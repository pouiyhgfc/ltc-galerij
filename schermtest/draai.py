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
    for _ in range(1):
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
sh('shell',f'mkdir -p {W} "/sdcard/Pictures/Fotobibliotheek/2025/Marokko"; cp /data/local/tmp/wa/* {W}/; cd /data/local/tmp/dcim; ls | tail -12 | while read f; do cp $f /sdcard/Pictures/Fotobibliotheek/2026/Japan/; done; ls | head -5 | while read f; do cp $f /sdcard/Pictures/Fotobibliotheek/2025/Marokko/; done; ls | sed -n 5,40p | while read f; do cp $f /sdcard/DCIM/Camera/; done')
sh('push','schermtest/echt','/data/local/tmp/'); sh('shell','cd /data/local/tmp/echt; for f in $(ls); do sleep 1.2; case $f in *.mp4) cp $f /sdcard/DCIM/Camera/VID_$f;; *) cp $f /sdcard/DCIM/Camera/IMG_$f;; esac; done')
print(sh('shell',f'ls /sdcard/DCIM/Camera | wc -l; ls {W} | wc -l'))
sh('shell','content','call','--uri','content://media','--method','scan_volume','--arg','external_primary'); time.sleep(8)
sh('install','-r','-g', glob.glob('app/build/outputs/apk/release/*.apk')[0])
for p in ('READ_MEDIA_IMAGES','READ_MEDIA_VIDEO','ACCESS_MEDIA_LOCATION','READ_MEDIA_VISUAL_USER_SELECTED'): sh('shell','pm','grant','nl.ltc.galerij','android.permission.'+p, ok=False)
sh('logcat','-c'); print(sh('shell','dumpsys package nl.ltc.galerij | grep -i "permission.*granted"'))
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
print('api', sh('shell','getprop','ro.build.version.release'), sh('shell','appops get nl.ltc.galerij | grep -i location'))
sh('shell','am','start','-W','-n','nl.ltc.galerij/.MainActivity'); time.sleep(25); time.sleep(10); zoek('Mappen', 8)
tabs = {t: zoek(t) for t in ('Mappen','Structuur','Kaart')}; print(tabs)
foto('alles')
print('--- app dicht, zonder lader'); sh('shell','dumpsys','battery','unplug'); sh('shell','input','keyevent','3'); time.sleep(75)
print(sh('shell','dumpsys jobscheduler nl.ltc.galerij | grep -iE "running for|satisfied|required constraints|ZoekTaak" | head -20'))
print(sh('logcat','-d','-s','LtcZoek:V')[-3000:]); sh('shell','dumpsys','battery','reset')
sh('shell','am','start','-n','nl.ltc.galerij/.MainActivity'); time.sleep(8)

for _ in range(3): veeg(.5,.8,.5,.2,150,.3)
time.sleep(1); foto('alles-gescrold')
veeg(.5,.3,.5,.95,120,.4); veeg(.5,.3,.5,.95,120,1); foto('alles-boven')
op('Instellingen',2); foto('instellingen')
for k in range(50):
    r = sh('shell','uiautomator','dump','/sdcard/u.xml', ok=False); x = sh('shell','cat','/sdcard/u.xml', ok=False) or ''
    m = re.findall(r'text="([^"]*(?: van |ingelezen|inlezen|ongeveer)[^"]*)"', x); print(k, m)
    if k == 3: foto('instellingen-bezig')
    if any('Alles is ingelezen' in t for t in m): break
    time.sleep(12)
print(sh('logcat','-d','-s','LtcZoek:V','AndroidRuntime:E','MlKitContext:V','TextRecognizer:V','DecoupledTextDelegate:V','native:E','tflite:E')[:9000]); foto('instellingen-klaar'); sh('shell','input','keyevent','4'); time.sleep(1)
op('Zoeken',3); foto('zoek-begin')
def zoek_op(tekst):
    sh('shell','input','text',tekst.replace(' ','%s').replace("'", "\\'")); time.sleep(4); sh('shell','input','keyevent','66'); time.sleep(2); foto('zoek-'+tekst.replace(' ','-'))
for t in ('bouziani','bouzianl','oosterhuis pieter','kadiri','paspoort','kat'):
    zoek_op(t); time.sleep(5); foto('later-'+t.replace(' ','-')); op('Wissen',1.5)
sh('shell','input','keyevent','4'); time.sleep(1); sh('shell','input','keyevent','4'); time.sleep(1); op('Kaart',12); foto('kaart'); op('Mappen',3); foto('mappen')
print(sh('logcat','-d','-s','LtcZoek:V')[:9000])
print(sh('shell','content','query','--uri','content://media/external/video/media','--projection','_id:_display_name:duration'))

log = sh('logcat','-d','-v','brief'); open(f'{UIT}/log.txt','w').write('\n'.join(l for l in log.splitlines() if re.search(r'AndroidRuntime|LtcZoek|LtcKaart|LtcTijdzone|nl\.ltc|FATAL|Mbgl|zstd', l))[-60000:])
