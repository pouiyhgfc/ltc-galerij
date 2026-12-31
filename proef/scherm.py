"""Loopt de app door op een echte Android en controleert wat er op de opslag gebeurt. Uitslag in uitslag/."""
import os, re, subprocess, time, traceback, io, random, zipfile
from PIL import Image, ImageDraw

PKG = "nl.ltc.bestanden.proef"
S = "/storage/emulated/0"
UIT = "uitslag/scherm"
os.makedirs(UIT, exist_ok=True)
fouten = []


def adb(*a, binair=False, tijd=180):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=tijd)
    return r.stdout if binair else r.stdout.decode(errors="replace")


def sh(opdracht, tijd=180):
    return adb("shell", opdracht, tijd=tijd)


def beeld(naam):
    png = adb("exec-out", "screencap", "-p", binair=True)
    b = Image.open(io.BytesIO(png)).convert("RGB")
    b.thumbnail((720, 1200))
    b.save(f"{UIT}/{naam}.jpg", quality=80)


def boom():
    for _ in range(4):
        sh("rm -f /sdcard/ui.xml; uiautomator dump /data/local/tmp/ui.xml > /dev/null 2>&1")
        x = sh("cat /data/local/tmp/ui.xml")
        if "<node" in x:
            return x
        time.sleep(0.5)
    return ""


def vind(tekst, deel=False):
    for m in re.finditer(r"<node [^>]*>", boom()):
        n = m.group(0)
        t = re.search(r'text="([^"]*)"', n).group(1)
        d = re.search(r'content-desc="([^"]*)"', n).group(1)
        if tekst in (t, d) or (deel and (tekst in t or tekst in d)):
            x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def wacht(tekst, deel=False, sec=12):
    eind = time.time() + sec
    while time.time() < eind:
        p = vind(tekst, deel)
        if p:
            return p
        time.sleep(0.3)
    raise AssertionError(f"niet in beeld: {tekst}")


def tik(tekst, deel=False, sec=12):
    x, y = wacht(tekst, deel, sec)
    sh(f"input tap {x} {y}")
    time.sleep(0.7)


def terug():
    sh("input keyevent 4")
    time.sleep(0.6)


def lees(pad):
    return sh(f"cat '{S}/{pad}' 2>/dev/null")


def is_er(pad):
    return "ja" in sh(f"[ -e '{S}/{pad}' ] && echo ja")


def zeker(waar, wat):
    print(("GOED  " if waar else "FOUT  ") + wat, flush=True)
    if not waar:
        fouten.append(wat)


def start():
    sh(f"am start -W -n {PKG}/nl.ltc.bestanden.MainActivity")
    time.sleep(1.5)


def stop():
    sh(f"am force-stop {PKG}")


def foto(pad, i):
    r = random.Random(i)
    b = Image.new("RGB", (1600, 1200), tuple(r.randrange(40, 200) for _ in range(3)))
    t = ImageDraw.Draw(b)
    for _ in range(12):
        x, y = r.randrange(1600), r.randrange(1200)
        t.ellipse([x, y, x + r.randrange(80, 500), y + r.randrange(80, 500)], fill=tuple(r.randrange(256) for _ in range(3)))
    b.save(pad, quality=88)


def klaarzetten():
    adb("root"); time.sleep(3); adb("wait-for-device")
    print(adb("install", "-r", "-g", "uitslag/LTC-Bestanden.apk"))
    w = "/tmp/proef"
    for d in ("DCIM/Camera", "Pictures/Fotobibliotheek/2026/Okinawa", "Download/Reis", "Documents/School", "Documents/Bewaard"):
        os.makedirs(f"{w}/{d}", exist_ok=True)
    for i in range(30):
        foto(f"{w}/DCIM/Camera/IMG_2026{i:04}.jpg", i)
    for i in range(6):
        foto(f"{w}/Pictures/Fotobibliotheek/2026/Okinawa/zee{i}.jpg", 100 + i)
        foto(f"{w}/Download/Reis/strand{i}.jpg", 200 + i)
    for n in ("Factuur.pdf", "Notities.txt", "Een hele lange bestandsnaam van een verslag dat niet op een regel past versie 12 definitief.docx", "Lied.mp3", "app.apk"):
        open(f"{w}/Download/{n}", "w").write("nieuw " + n)
    open(f"{w}/Documents/Factuur.pdf", "w").write("oud Factuur.pdf")
    open(f"{w}/Documents/School/rooster.txt", "w").write("rooster")
    with zipfile.ZipFile(f"{w}/Download/Pakket.zip", "w") as z:
        z.writestr("leesmij.txt", "hallo"); z.writestr("map/diep.txt", "diep")
    for d in os.listdir(w):
        adb("push", f"{w}/{d}", f"{S}/", tijd=600)
    # rechtstreeks op schijf, anders duurt het minuten
    sh("mkdir -p /data/media/0/Download/Veel && cd /data/media/0/Download/Veel && for i in $(seq 1 10000); do echo -n > bestand$i.txt; done; chown -R media_rw:media_rw /data/media/0/Download/Veel", tijd=600)
    sh(f"dd if=/dev/urandom of={S}/Download/film.mp4 bs=1048576 count=900", tijd=600)
    sh(f"content call --method scan_volume --uri content://media --arg external_primary", tijd=300)
    sh("settings put system screen_off_timeout 1800000; settings put global window_animation_scale 1; logcat -c")


