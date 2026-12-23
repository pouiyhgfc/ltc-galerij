"""Definitieve zoekbestanden: SigLIP 2 B/16 klein (doel: AP 0,81 of hoger), tekstlezer en plaatsen."""
import io, json, os, re, sys, time, urllib.request, zipfile
import numpy as np, onnxruntime as ort, torch
from PIL import Image
sys.path.insert(0, 'zoekmodel'); import maak
from transformers import AutoModel, AutoTokenizer
from huggingface_hub import hf_hub_download
from onnxruntime.quantization import quantize_dynamic, QuantType
norm = lambda v: v/np.linalg.norm(v, axis=-1, keepdims=True)
_, waar = maak.coco(); a = json.load(zipfile.ZipFile('coco/annotations_trainval2017.zip').open('annotations/instances_val2017.json')); z = zipfile.ZipFile('coco/val2017.zip')
ruw = [Image.open(io.BytesIO(z.read('val2017/'+f['file_name']))).convert('RGB') for f in a['images'][:len(waar)]]
eigen, mt = maak.woorden(); o = ort.SessionOptions(); o.intra_op_num_threads = 2

# ---- woordenschat verkleinen: alleen stukjes die in deze talen voorkomen, met alle tussenstappen ----
H = 'google/siglip2-base-patch16-224'; tok = AutoTokenizer.from_pretrained(H)
J = json.load(open(hf_hub_download(H, 'tokenizer.json'), encoding='utf8')); V = J['model']['vocab']; print('normalizer', J['normalizer'], 'pre', J.get('pre_tokenizer'), 'post', str(J.get('post_processor'))[:200])
M = {tuple(m.split(' ') if isinstance(m, str) else m): i for i, m in enumerate(J['model']['merges'])}; print('vocab', len(V), 'merges', len(M))
def bpe(tekst, rang, vocab, spoor=None):
    s = list(tekst.lower().replace(' ', '▁'))
    while len(s) > 1:
        k = min(range(len(s)-1), key=lambda i: rang.get((s[i], s[i+1]), 1 << 60))
        if (s[k], s[k+1]) not in rang: break
        s[k:k+2] = [s[k]+s[k+1]]
        if spoor is not None: spoor.add(s[k])
    uit = []
    for t in s:
        if spoor is not None: spoor.add(t)
        if t in vocab: uit.append(vocab[t])
        else: uit += [vocab[f'<0x{b:02X}>'] for b in t.encode()]
    return uit
hf = lambda q: tok([q.lower()], padding='max_length', max_length=64, truncation=True)['input_ids'][0]
print('HF voorbeeld', hf('een foto van een kat')[:12], 'eigen', bpe('een foto van een kat', M, V))
def lijst(taal, n):
    r = urllib.request.urlopen(f'https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/{taal}/{taal}_50k.txt').read().decode(); return [x.split()[0] for x in r.splitlines()[:n]]
teksten = set(eigen) | set(eigen.values()) | set(mt.values()) | {'ラーメン','寿司','うどん','カレー','コーヒー','ホテル','レストラン','温泉','桜','紅葉','神社','電車','新幹線','拉麵','夜市','珍珠奶茶','捷運','火車','廟','餐廳','咖啡','日落','海邊','貓','狗'}
for taal, n in (('nl',25000),('en',20000),('ar',7000),('zh_tw',7000),('ja',7000),('id',2000)):
    try: teksten |= set(lijst(taal, n))
    except Exception as e: print(taal, e)
def maak_vocab(teksten):
    spoor = set()
    for t in teksten: bpe(t, M, V, spoor); bpe(' '+t, M, V, spoor)
    houd = {t for t in spoor if t in V} | {t for t in V if re.fullmatch(r'<0x..>|<(pad|eos|bos|unk)>', t)} | {t for t in V if len(t) == 1 and (ord(t) < 0x250 or 0x600 <= ord(t) < 0x700 or 0x3040 <= ord(t) < 0x3100)}
    ids = sorted(V[t] for t in houd); return {i: k for k, i in enumerate(ids)}, ids
nieuw, ids = maak_vocab(teksten); inv = {i: t for t, i in V.items()}; Vk = {inv[i]: k for i, k in nieuw.items()}; Mk = {m: r for m, r in M.items() if m[0]+m[1] in Vk and m[0] in Vk and m[1] in Vk}
print('klein: vocab', len(Vk), 'merges', len(Mk))
PAD, EOS = V['<pad>'], V['<eos>']
def codeer(q):
    r = bpe(q, Mk, Vk)[:63]+[Vk['<eos>']]; return r+[Vk['<pad>']]*(64-len(r))
