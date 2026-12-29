#!/usr/bin/env python3
"""Draws the nibblewight (Pim's kind) and puts it into app/src/main/resources/animals.bin, in the form animals.py describes.

  python3 wight.py [file]     after animals.py; a wight that is already in there is replaced

Our own model, made of nothing but the numbers below: cat-sized, round, moss-green fur, bat ears, amber eyes, a pouch of buttons."""
import os, struct, sys
import numpy as np

OUT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '../../app/src/main/resources/animals.bin')
rng = np.random.default_rng(7); rgb = lambda h: np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)]) / 255
MOSS, DEEP, PALE, SKIN, INNER, AMBER, DARK, WHITE, LEATHER, STRAP, NOSE, CLAW = map(rgb, ('7E9E44', '58762F', 'B7C27A', '5E6B3E', 'C98F86', 'F2A21E', '17120E', 'FFFFFF', '7A4E2A', '5A371D', '4A3030', 'D8CDAE'))
BONES = ['body', 'head', 'earL', 'earR', 'armL', 'armR', 'legL', 'legR', 'tail', 'lids']; BODY, HEAD, EARL, EARR, ARML, ARMR, LEGL, LEGR, TAIL, LIDS = range(10)
UP = {HEAD: BODY, EARL: HEAD, EARR: HEAD, ARML: BODY, ARMR: BODY, TAIL: BODY, LIDS: HEAD}      # the legs stand on the ground, not on the body
AT = {BODY: (0, .06, 0), HEAD: (0, .235, 0), EARL: (.085, .37, -.01), EARR: (-.085, .37, -.01), ARML: (.088, .2, .01), ARMR: (-.088, .2, .01), LEGL: (.052, .085, 0), LEGR: (-.052, .085, 0), TAIL: (0, .09, -.085), LIDS: (0, .327, .05)}
P, N, C, J, W, I = [], [], [], [], [], []; count = 0

def put(p, n, c, tri, bone, other=None, share=None):
    """[share] of every corner moves with [other]."""
    global count
    k = len(p); n = n / (np.linalg.norm(n, axis=1, keepdims=True) + 1e-9); tri = np.asarray(tri).reshape(-1, 3); a, b, d = p[tri[:, 0]], p[tri[:, 1]], p[tri[:, 2]]
    wrong = (np.cross(b - a, d - a) * n[tri].sum(1)).sum(1) < 0; tri = np.where(wrong[:, None], tri[:, ::-1], tri)
    j = np.zeros((k, 3), int); w = np.zeros((k, 3)); j[:, 0] = bone; w[:, 0] = 1
    if other is not None: j[:, 1] = other; w[:, 1] = share; w[:, 0] = 1 - share
    P.append(p); N.append(n); C.append(np.broadcast_to(c, (k, 3)).copy()); J.append(j); W.append(w); I.append(tri.ravel() + count); count += k

