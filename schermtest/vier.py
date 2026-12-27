"""Zet voorbeeldfoto's op de emulator, loopt de app door en maakt schermafbeeldingen."""
import functools, glob, os, random, re, subprocess, time, datetime as dt, shutil
from PIL import Image
print = functools.partial(print, flush=True)
UIT = 'schermbeelden'; os.makedirs(UIT, exist_ok=True)
def sh(*a, ok=True, bytes_=False):
    try: r = subprocess.run(['adb', *a], capture_output=True, timeout=90)
    except subprocess.TimeoutExpired: print('TE LANG', a[:4]); return b'' if bytes_ else ''
    if ok and r.returncode: print('LET OP', a, r.stderr[-300:])
    return r.stdout if bytes_ else r.stdout.decode(errors='ignore')
r = random.Random(1); fotos = sorted(glob.glob('schermtest/fotos/*.jpg'))
plekken = [('TW',25.04,121.53,.25,150),('TW',24.15,120.66,.3,40),('TW',22.63,120.30,.1,30),('JP',35.0,135.76,.05,60),('JP',35.68,139.70,.08,50),
           ('JP',26.21,127.68,.1,30),('NL',51.92,4.47,.1,45),('NL',52.37,4.90,.05,20),('MA',35.17,-2.93,.05,18),('ID',-6.2,106.84,.05,9)]
def graden(x):
    x = abs(x); g = int(x); m = int((x-g)*60); return (float(g), float(m), round(((x-g)*60-m)*60, 2))
os.makedirs('dcim', exist_ok=True); os.makedirs('wa', exist_ok=True); t = dt.datetime(2026,12,20,16,42); n = 0
for land, la, lo, sp, aantal in plekken:
    for _ in range(9):
        t -= dt.timedelta(hours=r.uniform(1,30)); n += 1; f = r.choice(fotos)
        a, o = la + r.gauss(0, sp/3), lo + r.gauss(0, sp/3); s = t.strftime('%Y:%m:%d %H:%M:%S').encode()
        ex = Image.Exif(); ex[271] = 'Xiaomi'; ex.get_ifd(34665).update({36867: s.decode(), **({36881: '+08:00'} if land in ('TW','JP') else {})})
        ex.get_ifd(34853).update({1:'N' if a>=0 else 'S',2:graden(a),3:'E' if o>=0 else 'W',4:graden(o)})
        d = f'dcim/IMG_{t:%Y%m%d_%H%M%S}.jpg'; Image.open(f).save(d, exif=ex, quality='keep')
for i, f in enumerate(fotos[:6]): shutil.copy(f, f'wa/IMG-20261223-WA000{i}.jpg')
sh('shell','settings','put','global','hide_error_dialogs','1')
sh('shell','mkdir','-p','/sdcard/DCIM/Camera','/sdcard/Pictures/Fotobibliotheek/2026/Japan','/sdcard/Android/media/com.whatsapp/WhatsApp/Media')
time.sleep(20); W='"/sdcard/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"'
sh('push','dcim','/data/local/tmp/'); sh('push','wa','/data/local/tmp/')
sh('shell',f'mkdir -p {W} "/sdcard/Pictures/Fotobibliotheek/2025/Marokko"; cp /data/local/tmp/wa/* {W}/; mkdir -p "/sdcard/Pictures/Fotobibliotheek/2026/2026-11 Japanreis" "/sdcard/Pictures/Fotobibliotheek/2026/2026-12 Japan"; cp /data/local/tmp/wa/*0.jpg /data/local/tmp/wa/*1.jpg "/sdcard/Pictures/Fotobibliotheek/2026/2026-12 Japan/"; cp /data/local/tmp/wa/*2.jpg "/sdcard/Pictures/Fotobibliotheek/2026/2026-11 Japanreis/"; cd /data/local/tmp/dcim; ls | tail -12 | while read f; do cp $f /sdcard/Pictures/Fotobibliotheek/2026/Japan/; done; ls | head -5 | while read f; do cp $f /sdcard/Pictures/Fotobibliotheek/2025/Marokko/; done; ls | sed -n 5,40p | while read f; do cp $f /sdcard/DCIM/Camera/; done')
sh('push','schermtest/echt','/data/local/tmp/'); sh('shell','cd /data/local/tmp/echt; for f in $(ls); do sleep 1.2; case $f in *.mp4) cp $f /sdcard/DCIM/Camera/VID_$f;; *) cp $f /sdcard/DCIM/Camera/IMG_$f;; esac; done')
print(sh('shell',f'ls /sdcard/DCIM/Camera | wc -l; ls {W} | wc -l'))
sh('shell','content','call','--uri','content://media','--method','scan_volume','--arg','external_primary'); time.sleep(8)
sh('install','-r', glob.glob('app/build/outputs/apk/release/*.apk')[0]); sh('logcat','-c')
b, h = map(int, re.search(r'(\d+)x(\d+)', sh('shell','wm','size')).groups()); beeld = 0
def foto(naam):
    global beeld; beeld += 1; open(f'{UIT}/{beeld:02d}-{naam}.png','wb').write(sh('exec-out','screencap','-p',bytes_=True)); print(beeld, naam)
