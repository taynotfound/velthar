#!/usr/bin/env python3
"""Turns the KayKit character models (Kay Lousberg, CC0) into app/src/main/resources/figures.bin.

  npm pack @nice2dev/assets-3d-games   (or the packs from kaylousberg.itch.io), unpack it, then
  python3 tools/figures/build.py <folder with kaykit-adventurers/ and kaykit-animations/> <folder with Polyfork's dragonborn-monk-base.glb as dragonborn.glb>

What comes out (little endian): the skeleton, a few clips at 15 pictures a second, and the models cut into parts that fit
each other: bodies, heads, beards, headwear, cloaks. Colours lie in the corners instead of a texture; skin, hair and
the main cloth can be dyed (see Figures.kt)."""
import json, struct, sys, os
import numpy as np
from PIL import Image

ROOT = sys.argv[1]; OUT = os.path.join(os.path.dirname(__file__), '../../app/src/main/resources/figures.bin')
TYPE = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}; WIDE = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}

class Glb:
    def __init__(self, f):
        b = open(os.path.join(ROOT, f), 'rb').read(); n = struct.unpack('<I', b[12:16])[0]; self.j = json.loads(b[20:20 + n]); self.b = b[28 + n:]
    def get(self, i):
        c = self.j['accessors'][i]; v = self.j['bufferViews'][c['bufferView']]; t = TYPE[c['componentType']]; k = WIDE[c['type']]; size = np.dtype(t).itemsize
        r = np.ndarray((c['count'], k), t, self.b, v.get('byteOffset', 0) + c.get('byteOffset', 0), (v.get('byteStride') or k * size, size)).copy()
        return np.maximum(r / np.iinfo(t).max, -1.0) if c.get('normalized') else r.astype(np.float64)

# ---- the skeleton: parents before children
g = Glb('kaykit-adventurers/knight.glb'); nodes = g.j['nodes']; parent = {c: i for i, n in enumerate(nodes) for c in n.get('children', [])}
joints = g.j['skins'][0]['joints']; order = []
def walk(i):
    if i in joints: order.append(i)
    for c in sorted(nodes[i].get('children', [])): walk(c)
walk(next(i for i in joints if parent.get(i) not in joints))
NAMES = [nodes[i]['name'] for i in order]; AT = {n: k for k, n in enumerate(NAMES)}
PARENT = [order.index(parent[i]) if parent.get(i) in order else -1 for i in order]
bind = g.get(g.j['skins'][0]['inverseBindMatrices']); INVERSE = np.array([bind[joints.index(i)] for i in order])
REST_T = np.array([nodes[i].get('translation', [0, 0, 0]) for i in order]); REST_R = np.array([nodes[i].get('rotation', [0, 0, 0, 1]) for i in order])

# ---- the clips
CLIPS = [('Idle_A', 'general'), ('Idle_B', 'general'), ('Walking_A', 'movement-basic'), ('Running_A', 'movement-basic'), ('Sit_Chair_Idle', 'simulation'), ('Waving', 'simulation'), ('Cheering', 'simulation'),
         ('Interact', 'general'), ('Use_Item', 'general'), ('PickUp', 'general'), ('Ranged_Magic_Raise', 'combat-ranged'), ('Hit_A', 'general')]
FPS = 15
def slerp(a, b, u):
    d = (a * b).sum(-1, keepdims=True); b = np.where(d < 0, -b, b); r = a + (b - a) * u; return r / np.linalg.norm(r, axis=-1, keepdims=True)
def clip(name, lib):
    q = Glb(f'kaykit-animations/rig-medium-{lib}.glb'); a = next(x for x in q.j['animations'] if x['name'] == name); names = [n.get('name') for n in q.j['nodes']]
    end = max(q.get(s['input']).max() for s in a['samplers']); n = max(2, round(end * FPS) + 1); times = np.linspace(0, end, n)
    R = np.repeat(REST_R[None], n, 0); M = np.repeat(REST_T[None], n, 0)
    for c in a['channels']:
        k = AT.get(names[c['target']['node']]); path = c['target']['path']
        if k is None or path == 'scale': continue
        s = a['samplers'][c['sampler']]; t = q.get(s['input'])[:, 0]; v = q.get(s['output'])
        i = np.clip(np.searchsorted(t, times, 'right') - 1, 0, max(0, len(t) - 2)); j = np.minimum(i + 1, len(t) - 1); u = np.clip((times - t[i]) / np.maximum(t[j] - t[i], 1e-6), 0, 1)[:, None]
        if path == 'rotation': R[:, k] = slerp(v[i], v[j], u)
        else: M[:, k] = v[i] + (v[j] - v[i]) * u
    return end, R, M