def ball(at, r, c, bone, n=16, tint=None, turn=None, keep=None, **k):
    """An egg with the radii [r]; [tint] colours it by the way it faces, [keep] leaves corners out."""
    rows = max(5, n * 2 // 3); t = np.linspace(0.001, np.pi - 0.001, rows + 1); a = np.linspace(0, 2 * np.pi, n, endpoint=False); T, A = np.meshgrid(t, a, indexing='ij')
    d = np.stack([np.sin(T) * np.sin(A), np.cos(T), np.sin(T) * np.cos(A)], -1).reshape(-1, 3); q = [(i * n + j, i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j) for i in range(rows) for j in range(n)]
    tri = np.array([x for a, b, e, f in q for x in ((a, b, e), (a, e, f))])
    if keep is not None: ok = keep(d.T); tri = tri[ok[tri].all(1)]
    p = d * r; m = d / np.array(r); col = c if tint is None else np.array([tint(x) for x in d])
    if turn is not None: p = p @ turn.T; m = m @ turn.T
    put(p + at, m, col, tri, bone, **k); return d

def limb(a, b, ra, rb, c, bone, n=10):
    a, b = np.array(a, float), np.array(b, float); w = (b - a) / np.linalg.norm(b - a); s = np.cross(w, [0, 0, 1.]) if abs(w[2]) < .9 else np.cross(w, [1., 0, 0]); s /= np.linalg.norm(s); u = np.cross(w, s); p, m = [], []
    for t in np.linspace(0, 1, 5):
        for x in np.linspace(0, 2 * np.pi, n, endpoint=False): d = s * np.cos(x) + u * np.sin(x); p.append(a + (b - a) * t + d * (ra + (rb - ra) * t)); m.append(d)
    put(np.array(p), np.array(m), c, [x for i in range(4) for j in range(n) for x in ((i * n + j, i * n + (j + 1) % n, (i + 1) * n + j), (i * n + (j + 1) % n, (i + 1) * n + (j + 1) % n, (i + 1) * n + j))], bone)

def fur(at, r, bone, many, long, comb, bare=lambda d: False, tone=lambda d: MOSS, wide=.009):
    """Tufts all over an egg, combed towards [comb]. They are lit like the surface they grow on."""
    k = np.arange(many) + .5; t = np.arccos(1 - 2 * k / many); a = np.pi * (1 + 5 ** .5) * k; D = np.stack([np.sin(t) * np.sin(a), np.cos(t), np.sin(t) * np.cos(a)], -1); p, m, c, tri = [], [], [], []
    for d in D:
        if bare(d): continue
        n = d / np.array(r); n /= np.linalg.norm(n); way = np.array(comb(d), float); way -= n * (way @ n); way = way / (np.linalg.norm(way) + 1e-6) + rng.normal(0, .22, 3); side = np.cross(n, way); side /= np.linalg.norm(side) + 1e-9
        root = np.array(at) + d * r - n * .003; l = long * rng.uniform(.75, 1.3); w = wide * rng.uniform(.8, 1.25); tip = root + (way * .8 + n * .5) * l; col = np.clip(tone(d) * rng.uniform(.8, 1.2), 0, 1); o = len(p)
        p += [root - side * w, root + side * w, root + n * w * .9 + way * l * .3, tip]; m += [n - side * .5, n + side * .5, n, n + way * .3]; c += [col * .8, col * .8, col, np.clip(col * 1.22, 0, 1)]; tri += [(o, o + 2, o + 3), (o + 2, o + 1, o + 3)]
    put(np.array(p), np.array(m), np.array(c), tri, bone)

belly = lambda d: PALE if d[2] > .55 and abs(d[0]) < .5 and d[1] < .55 else MOSS
# The body with its belly, and the head.
B, RB = (0, .152, 0), (.103, .112, .094); H, RH = (0, .315, .004), (.122, .096, .1)
ball(B, RB, MOSS * .85, BODY, 22, tint=lambda d: belly(d) * .85); fur(B, RB, BODY, 520, .03, lambda d: (0, -1, 0), tone=belly)
ball(H, RH, MOSS * .85, HEAD, 24)
eye = lambda d: min(np.hypot(d[0] - q * .42, d[1] - .1) for q in (-1, 1)) < .36 and d[2] > 0 or abs(d[0]) < .3 and -.55 < d[1] < .12 and d[2] > .5
fur(H, RH, HEAD, 640, .027, lambda d: (d[0] * 1.2, -.25 if d[2] > 0 else -.8, -.8), bare=eye, tone=lambda d: DEEP if d[1] > .75 else MOSS)
for q in (-1, 1): ball((q * .098, .285, .03), (.03, .026, .03), MOSS * .85, HEAD, 10); fur((q * .098, .285, .03), (.03, .026, .03), HEAD, 60, .036, lambda d: (q, -.35, -.5), tone=lambda d: PALE)      # cheeks
fur((0, .4, .02), (.035, .02, .04), HEAD, 46, .05, lambda d: (0, 1, -.7), tone=lambda d: DEEP)      # what stands up on top
# The muzzle, the nose, a mouth that has just thought of a trade, two teeth.
ball((0, .285, .092), (.042, .028, .026), PALE, HEAD, 14); ball((0, .303, .116), (.0125, .0085, .008), NOSE, HEAD, 10)
arc = [np.array([x, .2765 + 9 * x * x, .1175 - 7 * x * x]) for x in np.linspace(-.03, .03, 9)]
for a, b in zip(arc, arc[1:]): limb(a, b, .0021, .0021, DARK, HEAD, 6)
for q in (-1, 1): ball((q * .0105, .271, .1165), (.0042, .0068, .003), WHITE * .97, HEAD, 7)
# Eyes: amber, with a wide pupil and a light in them; the lids belong to a bone of their own and close.
for q in (-1, 1):
    at = np.array([q * .052, .327, .078]); ball(at, (.0405, .0405, .034), AMBER, HEAD, 18, tint=lambda d: AMBER * (1.12 if d[1] < -.1 else .92) if d[2] > .35 else AMBER * .45)
    ball(at + [-q * .003, .001, .0225], (.0205, .0245, .0135), DARK, HEAD, 14); ball(at + [q * .008, .013, .0345], (.0068, .0068, .003), WHITE, HEAD, 8); ball(at + [-q * .011, -.011, .0335], (.0032, .0032, .002), WHITE, HEAD, 6)
    ball(at, (.0435, .0435, .037), DEEP, LIDS, 18, keep=lambda d: d[1] > .62 - .25 * d[2])
# Ears: a hollow leaf, pink inside.
for q, bone in ((-1, EARR), (1, EARL)):
    a = np.array([q * .078, .355, -.012]); tip = np.array([q * .205, .5, -.035]); way = tip - a; along = way / np.linalg.norm(way); side = np.cross(along, [0, 0, 1.]); side /= np.linalg.norm(side); front = np.cross(side, along); front *= np.sign(front[2])
    for back in (0, 1):
        p, m, c = [], [], []; k = 9; rows = 12
        for i in range(rows + 1):
            t = i / rows; w = .047 * (np.sin(np.pi * min(1, t * .8 + .22)) ** .8) * (1 - t ** 3) + .0008
            for x in np.linspace(-1, 1, k): cup = .02 * (x * x) * (1 - t); p.append(a + way * t + side * w * x + front * (cup - (.005 if back else 0)) + [0, 0, .012 * np.sin(np.pi * t)]); m.append(front * (-1 if back else 1) + side * x * (.5 if back else -.6)); c.append(MOSS * (.8 + .15 * t) if back else INNER * (1 - .35 * (1 - abs(x)) * (1 - t)) if abs(x) < .8 else MOSS)
        put(np.array(p), np.array(m), np.array(c), [y for i in range(rows) for j in range(k - 1) for y in ((i * k + j, i * k + j + 1, (i + 1) * k + j), (i * k + j + 1, (i + 1) * k + j + 1, (i + 1) * k + j))], bone, other=HEAD, share=np.repeat(np.clip(1 - np.arange(rows + 1) / 3, 0, 1), k) * .7)
    fur(a + way * .12, (.03, .03, .018), bone, 46, .03, lambda d: along, tone=lambda d: MOSS)
# Arms that hold something small together, hands with claws; feet.
for q, bone in ((-1, ARMR), (1, ARML)):
    s, e, h = np.array([q * .088, .2, .01]), np.array([q * .122, .145, .035]), np.array([q * .085, .112, .092]); limb(s, e, .024, .02, MOSS * .85, bone); limb(e, h, .02, .015, MOSS * .85, bone); ball(e, (.021, .021, .021), MOSS * .85, bone, 10); ball(s, (.026, .026, .026), MOSS * .85, bone, 10)
    for m in ((s + e) / 2, e, (e + h) / 2): fur(m, (.023, .025, .022), bone, 56, .024, lambda d: (0, -.8, .3))
    ball(h, (.018, .015, .018), SKIN, bone, 10)
    for f in (-1, 0, 1): g = h + [f * .0105 - q * .004, -.004, .012]; k = g + [f * .003 - q * .004, -.007, .015]; limb(g, k, .0062, .0045, SKIN, bone, 6); ball(k, (.0045, .0045, .0055), CLAW, bone, 6)
for q, bone in ((-1, LEGR), (1, LEGL)):
    limb((q * .052, .085, 0), (q * .057, .02, .005), .04, .026, MOSS * .85, bone); fur((q * .055, .062, 0), (.04, .034, .042), bone, 120, .026, lambda d: (0, -1, 0)); ball((q * .06, .016, .024), (.027, .016, .043), SKIN, bone, 12)
    for f in (-1, 0, 1): ball((q * .06 + f * .0155, .0125, .063), (.0088, .0095, .012), SKIN, bone, 8); ball((q * .06 + f * .0165, .011, .074), (.004, .0042, .0062), CLAW, bone, 6)
ball((0, .1, -.112), (.024, .022, .032), MOSS * .85, TAIL, 10); fur((0, .1, -.112), (.024, .022, .032), TAIL, 90, .036, lambda d: (0, .5, -1), tone=lambda d: PALE if d[2] < -.5 else MOSS)
# The strap over the shoulder, the pouch, and what does not fit in any more.
ring = []
for x in np.linspace(0, 2 * np.pi, 33)[:-1]: d = np.array([np.sin(x), 0, np.cos(x)]); y = .152 - .062 * np.sin(x) * 1.15; r = np.sqrt(max(0, 1 - ((y - B[1]) / RB[1]) ** 2)); ring.append(np.array([d[0] * RB[0] * r, y, d[2] * RB[2] * r]) + d * .013)
for i in range(32): limb(ring[i], ring[(i + 1) % 32], .0062, .0062, STRAP, BODY, 6)
G = np.array([.102, .085, .034]); ball(G, (.03, .036, .032), LEATHER, BODY, 14, tint=lambda d: LEATHER * (.82 + .3 * max(0, d[1]))); ball(G + [.002, .022, .004], (.0315, .017, .034), LEATHER * .72, BODY, 14)
def button(at, face, r, c):
    f = np.array(face, float); f /= np.linalg.norm(f); s = np.cross(f, [0, 1., 0]); s /= np.linalg.norm(s); u = np.cross(s, f); a = np.linspace(0, 2 * np.pi, 13)[:-1]; at = np.array(at); rim = np.array([at + (s * np.cos(x) + u * np.sin(x)) * r for x in a])
    put(np.vstack([rim + f * .003, at + f * .002]), np.repeat(f[None], 13, 0), c, [(i, (i + 1) % 12, 12) for i in range(12)], BODY); put(np.vstack([rim + f * .003, rim]), np.vstack([rim - at] * 2), c * .75, [y for i in range(12) for y in ((i, (i + 1) % 12, i + 12), ((i + 1) % 12, (i + 1) % 12 + 12, i + 12))], BODY)
    for x, y in ((-1, -1), (1, -1), (-1, 1), (1, 1)): h = at + f * .0034 + (s * x + u * y) * r * .27; e = np.linspace(0, 2 * np.pi, 7)[:-1]; put(np.array([h + (s * np.cos(t) + u * np.sin(t)) * r * .13 for t in e]), np.repeat(f[None], 6, 0), DARK, [(0, i, i + 1) for i in range(1, 5)], BODY)
button(G + [.012, -.002, .032], (.25, .05, 1), .0125, rgb('D9A93A')); button(G + [-.004, .036, .012], (-.1, .5, .9), .012, rgb('B8483E')); button(G + [.018, .037, .004], (.5, .5, .8), .0115, rgb('4E86B0')); button(ring[1] + [0, 0, .006], (0, .1, 1), .0095, rgb('D8D6CE'))

P, N, C, J, W, I = map(np.concatenate, (P, N, C, J, W, I)); P[:, 1] -= P[:, 1].min(); print('corners', len(P), 'triangles', len(I) // 3, 'height', P[:, 1].max().round(3)); assert len(P) < 65536

def turn(x=0., y=0., z=0.):
    a, b, c = np.cos([x, y, z]); s, t, u = np.sin([x, y, z]); return np.array([[b, 0, t], [0, 1, 0], [-t, 0, b]]) @ np.array([[1, 0, 0], [0, a, -s], [0, s, a]]) @ np.array([[c, -u, 0], [u, c, 0], [0, 0, 1]])
def pose(move):
    """[move]: bone -> (turn, shift, size); every bone turns about its own place and takes along what hangs on it."""
    done = {}
    def of(b):
        if b in done: return done[b]
        R, s, k = (list(move.get(b, ())) + [np.eye(3), (0, 0, 0), (1, 1, 1)][len(move.get(b, ())):]); M = np.eye(4); M[:3, :3] = R @ np.diag(k); at = np.array(AT[b]); M[:3, 3] = at + s - M[:3, :3] @ at; done[b] = of(UP[b]) @ M if b in UP else M; return done[b]
    return np.array([of(b)[:3] for b in range(len(BONES))])
wave = lambda t, n=1, o=0.: np.sin(2 * np.pi * (t * n + o)); bump = lambda t, at, w: np.exp(-((t - at) / w) ** 2)
def idle(t):
    look = .34 * (bump(t, .3, .09) - bump(t, .62, .1)); tip = .16 * bump(t, .62, .1); blink = max(bump(t, .14, .012), bump(t, .47, .012), bump(t, .5, .012), bump(t, .86, .012)); fl = .5 * bump(t, .4, .015) - .35 * bump(t, .43, .015); b = .012 * wave(t, 2)
    return {BODY: (turn(), (0, 0, 0), (1 - b * .6, 1 + b, 1 - b * .6)), HEAD: (turn(.04 * wave(t, 2, .1), look, tip), (0, .001, 0)), EARL: (turn(0, 0, .05 * wave(t, 2) + fl),), EARR: (turn(0, 0, -.05 * wave(t, 2) + .4 * bump(t, .75, .015)),),
            ARML: (turn(.06 * wave(t, 4), .06 * wave(t, 2)),), ARMR: (turn(.06 * wave(t, 4, .5), -.06 * wave(t, 2)),), TAIL: (turn(0, .3 * wave(t, 3)),), LIDS: (turn(1.25 * blink),)}
def go(t, step, hop, lean):
    s = wave(t); return {BODY: (turn(lean, .1 * s, .07 * s), (0, hop * abs(wave(t, 1, .25)), 0)), HEAD: (turn(-lean * .7, -.08 * s, -.05 * s),), LEGL: (turn(-step * s), (0, max(0, wave(t, 1, .25)) * .02 + hop * .5 * abs(wave(t, 1, .25)), 0)), LEGR: (turn(step * s), (0, max(0, wave(t, 1, .75)) * .02 + hop * .5 * abs(wave(t, 1, .25)), 0)),
            ARML: (turn(.45 * s),), ARMR: (turn(-.45 * s),), EARL: (turn(-lean, 0, -.12 * abs(s) - lean * .5),), EARR: (turn(-lean, 0, .12 * abs(s) + lean * .5),), TAIL: (turn(0, .5 * s),)}
CLIPS = [('Idle', 5.0, 101, idle), ('Walk', .7, 17, lambda t: go(t, .62, .012, .06)), ('Run', .45, 15, lambda t: go(t, 1.0, .04, .28))]

o = bytearray(); w = lambda f, *v: o.extend(struct.pack('<' + f, *v))
def text(s): b = s.encode(); w('B', len(b)); o.extend(b)
text('wight'); w('HI', len(P), len(I)); o += np.round(P * 8192).astype('<i2').tobytes(); o += np.round(N * 127).astype('i1').tobytes(); o += np.round(np.clip(C, 0, 1) * 255).astype('u1').tobytes(); o += bytes(len(P)); o += J.astype('u1').tobytes(); o += np.round(W[:, :2] * 255).astype('u1').tobytes(); o += I.astype('<u2').tobytes()
w('B', len(CLIPS)); w('B', len(BONES))
for name, end, frames, f in CLIPS: text(name); w('f', end); w('H', frames); o += np.round(np.array([pose(f(i / (frames - 1))) for i in range(frames)]) * 4096).astype('<i2').tobytes()

old = open(OUT, 'rb').read(); at = 5; kept = []
for _ in range(old[4]):
    a = at; n = old[at]; name = old[at + 1:at + 1 + n].decode(); at += 1 + n; k, i = struct.unpack_from('<HI', old, at); at += 6 + k * 18 + i * 2; clips, bones = old[at], old[at + 1]; at += 2
    for _ in range(clips): at += 1 + old[at]; f = struct.unpack_from('<H', old, at + 4)[0]; at += 6 + f * bones * 24
    if name != 'wight': kept.append(old[a:at])
assert at == len(old); open(OUT, 'wb').write(old[:4] + bytes([len(kept) + 1]) + b''.join(kept) + bytes(o)); print(len(kept) + 1, 'animals,', len(o), 'bytes for the wight')
