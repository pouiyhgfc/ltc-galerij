"""Zet voorbeeldfoto's op de emulator, test verplaatsen (met SHA-256 en Terugzetten) en maakt schermafbeeldingen."""
import functools, glob, os, random, re, subprocess, time, datetime as dt, shutil
from collections import Counter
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
sh('shell','mkdir','-p','/sdcard/DCIM/Camera','/sdcard/Pictures/Fotobibliotheek/2026/Japan','/sdcard/Pictures/Fotobibliotheek/2026/Bots','/sdcard/Android/media/com.whatsapp/WhatsApp/Media')
time.sleep(20); W='"/sdcard/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"'
sh('push','dcim','/data/local/tmp/'); sh('push','wa','/data/local/tmp/')
sh('shell',f'mkdir -p {W} "/sdcard/Pictures/Fotobibliotheek/2025/Marokko"; cp /data/local/tmp/wa/* {W}/; mkdir -p "/sdcard/Pictures/Fotobibliotheek/2026/2026-11 Japanreis" "/sdcard/Pictures/Fotobibliotheek/2026/2026-12 Japan"; cp /data/local/tmp/wa/*0.jpg /data/local/tmp/wa/*1.jpg "/sdcard/Pictures/Fotobibliotheek/2026/2026-12 Japan/"; cp /data/local/tmp/wa/*2.jpg "/sdcard/Pictures/Fotobibliotheek/2026/2026-11 Japanreis/"; cd /data/local/tmp/dcim; ls | tail -12 | while read f; do cp $f /sdcard/Pictures/Fotobibliotheek/2026/Japan/; done; ls | head -5 | while read f; do cp $f /sdcard/Pictures/Fotobibliotheek/2025/Marokko/; done; ls | sed -n 5,40p | while read f; do cp $f /sdcard/DCIM/Camera/; done')
sh('push','schermtest/echt','/data/local/tmp/'); sh('shell','cd /data/local/tmp/echt; for f in $(ls); do sleep 1.2; case $f in *.mp4) cp $f /sdcard/DCIM/Camera/VID_$f;; *) cp $f /sdcard/DCIM/Camera/IMG_$f;; esac; done')

# Botsingsbestand (andere inhoud dan DCIM/Camera/IMG_4-voertuig.jpg) en verse WhatsApp-foto bovenaan in Alles
os.makedirs('bots', exist_ok=True); os.makedirs('wa_nieuw', exist_ok=True)
Image.open('schermtest/fotos/kat.jpg').convert('RGB').save('bots/IMG_4-voertuig.jpg', quality=90)
Image.open('schermtest/fotos/strand.jpg').convert('RGB').save('wa_nieuw/IMG-20270102-WA9999.jpg', quality=90)
sh('push','bots/IMG_4-voertuig.jpg','/sdcard/Pictures/Fotobibliotheek/2026/Bots/IMG_4-voertuig.jpg')
sh('push','wa_nieuw/IMG-20270102-WA9999.jpg','/data/local/tmp/IMG-20270102-WA9999.jpg')
sh('shell', f'cp /data/local/tmp/IMG-20270102-WA9999.jpg {W}/IMG-20270102-WA9999.jpg; touch {W}/IMG-20270102-WA9999.jpg')

sh('shell','content','call','--uri','content://media','--method','scan_volume','--arg','external_primary'); time.sleep(8)
sh('install','-r', glob.glob('app/build/outputs/apk/release/*.apk')[0]); sh('logcat','-c')
b, h = map(int, re.search(r'(\d+)x(\d+)', sh('shell','wm','size')).groups()); beeld = 0
def foto(naam):
    global beeld; beeld += 1; open(f'{UIT}/{beeld:02d}-{naam}.png','wb').write(sh('exec-out','screencap','-p',bytes_=True)); print(beeld, naam)
def dump():
    sh('shell','rm','-f','/sdcard/u.xml', ok=False); sh('shell','uiautomator','dump','/sdcard/u.xml', ok=False); return sh('shell','cat','/sdcard/u.xml', ok=False) or ''
def nodes(xml):
    uit = []
    for m in re.finditer(r'<node [^>]*?>', xml):
        k = m.group(0)
        bm = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', k)
        if not bm: continue
        a,c,d,e = map(int, bm.groups())
        tm = re.search(r'text="([^"]*)"', k)
        cm = re.search(r'content-desc="([^"]*)"', k)
        em = re.search(r'enabled="([^"]*)"', k)
        uit.append((tm.group(1) if tm else '', cm.group(1) if cm else '', (a+d)/2, (c+e)/2, (em.group(1) if em else 'true') == 'true', k))
    return uit
def teksten(xml=None):
    xml = dump() if xml is None else xml
    return [t for t in re.findall(r'(?:text|content-desc)="([^"]+)"', xml)]
def vind(tekst, xml=None):
    xml = dump() if xml is None else xml
    for t, c, x, y, en, _ in nodes(xml):
        if t == tekst or c == tekst: return (x, y, en)
    return None
def zoek(tekst, pogingen=5):
    for _ in range(pogingen):
        xml = dump()
        w = vind('Wait', xml)
        if w: print('systeemvenster weg'); tik(w[0], w[1], 6); continue
        p = vind(tekst, xml)
        if p: return (p[0], p[1])
        time.sleep(2)
    return None
def tik(x, y, w=1.0): sh('shell','input','tap',str(int(x*b if x<=1 else x)),str(int(y*h if y<=1 else y))); time.sleep(w)
def op(tekst, w=1.5):
    p = zoek(tekst); print('tik', tekst, p)
    if p: tik(*p, w)
    return p