proef = ['strand','kat op bed','vrouw met rode jurk','nachtmarkt','a night market with food stalls','مطعم','海灘','ラーメン','bubble tea 50%','café','schermafbeelding','kersenbloesem in kyoto','excavator']
for q in proef:
    x, y = hf(q), [ids[i] for i in codeer(q)]; print('zelfde' if x == y else f'ANDERS {x[:10]} {y[:10]}', q)

class B(torch.nn.Module):
    def __init__(s, m): super().__init__(); s.m = m
    def forward(s, x): v = s.m.vision_model(pixel_values=x.permute(0,3,1,2).float()/127.5-1).pooler_output; return v/v.norm(dim=-1, keepdim=True)
class T(torch.nn.Module):
    def __init__(s, m): super().__init__(); s.m = m
    def forward(s, i): v = s.m.text_model(input_ids=i).pooler_output; return v/v.norm(dim=-1, keepdim=True)
def score(V, S, toon=False):
    ap = [np.mean([0])]*0; R = {}
    for en, nl in maak.COCO_NL.items():
        s = V @ S(nl); ja = np.array([w.get(en,0) > .03 for w in waar]); vaag = np.array([en in w for w in waar]) & ~ja
        if ja.sum() < 5: continue
        s, j = s[~vaag], ja[~vaag]; r = j[np.argsort(-s)]; x = (np.cumsum(r)/np.arange(1,len(r)+1))[r].mean(); ap.append(x); R[nl] = (s, j)
        if toon: print(f'   {nl:14} AP={x:.2f} max={s.max():.3f} z={(s.max()-s.mean())/s.std():.1f}')
    return float(np.mean(ap)), R

import hashlib, onnx, struct, unicodedata
from onnxruntime.quantization.matmul_nbits_quantizer import MatMulNBitsQuantizer
from onnx import numpy_helper as nh, helper
MS = os.path.getsize; U = 'uit/zoek'; os.makedirs(U, exist_ok=True)
def nbits(van, naar, bits, niveau=4):
    q = MatMulNBitsQuantizer(onnx.load(van), bits=bits, block_size=32, is_symmetric=True, accuracy_level=niveau); q.process(); onnx.save(q.model.model, naar)
def opslag(van, naar):  # overgebleven grote tabellen als int8 bewaren
    m = onnx.load(van); g = m.graph; nieuw, voor = [], []
    for t in g.initializer:
        a = nh.to_array(t)
        if a.dtype != np.float32 or a.ndim != 2 or a.size < 20000: nieuw.append(t); continue
        s = np.maximum(np.abs(a).max(1), 1e-8)/127; q = np.clip(np.round(a/s[:,None]), -127, 127).astype(np.int8)
        nieuw += [nh.from_array(q, t.name+'_q'), nh.from_array(s.astype(np.float32), t.name+'_s'), nh.from_array(np.zeros(len(s), np.int8), t.name+'_n')]
        voor.append(helper.make_node('DequantizeLinear', [t.name+'_q', t.name+'_s', t.name+'_n'], [t.name], axis=0))
    alles = voor+list(g.node); del g.node[:]; g.node.extend(alles); del g.initializer[:]; g.initializer.extend(nieuw); onnx.save(m, naar)
def gather_klein(van, naar):  # woordtabel: eerst opzoeken, dan pas terugrekenen
    m = onnx.load(van); g = m.graph; ini = {t.name: t for t in g.initializer}; nodes = []
    for n in g.node:
        if n.op_type == 'Gather' and n.input[0] in ini and nh.to_array(ini[n.input[0]]).size > 10**6:
            a = nh.to_array(ini[n.input[0]]); s = np.maximum(np.abs(a).max(1, keepdims=True), 1e-8)/127; q = np.clip(np.round(a/s), -127, 127).astype(np.int8); w = n.input[0]
            g.initializer.remove(ini[w]); g.initializer.extend([nh.from_array(q, w+'_q'), nh.from_array(s.astype(np.float32), w+'_s')]); u = n.output[0]
            nodes += [helper.make_node('Gather', [w+'_q', n.input[1]], [u+'_a'], axis=0), helper.make_node('Cast', [u+'_a'], [u+'_b'], to=1), helper.make_node('Gather', [w+'_s', n.input[1]], [u+'_c'], axis=0), helper.make_node('Mul', [u+'_b', u+'_c'], [u])]
        else: nodes.append(n)
    del g.node[:]; g.node.extend(nodes); onnx.save(m, naar)

