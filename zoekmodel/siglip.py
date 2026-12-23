"""Vergelijkt SigLIP 2 (Nederlands, zonder vertalen) met TinyCLIP (via de woordenlijst) op dezelfde foto's en woorden."""
import io, json, os, time, zipfile, sys
import numpy as np, onnxruntime as ort
from PIL import Image
sys.path.insert(0, 'zoekmodel'); import maak
from huggingface_hub import hf_hub_download, HfApi
from transformers import AutoTokenizer
R = 'onnx-community/siglip2-base-patch16-224-ONNX'
for f in HfApi().model_info(R, files_metadata=True).siblings:
    if f.rfilename.startswith('onnx/') : print(f.rfilename, round((f.size or 0)/1e6), 'MB')
def haal(n):
    p = hf_hub_download(R, 'onnx/'+n)
    try: hf_hub_download(R, 'onnx/'+n+'_data')
    except Exception: pass
    return p
_, waar = maak.coco(); a = json.load(zipfile.ZipFile('coco/annotations_trainval2017.zip').open('annotations/instances_val2017.json')); z = zipfile.ZipFile('coco/val2017.zip')
X = np.stack([np.asarray(Image.open(io.BytesIO(z.read('val2017/'+f['file_name']))).convert('RGB').resize((224,224), Image.BILINEAR), np.uint8) for f in a['images'][:len(waar)]])
tok = AutoTokenizer.from_pretrained('google/siglip2-base-patch16-224'); o = ort.SessionOptions(); o.intra_op_num_threads = 2
eigen, mt = maak.woorden()
norm = lambda v: v/np.linalg.norm(v, axis=-1, keepdims=True)
def kies(uit, namen): i = [n.name for n in uit].index('pooler_output'); return i
def beeld(naam):
    s = ort.InferenceSession(haal(naam), o); i = kies(s.get_outputs(), 0); t = time.time(); V = []
    for x in X: V.append(s.run(None, {'pixel_values': ((x.astype(np.float32)/255-.5)/.5).transpose(2,0,1)[None]})[i][0])
    print(naam, 'ms/foto', round((time.time()-t)/len(X)*1000)); return norm(np.array(V))
def tekst(naam):
    s = ort.InferenceSession(haal(naam), o); i = kies(s.get_outputs(), 0)
    return lambda q: norm(s.run(None, {'input_ids': np.array(tok([q.lower()], padding='max_length', max_length=64, truncation=True)['input_ids'], np.int64)})[i][0])
def ap(V, T, vorm, toon=False):
    uit, P, G, Q = [], [], [], []
    for en, nl in maak.COCO_NL.items():
        s = V @ T(vorm(nl)); ja = np.array([w.get(en,0) > .03 for w in waar]); vaag = np.array([en in w for w in waar]) & ~ja
        if ja.sum() < 5: continue
        s, j = s[~vaag], ja[~vaag]; r = j[np.argsort(-s)]; x = (np.cumsum(r)/np.arange(1,len(r)+1))[r].mean(); uit.append(x)
        k = (s > s.mean()+2.5*s.std()) & (s > s.max()-.06); P.append(j[k].mean() if k.any() else 0); G.append((j&k).sum()/j.sum()); Q.append(s.max())
        if toon: print(f'   {nl:14} AP={x:.2f} top10={r[:10].mean():.1f} max={s.max():.3f}')
    print(f'   gemiddeld AP={np.mean(uit):.3f} | regel uit advies: precisie={np.mean(P):.2f} vindt={np.mean(G):.2f} | max-score {min(Q):.3f}..{max(Q):.3f}', flush=True)
vormen = {'los woord': lambda w: w, 'een foto van': lambda w: 'een foto van '+w, 'Engels via woordenlijst': lambda w: 'a photo of '+maak.vertaal(w, eigen, mt)}
Vf = beeld('vision_model.onnx'); Tf = tekst('text_model.onnx')
for n, v in vormen.items(): print('SIGLIP2 f32/f32', n); ap(Vf, Tf, v, n == 'een foto van')
for vn in ('vision_model_quantized.onnx','vision_model_int8.onnx','vision_model_fp16.onnx'):
    try: Vq = beeld(vn); print('SIGLIP2', vn, 'tegen f32', round(float((Vq*Vf).sum(1).mean()),4)); ap(Vq, Tf, vormen['een foto van'])
    except Exception as e: print(vn, type(e).__name__, str(e)[:120])
for tn in ('text_model_quantized.onnx','text_model_int8.onnx','text_model_q4.onnx'):
    try: print('SIGLIP2 tekst', tn); ap(Vf, tekst(tn), vormen['een foto van'])
    except Exception as e: print(tn, type(e).__name__, str(e)[:120])
T = tekst('text_model.onnx')
for q in ('moskee','vuurwerk','graafmachine','paspoort','strand','rode bus','kat op bed','مطعم','海灘','zonsondergang'):
    s = Vf @ T('een foto van '+q); print(f'{q:15} max={s.max():.3f} zmax={(s.max()-s.mean())/s.std():.1f} boven grens={((s>s.mean()+2.5*s.std())&(s>s.max()-.06)).sum()}')
