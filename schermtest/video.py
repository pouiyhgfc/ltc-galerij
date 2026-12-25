"""Video's: speler, editor en het bewaarde resultaat."""
import json, sys
def ff(*a): 
    r = subprocess.run(['ffmpeg','-y','-loglevel','error',*a], capture_output=True, text=True)
    if r.returncode: print('FFMPEG', r.stderr[-400:])
import subprocess, os
os.makedirs('vid', exist_ok=True)
G = ['-f','lavfi','-i','sine=frequency=440:duration=8']
meta = lambda t: ['-metadata',f'creation_time={t}','-metadata','location=+25.0400+121.5300/']
# een echte foto die langzaam verschuift: dan zie je kleurverschil en het moment
def bron(f): return ['-loop','1','-t','8','-i',f,*G,'-vf','scale=1500:-2,crop=1280:720:t*20:40,format=yuv420p','-r','30']
ff(*bron('schermtest/echt/4-voertuig.jpg'),'-c:v','libx264','-b:v','6M','-g','30','-c:a','aac','-shortest',*meta('2026-12-25T10:01:00Z'),'vid/C_liggend.mp4')
ff(*bron('schermtest/echt/6-dier.jpg'),'-c:v','libx264','-b:v','6M','-g','30','-c:a','aac','-shortest',*meta('2026-12-25T10:02:00Z'),'vid/x.mp4')
ff('-display_rotation','90','-i','vid/x.mp4','-c','copy',*meta('2026-12-25T10:02:00Z'),'vid/B_staand.mp4'); os.remove('vid/x.mp4')
ff('-loop','1','-t','6','-i','schermtest/echt/3-raket.jpg','-vf','scale=640:-2,crop=640:360:0:t*8,format=yuv420p','-r','30','-c:v','libx265','-tag:v','hvc1',*meta('2026-12-25T10:03:00Z'),'vid/A_stil.mp4')
exec(open('schermtest/basis.py').read().replace("sh('push','schermtest/echt','/data/local/tmp/'); sh(","sh('push','vid','/data/local/tmp/'); sh('shell','cd /data/local/tmp/vid; for f in C_liggend B_staand A_stil; do cp $f.mp4 /sdcard/DCIM/Camera/VID_$f.mp4; sleep 2; done'); 0 and sh("))
sommen = lambda: sh('shell','cd /sdcard/DCIM/Camera; sha256sum VID_*')
voor = sommen(); print(voor)
def teksten():
    sh('shell','rm','-f','/sdcard/u.xml', ok=False); sh('shell','uiautomator','dump','/sdcard/u.xml', ok=False); x = sh('shell','cat','/sdcard/u.xml', ok=False) or ''
    return [t for t in re.findall(r'(?:text|content-desc)="([^"]+)"', x)]
def bewaar(naam):
    op('Bewaren', 0); t0 = time.time(); zag = []
    for _ in range(60):
        t = [k for k in teksten() if 'ewar' in k or 'eheugen' in k or 'uimte' in k]
        zag.append(t)
        if any('mislukt' in k or 'uimte' in k for k in t): print('MISLUKT', t); foto('mislukt-'+naam); break
        if not any(k.startswith('Bewaren') or k == 'Kopie bewaard in LTC Bewerkt' for k in t): break
    print(naam, 'bewaard na', round(time.time()-t0), 's', zag[:3], zag[-2:])
time.sleep(5); foto('alles')
# --- speler: de nieuwste video staat linksboven; veeg naar de andere
y = .22
tik(.17, y, 3); foto('A-klaar'); print(teksten())
veeg(.85,.5,.15,.5,200,3); foto('B-klaar')
veeg(.85,.5,.15,.5,200,3); foto('C-klaar'); print(teksten())
tik(.5,.5,.4); foto('C-speelt'); time.sleep(3.2); foto('C-balken-weg'); print('balken weg:', teksten())
tik(.5,.5,.3); foto('C-balken-terug'); p = zoek1('Pauzeren'); print('pauze', p)
if p: tik(*p, 1)
veeg(.15,.5,.85,.5,200,2.5); veeg(.85,.5,.15,.5,200,2.5); foto('C-zelfde-plek')
sh('shell','settings','put','system','accelerometer_rotation','0'); tik(.5,.5,.8)
sh('shell','settings','put','system','user_rotation','1'); time.sleep(4); foto('C-gedraaid')
sh('shell','settings','put','system','user_rotation','0'); time.sleep(4); foto('C-weer-recht'); print(teksten())
if not zoek1('Bewerken'): tik(.5,.5,.3)
# --- C: alles tegelijk
op('Bewerken', 6); foto('editor'); print(teksten())
x = zoek('Filmstrook'); fy = x[1]/h if x else .7
sh('shell','input','swipe',*(str(int(v)) for v in (b*.055, fy*h, b*.30, fy*h)),'900'); time.sleep(1); foto('begin-gesleept'); print(teksten())
sh('shell','input','swipe',*(str(int(v)) for v in (b*.945, fy*h, b*.75, fy*h)),'900'); time.sleep(1)
op('Begin later', .6); op('Begin later', 1); foto('ingekort'); print(teksten())
op('Als foto', 5)
tik(.5,.35,1.5); foto('editor-speelt'); tik(.5,.35,1)
op('Licht en kleur', 1); op('Contrast', .6); veeg(.6,fy,.25,fy,500,1); op('Schaduw', .6); veeg(.6,fy,.2,fy,500,1); op('Warmte', .6); veeg(.6,fy,.3,fy,500,1.5); foto('kleur')
op('Bijsnijden', 3); foto('bijsnijden'); print(teksten())
for k in ('Draaien','Spiegelen','1:1'):
    if zoek1(k): op(k, 2)
