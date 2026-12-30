"""Writes app/src/main/assets/voices.json: every voice model the app can download, with sizes and SHA-256.
usage: index.py <folder with de-small, de-big, …> <upload folder>
The upload folder gets the files under the names they have in the release (<pack>.<file>)."""
import hashlib, json, os, sys
SRC, UP = sys.argv[1:3]
API = 'https://velthar-api.taymaerz.de/v1/app/voice/'   # the repository is private: the server redirects to GitHub's storage
FILES = ['lm_main.int8.onnx', 'decoder.int8.onnx', 'encoder.onnx', 'lm_flow.int8.onnx', 'text_conditioner.onnx', 'vocab.json', 'token_scores.json']
sha = lambda p: hashlib.sha256(open(p, 'rb').read()).hexdigest()
os.makedirs(UP, exist_ok=True); out = []
for lang in ('de', 'en', 'fr', 'es', 'it'):
    for size in ('small', 'big'):
        d = f'{SRC}/{lang}-{size}'
        if not os.path.isdir(d): continue
        files = [[f, os.path.getsize(f'{d}/{f}'), sha(f'{d}/{f}')] for f in FILES]
        for f in FILES:
            t = f'{UP}/{lang}-{size}.{f}'
            if not os.path.exists(t): os.link(f'{d}/{f}', t)
        out.append(dict(id=f'{lang}-{size}', lang=lang, big=size == 'big', base=f'{API}{lang}-{size}.', files=files))
# Supertonic 3 (MIT, supertonic3.license.txt lies next to it) is a copy of
# https://huggingface.co/csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11/resolve/cca5a0e6c96e1d2c720986bf7e75fcc81dee3ae4/
out.append(dict(id='supertonic3', lang=None, big=False, base=f'{API}supertonic3.', files=[
    ['duration_predictor.int8.onnx', 3700147, 'c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db'],
    ['text_encoder.int8.onnx', 36416150, 'c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff'],
    ['tts.json', 8253, '42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09'],
    ['unicode_indexer.bin', 262144, '8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30'],
    ['vector_estimator.int8.onnx', 78400833, '20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd'],
    ['vocoder.int8.onnx', 25991073, 'e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152'],
    ['voice.bin', 517168, '67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8']]))
p = os.path.join(os.path.dirname(__file__), '../../app/src/main/assets/voices.json')
open(p, 'w').write('[\n' + ',\n'.join(json.dumps(o, separators=(',', ':')) for o in out) + '\n]\n')
for o in out: print(o['id'], round(sum(f[1] for f in o['files']) / 1e6), 'MB')
