"""LTC-app (laptop) en LTC Galerij samen op een echte Android: twee exports zoals in het echt, met de galerij-app ertussen.
Vergelijkt daarna per bestand wat de galerij-app onthield met wat erin hoort te staan. Draait in de workflow Samen."""
import collections, glob, os, sqlite3, subprocess, sys, time, types
sys.path[:0] = ["ltc-app/tests", "ltc-app"]
import echte_android as ea

APP = "nl.ltc.galerij"


def adb(*a, t=300):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=t)
    return (r.stdout + r.stderr).decode(errors="replace").strip()


def index():
    """De index van de app zoals hij nu is: {pad: rij}"""
    os.makedirs("db", exist_ok=True)
    for f in glob.glob("db/*"):
        os.remove(f)
    for e in ("", "-wal", "-shm"):
        adb("pull", f"/data/data/{APP}/databases/index.db{e}", "db/")
    c = sqlite3.connect("db/index.db"); c.row_factory = sqlite3.Row
    return {f"{r['map']}/{r['naam']}": dict(r) for r in c.execute("select * from media")}


def open_app():
    print(adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity").replace("\n", " | ")[:200], flush=True)


def wacht(tekst, hoogstens=900):
    t0, vorig, stil = time.time(), None, 0
    while time.time() - t0 < hoogstens:
        time.sleep(15)
        x = index(); nu = (len(x), sum(r["metadataGelezen"] for r in x.values()), sum(r["lat"] is not None for r in x.values()))
        print(f"  {tekst} {time.time() - t0:.0f} s: {nu[0]} items, {nu[1]} gelezen, {nu[2]} met plek", flush=True)
        stil = stil + 1 if nu == vorig else 0
        vorig = nu
        if stil >= (2 if nu[0] and nu[0] == nu[1] else 6):
            break
    return x


def vergelijk(x, verwacht, tekst):
    C, vb = collections.Counter(), {}
    for p, v in verwacht.items():
        r = x.get(p)
        if r is None: u = "NIET IN DE APP"
        elif not r["metadataGelezen"] and (r["lat"] is None): u = "NIET GELEZEN"
        elif v["plek"] and r["lat"] is None: u = "PLEK MIST"
        elif v["plek"] and (abs(r["lat"] - v["plek"][0]) > .001 or abs(r["lon"] - v["plek"][1]) > .001): u = "ANDERE PLEK"
        elif not v["plek"] and r["lat"] is not None: u = "PLEK TE VEEL"
        else: u = "goed" if r["metadataGelezen"] else "goed, tijd volgt"
        C[v["soort"], "met plek" if v["plek"] else "zonder", u] += 1; vb.setdefault(u, p)
    print(tekst); [print("  ", n, *k) for k, n in sorted(C.items())]
    te = [p for p in x if p.startswith(ea.BIB) and p not in verwacht]
    print("   te veel in de app:", len(te), te[:2], flush=True)
    slecht = sum(n for k, n in C.items() if not k[2].startswith("goed")) + len(te)
    print("   voorbeelden", {k: v for k, v in vb.items() if not k.startswith("goed")}, flush=True)
    return slecht


def tussen(tel, oud):
    print(adb("root"), flush=True); time.sleep(5); adb("wait-for-device")
    print(adb("install", "-r", glob.glob("app/build/outputs/apk/release/*.apk")[0], t=600)[-200:], flush=True)
    for r in ("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_VISUAL_USER_SELECTED", "ACCESS_MEDIA_LOCATION"):
        adb("shell", "pm", "grant", APP, f"android.permission.{r}")
    open_app(); vergelijk(wacht("eerste keer"), oud, "NA DE EERSTE EXPORT")


tel, nu, mist, te = ea.main("/tmp/proef", tussen)
open_app(); x = wacht("na export")
adb("shell", "input", "keyevent", "3"); time.sleep(3); open_app(); time.sleep(10); x = wacht("nog eens openen", 120)
slecht = vergelijk(x, nu, "NA DE TWEEDE EXPORT, ZONDER LIJST")

# en nu zoals de laptop-app het na elke export doet: kijken of Android alles ziet, en de lijst geven
from kern import telefoonlijst
bib = "/tmp/proef/bib"
for p, v in nu.items():
    q = bib + p[len(ea.BIB):]
    os.makedirs(os.path.dirname(q), exist_ok=True); os.link(v["pad"], q)
os.makedirs("/tmp/proef/werk", exist_ok=True)
ctx = types.SimpleNamespace(telefoon=tel, cfg={"bibliotheek": bib, "werkmap": "/tmp/proef/werk", "exiftool": "exiftool",
                                               "telefoon_root": "/storage/emulated/0", "telefoon_bibliotheek": "Pictures/Fotobibliotheek"})
op_tel = {p[len(ea.BIB) + 1:]: v["g"] for p, v in nu.items()}
adb("shell", "am", "force-stop", APP)                       # ook als de app dicht is
t0 = time.time(); print("CONTROLE", telefoonlijst.controleer(ctx, op_tel), f"{time.time() - t0:.0f} s", flush=True)
print("STAND", telefoonlijst.stand(tel), "nog een lijst nodig:", telefoonlijst.moet_lijst(ctx, op_tel), flush=True)
slecht = vergelijk(index(), nu, "MET DE LIJST")
van, naar = next(iter(nu)), next(iter(nu.values()))["pad"]
from kern import zelfde
print("vingerafdruk gelijk:", tel.vingers([van])[van] == zelfde.vinger(naar))
print("gewone app mag er niet bij:", adb("shell", "dumpsys", "package", APP).count("android.permission.DUMP") > 0)
open_app(); time.sleep(8); adb("shell", "screencap", "-p", "/data/local/tmp/s.png")
print("LOG", adb("logcat", "-d", "-s", "LtcIndex", "LtcMeta", "LtcLaptop")[:3500])
crash = adb("logcat", "-b", "crash", "-d"); print("CRASH", crash[:3500])
sys.exit(1 if slecht or mist or te or APP in crash else 0)
