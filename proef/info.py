"""Wat laat Info zien bij foto's uit WhatsApp? Verzonnen foto's op een nagebootste telefoon; print de teksten van het scherm."""
import functools, glob, os, re, struct, subprocess, time
from PIL import Image
print = functools.partial(print, flush=True)
APP = "nl.ltc.galerij"; os.makedirs("beelden", exist_ok=True); os.makedirs("f", exist_ok=True)


def adb(*a, b=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=600)
    return r.stdout if b else (r.stdout + r.stderr).decode(errors="replace").strip()


VOL = ["-Make=Merk", "-Model=Toestel 5", "-LensModel=Hoofdcamera", "-DateTimeOriginal=2026:05:04 18:30:00", "-OffsetTimeOriginal=+09:00", "-FNumber=1.8",
       "-ExposureTime=1/120", "-ISO=100", "-FocalLength=5.4", "-FocalLengthIn35mmFormat=24"]
PLEK = ["-GPSLatitude=10.5", "-GPSLatitudeRef=N", "-GPSLongitude=20.25", "-GPSLongitudeRef=E"]
for i, n in enumerate(("VOL", "PIEXIF", "LEEG", "KAAL", "NIEUW")):
    Image.new("RGB", (1200, 900), (40 * i, 120, 200 - 30 * i)).save(f"f/{n}.jpg", quality=85)
for n in ("VOL", "LEEG", "NIEUW"):
    subprocess.run(["exiftool", "-q", "-overwrite_original", *VOL, *PLEK, f"f/{n}.jpg"], check=True)
import piexif
piexif.insert(piexif.dump({"0th": {271: "Merk", 272: "Toestel 5"}, "Exif": {36867: "2026:05:04 18:30:00"},
                           "GPS": {1: "N", 2: ((10, 1), (30, 1), (0, 1)), 3: "E", 4: ((20, 1), (15, 1), (0, 1))}}), "f/PIEXIF.jpg")
# zoals Android de plek leegmaakt: het vak blijft, de cijfers worden nul
b = bytearray(open("f/LEEG.jpg", "rb").read()); eind = "<" if b[b.find(b"Exif\0\0") + 6:][:2] == b"II" else ">"
for g in (10, 20):
    k = b.find(struct.pack(eind + "II", g, 1)); assert k > 0; b[k:k + 24] = bytes(24)
open("f/LEEG.jpg", "wb").write(b)
print(subprocess.run(["exiftool", "-G1", "-GPSLatitude", "-Model", "-DateTimeOriginal", "f"], capture_output=True, text=True).stdout)

W = "/sdcard/Android/media/com.whatsapp/WhatsApp/Media"
for _ in range(60):
    if "ok" in adb("shell", "mkdir -p /sdcard/DCIM/x && echo ok"): break
    time.sleep(2)
adb("shell", f"mkdir -p '{W}/WhatsApp Documents' '{W}/WhatsApp Images'")
for n in ("VOL", "PIEXIF", "LEEG"): print(adb("push", f"f/{n}.jpg", f"{W}/WhatsApp Documents/{n}.jpg")[-60:])
adb("push", "f/KAAL.jpg", f"{W}/WhatsApp Images/KAAL.jpg")
# pas verder als Android de vier foto's echt kent
for _ in range(20):
    adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary"); time.sleep(4)
    q = adb("shell", "content", "query", "--uri", "content://media/external/images/media", "--projection", "_display_name")
    if q.count("Row:") >= 4: break
    for n in ("VOL", "PIEXIF", "LEEG"): adb("push", f"f/{n}.jpg", f"{W}/WhatsApp Documents/{n}.jpg")
    adb("push", "f/KAAL.jpg", f"{W}/WhatsApp Images/KAAL.jpg")
print("MediaStore:", q)
print(adb("install", "-r", glob.glob("app/build/outputs/apk/release/*.apk")[0])[-60:])
for r in ("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_VISUAL_USER_SELECTED", "ACCESS_MEDIA_LOCATION"):
    adb("shell", "pm", "grant", APP, f"android.permission.{r}")


def knopen():
    adb("shell", "rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml"); x = adb("shell", "cat", "/sdcard/u.xml"); uit = []
    for m in re.finditer(r'<node [^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
        a, c, d, e = map(int, m.groups())
        for t in re.findall(r'(?:text|content-desc)="([^"]+)"', m.group(0)): uit.append((t, (a + d) // 2, (c + e) // 2))
    return uit


def tik(tekst, w=2.5):
    for _ in range(6):
        k = knopen()
        for t, x, y in k:
            if t == "Wait": adb("shell", "input", "tap", str(x), str(y)); time.sleep(4)
        raak = [(x, y) for t, x, y in k if t == tekst or t.startswith(tekst + ".") or t.startswith(tekst + ",")]
        if raak: adb("shell", "input", "tap", *map(str, raak[0])); time.sleep(w); return True
        time.sleep(2)
    print("NIET GEVONDEN", tekst, [t for t, _, _ in k][:40]); return False


def foto(n): open(f"beelden/{n}.png", "wb").write(adb("exec-out", "screencap", "-p", b=True))


def terug_tot(tekst):
    for _ in range(6):
        if any(t.startswith(tekst) for t, _, _ in knopen()) and not any(t == "Info" or t == "Close sheet" for t, _, _ in knopen()): return
        adb("shell", "input", "keyevent", "4"); time.sleep(2.5)


def info(n, lijst="Mappen"):
    if not tik(n): return
    tik("Info", 5); foto(n); print("INFO", n, "|", " | ".join(t for t, _, _ in knopen())); terug_tot(lijst)


adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity"); time.sleep(20)
tik("Zoeken", 4); foto("k0-zoek"); print("ZOEK", [t for t, _, _ in knopen()][:30])
tik("Datum", 3); foto("k1-datum"); tik("Kies dagen…", 4); foto("k2-kalender"); print("KAL", [t for t, _, _ in knopen()][:20])
def titel(): return next((t for t, _, _ in knopen() if re.fullmatch(r"[a-z]+ \d{4}", t)), "?")
for _ in range(2): tik("Vorige maand", 1.5)
print("MAAND", titel())
tik(titel(), 2); foto("k4-maanden"); tik("mei", 3); print("NA MEI", titel())
tik("6 mei 2026", 1.5); tik("4 mei 2026", 1.5); foto("k5-reeks"); print("REEKS", [t for t, _, _ in knopen()][:12])
k = [(x, y) for t, x, y in knopen() if t == "Zoeken"]; adb("shell", "input", "tap", *map(str, max(k, key=lambda p: p[1]))); time.sleep(5)
foto("k6-uitslag"); print("UITSLAG", [t for t, _, _ in knopen()][:25])
print("CRASH", adb("logcat", "-b", "crash", "-d")[-1500:])