foto('bijgesneden'); op('Inkorten', 2)
op('Begin later', .6); op('Begin eerder', 1.5); foto('eindstand')
op('Als foto', 6); bewaar('C'); time.sleep(3); foto('na-bewaren')
# --- B: alleen inkorten; A: alleen het eind eraf, zonder geluid
def naar(n):
    sh('shell','input','keyevent','4'); time.sleep(2); tabs = zoek('Mappen'); tik(*tabs, 2); op('Camera', 2.5); foto('map-'+n)
    q = [m for m in teksten() if 'VID_' in m]; print('in map', q)
naar('B')

def open_video(naam):
    """Open vanuit de map: cellen staan nieuwste eerst, veeg tot Info de naam toont."""
    tik(.17,.25,3)
    for k in range(6):
        if not zoek1('Info'): tik(.5,.3,.5)
        op('Info', 1.5); t = teksten(); sh('shell','input','keyevent','4'); time.sleep(1)
        if any(naam in s for s in t): print('open', naam); return True
        veeg(.85,.5,.15,.5,200,2)
    print('NIET GEVONDEN', naam); return False
if open_video('B_staand'):
    op('Bewerken', 5); foto('B-editor')
    sh('shell','input','swipe',*(str(int(v)) for v in (b*.055, fy*h, b*.35, fy*h)),'900'); time.sleep(1); op('Als foto', 5); foto('B-ingekort'); bewaar('B'); time.sleep(2)
naar('A')
if open_video('A_stil'):
    op('Bewerken', 5); sh('shell','input','swipe',*(str(int(v)) for v in (b*.945, fy*h, b*.6, fy*h)),'900'); time.sleep(1); op('Geluid aan', 1); foto('A-editor'); bewaar('A')
time.sleep(4); na = sommen(); print('ORIGINELEN ONGEWIJZIGD' if na == voor else 'LET OP: ORIGINEEL GEWIJZIGD')
print(sh('shell','ls -la "/sdcard/Pictures/LTC Bewerkt/"; ls -la /data/data/nl.ltc.galerij/cache 2>/dev/null | grep bewerkt'))
print(sh('shell','content query --uri content://media/external/video/media --projection _display_name:datetaken:duration:width:height:orientation:relative_path'))
os.makedirs('uit', exist_ok=True); sh('pull','/sdcard/Pictures/LTC Bewerkt','uit')
for f in sorted(glob.glob('uit/**/*', recursive=True)):
    if f.endswith('.mp4'):
        j = json.loads(subprocess.run(['ffprobe','-v','error','-print_format','json','-show_format','-show_streams',f],capture_output=True,text=True).stdout or '{}')
        print('BESTAND', os.path.basename(f), j['format'].get('duration'), j['format'].get('bit_rate'), j['format'].get('tags'), [(s['codec_name'], s.get('width'), s.get('height'), s.get('nb_frames'), [d.get('rotation') for d in s.get('side_data_list',[])]) for s in j['streams']])
        ff('-i',f,'-frames:v','1','-q:v','2',UIT+'/r-'+os.path.basename(f)[:14]+'.jpg')
    elif f.endswith('.jpg'):
        i = Image.open(f); ex = i.getexif(); print('FOTO', os.path.basename(f), i.size, ex.get_ifd(34665).get(36867), dict(ex.get_ifd(34853))); shutil.copy(f, UIT+'/f-'+os.path.basename(f))
from PIL import ImageChops, ImageStat
for v in glob.glob(UIT+'/r-*'):
    a = Image.open(v).convert('RGB')
    for fo in sorted(glob.glob(UIT+'/f-'+os.path.basename(v)[2:]+'*')) + sorted(glob.glob(UIT+'/f-VID_'+os.path.basename(v)[6:7]+'*')):
        c = Image.open(fo).convert('RGB')
        if abs(a.width/a.height - c.width/c.height) < .03: print('VERSCHIL', os.path.basename(v), os.path.basename(fo), [round(z,1) for z in ImageStat.Stat(ImageChops.difference(a, c.resize(a.size))).mean])
open(UIT+'/log.txt','w').write(sh('logcat','-d','-v','time')[-400000:])
print(sh('logcat','-d','-s','LtcVideo:V','AndroidRuntime:E')[-4000:])
