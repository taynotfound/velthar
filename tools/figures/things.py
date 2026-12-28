#!/usr/bin/env python3
"""Turns furniture and goods of the KayKit packs (Kay Lousberg, CC0) into app/src/main/resources/things.bin; see build.py for where to get them.

What comes out (little endian): for every thing its corners (place in 1/4096, direction, colour) and triangles. No textures: the colours lie in the corners."""
import json, struct, sys, os
import numpy as np
from PIL import Image

ROOT = sys.argv[1]; OUT = os.path.join(os.path.dirname(__file__), '../../app/src/main/resources/things.bin')
TYPE = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}; WIDE = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3}
THINGS = {'dungeon': ['table-round-medium', 'table-medium', 'table-long', 'table-long-tablecloth', 'chair', 'stool-round', 'barrel-small', 'keg', 'box-large', 'box-small', 'bed-a-single', 'bed-b-single',
                      'chest', 'candle-triple', 'bottle-a-brown', 'bottle-b-green', 'bottle-c-brown', 'plate-food-a', 'plate-food-b', 'plate-stack', 'bench', 'trunk-medium-a', 'sword-shield'],
          'adventurers': ['mug-full', 'spellbook-open'], 'weapons': ['potion-medium-blue', 'potion-medium-red', 'potion-large-green', 'potion-small-orange'],
          'resources': ['food-crate-small-berries', 'food-cheese'],
          'forest': ['tree-1-a', 'tree-1-b', 'tree-1-c', 'tree-7-a', 'tree-5-a', 'tree-5-b', 'bush-1-d', 'bush-3-b', 'rock-3-k', 'rock-3-r', 'rock-3-c', 'rock-5-c'],
          'city': ['streetlight-old-single'],
          'hexagon': ['cart', 'cart-merchant', 'boat', 'building-tent', 'wheelbarrow', 'tent', 'building-well'],
          'kitchen': ['crate-carrots', 'crate-buns', 'crate-cheese', 'crate-tomatoes', 'crate-mushrooms', 'jar-a-medium', 'jar-b-medium', 'jar-c-medium']}

CLOTH = ('tent', 'building-well')

def load(pack, name):
    folder = next((p for p in [pack, 'weapons', 'adventurers'] if os.path.exists(os.path.join(ROOT, f'kaykit-{p}', name + '.glb'))), None)
    if folder is None: raise SystemExit(f'no {name}')
    b = open(os.path.join(ROOT, f'kaykit-{folder}', name + '.glb'), 'rb').read(); n = struct.unpack('<I', b[12:16])[0]; j = json.loads(b[20:20 + n]); raw = b[28 + n:]
    def get(i):
        c = j['accessors'][i]; v = j['bufferViews'][c['bufferView']]; t = TYPE[c['componentType']]; k = WIDE[c['type']]; size = np.dtype(t).itemsize
        r = np.ndarray((c['count'], k), t, raw, v.get('byteOffset', 0) + c.get('byteOffset', 0), (v.get('byteStride') or k * size, size)).astype(np.float64)
        return np.maximum(r / np.iinfo(t).max, -1.0) if c.get('normalized') else r
    out = [[], [], [], []]; count = 0
    def walk(i, at, turn, top):
        nonlocal count
        q = j['nodes'][i]; x, y, z, w = q.get('rotation', [0, 0, 0, 1]); R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)], [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
        size = np.array([1.0, 1, 1] if top else q.get('scale', [1, 1, 1])); at = at + turn @ np.array(q.get('translation', [0.0, 0, 0])); full = turn @ R @ np.diag(size)      # the outermost node only makes it smaller
        if 'mesh' in q:
            for p in j['meshes'][q['mesh']]['primitives']:
                a = p['attributes']; P = get(a['POSITION']) @ full.T + at; N = get(a['NORMAL']) @ (turn @ R).T; U = get(a['TEXCOORD_0']); m = j['materials'][p['material']]['pbrMetallicRoughness']; T = get(p['indices']).astype(int).ravel()
                tex = np.asarray(Image.open(os.path.join(ROOT, f'kaykit-{folder}', j['images'][j['textures'][m['baseColorTexture']['index']]['source']]['uri'])).convert('RGB')) / 255.0
                U = U[T].reshape(-1, 3, 2); U = U + (U.mean(1, keepdims=True) - U) * 0.03; U = U.reshape(-1, 2)      # a hair towards the middle of the triangle, never into the next colour
                C = tex[np.clip(U[:, 1] % 1 * tex.shape[0], 0, tex.shape[0] - 1).astype(int), np.clip(U[:, 0] % 1 * tex.shape[1], 0, tex.shape[1] - 1).astype(int)]
                V = np.hstack([np.round(P[T] * 4096), np.round(N[T] * 127), np.round(C * 255)]); V, I = np.unique(V, axis=0, return_inverse=True)
                out[0].append(V[:, :3]); out[1].append(V[:, 3:6]); out[2].append(V[:, 6:]); out[3].append(I.ravel() + count); count += len(V)
        for c in q.get('children', []): walk(c, at, full, False)
    for r in j['scenes'][j.get('scene', 0)]['nodes']: walk(r, np.zeros(3), np.eye(3), True)
    P, N, C, T = [np.concatenate(x) for x in out]
    if name in CLOTH:      # cloth is dyed by the town: it leaves here in green, as light as it was, the way leaves do
        r, g, b = C[:, 0], C[:, 1], C[:, 2]; dyed = (b > r * 1.15) if name == 'building-well' else (r > 200)
        light = (r * 0.3 + g * 0.59 + b * 0.11)[dyed]; light = light / light.max(); C[dyed] = np.stack([light * 90, light * 200, light * 60], 1).round()
    return [P, N, C, T]

o = bytearray(b'THG1'); names = [(p, n) for p, ns in THINGS.items() for n in ns]; o += struct.pack('<H', len(names))
for pack, name in names:
    P, N, C, T = load(pack, name); b = name.encode(); o += struct.pack('<B', len(b)) + b + struct.pack('<HI', len(P), len(T)) + P.astype('<i2').tobytes() + N.astype('i1').tobytes() + C.astype('u1').tobytes() + T.astype('<u2').tobytes()
    lo, hi = P.min(0) / 4096, P.max(0) / 4096; print(f'{name:28} {len(P):5} corners {len(T) // 3:5} triangles   {np.round(lo, 2)} .. {np.round(hi, 2)}')
open(OUT, 'wb').write(o); print(len(o) // 1024, 'KiB')