# ---- the parts. Every texture is a chart of 8 x 4 colours that run from light to dark: 0 is skin, 1 hair, the rest cloth, leather, metal
RAW, CLOTH, HAIR, SKIN, CLOAK, EYE, BROW = range(7)
DYES = {'barbarian': {}, 'druid': {8: CLOTH, 9: CLOAK, 17: CLOAK}, 'engineer': {5: CLOTH}, 'knight': {8: CLOTH}, 'mage': {8: CLOTH, 9: CLOTH, 10: CLOAK}, 'ranger': {5: CLOTH, 6: CLOTH, 8: CLOAK}, 'rogue': {8: CLOTH, 9: CLOAK}, 'rogue-hooded': {8: CLOTH, 9: CLOAK}}
def pieces(P, I):
    """Which corner belongs to which connected piece."""
    up = list(range(len(P))); seen = {}
    def f(x):
        while up[x] != x: up[x] = up[up[x]]; x = up[x]
        return x
    for i, q in enumerate(map(tuple, np.round(P, 4))): up[f(i)] = f(seen.setdefault(q, i))
    for a, b, c in I: up[f(a)] = f(b); up[f(b)] = f(c)
    return np.array([f(i) for i in range(len(P))])

PARTS = {}
def add(name, who, P, N, C, M, J, W, T):
    keep = np.unique(T); at = np.full(len(P), -1); at[keep] = np.arange(len(keep)); PARTS[name] = (P[keep], N[keep], C[keep], M[keep], J[keep], W[keep], at[T])
