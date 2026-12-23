"""SigLIP 2 kleiner maken (ongebruikte talen eruit, INT8) en meten of het beter blijft dan TinyCLIP (0,663)."""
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
teksten = set(eigen) | set(eigen.values()) | set(mt) | set(mt.values())
for taal, n in (('nl',50000),('en',30000),('ar',12000),('zh_tw',12000),('zh_cn',6000),('ja',12000),('id',6000),('fr',4000),('de',4000),('es',4000)):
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
MS = os.path.getsize
for naam, hfn in (('p16', H), ('p32', 'google/siglip2-base-patch32-256')):
    m = AutoModel.from_pretrained(hfn, attn_implementation='eager').eval(); zijde = m.config.vision_config.image_size; print('=====', naam, zijde, type(m).__name__)
    X = np.stack([np.asarray(r.resize((zijde, zijde), Image.BILINEAR), np.uint8) for r in ruw])
    e = m.text_model.embeddings.token_embedding; oud = T(m)(torch.tensor([hf('kat op bed')])).detach()
    k = torch.nn.Embedding(len(ids), e.embedding_dim); k.weight.data = e.weight.data[ids].clone(); m.text_model.embeddings.token_embedding = k
    print('tekst na knippen gelijk:', float((oud*T(m)(torch.tensor([codeer('kat op bed')]))).sum()))
    torch.onnx.export(B(m), (torch.tensor(X[:1]),), f'{naam}-b.onnx', input_names=['beeld'], output_names=['vector'], opset_version=17, dynamo=False)
    torch.onnx.export(T(m), (torch.tensor([codeer('kat')]),), f'{naam}-t.onnx', input_names=['ids'], output_names=['vector'], opset_version=17, dynamo=False)
    maak.alleen_opslag(f'{naam}-t.onnx', f'{naam}-t.klein.onnx'); maak.alleen_opslag(f'{naam}-b.onnx', f'{naam}-b.opslag.onnx')
    print('tekst MB', MS(f'{naam}-t.onnx')//10**6, '->', MS(f'{naam}-t.klein.onnx')//10**6, flush=True)
    st = ort.InferenceSession(f'{naam}-t.klein.onnx', o); tv = lambda q: st.run(None, {'ids': np.array([codeer(q)], np.int64)})[0][0]
    en = lambda w: 'a photo of '+maak.vertaal(w, eigen, mt)
    vormen = {'nl': tv, 'en': lambda w: tv(en(w)), 'nl+en': lambda w: norm(tv(w)+tv(en(w)))}
    import onnx; knopen = [n for n in onnx.load(f'{naam}-b.onnx').graph.node if n.op_type in ('MatMul','Gemm')]; fc2 = [n.name for n in knopen if 'fc2' in n.name]; kop = [n.name for n in knopen if '/head/' in n.name]
    soorten = {'s8r': dict(weight_type=QuantType.QInt8, per_channel=True, reduce_range=True), 's8r-zonder-fc2-kop': dict(weight_type=QuantType.QInt8, per_channel=True, reduce_range=True, nodes_to_exclude=fc2+kop), 'u8': dict(weight_type=QuantType.QUInt8, per_channel=True), 'opslag': None}
    best = {}
    for s, w in soorten.items():
        p = f'{naam}-b.{s}.onnx'
        if w: quantize_dynamic(f'{naam}-b.onnx', p, op_types_to_quantize=['MatMul','Gemm'], **w)
        ses = ort.InferenceSession(p, o); t0 = time.time(); Vb = np.concatenate([ses.run(None, {'beeld': X[i:i+1]})[0] for i in range(len(X))]); ms = (time.time()-t0)/len(X)*1000
        print(f'{naam} {s:20} {MS(p)//10**6:4} MB {ms:4.0f} ms/foto', ' '.join(f'{n}={score(Vb, f)[0]:.3f}' for n, f in vormen.items()), flush=True); best[s] = Vb
    for s in ('s8r','opslag'):
        g, R = score(best[s], vormen['nl+en'], s == 's8r')
        for zg in (2, 2.5, 3):
            for c in (.03, .04, .05, .06):
                P, G = [], []
                for x, j in R.values(): kk = (x > x.mean()+zg*x.std()) & (x > x.max()-c); P.append(j[kk].mean()); G.append((j&kk).sum()/j.sum())
                print(f'{naam} {s} z>{zg} max-{c}: precisie={np.mean(P):.2f} vindt={np.mean(G):.2f}')
    for q in ('moskee','vuurwerk','graafmachine','paspoort','strand','rode bus','kat op bed','مطعم','海灘','ラーメン'):
        x = best['s8r'] @ vormen['nl+en'](q); print(f'{q:12} max={x.max():.3f} z={(x.max()-x.mean())/x.std():.1f}')
    # is x86-INT8 even goed op de telefoon? beeld tegen beeld: hoe lijken foto's op elkaar
    vb = best['opslag']; G = vb @ vb.T; print('foto-foto kwantielen', np.quantile(G[np.triu_indices(len(G),1)], [.5,.9,.99,.999]).round(3))
