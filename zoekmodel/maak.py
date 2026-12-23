"""Zet TinyCLIP om voor de telefoon, vertaalt een Nederlandse woordenlijst en meet of zoeken klopt."""
import json, os, re, sys, urllib.request, zipfile, io, random
import numpy as np, torch
from PIL import Image
from transformers import CLIPModel, CLIPTokenizer
import onnxruntime as ort
from onnxruntime.quantization import quantize_dynamic, QuantType
UIT = 'uit'; os.makedirs(UIT, exist_ok=True)
random.seed(1); torch.manual_seed(1)
MODELLEN = {'tiny40': 'wkcn/TinyCLIP-ViT-40M-32-Text-19M-LAION400M', 'laionB32': 'laion/CLIP-ViT-B-32-laion2B-s34B-b79K'}
GEM = torch.tensor([0.48145466, 0.4578275, 0.40821073]).view(1,3,1,1); STD = torch.tensor([0.26862954, 0.26130258, 0.27577711]).view(1,3,1,1)

class Beeld(torch.nn.Module):
    def __init__(s, m): super().__init__(); s.m = m
    def forward(s, x):  # uint8 [n,224,224,3]
        x = (x.permute(0,3,1,2).float()/255 - GEM)/STD
        v = s.m.visual_projection(s.m.vision_model(pixel_values=x).pooler_output)
        return v / v.norm(dim=-1, keepdim=True)
class Tekst(torch.nn.Module):
    def __init__(s, m): super().__init__(); s.m = m
    def forward(s, ids, eind):  # [1,77], [1] = plek van het eindteken
        h = s.m.text_model.embeddings(input_ids=ids)
        masker = torch.full((77,77), float('-inf')).triu(1)[None,None]
        for laag in s.m.text_model.encoder.layers:
            h = laag(h, masker); h = h[0] if isinstance(h, tuple) else h
        h = s.m.text_model.final_layer_norm(h)
        v = s.m.text_projection(h[torch.arange(h.shape[0]), eind])
        return v / v.norm(dim=-1, keepdim=True)

def vierkant(im):
    im = im.convert('RGB'); b, h = im.size; k = 224/min(b,h); im = im.resize((max(224,round(b*k)), max(224,round(h*k))), Image.BICUBIC)
    b, h = im.size; l, t = (b-224)//2, (h-224)//2; return np.asarray(im.crop((l,t,l+224,t+224)), dtype=np.uint8)

