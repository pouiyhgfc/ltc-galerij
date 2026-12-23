import json, re
from optimum.onnxruntime import ORTModelForSeq2SeqLM
from transformers import AutoTokenizer
n = 'Xenova/opus-mt-nl-en'; t = AutoTokenizer.from_pretrained(n)
mt = ORTModelForSeq2SeqLM.from_pretrained(n, subfolder='onnx', encoder_file_name='encoder_model.onnx', decoder_file_name='decoder_model_merged.onnx')
lijst = sorted(json.load(open('lijst.json')), key=len); uit = {}
for i in range(0, len(lijst), 128):
    d = lijst[i:i+128]; g = mt.generate(**t(d, return_tensors='pt', padding=True), num_beams=1, do_sample=False, max_new_tokens=12)
    for w, v in zip(d, t.batch_decode(g, skip_special_tokens=True)):
        v = re.sub(r"[^a-z0-9' \-]", '', v.lower()).strip(); v = re.sub(r'\s+', ' ', v)
        if v and v != w and len(v.split()) <= 4: uit[w] = v
    if i % 6400 == 0: print(i, d[0], uit.get(d[0]), flush=True)
json.dump(uit, open('vertaald.json','w'))
