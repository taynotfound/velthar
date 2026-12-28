#!/usr/bin/env python3
"""Turns animals of Quaternius (CC0) and of Polyfork (CC BY 4.0, https://polyfork.dev) into app/src/main/resources/animals.bin.

  npm pack @netforge/asset-library-files meshoptimizer pengcut-models-1 pengcut-models-2 pengcut-models-3 pengcut-models-4, unpack them all, then
  for shiba, husky, fox and wolf in library/lowpoly: node unpack.mjs <meshopt_decoder.mjs> <in.glb> <folder>/<name>.glb
  for the others in glb/: copy <name>-base.glb to <folder>/<name>.glb, then python3 animals.py <folder>

What comes out (little endian): for every animal its corners with colour, dye, three bones and two weights, its triangles, and for
every clip the finished bone matrices, three rows of four for each bone, 1/4096 each. Changed: fewer bones, colours that can be dyed."""
import json, struct, sys, os
import numpy as np

ROOT = sys.argv[1]; OUT = os.path.join(os.path.dirname(__file__), '../../app/src/main/resources/animals.bin'); BONES = 28
TYPE = {5120: np.int8, 5121: np.uint8, 5122: np.int16, 5123: np.uint16, 5125: np.uint32, 5126: np.float32}; WIDE = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}
CLIPS = [(('Idle', 'Idle (folded wings)'), 10), (('Walk', 'Walk (folded wings)'), 15), (('Fly', 'Run (open wings)', 'Gallop', 'Run'), 18)]
RAW, FUR, LIGHT = range(3)
# Which colours a description may change: the coat, and what is lighter under it (None: painted as it is).
DYE = {'cat': 2, 'raven': 1, 'goat': 2, 'rabbit': 2, 'rat': 1, 'bear': 1, 'dragon': 2, 'chicken': 1, 'sheep': 1, 'horse': 1, 'salamander': 2, 'peacock': 1, 'duck': 1, 'donkey': 1}
ANIMALS = {'dog': ('shiba', 0.78), 'husky': ('husky', 0.92), 'wolf': ('wolf', 1.0), 'fox': ('fox', 0.68), 'cat': ('cat', 0.46), 'raven': ('crow', 0.42), 'owl': ('owl', 0.45), 'parrot': ('parrot', 0.46),
           'goat': ('goat', 0.95), 'frog': ('frog', 0.26), 'rabbit': ('rabbit', 0.42), 'rat': ('rat', 0.24), 'bear': ('bear', 1.25), 'dragon': ('red-fire-dragon', 1.0),
           'chicken': ('chicken', 0.4), 'sheep': ('sheep', 0.85), 'horse': ('horse', 1.75),
           'beetle': ('stag-beetle', 0.2), 'gull': ('herring-gull', 0.44), 'hedgehog': ('thorn-boar', 0.3), 'imp': ('magma-goblin', 0.5), 'salamander': ('crocodile', 0.15), 'peacock': ('chicken', 0.62),
           'duck': ('duck', 0.36), 'pig': ('pig', 0.8), 'cow': ('cow', 1.4), 'deer': ('deer', 1.6), 'donkey': ('donkey', 1.3)}   # model, height in metres