def veeg(x1,y1,x2,y2,ms=300,w=0.8): sh('shell','input','swipe',*(str(int(v)) for v in (x1*b,y1*h,x2*b,y2*h)),str(ms)); time.sleep(w)
def lang_op(x, y, w=0.8): sh('shell','input','swipe',str(int(x)),str(int(y)),str(int(x)+1),str(int(y)),'900'); time.sleep(w)
def gek(xml=None): return next((t for t in teksten(xml) if t.endswith('gekozen')), None)

def hashes():
    out = sh('shell', "find /sdcard/DCIM /sdcard/Pictures /sdcard/Android/media -path '*/.*' -prune -o -type f -exec sha256sum {} + | sort -k2", ok=False)
    res = {}
    for line in out.splitlines():
        parts = line.split(None, 1)
        if len(parts) == 2 and len(parts[0]) == 64:
            res[parts[1]] = parts[0]
    return res

def vergelijk(label, a, b_map):
    weg = sorted(set(a) - set(b_map))
    bij = sorted(set(b_map) - set(a))
    gewijzigd = sorted(k for k in set(a) & set(b_map) if a[k] != b_map[k])
    inhoud_gelijk = Counter(a.values()) == Counter(b_map.values())
    print(f'[{label}] totaal={len(b_map)} weg={len(weg)} bij={len(bij)} gewijzigd={len(gewijzigd)} sha256_multiset_gelijk={inhoud_gelijk}')
    for k in weg: print('  WEG:', k, a[k][:10])
    for k in bij: print('  BIJ:', k, b_map[k][:10])
    for k in gewijzigd: print('  VERANDERD:', k, a[k][:10], '->', b_map[k][:10])
    return weg, bij, gewijzigd, inhoud_gelijk

# 1. Start app & geef toegang
sh('shell','am','start','-W','-n','nl.ltc.galerij/.MainActivity'); time.sleep(10)
for k in ('Toegang geven','Geef toegang','Toestaan',"Foto's toestaan"):
    p = vind(k)
    if p: tik(p[0], p[1], 4); break
if not (op('Allow all', 2) or op('Allow', 2)): print('GEEN TOESTEMMINGSVENSTER')
time.sleep(8)
sh('shell','cmd','appops','set','nl.ltc.galerij','MANAGE_MEDIA','allow')

# 2. Zet "Ook in Alles tonen" aan in Instellingen zodat WhatsApp-foto kiesbaar is
op('Instellingen', 2)
for _ in range(5):
    xml = dump()
    p = vind('Ook in Alles tonen', xml)
    if p: tik(p[0], p[1], 1.5); break
    veeg(.5, .75, .5, .25, 300, 0.8)
foto('instellingen-apps-aan')
op('Terug', 2)
op('Alles', 2)
for _ in range(6): veeg(.4, .3, .4, .85, 120, 0.2)
time.sleep(1.5)

def begin():
    op('Alles', 1.5)
    for _ in range(6): veeg(.4, .3, .4, .85, 120, 0.2)
    time.sleep(1)
def typ(tekst): sh('shell',"input text '"+tekst+"'"); time.sleep(1); sh('shell','input','keyevent','4'); time.sleep(.8)
begin(); v0 = hashes()
lang_op(*zoek('IMG_2-mens.jpg')); op('Naar map'); op('Nieuwe map'); typ('Eten&Drinken'); foto('en-teken'); op('Verplaatsen', 2.5); v1 = hashes(); vergelijk('EN_TEKEN', v0, v1)
begin(); lang_op(*zoek('IMG_3-raket.jpg')); op('Naar map'); op('Nieuwe map'); typ('2026-12%sBarbecue'); foto('jaar-maand'); xml = dump(); print('>> JAAR_MAAND:', [t for t in teksten(xml) if 'aar-maand' in t], [n[4] for n in nodes(xml) if n[0] == 'Verplaatsen']); op('Terug'); op('Terug'); print('>> na terug', gek())
begin(); v1 = hashes(); lang_op(*zoek('IMG_3-raket.jpg')); op('Naar map'); op('Nieuwe map'); typ('ETEN&drinken'); foto('bestaande-map'); print('>> BESTAAND:', [t for t in teksten() if 'estaande' in t or 'Fotobibliotheek/' in t]); op('Verplaatsen', 2.5); v2 = hashes(); vergelijk('BESTAANDE_MAP', v1, v2)
# andere foto met dezelfde naam in Bots (daar staat al een andere IMG_4-voertuig.jpg)
op('Mappen', 2); op('Camera', 3); v3 = hashes(); p = zoek('IMG_4-voertuig.jpg')
if p: lang_op(*p); op('Naar map'); op('Bots', 1.2); foto('zelfde-naam'); time.sleep(2); vergelijk('ZELFDE_NAAM', v3, hashes())
sh('shell','cmd','appops','set','nl.ltc.galerij','MANAGE_MEDIA','deny')
for antw in ('Deny','Allow'):
    begin(); v = hashes(); lang_op(*zoek('IMG_5-blad.jpg')); op('Naar map'); op('Bots', 3); foto('vraag-'+antw); print('>> VRAAG', teksten()[:8]); p = zoek(antw); print(antw, p); tik(*p, 3) if p else None; foto('na-'+antw); vergelijk('ZONDER_RECHT_'+antw, v, hashes()); print('scherm', teksten()[:5])
sh('shell','cmd','appops','set','nl.ltc.galerij','MANAGE_MEDIA','allow')
op('Kaart', 6); foto('kaart')
print('CRASH', sh('logcat','-b','crash','-d')[-3000:])
print('LtcVerplaats', sh('shell','logcat -d -s LtcVerplaats:W', ok=False)[-1500:])
