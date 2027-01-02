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

# dubbelen: verkleind via WhatsApp, andere metadata, twee vlak na elkaar, en een foto met alleen een andere plek
from PIL import ImageOps
D='schermtest/echt/'
def nieuw(bron, naam, tijd=None, plek=None, schaal=1.0, q=95, schuif=0, basis=1.0):
    im = Image.open(bron).convert('RGB'); w0, h0 = im.size
    if schuif or basis < 1: im = im.crop((int(schuif*w0), 0, int((schuif+basis)*w0), h0))
    if schaal != 1: im = im.resize((int(im.width*schaal), int(im.height*schaal)), Image.LANCZOS)
    ex = Image.Exif(); ex[271] = 'Xiaomi'
    if tijd: ex.get_ifd(34665).update({36867: tijd})
    if plek: ex.get_ifd(34853).update({1:'N',2:graden(plek[0]),3:'E',4:graden(plek[1])})
    im.save('dub/'+naam, quality=q, exif=ex)
os.makedirs('dub', exist_ok=True)
nieuw(D+'4-voertuig.jpg','IMG_20261001_100000.jpg','2026:10:01 10:00:00'); nieuw(D+'4-voertuig.jpg','IMG-20261002-WA0009.jpg',schaal=.6,q=55)
nieuw(D+'1-kop.jpg','IMG_20261003_100000.jpg','2026:10:03 10:00:00',basis=.97); nieuw(D+'1-kop.jpg','IMG_20261003_100002.jpg','2026:10:03 10:00:02',basis=.97,schuif=.002)
nieuw(D+'2-mens.jpg','IMG_20261004_100000.jpg','2026:10:04 10:00:00',(25.0330,121.5654)); nieuw(D+'2-mens.jpg','IMG_20261004_100000b.jpg','2026:10:04 10:00:00',(25.0331,121.5655))
sh('push','dub','/data/local/tmp/'); sh('shell','cp /data/local/tmp/dub/* /sdcard/DCIM/Camera/; cp /sdcard/DCIM/Camera/VID_z-film.mp4 /sdcard/Pictures/Fotobibliotheek/2026/VID_kopie.mp4')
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

from collections import Counter
def groot():  # echte uitslag volgens de bestanden zelf
    c = {}
    for r_ in voor.splitlines(): c.setdefault(r_.split('  ')[0], []).append(r_.split('  ')[1])
    return {k: v for k, v in c.items() if len(v) > 1}
melding('precies gelijk volgens sha256: groepen', len(groot()), 'weg', sum(len(v)-1 for v in groot().values()))

def beweeg(soort, x, y): sh('shell','input','motionevent',soort,str(int(x*b)),str(int(y*h)))






def lang(naam):
    p = zoek(naam); sh('shell','input','swipe',*(str(int(v)) for v in (p[0],p[1],p[0]+1,p[1])),'900'); time.sleep(1)
def gek(): return next((t for t in teksten() if t.endswith('gekozen')), None)
def in_map(): return zoek1('Camera') is not None and 'Alles' not in teksten()[:3]
def totaal(): return len(sommen().splitlines())
sh('shell','cmd','appops','set','nl.ltc.galerij','MANAGE_MEDIA','allow')
op('Alles', 2)
for k_ in range(6): veeg(.4,.3,.4,.8,120,.2)
time.sleep(1); c = cellen(); print(c[:9]); n0 = totaal()
lang(c[0]); foto('een-gekozen'); melding('1', gek()); tik(*zoek(c[1]), .8); tik(*zoek(c[3]), .8); f('drie-gekozen'); melding('3', gek())
tik(*zoek(c[1]), .8); melding('2 na uitzetten', gek()); veeg(.4,.7,.4,.4,200,1); melding('na scrollen', gek()); foto('na-scrollen'); veeg(.4,.4,.4,.8,200,1)
terug(1); melding('terug in Alles stopt', gek(), 'nog in app', zoek1('Mappen') is not None)
# verwijderen en samen terugzetten
c = cellen(); lang(c[0]); tik(*zoek(c[1]), .8); tik(*zoek(c[2]), .8); tik(*zoek('Verwijderen'), 1); foto('drie-weg'); t = zoek1('Terugzetten'); melding('balk', [x for x in teksten() if 'erwijderd' in x]); 
if t: tik(*t, 2)
melding('terug in beeld', cellen()[:3] == c[:3], 'aantal', totaal() - n0); f('weer-terug')
lang(c[0]); tik(*zoek(c[1]), .8); tik(*zoek('Verwijderen'), 1); time.sleep(13); melding('na wachten weg', totaal() - n0, [x in cellen() for x in c[:2]])
# delen
c = cellen(); lang(c[0]); tik(*zoek(c[1]), .8); tik(*zoek('Delen'), 4); foto('delen'); print(teksten()[:12]); terug(1.5); melding('na delen', gek())
if gek(): tik(*zoek('Kiezen stoppen'), 1)
melding('kruisje', gek())
# in een map: de terugknop hoort alleen het kiezen te stoppen
op('Mappen', 3); op('Camera', 3); c = cellen(); lang(c[0]); foto('map-gekozen'); melding('map', gek()); terug(1.5); foto('map-na-terug'); melding('kiezen weg', gek(), 'nog in de map', c[0] in cellen()); print(teksten()[:10])
op('Structuur', 3); print(teksten()[:14]); foto('structuur')
# zonder recht vraagt Android het
op('Alles', 2); sh('shell','cmd','appops','set','nl.ltc.galerij','MANAGE_MEDIA','deny'); c = cellen(); lang(c[0]); tik(*zoek(c[1]), .8); tik(*zoek('Verwijderen'), 3); foto('vraag'); print(teksten()[:8]); v_ = next((t for t in teksten() if t.lower() in ('allow','move to trash')), None); tik(*zoek(v_), 2) if v_ else None
foto('na-akkoord'); t = zoek1('Terugzetten'); melding('balk', t); 
print('CRASH', sh('logcat','-b','crash','-d')[-3000:]); print(sh('shell','logcat -d -s LtcDubbel')[-1500:])