def matrix(t, q, s):
    x, y, z, w = q; R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)], [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    M = np.eye(4); M[:3, :3] = R * np.array(s); M[:3, 3] = t; return M

class Model:
    def __init__(self, name):
        b = open(os.path.join(ROOT, name + '.glb'), 'rb').read(); n = struct.unpack('<I', b[12:16])[0]; self.j = json.loads(b[20:20 + n]); self.b = b[28 + n:]; N = self.j['nodes']; self.up = {c: i for i, x in enumerate(N) for c in x.get('children', [])}
        self.skin = self.j['skins'][0]; self.joints = self.skin['joints']; self.names = [N[i]['name'] for i in self.joints]; self.inverse = self.get(self.skin['inverseBindMatrices']).reshape(-1, 4, 4).transpose(0, 2, 1)
    def get(self, i):
        c = self.j['accessors'][i]; v = self.j['bufferViews'][c['bufferView']]; t = TYPE[c['componentType']]; k = WIDE[c['type']]; size = np.dtype(t).itemsize
        r = np.ndarray((c['count'], k), t, self.b, v.get('byteOffset', 0) + c.get('byteOffset', 0), (v.get('byteStride') or k * size, size)).astype(np.float64)
        return np.maximum(r / np.iinfo(t).max, -1.0) if c.get('normalized') else r
    def pose(self, clip=None, t=0.0):
        """Where every joint is, times its inverse bind."""
        N = self.j['nodes']; T = {i: [n.get('translation', [0, 0, 0]), n.get('rotation', [0, 0, 0, 1]), n.get('scale', [1, 1, 1])] for i, n in enumerate(N)}
        if clip:
            a = next(x for x in self.j['animations'] if x['name'] == clip)
            for c in a['channels']:
                s = a['samplers'][c['sampler']]; k = self.get(s['input'])[:, 0]; v = self.get(s['output']); i = int(np.clip(np.searchsorted(k, t, 'right') - 1, 0, max(0, len(k) - 2))); q = min(i + 1, len(k) - 1); u = np.clip((t - k[i]) / max(k[q] - k[i], 1e-6), 0, 1)
                b = v[q]
                if c['target']['path'] == 'rotation' and v[i] @ b < 0: b = -b
                r = v[i] + (b - v[i]) * u; T[c['target']['node']][{'translation': 0, 'rotation': 1, 'scale': 2}[c['target']['path']]] = r / np.linalg.norm(r) if c['target']['path'] == 'rotation' else r
        done = {}
        def world(i):
            if i not in done: M = matrix(*T[i]); done[i] = world(self.up[i]) @ M if i in self.up else M
            return done[i]
        return np.array([world(i) @ self.inverse[k] for k, i in enumerate(self.joints)])
    def length(self, clip): a = next(x for x in self.j['animations'] if x['name'] == clip); return max(self.get(s['input']).max() for s in a['samplers'])
    def clip(self, names): have = [a['name'] for a in self.j['animations']]; return next(n for n in names if n in have)

o = bytearray(b'ANI1'); w = lambda f, *v: o.extend(struct.pack('<' + f, *v))
def text(s): b = s.encode(); w('B', len(b)); o.extend(b)
w('B', len(ANIMALS))
for name, (model, tall) in ANIMALS.items():
    g = Model(model); rest = g.pose(); A = rest[g.names.index('Body')] if 'Body' in g.names else np.eye(4); P, Nn, C, M, J, W, I = [], [], [], [], [], [], []; count = 0
    for p in g.j['meshes'][0]['primitives']:
        a = p['attributes']; q = g.get(a['POSITION']); mat = g.j['materials'][p['material']] if 'COLOR_0' not in a else {'name': '', 'pbrMetallicRoughness': {}}; c = np.array(mat['pbrMetallicRoughness'].get('baseColorFactor', [1, 1, 1, 1])[:3]) ** (1 / 2.2); kind = {'Main': FUR, 'Material': FUR, 'Main_Light': LIGHT, 'Material.001': LIGHT}.get(mat['name'], RAW)
        P.append((A[:3, :3] @ q.T).T + A[:3, 3]); Nn.append((A[:3, :3] @ g.get(a['NORMAL']).T).T); C.append(np.clip(g.get(a['COLOR_0'])[:, :3], 0, 1) ** (1 / 2.2) if 'COLOR_0' in a else np.repeat(c[None], len(q), 0)); M.append(np.full(len(q), kind)); J.append(g.get(a['JOINTS_0']).astype(int)); W.append(g.get(a['WEIGHTS_0'])); I.append((g.get(p['indices'])[:, 0].astype(int) if 'indices' in p else np.arange(len(q))) + count); count += len(q)
    P, Nn, C, M, J, W, I = map(np.concatenate, (P, Nn, C, M, J, W, I)); Nn /= np.linalg.norm(Nn, axis=1, keepdims=True); W = W / W.sum(1, keepdims=True); back = np.linalg.inv(A)
    # Too many bones for the shader: those that move hardly anything go with the one they hang on.
    load = np.zeros(len(g.joints)); np.add.at(load, J.ravel(), W.ravel()); to = np.arange(len(g.joints)); at = {n: k for k, n in enumerate(g.joints)}
    spare = np.array([0 if n[:3] == 'Ear' else 1 if n in ('Tail3', 'Tail4', 'Tail6', 'Neck2') else 2 for n in g.names])
    for k in np.lexsort((load, spare)):
        if len({to[x] for x in range(len(to)) if load[x] > 0}) <= BONES: break
        if load[k] <= 0: continue
        up = g.up.get(g.joints[k])
        while up is not None and (up not in at or load[at[up]] <= 0): up = g.up.get(up)
        if up is not None: to[to == k] = to[at[up]]
    used = sorted({to[x] for x in range(len(to)) if load[x] > 0}); slot = {k: i for i, k in enumerate(used)}; J = np.vectorize(lambda x: slot.get(to[x], 0))(J)
    lo, hi = P.min(0), P.max(0); k = tall / (hi[1] - lo[1]); print(name, 'corners', len(P), 'triangles', len(I) // 3, 'bones', len(used), 'size', ((hi - lo) * k).round(2), [g.names[x] for x in used])
    B = np.diag([k, k, k, 1.0]); B[1, 3] = -lo[1] * k; into = B @ A; P = P * k + [0, -lo[1] * k, 0]
    if name in DYE:
        # The commonest colour by area is the coat, the commonest one far from it the lighter part.
        T = P[I].reshape(-1, 3, 3); area = np.zeros(len(P)); np.add.at(area, I, np.repeat(np.linalg.norm(np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0]), axis=1), 3)); tone = {}
        for part in range(DYE[name]):
            free = M == RAW; key = np.round(C * 12).astype(int); some, which = np.unique(key[free], axis=0, return_inverse=True); at0 = np.argmax(np.bincount(which.ravel(), area[free])); mid = np.average(C[free][which.ravel() == at0], axis=0, weights=area[free][which.ravel() == at0] + 1e-9)
            if name == 'cat': part = 1 - part      # the patches are dyed, not the white
            on = free & (np.linalg.norm(C - mid, axis=1) < 0.24); tone[part] = np.average(C[on], axis=0, weights=area[on] + 1e-9); M[on] = (FUR, LIGHT)[part]
        for part, mid in tone.items(): on = M == (FUR, LIGHT)[part]; C[on] = np.clip(C[on] / mid * [0.922, 0.867, 0.753], 0, 1); print('  ', ('coat', 'light')[part], '%.0f%%' % (100 * area[on].sum() / area.sum()), '0xFF' + ''.join('%02X' % int(round(v * 255)) for v in mid))
    if name == 'peacock':
        # A longer neck, a slimmer and lower body.
        y0 = 0.6 * tall; up = P[:, 1] > y0; P[:, 1] = np.where(up, y0 * 0.72 + (P[:, 1] - y0) * (1 - 0.6 * 0.72) / 0.4, P[:, 1] * 0.72); slim = 0.82 - 0.24 * np.clip((P[:, 1] / tall - 0.42) / 0.25, 0, 1); mid = P[up][:, 2].mean(); P[:, 0] *= slim; P[:, 2] = np.where(up, mid + (P[:, 2] - mid) * 0.72, P[:, 2])
        # The train: long feathers that trail behind, each with an eye at its end. Drawn here, no model of one was free.
        red = (M == RAW) & (C[:, 0] > C[:, 2] + 0.25) & (P[:, 1] > tall * 0.6); C[red & (C[:, 1] < 0.4)] = (0.10, 0.42, 0.46)      # no red comb
        body = max(range(len(used)), key=lambda i: W[J == i].sum()); z0 = P[:, 2].min(); base = np.array([0, tall * 0.4, z0 + 0.16]); new = []
        for f in range(13):
            a = np.radians((f - 6) * 6.5); long = 0.95 - 0.02 * abs(f - 6); lift = 0.035 * (f % 2); way = np.array([np.sin(a), 0, -np.cos(a)]); side = np.array([np.cos(a), 0, np.sin(a)])
            def at_(u, v): return base + way * long * u + side * v + [0, -0.24 * u - 0.05 * u * u + lift * u, 0]
            for u0, u1, w0, w1, col in ((0, 0.5, 0.012, 0.05, (0.13, 0.42, 0.32)), (0.5, 0.86, 0.05, 0.062, (0.20, 0.52, 0.30)), (0.86, 1.0, 0.062, 0.012, (0.36, 0.58, 0.24))):
                new.append(([at_(u0, -w0), at_(u0, w0), at_(u1, w1), at_(u1, -w1)], col))
            for size, up, col in ((0.046, 0.004, (0.80, 0.58, 0.22)), (0.032, 0.008, (0.10, 0.55, 0.62)), (0.018, 0.012, (0.08, 0.10, 0.36))):
                m = at_(0.85, 0) + [0, up, 0]; ring = [m + way * size * np.cos(t) * 1.25 + side * size * np.sin(t) for t in np.linspace(0, 2 * np.pi, 9)[:-1]]
                for q in range(0, 6, 2): new.append(([ring[0], ring[q + 1], ring[q + 2], ring[(q + 3) % 8]], col))
        for quad, col in new:
            q = np.array(quad); n = np.cross(q[1] - q[0], q[2] - q[0]); n = n / (np.linalg.norm(n) + 1e-9); n = n if n[1] > 0 else -n; order = [0, 1, 2, 0, 2, 3] if np.cross(q[1] - q[0], q[2] - q[0])[1] > 0 else [0, 2, 1, 0, 3, 2]
            for sgn, tri in ((1, order), (-1, order[::-1])):
                I = np.concatenate([I, np.array(tri) + len(P)]); P = np.concatenate([P, q - [0, 0.002 if sgn < 0 else 0, 0]]); Nn = np.concatenate([Nn, np.repeat(n[None] * sgn, 4, 0)]); C = np.concatenate([C, np.repeat(np.array(col)[None], 4, 0)]); M = np.concatenate([M, np.full(4, RAW)])
                j = np.zeros((4, J.shape[1]), int) + body; ww = np.zeros((4, W.shape[1])); ww[:, 0] = 1; J = np.concatenate([J, j]); W = np.concatenate([W, ww])
    if name == 'hedgehog': moss = (C[:, 1] > C[:, 0] * 0.96) & (C[:, 1] > C[:, 2] * 1.15); g0 = C[moss].mean(1, keepdims=True); C[moss] = np.clip(g0 * [1.12, 0.86, 0.64], 0, 1)      # no moss: brown
    # Corners that are the same in everything are kept once.
    top = np.argsort(-W, 1)[:, :3]; w3 = np.take_along_axis(W, top, 1); j3 = np.take_along_axis(J, top, 1); w3 /= w3.sum(1, keepdims=True); j3 = np.where(w3 < 0.004, 0, j3)
    row = np.concatenate([np.round(P * 8192), np.round(Nn * 127), np.round(C * 255), M[:, None], j3, np.round(w3[:, :2] * 255)], 1).astype(int); _, first, back2 = np.unique(row, axis=0, return_index=True, return_inverse=True); P, Nn, C, M, j3, w3, I = P[first], Nn[first], C[first], M[first], j3[first], w3[first], back2.ravel()[I]; print('  kept', len(P))
    text(name); w('HI', len(P), len(I));
    o += np.round(P * 8192).astype('<i2').tobytes(); o += np.round(Nn * 127).astype('i1').tobytes(); o += np.round(np.clip(C, 0, 1) * 255).astype('u1').tobytes(); o += M.astype('u1').tobytes(); o += j3.astype('u1').tobytes(); o += np.round(w3[:, :2] * 255).astype('u1').tobytes(); o += I.astype('<u2').tobytes()
    w('B', len(CLIPS)); w('B', len(used)); undo = np.linalg.inv(into)
    for clip, fps in CLIPS:
        clip = g.clip(clip); end = g.length(clip); n = max(2, round(end * fps) + 1); text(clip); w('fH', end, n)
        for t in np.linspace(0, end, n): F = np.array([(B @ m @ undo) for m in g.pose(clip, t)])[used][:, :3]; assert np.abs(F).max() < 7.9, (name, np.abs(F).max()); o += np.round(F * 4096).astype('<i2').tobytes()
open(OUT, 'wb').write(o); print(len(o) // 1024, 'KiB')
