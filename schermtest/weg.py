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

JA = ('Allow','Move to trash','Trash','Restore','Move','Delete')
def android(naam, ja=True, w=4):
    time.sleep(1.5); f(naam)
    for k in (JA if ja else ('Deny','Cancel',"Don\u2019t allow","Don't allow")):
        if zoek1(k): op(k, w); return
    print('GEEN ANDROID-VRAAG')
def sommen(): return sh('shell','cd /sdcard; find DCIM Pictures -type f -exec sha256sum {} +')
def snel_ja():
    # zonder eerst het scherm uit te lezen: dat duurt langer dan de melding in beeld staat
    p = zoek('Allow'); print('tik Allow', p); tik(*p, 2.5)
def terug(n=1):
    for _ in range(n): sh('shell','input','keyevent','4'); time.sleep(1.5)
voor = sommen(); print('bestanden', len(voor.splitlines()))
op('IMG_g-pas.jpg', 3); f('foto-geopend')
op('Verwijderen', 1); android('vraag', ja=False); f('na-nee')
op('Verwijderen', 1); snel_ja(); foto('na-ja'); tik(.63,.167,1); android('vraag-terug'); f('teruggezet')
print('ongewijzigd na terugzetten', set(sommen().splitlines()) == set(voor.splitlines()))
op('Verwijderen', 1); android('vraag-3'); time.sleep(7); f('melding-weg'); terug(); time.sleep(2); f('overzicht')
op('VID_z-film.mp4', 4); tik(.5,.45,3); op('Verwijderen', 1); android('video-vraag'); f('na-video')
print(sh('shell','dumpsys media.metrics | tail -3')[:300]); terug()
# de laatste foto van een map
op('Mappen', 3)
for _ in range(4):
    if zoek1('2026-11 Japanreis'): break
    veeg(.5,.75,.5,.4,400)
op('2026-11 Japanreis', 3); f('map-met-een-foto'); tik(.17,.2,3); op('Verwijderen', 1); android('laatste-vraag'); time.sleep(2); f('na-laatste')
op('Mappen', 2)
# zoeken: resultaat klopt daarna nog
op('Alles', 2); op('Zoeken', 3); sh('shell','input','text','japan'); time.sleep(3); terug(); f('gezocht'); tik(.17,.35,3); op('Verwijderen', 1); android('zoek-vraag'); terug(); time.sleep(3); f('gezocht-na'); op('Alles', 2)
# prullenbak
op('Mappen', 3)
for _ in range(6):
    if zoek1('Prullenbak'): break
    veeg(.5,.75,.5,.3,300)
f('mappen-onderaan'); op('Prullenbak', 3); f('prullenbak'); tik(.17,.25,1); tik(.5,.25,1); f('twee-gekozen'); op('2 terugzetten', 1); android('zet-terug'); time.sleep(2); f('prullenbak-na')
na = sommen(); print('weg', len(voor.splitlines()) - len(na.splitlines()), 'inhoud gelijk', set(l.split()[0] for l in na.splitlines()) <= set(l.split()[0] for l in voor.splitlines()))
print('\n'.join(sorted(set(voor.splitlines()) - set(na.splitlines()))))
print(sh('shell','ls -la /sdcard/DCIM/Camera | grep trashed'))
print('CRASH', sh('logcat','-b','crash','-d')[-3000:])
print(sh('shell','logcat -d | grep -E "LtcIndex|LtcZoek|AndroidRuntime" | tail -20'))