def tik(x, y, w=1.5): sh('shell','input','tap',str(int(x*b if x<=1 else x)),str(int(y*h if y<=1 else y))); time.sleep(w)
def zoek(tekst, pogingen=4):
    for _ in range(pogingen):
        w = zoek1('Wait')
        if w: print('systeemvenster weg'); tik(*w, 6)
        p = zoek1(tekst)
        if p: return p
        time.sleep(2)
def zoek1(tekst):
    sh('shell','rm','-f','/sdcard/u.xml', ok=False); sh('shell','uiautomator','dump','/sdcard/u.xml', ok=False); x = sh('shell','cat','/sdcard/u.xml', ok=False) or ''
    for m in re.finditer(r'<node [^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
        k = m.group(0)
        if f'text="{tekst}"' in k or f'content-desc="{tekst}"' in k: a,c,d,e = map(int, m.groups()); return (a+d)/2,(c+e)/2
def op(tekst, w=1.5):
    p = zoek(tekst); print('tik', tekst, p)
    if p: tik(*p, w)
    return p
def veeg(x1,y1,x2,y2,ms=300,w=1): sh('shell','input','swipe',*(str(int(v)) for v in (x1*b,y1*h,x2*b,y2*h)),str(ms)); time.sleep(w)

def teksten():
    sh('shell','rm','-f','/sdcard/u.xml', ok=False); sh('shell','uiautomator','dump','/sdcard/u.xml', ok=False); x = sh('shell','cat','/sdcard/u.xml', ok=False) or ''
    return [t for t in re.findall(r'(?:text|content-desc)="([^"]+)"', x)]
def f(naam): foto(naam); print('   ', teksten()[:40])
# helemaal nieuw: geen rechten, geen eerdere keer
sh('shell','am','start','-W','-n','nl.ltc.galerij/.MainActivity'); time.sleep(12); f('app-geopend')
for k in ('Toegang geven','Geef toegang','Toestaan','Foto\'s toestaan'):
    if zoek1(k): op(k, 4); break
f('na-eerste-knop')
if not (op('Allow all', 1) or op('Allow', 1)): print('GEEN TOESTEMMINGSVENSTER')
f('meteen-na-toestaan'); time.sleep(8); f('even-later')

def sommen(): return sh('shell','cd /sdcard; find DCIM Pictures -type f -name "[A-Z]*" -exec sha256sum {} +')
def terug(n=1):
    for _ in range(n): sh('shell','input','keyevent','4'); time.sleep(1.5)
voor = sommen(); print('bestanden', len(voor.splitlines()))


def weg(): return int(sh('shell','ls -a /sdcard/DCIM/Camera | grep -c trashed', ok=False).strip() or 0)
def cellen(): return [t for t in teksten() if re.match(r'(IMG|VID)', t)]
def open_foto(naam, w=2.5): return op(naam, w)
def in_viewer(): return zoek1('Delen') is not None
def melding(*a): print('>>', *a)
sh('shell','cmd','appops','set','nl.ltc.galerij','MANAGE_MEDIA','allow')
print(cellen())
# 1. twee achter elkaar, daarna samen terug
open_foto('IMG_4-voertuig.jpg'); V = zoek('Verwijderen'); tik(*V, .9); tik(*V, .5); foto('twee-weg'); melding('nog niets in prullenbak', weg())
t = zoek1('Terugzetten'); tik(*t, 1.5) if t else melding('GEEN KNOP'); f('samen-terug'); melding('prullenbak', weg())
# 2. twee weg, dan omlaag vegen: balk ook in het overzicht
tik(*V, .9); tik(*V, .5); veeg(.5,.35,.5,.8,250,.8); foto('overzicht-met-balk'); print(cellen()); t = zoek1('Terugzetten'); tik(*t, 1.5) if t else melding('GEEN KNOP'); f('overzicht-terug')
# 3. twee weg en wachten
open_foto('IMG_4-voertuig.jpg'); tik(*V, .9); tik(*V, .5); time.sleep(11); f('balk-weg'); melding('nu 2 in prullenbak', weg())
# 4. een weg en de app meteen dicht
tik(*V, .4); sh('shell','am','force-stop','nl.ltc.galerij'); melding('app dicht, nog 2', weg())
sh('shell','am','start','-W','-n','nl.ltc.galerij/.MainActivity'); time.sleep(6); f('opnieuw-open'); melding('nu 3', weg())
# 5. trekken zonder los te laten, terugduwen
n = cellen()[0]; open_foto(n)
def beweeg(soort, x, y): sh('shell','input','motionevent',soort,str(int(x*b)),str(int(y*h)))
beweeg('DOWN',.5,.4)
for y in (.42,.45,.5,.55): beweeg('MOVE',.5,y)
foto('half-omlaag')
for y in (.5,.45,.4): beweeg('MOVE',.5,y)
beweeg('UP',.5,.4); time.sleep(1); foto('teruggeduwd'); melding('nog in viewer', in_viewer())
# 6. omhoog en schuin sluiten niet
veeg(.5,.7,.5,.3,250); melding('na omhoog in viewer', in_viewer())
voor_ = [t for t in teksten()][:4]; veeg(.8,.45,.2,.55,250,1.5); melding('schuin bladert', in_viewer(), voor_, teksten()[:4])
# 7. ingezoomd: niet sluiten
x = int(.5*b); y = int(.45*h); sh('shell',f'input tap {x} {y} & sleep 0.12; input tap {x} {y}'); time.sleep(1.5); foto('ingezoomd'); veeg(.5,.35,.5,.7,250); foto('ingezoomd-veeg'); melding('ingezoomd in viewer', in_viewer())
terug(1) if in_viewer() or not zoek1('Mappen') else None
# 8. ver doorbladeren, dan omlaag: het overzicht staat bij die foto
time.sleep(1); open_foto(cellen()[0])
for _ in range(45): sh('shell','input','swipe',str(int(.85*b)),str(int(.4*h)),str(int(.15*b)),str(int(.4*h)),'120')
time.sleep(1.5); laatste = [t for t in teksten() if re.match(r'(IMG|VID)', t)]; f('ver-gebladerd'); veeg(.5,.35,.5,.8,250,1.5); f('terug-bij-foto'); melding('laatste', laatste, 'zichtbaar', set(laatste) & set(cellen()))
# 9. video: stil sluit, spelend niet
op('Alles', 2)
for _ in range(8):
    if zoek1('VID_z-film.mp4'): break
    veeg(.4,.3,.4,.8,200)
open_foto('VID_z-film.mp4', 3); veeg(.5,.3,.5,.75,250,1.5); melding('stille video dicht', not in_viewer()); foto('video-dicht')
open_foto('VID_z-film.mp4', 3); tik(.5,.35,1); veeg(.5,.3,.5,.75,250,.5); foto('spelende-video'); tik(.5,.3,1); melding('spelende video nog open', in_viewer() or teksten()[:6]); terug(1)
# 10. in een map, en Structuur
op('Mappen', 3); op('Camera', 3); c = cellen(); open_foto(c[2]); veeg(.5,.35,.5,.8,250,1.5); f('map-na-sluiten')
op('Structuur', 3); f('structuur')
# 11. bijwerken vanaf de vorige versie van de index
sh('root'); time.sleep(4); sh('shell','am','force-stop','nl.ltc.galerij'); D='/data/data/nl.ltc.galerij/databases/index.db'
print(sh('shell',f'sqlite3 {D} "select count(*) from media; select count(*) from wacht; drop table wacht; pragma user_version=4;"'))
sh('shell','am','start','-W','-n','nl.ltc.galerij/.MainActivity'); time.sleep(5); f('na-bijwerken'); print('versie', sh('shell',f'sqlite3 {D} "pragma user_version; select count(*) from media; select count(*) from wacht;"'))
na = sommen().splitlines(); print('weg of anders'); print('\n'.join(sorted(set(voor.splitlines()) - set(na))))
print(sh('shell','ls -la /sdcard/DCIM/Camera | grep trashed')); print('CRASH', sh('logcat','-b','crash','-d')[-3000:])