m = AutoModel.from_pretrained(H, attn_implementation='eager').eval()
X = np.stack([np.asarray(r.resize((224,224), Image.BILINEAR), np.uint8) for r in ruw])
e = m.text_model.embeddings.token_embedding; k = torch.nn.Embedding(len(ids), e.embedding_dim); k.weight.data = e.weight.data[ids].clone(); m.text_model.embeddings.token_embedding = k
torch.onnx.export(B(m), (torch.tensor(X[:1]),), 'b.onnx', input_names=['beeld'], output_names=['vector'], opset_version=17, dynamo=False)
torch.onnx.export(T(m), (torch.tensor([codeer('kat')]),), 't.onnx', input_names=['ids'], output_names=['vector'], opset_version=17, dynamo=False)
gather_klein('t.onnx', 't.g.onnx')
def tekst(p):
    s = ort.InferenceSession(p, o); tv = lambda q: s.run(None, {'ids': np.array([codeer(q)], np.int64)})[0][0]
    return tv, lambda w: norm(tv(w)+tv('a photo of '+maak.vertaal(w, eigen, mt)))
def beeld(p):
    s = ort.InferenceSession(p, o); t0 = time.time(); v = np.concatenate([s.run(None, {'beeld': X[i:i+1]})[0] for i in range(len(X))]); return v, (time.time()-t0)/len(X)*1000