def stap(naam, f):
    print(f"\n== {naam}", flush=True)
    try:
        f()
    except Exception as e:
        fouten.append(f"{naam}: {e}")
        print("FOUT  " + naam + ": " + "".join(traceback.format_exception_only(e)).strip(), flush=True)
        beeld("fout-" + re.sub(r"\W+", "-", naam))
        stop(); start()


def toegang():
    start(); beeld("01-toegang")
    zeker(vind("Toegang geven") is not None, "vraagt eerst toegang")
    sh(f"appops set --uid {PKG} MANAGE_EXTERNAL_STORAGE allow")
    stop(); start(); wacht("Download"); beeld("02-start")


def bladeren():
    tik("Download"); beeld("03-download-open")
    tik("Reis"); time.sleep(1); beeld("04-fotos")
    terug(); terug()
    zeker(vind("Factuur.pdf") is None, "terug klapt Download dicht")


def veel():
    tik("Download"); sh("logcat -c"); tik("Veel"); time.sleep(3)
    regel = re.findall(r"map geopend in \d+ ms", sh("logcat -d -s LTC"))
    print("10.000 bestanden:", regel)
    zeker(bool(regel) and int(re.findall(r"\d+", regel[-1])[0]) < 3000, "10.000 bestanden open binnen 3 s op deze langzame telefoon")
    beeld("05-veel")
    sh(f"dumpsys gfxinfo {PKG} reset")
    for _ in range(12):
        sh("input swipe 500 1800 500 500 120"); time.sleep(0.4)
    g = sh(f"dumpsys gfxinfo {PKG}")
    print("scrollen:", *re.findall(r"(?:Total frames rendered|Janky frames|50th percentile|90th percentile|95th percentile|Number Missed Vsync): .*", g)[:6], sep="\n  ")
    for _ in range(14):
        sh("input swipe 500 500 500 1900 80")
    time.sleep(1.5); terug(); terug()


def verplaatsen():
    # paneel B naar Documents
    tik("Paneel B", True); time.sleep(0.6); tik("Documents"); beeld("06-paneel-b")
    tik("Paneel A", True); time.sleep(0.6); tik("Download")
    tik("Notities.txt kiezen"); tik("Factuur.pdf kiezen"); beeld("07-gekozen")
    tik("Verplaats"); time.sleep(1); beeld("08-doel")
    wacht("Verplaats naar Documents")
    zeker(True, "knop noemt de doelmap")
    tik("Verplaats naar Documents"); time.sleep(1); beeld("09-conflict")
    zeker(lees("Download/Notities.txt") == "nieuw Notities.txt", "er gebeurt niets vóór het antwoord")
    tik("Overschrijf"); tik("Ga door"); time.sleep(2); beeld("10-verplaatst")
    zeker(lees("Documents/Notities.txt") == "nieuw Notities.txt" and not is_er("Download/Notities.txt"), "Notities verplaatst")
    zeker(lees("Documents/Factuur.pdf") == "nieuw Factuur.pdf" and not is_er("Download/Factuur.pdf"), "Factuur overschreven")
    zeker("oud Factuur.pdf" in sh(f"cat {S}/.LTC-Prullenbak/items/*/inhoud"), "oude Factuur ligt in de prullenbak")
    zeker(vind("Notities.txt") is None, "lijst is meteen bijgewerkt")


def verwijderen():
    tik("Lied.mp3 kiezen"); tik("Verwijder"); time.sleep(1)
    tik("Pakket.zip kiezen"); tik("Verwijder"); time.sleep(1); beeld("11-verwijderd")
    zeker(not is_er("Download/Lied.mp3") and not is_er("Download/Pakket.zip"), "twee keer verwijderd")
    tik("Terugzetten"); time.sleep(1.5)
    zeker(lees("Download/Lied.mp3") == "nieuw Lied.mp3" and is_er("Download/Pakket.zip"), "beide in één keer teruggezet")
    tik("Prullenbak"); time.sleep(1); beeld("12-prullenbak")
    tik("Factuur.pdf"); tik("Zet terug"); time.sleep(1.5); terug()
    zeker(lees("Documents/Factuur (2).pdf") == "oud Factuur.pdf", "bezet: teruggezet met een nummer ernaast")


def uitpakken():
    tik("Pakket.zip"); time.sleep(1); beeld("13-zip")
    tik("Uitpakken in Download"); time.sleep(1.5)
    zeker(lees("Download/Pakket/map/diep.txt") == "diep", "zip uitgepakt")