for who in ['barbarian', 'druid', 'engineer', 'knight', 'mage', 'ranger', 'rogue', 'rogue-hooded']:
    g = Glb(f'kaykit-adventurers/{who}.glb'); tex = np.asarray(Image.open(os.path.join(ROOT, f'kaykit-adventurers/{who.split("-")[0]}_texture.png')).convert('RGB')).astype(np.float64) / 255
    mine = [AT[g.j['nodes'][i]['name']] for i in g.j['skins'][0]['joints']]
    for mesh in g.j['meshes']:
        p = mesh['primitives'][0]; a = p['attributes']; P = g.get(a['POSITION']); N = g.get(a['NORMAL']); U = g.get(a['TEXCOORD_0']); J = np.array(mine)[g.get(a['JOINTS_0']).astype(int)]; W = g.get(a['WEIGHTS_0']); I = g.get(p['indices']).astype(int).reshape(-1, 3)
        cell = (np.clip(U[:, 1] * 4, 0, 3.999).astype(int) * 8 + np.clip(U[:, 0] * 8, 0, 7.999).astype(int))
        px = lambda u, v: tex[np.clip(v * tex.shape[0], 0, tex.shape[0] - 1).astype(int), np.clip(u * tex.shape[1], 0, tex.shape[1] - 1).astype(int)]
        C = px((cell % 8 + 0.5) / 8, np.clip(U[:, 1], (cell // 8) / 4 + 0.004, (cell // 8 + 1) / 4 - 0.004)); mid = px((cell % 8 + 0.5) / 8, (cell // 8) / 4 + 0.09)
        M = np.zeros(len(P), int); part = pieces(P, I); head = J[np.arange(len(P)), W.argmax(1)] == AT['head']; dyes = {0: SKIN, 1: HAIR, **DYES[who]}
        for k, m in dyes.items(): M[cell == k] = m
        M[(np.abs(mid - px(np.array([0.0625]), np.array([0.09]))).max(1) < 0.02)] = SKIN      # more than one field of the chart is skin
        kind = mesh['name'].split('_')[1]; base = f'{who}:{kind.lower()}'
        def bounds(r): q = P[part == r]; return q.min(0), q.max(0)
        groups = {}
        for r in np.unique(part):
            lo, hi = bounds(r); on = part == r; its = set(cell[on]); size = hi - lo; to = base
            if kind == 'Body':
                if head[on].mean() > 0.5 or (who == 'barbarian' and its == {7} and lo[1] > 1.0 and hi[1] < 1.4):
                    to = f'{who}:head'
                    if its == {2} and size[0] < 0.2 and 1.5 < lo[1] < 1.6 and lo[2] > 0.3: M[on] = EYE; to = f'{who}:eyes'
                    elif its == {1} and lo[1] > 1.6 and hi[1] < 1.9 and lo[2] > 0.2: M[on] = BROW; to = f'{who}:eyes'
                    elif who == 'barbarian' and its == {7}: to = f'{who}:beard'; M[on] = HAIR
                    elif who in ('engineer', 'ranger') and its == {1} and hi[1] < 1.53 and lo[2] > 0.3: to = f'{who}:beard'
                    elif who == 'druid' and (10 in its or its == {9}): to = 'druid:antlers'
                elif who == 'rogue-hooded' and its == {9} and lo[1] > 0.8 and size[0] > 0.8: to = 'rogue-hooded:cowl'
            groups.setdefault(to, []).append(r)
        for to, rs in groups.items():
            T = I[np.isin(part[I[:, 0]], rs)]
            if to == 'rogue-hooded:body': continue                  # the same as the rogue's
            dyed = (M > 0) & (M != EYE); D = np.where(dyed[:, None], np.clip(C.mean(1) / mid.mean(1), 0, 1.6)[:, None] * 0.6, C)
            if to == 'barbarian:beard': D = np.where(dyed[:, None], np.clip(C.mean(1) / mid.mean(1), 0, 1.6)[:, None] * 0.6, C)
            if to in PARTS: raise SystemExit(to)
            add(to, who, P, N, D, M, J, W, T)
            if to == 'barbarian:bearhat':                             # the bear's head is worn whole by who is half a beast: longer in the snout, the ears made elsewhere
                T = I[np.isin(part[I[:, 0]], [q for q in rs if not (bounds(q)[0][1] > 1.9 and bounds(q)[1][1] > 2.3)])]
                for name, m, long, flat in (('beast:wolf', HAIR, 1.55, 0.92),):
                    Q = P.copy(); front = np.clip((Q[:, 2] - 0.42) / 0.2, 0, 1); Q[:, 2] = np.where(Q[:, 2] > 0.42, 0.42 + (Q[:, 2] - 0.42) * long, Q[:, 2]); Q[:, 0] *= 1 - 0.12 * front
                    Q[:, 1] = 1.95 + (Q[:, 1] - 1.95) * (1 + (flat - 1) * front); Q[:, 1] = 1.0 + (Q[:, 1] - 1.41) * 1.16; Q[:, [0, 2]] *= 1.02
                    small = np.array([(part == q).sum() < 60 and set(cell[part == q]) == {8} for q in range(len(P))])[part]; fur = np.isin(cell, [7, 8, 10]) & ~small; K = np.where(fur, m, 0); add(name, who, Q, N, np.where(fur[:, None], np.clip(C.mean(1) / mid.mean(1), 0, 1.6)[:, None] * 0.6, np.where(small[:, None], 0.1, C)), K, J, W, T)

# ---- the head of a dragonborn (Polyfork, CC BY 4.0), as large as the heads here, in the skin of whoever wears it
def lizard():
    b = open(os.path.join(sys.argv[2], 'dragonborn.glb'), 'rb').read(); n = struct.unpack('<I', b[12:16])[0]; g = Glb.__new__(Glb); g.j = json.loads(b[20:20 + n]); g.b = b[28 + n:]; p = g.j['meshes'][0]['primitives'][0]; a = p['attributes']; bones = [g.j['nodes'][i]['name'] for i in g.j['skins'][0]['joints']]
    P = g.get(a['POSITION']); N = g.get(a['NORMAL']); C = np.clip(g.get(a['COLOR_0'])[:, :3], 0, 1) ** (1 / 2.2); W = g.get(a['WEIGHTS_0']); J = g.get(a['JOINTS_0']).astype(int); T = g.get(p['indices']).astype(int).reshape(-1, 3) if 'indices' in p else np.arange(len(P)).reshape(-1, 3)
    skin = (C[:, 1] > C[:, 0] * 1.12) & (C.sum(1) > 0.55); on = (W * np.isin(J, [bones.index('Head'), bones.index('Neck')])).sum(1) > 0.5; T = T[on[T].all(1) & (P[T][:, :, 1].min(1) > 1.5)]
    head = (W * (J == bones.index('Head'))).sum(1) > 0.5; T = T[(head | skin)[T].all(1)]                      # without the collar
    _, same = np.unique(np.round(P, 4), axis=0, return_inverse=True); same = same.ravel(); face = np.cross(P[T[:, 1]] - P[T[:, 0]], P[T[:, 2]] - P[T[:, 0]]); sums = np.zeros((same.max() + 1, 3))
    for k in range(3): np.add.at(sums, same[T[:, k]], face)
    round_ = sums[same]; round_ /= np.linalg.norm(round_, axis=1, keepdims=True) + 1e-9; soft = (round_ * N).sum(1) > 0.55; N = np.where(soft[:, None], round_, N)      # round like its neighbours, sharp where it was meant to be
    S = np.array([4.3, 4.0, 3.0]); Q = (P - [0, 1.60, 0.16]) * S + [0, 1.10, 0]; N = N / S; N /= np.linalg.norm(N, axis=1, keepdims=True); grey = C.mean(1) / 0.55
    K = np.where(skin, SKIN, 0); H = np.zeros((len(P), 1), int) + NAMES.index('head'); add('beast:lizard', 'polyfork', Q, N, np.where(skin[:, None], np.clip(grey, 0, 1.6)[:, None] * 0.6, C), K, np.hstack([H, H * 0, H * 0, H * 0]), np.tile([1.0, 0, 0, 0], (len(P), 1)), T.ravel() if PARTS['beast:wolf'][6].ndim == 1 else T)
    print('lizard', Q[np.unique(T)].min(0), Q[np.unique(T)].max(0), 'wolf', PARTS['beast:wolf'][0].min(0), PARTS['beast:wolf'][0].max(0))
lizard()

# ---- writing it down
o = bytearray(); w = lambda f, *v: o.extend(struct.pack('<' + f, *v))
def text(s): b = s.encode(); w('B', len(b)); o.extend(b)
o += b'FIG1'; w('B', len(NAMES))
for k, n in enumerate(NAMES): text(n); w('b', PARENT[k]); w('3f', *REST_T[k]); w('4f', *REST_R[k]); w('16f', *INVERSE[k])
w('B', len(CLIPS))
for name, lib in CLIPS:
    end, R, M = clip(name, lib); moves = [k for k in range(len(NAMES)) if np.abs(M[:, k] - REST_T[k]).max() > 0.003]
    text(name); w('fHB', end, len(R), len(moves)); o += bytes(moves); o += np.round(R * 32767).astype('<i2').tobytes(); o += M[:, moves].astype('<f4').tobytes()
w('B', len(PARTS))
for name, (P, N, C, M, J, W, T) in PARTS.items():
    top = np.argsort(-W, 1)[:, :3]; w3 = np.take_along_axis(W, top, 1); j3 = np.take_along_axis(J, top, 1); w3 /= w3.sum(1, keepdims=True); j3 = np.where(w3 < 0.004, 0, j3)
    text(name); w('HI', len(P), T.size); o += np.round(P * 8192).astype('<i2').tobytes(); o += np.round(N / np.linalg.norm(N, axis=1, keepdims=True) * 127).astype('i1').tobytes(); o += np.round(np.clip(C, 0, 1) * 255).astype('u1').tobytes()
    o += M.astype('u1').tobytes(); o += j3.astype('u1').tobytes(); o += np.round(w3[:, :2] * 255).astype('u1').tobytes(); o += T.astype('<u2').tobytes()
    print(f'{name:24} {len(P):6} corners {len(T):6} triangles  stuff {np.bincount(M, minlength=7)}')
open(OUT, 'wb').write(o); print(len(o) // 1024, 'KiB', NAMES)