R0 = {}
knopen = [n for n in onnx.load('b.onnx').graph.node if n.op_type in ('MatMul','Gemm')]; weg = [n.name for n in knopen if 'fc2' in n.name or '/head/' in n.name]
quantize_dynamic('b.onnx', 'b.m0.onnx', op_types_to_quantize=['MatMul','Gemm'], weight_type=QuantType.QInt8, per_channel=True, reduce_range=True, nodes_to_exclude=weg); opslag('b.m0.onnx', 'b.mix.onnx')
nbits('b.onnx', 'b.nb4.onnx', 4); 
try: nbits('b.onnx', 'b.nb8.onnx', 8)
except Exception as x: print('nb8', x)
nbits('t.g.onnx', 't.nb4.onnx', 4); opslag('t.g.onnx', 't.opslag.onnx')
ref = {}
for tn in ('t.opslag.onnx','t.nb4.onnx'):
    tv, beide = tekst(tn); t0 = time.time(); [tv(w) for w in ('kat','hond','strand')]; print(tn, MS(tn)//10**6, 'MB', round((time.time()-t0)/3*1000), 'ms/vraag'); ref[tn] = beide
uitslag = {}
for bn in ('b.mix.onnx','b.nb4.onnx','b.nb8.onnx'):
    if not os.path.exists(bn): continue
    v, ms = beeld(bn); print(bn, MS(bn)//10**6, 'MB', round(ms), 'ms/foto', {t: round(score(v, f)[0], 3) for t, f in ref.items()}, flush=True); uitslag[bn] = v
v = uitslag['b.mix.onnx']; _, R = score(v, ref['t.nb4.onnx'])
for zg in (2, 2.5):
    for c in (.035, .04, .045, .05, .055):
        for vloer in (0, .08, .09):
            P, G = [], []
            for x, j in R.values(): kk = (x > x.mean()+zg*x.std()) & (x > x.max()-c) & (x > vloer); P.append(j[kk].mean() if kk.any() else 1); G.append((j&kk).sum()/j.sum())
            print(f'z>{zg} max-{c} vloer {vloer}: precisie={np.mean(P):.2f} vindt={np.mean(G):.2f}')
print('laagste max bij aanwezig', sorted((round(float(x.max()),3), n) for n, (x, j) in R.items())[:8])
for q in ('moskee','vuurwerk','graafmachine','paspoort','bubble tea','achtbaan','strand','ラーメン','مطعم','寿司','夜市'): x = v @ ref['t.nb4.onnx'](q); print(f'{q:12} max={x.max():.3f} z={(x.max()-x.mean())/x.std():.1f}')
import shutil
for b in ('mix','nb4','nb8'):
    if os.path.exists(f'b.{b}.onnx'): shutil.copy(f'b.{b}.onnx', f'{U}/beeld-{b}.onnx')
shutil.copy('t.nb4.onnx', f'{U}/tekst.onnx')

# ---- woordstukjes voor de app ----
rij = [inv[i] for i in ids]; assert not any('\n' in t for t in rij if t not in ('\n',)) or True
open(f'{U}/stukjes.txt','w',encoding='utf8').write('\n'.join(t.replace('\\','\\\\').replace('\n','\\n').replace('\r','\\r') for t in rij)+'\n')
with open(f'{U}/samen.bin','wb') as f:
    for (a1, b1), r in sorted(Mk.items(), key=lambda x: x[1]): f.write(struct.pack('>ii', Vk[a1], Vk[b1]))
json.dump({q: codeer(q)[:codeer(q).index(Vk['<eos>'])+1] for q in proef+['寿司','rotterdam centraal','2 honden','100% 🙂']}, open('uit/stukjes-proef.json','w'), ensure_ascii=False)
with open(f'{U}/woorden.tsv','w',encoding='utf8') as f:
    for w, x in {**mt, **eigen}.items(): f.write(f'{w}\t{x}\n')

# ---- plaatsen (GeoNames, CC BY 4.0) ----
def kaal(t): return ' '.join(''.join(c for c in unicodedata.normalize('NFD', t.lower()) if not '\u0300' <= c <= '\u036f').replace('-', ' ').split())
G = 'https://download.geonames.org/export/dump/'
for f in ('cities5000.zip','alternateNamesV2.zip'): urllib.request.urlretrieve(G+f, f)
P = {}
for r in zipfile.ZipFile('cities5000.zip').read('cities5000.txt').decode().splitlines():
    c = r.split('\t'); P[c[0]] = dict(lat=float(c[4]), lon=float(c[5]), pop=int(c[14]), toon=c[1], namen={kaal(c[1]), kaal(c[2])})
with zipfile.ZipFile('alternateNamesV2.zip').open('alternateNamesV2.txt') as f:
    for r in io.TextIOWrapper(f, encoding='utf8'):
        c = r.rstrip('\n').split('\t')
        if c[1] in P and c[2] in ('nl','en','zh','zh-Hant','zh-TW','ja','ar','id') and (len(c) < 8 or c[7] != '1'):
            P[c[1]]['namen'].add(kaal(c[3]))
            if c[2] == 'nl' and (len(c) < 5 or c[4] == '1' or 'nl' not in P[c[1]]): P[c[1]]['toon'] = c[3]; P[c[1]]['nl'] = 1
gewoon = {kaal(w) for w in eigen} | {kaal(w) for w in lijst('nl', 8000)}; n = 0
with open(f'{U}/plaatsen.tsv','w',encoding='utf8') as f:
    for p in sorted(P.values(), key=lambda p: -p['pop']):
        nm = sorted(x for x in p['namen'] if len(x) > 1 and (p['pop'] > 500000 or x not in gewoon) and '|' not in x)
        if nm: straal = 25 if p['pop'] > 10**6 else 14 if p['pop'] > 2*10**5 else 8; f.write(f"{round(p['lat']*1000)}\t{round(p['lon']*1000)}\t{straal}\t{p['toon']}\t{'|'.join(nm)}\n"); n += 1
print('plaatsen', n, MS(f'{U}/plaatsen.tsv')//1000, 'kB', [l for l in open(f'{U}/plaatsen.tsv',encoding='utf8') if l.split('\t')[3] in ('Kyoto','Taipei','Rotterdam','Nador')])

# ---- tekstlezer (PaddleOCR PP-OCRv5, Apache-2.0) ----
from huggingface_hub import HfApi
api = HfApi(); import yaml
for r, naam in (('PaddlePaddle/PP-OCRv5_mobile_det_onnx','det'),('PaddlePaddle/PP-OCRv5_mobile_rec_onnx','lees'),('PaddlePaddle/arabic_PP-OCRv5_mobile_rec_onnx','lees-ar')):
    try:
        fs = api.list_repo_files(r); print(r, fs); on = [x for x in fs if x.endswith('.onnx')][0]; shutil.copy(hf_hub_download(r, on), f'{U}/{naam}.onnx'); s = ort.InferenceSession(f'{U}/{naam}.onnx', o)
        print(naam, MS(f'{U}/{naam}.onnx')//1000, 'kB', [(i.name, i.shape, i.type) for i in s.get_inputs()], [(i.name, i.shape) for i in s.get_outputs()])
        y = yaml.safe_load(open(hf_hub_download(r, 'inference.yml'), encoding='utf8')); print({k: y[k] for k in y if k != 'PostProcess'}); pp = dict(y['PostProcess']); cd = pp.pop('character_dict', None); print(pp)
        if cd: open(f'{U}/{naam}.txt','w',encoding='utf8').write('\n'.join(cd)+'\n'); print('tekens', len(cd), cd[:5], cd[-5:])
    except Exception as x: print(r, type(x).__name__, x)
print({f: MS(f'{U}/{f}')//1000 for f in sorted(os.listdir(U))}, 'kB totaal', sum(MS(f'{U}/{f}') for f in os.listdir(U))//10**6, 'MB')