def nieuwe_map():
    tik("Nieuwe map"); sh("input text Zomer"); time.sleep(0.5); beeld("14-nieuwe-map"); tik("Maken"); time.sleep(1)
    zeker(is_er("Download/Zomer"), "map gemaakt")
    tik("Zomer kiezen"); tik("Meer"); beeld("15-meer"); tik("Hernoemen"); time.sleep(0.5)
    sh("input text Winter"); tik("Hernoem"); time.sleep(1)
    zeker(is_er("Download/Winter") and not is_er("Download/Zomer"), "map hernoemd")
    tik("Winter kiezen"); tik("Meer"); tik("Bij favorieten"); time.sleep(0.5)
    tik("Favorieten"); beeld("16-favorieten"); zeker(vind("Winter") is not None, "favoriet staat erin"); tik("Mappen")


def fotolijst():
    def rijen(map_):
        return len(re.findall(re.escape(map_), sh("content query --uri content://media/external/images/media --projection _data")))
    voor = rijen("Download/Reis/")
    tik("Reis kiezen"); tik("Verplaats"); time.sleep(1); tik("Verplaats naar Documents"); time.sleep(5)
    na_oud, na_nieuw = rijen("Download/Reis/"), rijen("Documents/Reis/")
    print("fotolijst van Android:", voor, "->", na_oud, "oud en", na_nieuw, "nieuw")
    zeker(voor == 6 and na_oud == 0 and na_nieuw == 6, "Android (en dus LTC Galerij) ziet de verplaatste foto's")


def zoeken():
    tik("Zoeken"); sh("input text zee3"); time.sleep(3); beeld("17-zoeken")
    zeker(vind("zee3.jpg") is not None, "zoeken vindt zee3.jpg")
    tik("Toon in map"); time.sleep(1.5); beeld("18-toon-in-map")
    zeker(vind("laptop", True) is not None, "fotomap laat de laptopregel zien")


def opslag():
    tik("Opslag"); time.sleep(6); beeld("19-opslag")
    zeker(vind("Download") is not None, "opslag gemeten"); tik("Download"); time.sleep(1); beeld("20-opslag-download"); terug(); tik("Mappen")


def instellingen():
    tik("Instellingen"); beeld("21-instellingen"); terug()


def liggend():
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(3); beeld("22-liggend")
    zeker(vind("Paneel A", True) is not None, "liggend werkt"); sh("settings put system user_rotation 0"); time.sleep(2)


def groot(doden):
    def f():
        sh(f"rm -rf {S}/Documents/film.mp4"); stop(); start()
        for _ in range(4):
            if vind("film.mp4 kiezen"): break
            tik("Download")
        tik("film.mp4 kiezen"); tik("Kopieer"); time.sleep(1); tik("Kopieer naar", True)
        time.sleep(1.2)
        if vind("Toestaan", True) or vind("Allow"): tik("Allow")
        if doden:
            beeld("23-bezig")
            halve = sh(f"ls -la {S}/Documents/ | grep ltc-tmp")
            print("tijdens:", halve.strip()); sh("input keyevent 3"); pid = sh(f"pidof {PKG}").strip(); sh(f"kill -9 {pid}")
            zeker(not is_er("Documents/film.mp4") and bool(halve), "na afschieten geen half bestand onder de echte naam")
            start(); time.sleep(2)
            zeker(sh(f"ls -a {S}/Documents | grep ltc-tmp").strip() == "", "tijdelijk bestand opgeruimd bij het openen")
            zeker(sh(f"stat -c %s {S}/Download/film.mp4").strip() == str(900 << 20), "origineel is heel")
        else:
            sh("input keyevent 3"); time.sleep(1)
            print("dienst:", "isForeground=true" in sh(f"dumpsys activity services {PKG}"))
            sh("input keyevent 223")
            t = time.time()
            while time.time() - t < 120 and not is_er("Documents/film.mp4"):
                time.sleep(1)
            sh("input keyevent 224; wm dismiss-keyguard")
            gelijk = sh(f"md5sum {S}/Download/film.mp4 {S}/Documents/film.mp4 | cut -c1-32 | uniq | wc -l", tijd=300).strip()
            zeker(gelijk == "1" and is_er("Documents/film.mp4"), f"900 MB gekopieerd met het scherm uit ({time.time() - t:.0f} s)")
            start(); beeld("24-klaar")
    return f


klaarzetten()
for naam, f in [("toegang", toegang), ("bladeren", bladeren), ("veel bestanden", veel), ("verplaatsen", verplaatsen), ("verwijderen", verwijderen),
                ("zip", uitpakken), ("nieuwe map", nieuwe_map), ("fotolijst", fotolijst), ("zoeken", zoeken), ("opslag", opslag),
                ("instellingen", instellingen), ("liggend", liggend), ("afgeschoten", groot(True)), ("scherm uit", groot(False))]:
    stap(naam, f)
crash = sh("logcat -d -b crash")
open("uitslag/crash.txt", "w").write(crash)
zeker(PKG not in crash.replace("Process: " + PKG + " has been killed", ""), "geen enkele crash")
print("\nEINDE:", "alles goed" if not fouten else f"{len(fouten)} fout: " + "; ".join(fouten))