def zet_om(naam, hf):
    m = CLIPModel.from_pretrained(hf, attn_implementation='eager').eval(); tok = CLIPTokenizer.from_pretrained(hf)
    x = torch.randint(0,255,(2,224,224,3),dtype=torch.uint8); ids = torch.zeros((1,77),dtype=torch.long); ids[0,0]=49406; ids[0,1]=2368; ids[0,2]=49407; e = torch.tensor([2])
    B, T = Beeld(m), Tekst(m)
    with torch.no_grad():
        ref = m.get_text_features(input_ids=ids[:, :3]); ref = getattr(ref,'pooler_output',ref); ref = ref/ref.norm(dim=-1,keepdim=True); print(naam, 'tekstcontrole', float((ref*T(ids,e)).sum()))
    torch.onnx.export(B, (x,), f'{naam}-beeld.onnx', input_names=['beeld'], output_names=['vector'], dynamic_axes={'beeld':{0:'n'},'vector':{0:'n'}}, opset_version=17, dynamo=False)
    torch.onnx.export(T, (ids,e), f'{naam}-tekst.onnx', input_names=['ids','eind'], output_names=['vector'], opset_version=17, dynamo=False)
    for d in ('beeld','tekst'):
        quantize_dynamic(f'{naam}-{d}.onnx', f'{UIT}/{naam}-{d}.int8.onnx', weight_type=QuantType.QInt8, per_channel=True, op_types_to_quantize=['MatMul','Gather'] if d=='tekst' else ['MatMul'])
        print(naam, d, os.path.getsize(f'{naam}-{d}.onnx')//1e6, '->', os.path.getsize(f'{UIT}/{naam}-{d}.int8.onnx')//1e6, 'MB')
    return tok

# ---- woordenlijst ----
def woorden():
    eigen = dict((l.rstrip('\n').split('\t')+[''])[:2] for l in open('zoekmodel/eigen_woorden.tsv', encoding='utf8') if l.strip())
    ruw = urllib.request.urlopen('https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/nl/nl_50k.txt').read().decode()
    lijst = [r.split()[0] for r in ruw.splitlines()]; lijst = [w for w in lijst if re.fullmatch(r"[a-zà-ÿ][a-zà-ÿ\-]{2,}", w) and w not in eigen][:40000]
    from transformers import MarianMTModel, MarianTokenizer
    n = 'Helsinki-NLP/opus-mt-nl-en'; t = MarianTokenizer.from_pretrained(n); mt = MarianMTModel.from_pretrained(n).eval(); uit = {}
    lijst_s = sorted(lijst, key=len)
    with torch.no_grad():
        for i in range(0, len(lijst_s), 256):
            d = lijst_s[i:i+256]; g = mt.generate(**t(d, return_tensors='pt', padding=True), num_beams=1, do_sample=False, max_new_tokens=12)
            for w, v in zip(d, t.batch_decode(g, skip_special_tokens=True)):
                v = re.sub(r"[^a-z0-9' \-]", '', v.lower()).strip(); v = re.sub(r'\s+', ' ', v)
                if v and v != w and len(v.split()) <= 4: uit[w] = v
    print('vertaald', len(uit), 'eigen', len(eigen)); print({w: uit.get(w) for w in ('giraf','vork','klok','teddybeer','olifant','schaar','wandelstok','bergtop','brandweer','gitaar','schaduw','zebra','surfplank')})
    return eigen, uit

def vertaal(q, eigen, mt):
    q = q.lower().strip(); delen = q.split(); uit = []; i = 0
    while i < len(delen):
        for n in (3,2,1):
            f = ' '.join(delen[i:i+n])
            if i+n <= len(delen) and f in eigen: uit.append(eigen[f]); break
        else: n = 1; uit.append(mt.get(delen[i], delen[i]))
        i += n
    return ' '.join(x for x in uit if x)

COCO_NL = {'person':'mensen','bicycle':'fiets','car':'auto','motorcycle':'motor','airplane':'vliegtuig','bus':'bus','train':'trein','truck':'vrachtwagen','boat':'boot','traffic light':'stoplicht','fire hydrant':'brandkraan','stop sign':'stopbord','bench':'bankje','bird':'vogel','cat':'kat','dog':'hond','horse':'paard','sheep':'schaap','cow':'koe','elephant':'olifant','bear':'beer','zebra':'zebra','giraffe':'giraf','umbrella':'paraplu','tie':'stropdas','suitcase':'koffer','frisbee':'frisbee','skis':'skiën','snowboard':'snowboard','kite':'vlieger','skateboard':'skateboard','surfboard':'surfplank','tennis racket':'tennis','bottle':'fles','wine glass':'wijn','cup':'koffie','fork':'vork','banana':'banaan','apple':'appel','sandwich':'broodje','orange':'sinaasappel','broccoli':'broccoli','carrot':'wortel','hot dog':'hotdog','pizza':'pizza','donut':'donut','cake':'taart','couch':'bank','potted plant':'plant','bed':'bed','dining table':'eettafel','toilet':'wc','tv':'tv','laptop':'laptop','keyboard':'toetsenbord','cell phone':'telefoon','microwave':'magnetron','oven':'oven','sink':'wastafel','refrigerator':'koelkast','book':'boek','clock':'klok','vase':'vaas','scissors':'schaar','teddy bear':'teddybeer','toothbrush':'tandenborstel'}

def coco(n=2500):
    os.makedirs('coco', exist_ok=True)
    for u in ('http://images.cocodataset.org/annotations/annotations_trainval2017.zip','http://images.cocodataset.org/zips/val2017.zip'):
        p = 'coco/'+u.split('/')[-1]
        if not os.path.exists(p): urllib.request.urlretrieve(u, p)
    a = json.load(zipfile.ZipFile('coco/annotations_trainval2017.zip').open('annotations/instances_val2017.json')); cat = {c['id']:c['name'] for c in a['categories']}
    foto = a['images'][:n]; maat = {f['id']: f['width']*f['height'] for f in foto}; waar = {f['id']: {} for f in foto}
    for x in a['annotations']:
        if x['image_id'] in waar: d = waar[x['image_id']]; c = cat[x['category_id']]; d[c] = d.get(c,0) + x['area']/maat[x['image_id']]
    z = zipfile.ZipFile('coco/val2017.zip'); beelden = [vierkant(Image.open(io.BytesIO(z.read('val2017/'+f['file_name'])))) for f in foto]
    return np.stack(beelden), [waar[f['id']] for f in foto]

def meet(naam, tok, beelden, waar, eigen, mt):
    import time
    o = ort.SessionOptions(); o.intra_op_num_threads = 2
    b = ort.InferenceSession(f'{UIT}/{naam}-beeld.int8.onnx', o); f = ort.InferenceSession(f'{naam}-beeld.onnx', o); t = ort.InferenceSession(f'{UIT}/{naam}-tekst.int8.onnx', o)
    t0 = time.time(); V = np.concatenate([b.run(None, {'beeld': beelden[i:i+1]})[0] for i in range(len(beelden))]); print(naam, 'ms/foto', (time.time()-t0)/len(beelden)*1000)
    Vf = f.run(None, {'beeld': beelden[:64]})[0]; print(naam, 'int8 tegen float', float((V[:64]*Vf).sum(1).mean()))
    def vec(zin):
        ids = tok(zin)['input_ids'][:77]; a = np.zeros((1,77),np.int64); a[0,:len(ids)] = ids; return t.run(None, {'ids': a, 'eind': np.array([len(ids)-1])})[0][0]
    leeg = V @ np.mean([vec(z) for z in ('a photo','an image','a picture of something')], axis=0)
    S = {}; ap = []
    for en, nl in COCO_NL.items():
        zin = 'a photo of ' + vertaal(nl, eigen, mt); s = V @ vec(zin)
        ja = np.array([w.get(en,0) > .03 for w in waar]); misschien = np.array([en in w for w in waar]) & ~ja  # klein in beeld: niet meetellen
        if ja.sum() < 5: continue
        s2, j2 = s[~misschien], ja[~misschien]; orde = np.argsort(-s2); r = j2[orde]; p = (np.cumsum(r)/np.arange(1,len(r)+1))[r].mean(); ap.append(p); S[nl] = (s2, j2, (s-leeg)[~misschien]); 
        print(f'{nl:15} {zin:40} n={ja.sum():4} AP={p:.2f} top10={r[:10].mean():.1f} max={s2.max():.3f}')
    print(naam, 'GEMIDDELD AP', np.mean(ap))
    def regel(oms, kies):
        P, R = [], []
        for s, j, v in S.values():
            k = kies(s, v); P.append(j[k].mean() if k.any() else 0); R.append((j&k).sum()/j.sum())
        print(f'{naam} {oms:34} precisie={np.mean(P):.2f} vindt={np.mean(R):.2f} F={2*np.mean(P)*np.mean(R)/(np.mean(P)+np.mean(R)):.2f}')
    for a in (.20,.21,.22,.23,.24,.25): regel(f's>{a}', lambda s,v: s>a)
    for c in (.03,.04,.05,.06,.07): regel(f's>max-{c}', lambda s,v: s>s.max()-c)
    for z in (2,2.5,3,3.5): regel(f'z>{z}', lambda s,v: s>s.mean()+z*s.std())
    for z in (2,2.5,3):
        for a in (.19,.20,.21,.22): regel(f'z>{z} en s>{a}', lambda s,v: (s>s.mean()+z*s.std())&(s>a))
    for z in (2,2.5): 
        for c in (.05,.06,.07): regel(f'z>{z} en s>max-{c}', lambda s,v: (s>s.mean()+z*s.std())&(s>s.max()-c))
    # iets wat er niet is: hoeveel komt er dan toch?
    for q in ('moskee','vuurwerk','graafmachine','paspoort','bubble tea','kersenbloesem','achtbaan','zonsondergang','strand','sneeuw','rode bus','man met hoed','kat op bed'):
        s = V @ vec('a photo of ' + vertaal(q, eigen, mt)); z = (s.max()-s.mean())/s.std(); print(f'{q:15} {vertaal(q,eigen,mt):30} max={s.max():.3f} gem={s.mean():.3f} std={s.std():.3f} zmax={z:.1f} aantal(z>2.5,s>.21)={((s>s.mean()+2.5*s.std())&(s>.21)).sum()}')

if __name__ == '__main__':
    eigen, mt = woorden(); beelden, waar = coco()
    with open(f'{UIT}/woorden.tsv','w',encoding='utf8') as f:
        for w, v in {**mt, **eigen}.items(): f.write(f'{w}\t{v}\n')
    for naam, hf in MODELLEN.items():
        tok = zet_om(naam, hf); meet(naam, tok, beelden, waar, eigen, mt)
    zinnen = ['a photo of a cat','a photo of a night market with food stalls','a photo of ramen',"a photo of a child's drawing",'a photo of taipei 101','a photo of xinyi district','a photo of a qr code','a photo of hello, world!!','a photo of café','a photo of a woman with red dress on a high-speed train','a photo of 1234 euro','a photo of supercalifragilistic']
    json.dump([{'zin': z, 'ids': tok(z)['input_ids']} for z in zinnen], open(f'{UIT}/token-proef.json','w'), ensure_ascii=False, indent=0)
    mrg = urllib.request.urlopen('https://huggingface.co/openai/clip-vit-base-patch32/resolve/main/merges.txt').read(); open(f'{UIT}/merges.txt','wb').write(mrg)
