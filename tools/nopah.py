"""統合版アドオン Stalker Virus Nopah から借りる30種のモーション。形はアドオンの .mcaddon から読むので、作り直す時だけ手元に要る:
    NOPAH=/path/to/StalkersVirus.mcaddon python3 anims.py      (無ければ、置いてある JSON をそのまま使う)
手の行き先は敵の体の位置(px)で書く。5ブロックの体でも届くように、腰の折り方・沈み方・踏み込みは fit が探す。"""
import glob, itertools, zipfile
from multiprocessing import Pool
import extra
from deep import *
from duo import DUO
SRC = os.environ.get('NOPAH'); KIND = open(f'{HERE}/../src/main/java/com/friendlyhorror/Kind.java', encoding='utf-8').read()
KINDS = {m[1]: (m[2], float(m[3]), float(m[4] or 1)) for m in re.finditer(r'V_\w+\("(\w+)", new Rift\("(\w+)", "\w+", ([\d.]+)f?, ([\d.]+)f?,', KIND)}
NAME = {'armL': 'ra', 'armL2': 'rf', 'armR': 'la', 'armR2': 'lf', 'arma': 'ra', 'arma2': 'rf', 'armb': 'la', 'armb2': 'lf', 'lowerL': 'rf', 'lowerR': 'lf', 'legL': 'rl', 'legL2': 'rs', 'legR': 'll', 'legR2': 'ls', 'xarm2': 'rx', 'xarm22': 'rxf', 'xarm1': 'lx', 'xarm12': 'lxf', 'skull': 'head'}   # 作者の L は見る人の左 = 本人の右(x が負)
ODD = {'virus_white': {'legR': 'rl', 'legR2': 'rs', 'legL': 'll', 'legL2': 'ls'}, 'virus_skull': {'legC1': 'rl', 'legC2': 'll', 'upperL': 'rx', 'upperR': 'lx'}, 'virus_cave': {'head1': 'head', 'neck2': 'neck2', 'tail': 'la', 'head3': 'lf'}, 'virus_final': {'handL': 'rx', 'handR': 'lx'}, 'virus_corner': {'armR': 'la', 'armR2': 'lf'}}
ODD['virus_window'] = ODD['virus_white']

class Rel(float):
    """肩や頭を基準に書いた高さ。手の目標の高さがこれなら、その点は体の傾きと一緒に動く(敵の体を狙う点は動かない)。"""
    def __add__(a, b): return Rel(float(a) + b)
    def __sub__(a, b): return Rel(float(a) - b)
    def __mul__(a, b): return Rel(float(a) * b)
    __radd__, __rmul__ = __add__, __mul__

class N(D):
    def __init__(s, Rig, kid):
        geo, px, zoom = KINDS[kid]; z = zipfile.ZipFile(SRC); g = json.loads(z.read(next(n for n in z.namelist() if n.endswith(f'models/entity/{geo}.geo.json'))).decode('utf-8-sig'))['minecraft:geometry'][0]; gid = g['description']['identifier']; g = g['bones']
        look = [d for d in (json.loads(z.read(n).decode('utf-8-sig'))['minecraft:client_entity']['description'] for n in z.namelist() if re.search(r'RP/entity/[\w.]+\.json$', n)) if gid in d['geometry'].values()]; assert look, (kid, gid)
        top = max(c['origin'][1] + c['size'][1] for b in g for c in b.get('cubes', [])); big = {float(x) for d in look for x in re.findall(r'(?<![\w.])\d+(?:\.\d+)?(?=[ )])', str(d.get('scripts', {}).get('scale', '')).split('?', 1)[-1])} or {1.}; assert abs(top - px) < .1 and zoom in big, (kid, top, px, zoom, big)   # 背丈と倍率は元の素材どおり
        mul = lambda v: [c * zoom for c in v]; nm = {**NAME, **ODD.get(kid, {})}; one = len(g) == 1; names = {b['name'] for b in g}
        real = {b['name']: 'root' if one or b['name'] == ('root' if 'root' in names else 'svroot') else nm.get(b['name'], b['name']) for b in g}; s.g = {}
        for b in g:
            c = [{**q, 'origin': mul(q['origin']), 'size': mul(q['size']), **({'pivot': mul(q['pivot'])} if 'pivot' in q else {})} for q in b.get('cubes', [])]; s.g['j_' + real[b['name']]] = {'name': 'j_' + real[b['name']], 'parent': 'j_' + real[b['parent']] if 'parent' in b else None, 'pivot': mul(b['pivot']), 'rotation': b.get('rotation', [0, 0, 0]), 'cubes': c}
        s.r0 = {n: b['rotation'] for n, b in s.g.items() if any(b['rotation'])}; s.k = kid; s.src = None; s.pre = ''; s.soft = .03; s.memo = {}; s.base = {}; s.taken = set(); s.one = one; s.plant = [n for n in ('rl', 'll') + (('rx', 'lx') if kid == 'virus_skull' else ()) if 'j_' + n in s.g]
        s.r = Rig(kid, {v: k for k, v in real.items()}, k=1 / zoom); s.put = s.r.add; s.r.add = s.add; s.limb = {n: [j for j in js if 'j_' + j in s.g] for n, js in LIMB.items() if 'j_' + js[0] in s.g}; s.path, s.tip, s.sole = {}, {}, {}
        for n, js in s.limb.items():
            b = 'j_' + js[-1]; up = []
            while b in s.g: up.insert(0, b); b = s.g[b].get('parent')
            s.path[n] = up; I = np.linalg.inv(s.fk(up, {})); s.tip[n] = I @ s.end(n, 'j_' + js[-1]); s.sole[n] = I @ s.pts.T if n in s.plant else None
        s.rest = {n: s.where(n, {}) for n in s.limb}; s.rest.update({n: (q[0], max(0, (s.fk(s.path[n], {}) @ s.sole[n])[1].min()), q[2]) for n, q in s.rest.items() if s.sole[n] is not None})
        s.H = Rel(px * zoom); at = lambda b: s.g[b]['pivot']; s.arms = [n for n in 'rl' if n in s.limb]; s.shoulder = {n: s.limb[n][0] for n in s.limb}; s.len = {}
        for n in s.limb: p = [np.array(at('j_' + j)) for j in s.limb[n]]; t = np.array([s.rest[n][0], (s.fk(s.path[n], {}) @ s.tip[n])[1], -s.rest[n][2]]); s.len[n] = sum(np.linalg.norm(b - a) for a, b in zip(p, [*p[1:], t]))
        s.sh = Rel(max([at('j_' + s.limb[n][0])[1] for n in s.arms], default=.7 * s.H)); s.al = max([s.len[n] for n in s.arms], default=.4 * s.H); s.hip = max([at('j_' + s.limb[n][0])[1] for n in ('rl', 'll') if n in s.limb], default=0); s.w = max([abs(s.rest[n][0]) for n in s.arms], default=6)
        s.ape = len(s.arms) == 2 and all(s.rest[n][1] < 9 for n in s.arms); s.more = [b[2:] for b in s.g if b[2:] not in {j for q in s.limb.values() for j in q} | {'root', 'svroot', 'body', 'head', 'neck', 'sign', 'mask'}]
        s.fitted = {}
    def reach(s, P, n):
        """肩から目標までが、腕の長さをどれだけ超えているか。"""
        up = s.path[n]; i = up.index('j_' + s.limb[n][0]); p = s.g[up[i]]['pivot']; q = s.fk(up[:i], P) @ np.array([-p[0], p[1], p[2], 1]); t = P['@' + n]; return math.dist((-q[0], q[1], -q[2]), t) - .97 * s.len[n]
    def fit(s, P):
        P = {k: v for k, v in P.items() if v is not None}
        if 'r' not in s.arms and s.arms and '@r' in P and '@l' not in P: P['@l'] = (-P['@r'][0], *P['@r'][1:])   # 片腕の体は、右手の技も左手で
        own = {k: P.pop(k) for k in ('@r', '@l') if k in P and isinstance(P[k][1], Rel) and k[1] in s.arms}; hs = [n for n in s.arms if '@' + n in P]; far = [P[k] for k in ('@r', '@l') if k in P]
        if not s.hip and '@fly' not in P:   # 足の無い体は、寝そべらない。届かない分は、裾を床へ沈めて低くなる
            if 'root.position' in P: x, y, z = P['root.position']; P['root.position'] = (x, y * .4, z)
            if s.arms and P.get('body', (0,))[0] > 40: P['body'] = (40, *P['body'][1:])
        if hs and '@fly' not in P: P = s.near(P, hs)
        for k, v in own.items(): P[k] = s.carry(P, v)
        if '@r' in P and 'rx' in s.limb and s.k != 'virus_skull' and '@rx' not in P: P['@rx'] = tuple(a + b for a, b in zip(P['@r'], (-5, 11, -7)))
        if '@l' in P and 'lx' in s.limb and s.k != 'virus_skull' and '@lx' not in P: P['@lx'] = tuple(a + b for a, b in zip(P['@l'], (5, 11, -7)))
        if 'j_sign' in s.g and far and 'sign' not in P: P['sign'] = (78, 0, 0) if far[0][2] > 15 else (-34, 0, 0)   # 手の代わりに看板を振る
        if far and '@fly' not in P and (not s.arms or s.one):   # 手の無い体は、体ごとぶつかる
            z = far[0][2]; b, r = P.get('body', (0, 0, 0)), P.get('root.position', (0, 0, 0))
            if z > 15: P['body'] = (b[0] + 12, *b[1:]); P['root.position'] = (r[0], r[1], r[2] - 6)
            elif far[0][1] > .5 * s.H: P['body'] = (b[0] - 8, *b[1:]); P['root.position'] = (r[0], r[1], r[2] + 3)
        if P.get('sign', (0,))[0] > 40: P['sign'] = (min(P['sign'][0], 74 - P.get('body', (0,))[0] - P.get('root', (0,))[0]), *P['sign'][1:]); P['sign.position'] = (0, 7, 0)   # 棒の根元を持ち上げ、敵の胴へ当てる
        if s.one:
            t = [P.pop(k, (0, 0, 0)) for k in ('root', 'body', 'head')]; P['root'] = tuple(round(a + .85 * b + .2 * c, 2) for a, b, c in zip(*t))
        return P
    def carry(s, P, v):
        """立ち姿での点 v が、体の傾きに付いて行った先。"""
        up = s.path[s.arms[0]]; M = s.fk(up[:up.index('j_body') + 1], P); q = M @ np.array([-v[0], v[1], -v[2], 1]); return (-q[0], q[1], -q[2])
    def near(s, P, hs):
        """敵に手が届くまで、腰を折り、沈み、踏み込む。"""
        b, h, r = P.get('body', (0, 0, 0)), P.get('head', (0, 0, 0)), P.get('root.position', (0, 0, 0)); key = tuple(np.round([*b, *r, *P.get('root', (0, 0, 0)), *(c for n in hs for c in P['@' + n])], 1))
        if key not in s.fitted:
            best = None
            for c, e, d, z in CAND:
                if not s.hip and e and b[0] + e > 40: continue
                Q = {**P, 'body': (b[0] + e, *b[1:]), 'root.position': (r[0], r[1] - d * (s.hip or .4 * s.H), r[2] - z)}; m = max(0, max(s.reach(Q, n) for n in hs))
                if best is None or m < best[0] - .5: best = (m, e, d, z)
                if m < .5: break
            s.fitted[key] = best[1:]
        e, d, z = s.fitted[key]; return {**P, 'body': (b[0] + e, *b[1:]), 'head': (h[0] - e * .6, *h[1:]), 'root.position': (r[0], r[1] - d * (s.hip or .4 * s.H), r[2] - z)}
    def solve(s, P): return super().solve(s.fit(P))
    def add(s, name, L, frames, **o):
        out = []
        for i, f in enumerate(frames):
            p, _, z = f[1].get('body', (0, 0, 0)); q = {j: (-p * .22 + 5 * (-1) ** (i + n), 0, -z * .3 + 3 * (-1) ** (i // 2 + n)) for n, j in enumerate(s.more) if j not in f[1]}   # 余分な頭や腕、垂れた物は、体の動きに遅れてついて来る
            out.append((f[0], {**q, **f[1]}, *f[2:]))
        super().add(name, L, out, **o)
    def finish(s):
        r = s.r; r.shared(); r.save()
        for a in r.an.values():
            if 'head' in r.b: a['bones'].setdefault(r.b['head'], {}).setdefault('rotation', [0, 0, 0])
        r.dump()
CAND = sorted(((e / 40 + d * 1.5 + z / 14, e, d, z) for e in range(0, 61, 10) for d in (0, .12, .24, .36, .48, .58) for z in (0, 4, 8, 12, 16)))

# ------------------------------------------------ 姿勢の部品
L = lambda p, y=0, z=0: dict(body=(p, y, z), head=(-p * .6, -y * .7, -z)); R = lambda y=0, z=0, x=0: dict(root_pos=(x, y, z)); H = lambda q, p=0, y=0: dict(head=(p, y, q)); SD = lambda q, x, y, z, **o: RT(-x, y, z, **o) if q > 0 else LT(x, y, z, **o); YAW = lambda q, *d, **k: B(*d, root=(0, q, 0), **k); FLY = {'@fly': 1}
def words(s):
    """体の大きさで決まる姿勢。"""
    a, h = s.al, s.sh
    s.HIGH = B(TWO(.35 * a, h + .7 * a, .3 * a), L(-10)); s.WIDE = B(TWO(.8 * a, h + .15 * a, .2 * a), L(-8)); s.FRONT = B(TWO(5, 24, 27), L(10)); s.SMASH = B(TWO(5, 7, 25), L(24), R(-3, -4)); s.CHEST = TWO(3, h - .15 * a, .35 * a); s.FACE = TWO(5, min(s.H * .9, h + .3 * a), .35 * a); s.LOW = B(TWO(9, 3, 14), L(26), R(-.3 * s.hip)); s.BITE = B(TWO(12, 14, 22), L(30), R(-.15 * s.hip, -8)); s.BACK = B(L(-16), R(0, 4))
    s.W = lambda q, **k: B(SD(q, .7 * a, h + .35 * a, -.15 * a), L(-4, 24 * q), **k); s.X = lambda q, y=20, x=0, **k: B(SD(q, x, y, 27), L(12, -24 * q), R(0, -3), **k); s.SW = lambda q, y=20, **k: (s.W(q), s.X(q, y, **k)); s.PT = lambda q: B(SD(q, 3, h - .1 * a, .8 * a), L(4, -8 * q))
    s.FALL = lambda p, y=4: B(FLY, root=(p, 0, 0), root_pos=(0, y, 0)); s.UNDER = -1.02 * s.H; s.SMALL = s.H < 30

# ------------------------------------------------ 基本の動き
APPEAR = {
 'rise': lambda s: ((0, B(FLY, R(s.UNDER))), (.4, B(FLY, R(s.UNDER * .55), H(24))), (.75, B(FLY, R(s.UNDER * .22), H(-20)), 1), (.95, B(s.LOW, H(18, -20))), (1.2, B(L(4)), 1)),
 'drop': lambda s: ((0, B(FLY, R(44), root=(180, 0, 0))), (.45, B(FLY, R(40), root=(180, 0, 0), head=(0, 0, 40))), (.75, B(s.SMASH, L(38), R(-.4 * s.hip, 0)), 1), (1.0, B(s.SMASH, H(26, -20)))),
 'slide': lambda s: ((0, B(FLY, R(0, 0, -50), root=(0, 0, 50))), (.4, B(FLY, R(0, 0, -34), root=(0, 0, 40), head=(0, 0, -40))), (.75, B(R(0, 0, -10), root=(0, 0, 18), head=(0, 0, -30))), (.9, B(R(0, 0, -10), root=(0, 0, 18), head=(0, 0, 24)), 1), (1.15, B(L(4)))),
 'turn': lambda s: ((0, YAW(180, root_scl=(.05, 1, .05))), (.25, YAW(180)), (.6, YAW(180, H(30))), (.7, YAW(180, H(-30)), 1), (.95, YAW(60, H(0, 0, -50))), (1.12, B(L(6)), 1)),
 'thin': lambda s: ((0, B(root_scl=(.03, 1.1, .03))), *[(.15 + i * .1, B(root_scl=(.12 * (1 + i % 2 * 4), 1, .1), root_pos=(4 * (-1) ** i, 0, 0))) for i in range(6)], (.85, B(s.WIDE, H(24)), 1), (1.15, B(L(4), H(-10)))),
 'peek': lambda s: ((0, B(FLY, R(s.UNDER * .75), H(0))), (.35, B(FLY, R(s.UNDER * .5), H(30))), (.7, B(FLY, R(s.UNDER * .5), H(-30)), 1), (.8, B(FLY, R(s.UNDER * .5), H(-30))), (1.1, B(s.HIGH), 1))}
VANISH = {
 'sink': lambda s: ((.2, B(H(26), L(6))), (.4, B(H(30), L(6))), (1.0, B(FLY, R(s.UNDER * 1.05), H(-20)), 1)), 'thin': lambda s: ((.25, B(H(-24))), (.5, B(root_scl=(.5, 1.1, .5), head=(0, 0, -40))), (.95, B(root_scl=(.02, 1.1, .02)), 1)),
 'up': lambda s: ((.3, B(s.LOW)), (.45, B(s.LOW, H(20, -20))), (1.0, B(FLY, R(120), root_scl=(.6, 1.1, .6)), 1)), 'back': lambda s: ((.3, B(L(-6), H(20))), (.6, B(R(0, 20), L(-8), H(24))), (1.0, B(R(0, 60), root_scl=(.05, .9, .05)), 1)),
 'turn': lambda s: ((.3, YAW(90, H(0, 0, -60))), (.6, YAW(180, H(0, 0, 0))), (.95, YAW(180, R(0, 14), root_scl=(.02, 1, .02)), 1))}
OMEN = {
 'tilt': lambda s: ((.3, B(H(30), L(4)), 1), (.8, B(H(33), L(4))), (.86, B(H(-30), L(4)), 1), (1.3, B(H(-34), L(8)))), 'lean': lambda s: ((.5, B(L(22), H(0, -20))), (.9, B(L(28), H(0, -24))), (.96, B(L(28), H(26, -24)), 1), (1.3, B(L(30), H(28, -24)))),
 'arms': lambda s: ((.35, B(s.LOW)), (.7, s.WIDE, 1), (1.0, B(s.WIDE, H(22))), (1.06, B(s.WIDE, H(-22)), 1), (1.35, s.WIDE)), 'jitter': lambda s: (*[(.1 + i * .09, B(R(0, 0, 2.5 * (-1) ** i), H(26 * (-1) ** (i // 3), 0, 14 * (-1) ** i))) for i in range(12)], (1.3, B(L(14), H(0, -8)), 1)),
 'count': lambda s: (*[(.15 + i * .22, B(s.PT(1), H(8 * (-1) ** i, 14 * (i % 2))), 1) for i in range(5)], (1.35, B(s.PT(1), H(30))))}
IDLE = {
 'sway': lambda s: (L(2), B(L(3, 0, 2), H(5, 0, 8)), B(L(4), H(-3)), B(L(3, 0, -2), H(-7, 0, -8))), 'still': lambda s: (B(H(0)), B(H(1), L(1)), B(H(16), L(1)), B(H(17), L(2))), 'twitch': lambda s: (B(L(3)), B(L(5), H(9)), B(L(5), H(-14, 4, 12)), B(L(3), H(-13)), B(L(4), H(20)), B(L(4), H(18))),
 'breath': lambda s: (B(L(6)), B(L(-2), R(.5)), B(L(8), R(-1)), B(L(0), H(-8))), 'scared': lambda s: (B(s.CHEST, L(16), R(-.1 * s.hip)), B(s.CHEST, L(18), H(4, -6, 30), R(-.1 * s.hip)), B(s.CHEST, L(17), H(0, -6, 0)), B(s.CHEST, L(18), H(-4, -6, -30), R(-.1 * s.hip)))}
FID = {
 'neck': lambda s: ((8, H(44)), (20, H(48)), (23, H(-44), 1), (36, H(-50)), (42, H(0))), 'look': lambda s: ((10, H(0, 0, 60)), (20, H(8, 0, 64)), (24, H(0, 0, -60), 1), (38, H(-8, 0, -64))), 'hands': lambda s: ((8, B(s.CHEST, H(0, 20))), *[(14 + i * 5, B(s.CHEST, SD((-1) ** i, 6, s.sh - .05 * s.al, .45 * s.al), H(12 * (-1) ** i, 20))) for i in range(5)], (42, B(H(0)))),
 'crouch': lambda s: ((10, s.LOW), (20, B(s.LOW, H(30, -16))), (30, B(s.LOW, H(-30, -16))), (38, s.LOW)), 'sing': lambda s: tuple((6 + i * 7, B(R(1.5 * (i % 2)), root=(0, 0, 6 * (-1) ** i), head=(0, 0, 14 * (-1) ** i))) for i in range(6)),
 'cower': lambda s: ((8, B(s.FACE, L(28), R(-.2 * s.hip))), *[(12 + i * 3, B(s.FACE, L(30, 0, 3 * (-1) ** i), R(-.2 * s.hip))) for i in range(8)], (40, B(L(8), H(0, 0, 40)))), 'freeze': lambda s: ((4, B(root=(0, 24, 0)), 1), (18, B(root=(0, 24, 0))), (20, B(root=(0, -20, 0), head=(0, 0, 20)), 1), (38, B(root=(0, -20, 0), head=(0, 0, 22))))}
GLO = {
 'over': lambda s: [(8, B(s.LOW, L(34))), (16, B(s.LOW, L(38), H(0, 10))), (22, B(s.LOW, L(38), H(34, 6)), 1), (34, B(s.LOW, L(38), H(38, 6)))], 'arms': lambda s: [(8, s.LOW), (14, s.HIGH, 1), (24, B(s.HIGH, H(16))), (34, B(s.HIGH, H(-16)))], 'laugh': lambda s: [(4 + i * 4, B(s.CHEST, L(-14 if i % 2 else 10), H(10 * (-1) ** i))) for i in range(8)],
 'eat': lambda s: [(6, B(s.LOW, L(36)))] + [(10 + i * 5, B(s.LOW if i % 2 else s.FACE, L(36 if i % 2 else 8), H(12 * (-1) ** i, 10))) for i in range(5)], 'hop': lambda s: [(4 + i * 5, B(R(5 * (i % 2)), H(16 * (-1) ** i), root=(0, 60 * i, 0))) for i in range(7)] + [(37, B(root=(0, 360, 0)))], 'back': lambda s: [(8, YAW(90)), (16, YAW(180)), (24, YAW(180, H(0, 0, 60)), 1), (34, YAW(180, H(20, 0, 64)))]}
DIE = {
 'back': lambda s: [(5, B(s.WIDE, L(-14))), (10, B(L(-10), R(-.3 * s.hip), H(0, -20))), (20, s.FALL(-88), 1), (23, s.FALL(-84, 5)), (27, s.FALL(-88))], 'face': lambda s: [(5, B(s.CHEST, L(20))), (12, B(s.LOW, L(40), R(-.45 * s.hip))), (22, s.FALL(88), 1), (28, s.FALL(88))],
 'melt': lambda s: [(6, B(L(12), H(30))), (14, B(FLY, R(s.UNDER * .4), H(-30), root=(0, 0, 10))), (22, B(FLY, R(s.UNDER * .8), H(40), root=(0, 0, -14)), 1), (28, B(FLY, R(s.UNDER * 1.05)))], 'side': lambda s: [(5, B(L(6, 0, 14), H(-30))), (10, B(L(6, 0, -14), H(30))), (20, B(FLY, R(3), root=(0, 0, 88)), 1), (27, B(FLY, R(3), root=(0, 0, 88)))],
 'fold': lambda s: [(5, B(L(-20))), (10, B(L(40), R(-.3 * s.hip))), (16, B(L(70), R(-.5 * s.hip), H(0, 40)), 1), (22, B(L(76), root_scl=(1, .4, 1))), (27, B(L(80), root_scl=(1, .06, 1)), 1)], 'stand': lambda s: [(6, H(50)), (14, H(60)), (16, B(H(0)), 1), (22, B(root=(-20, 0, 0))), (28, s.FALL(-88), 1)]}
def basics(s, v):
    r = s.r; hip = s.hip or .3 * s.H; st = .42 * hip; g = lambda q, up, k=1: {} if not s.hip else {'@rl': (0, up * .16 * hip if q > 0 else 0, st * k * q), '@ll': (0, up * .16 * hip if q < 0 else 0, -st * k * q)}
    # 歩き: 0 と 2 で足が一番開き、1 と 3 で浮いた足が体の下を通る
    def gait(nm, T, k, lean, arm, bob):
        F = []
        for i in range(4):
            q = (1, 0, -1, 0)[i]; lift = (0, 1, 0, 1)[i]; P = B(L(lean, 5 * q), R(bob * lift), H(3 * q, -lean * .6))
            if s.hip: P.update({'@rl': (0, lift * (i == 3) * .2 * hip, st * k * q), '@ll': (0, lift * (i == 1) * .2 * hip, -st * k * q)})
            else: P.update(B(root=((8 if s.k == 'virus_chaser' else 0) * q, 0, (0 if s.k == 'virus_chaser' else 5 + 4 * (k > 1)) * q), root_pos=(0, .04 * s.H * lift, 0)))
            if s.k == 'virus_skull': P.update({'@rx': (0, lift * (i == 1) * 5, -st * k * q), '@lx': (0, lift * (i == 3) * 5, st * k * q)})
            if s.ape: a = s.rest; P.update({'@r': (a['r'][0], 2 + lift * (i == 1) * .12 * s.al, a['r'][2] + 6 - .3 * s.al * k * q), '@l': (a['l'][0], 2 + lift * (i == 3) * .12 * s.al, a['l'][2] + 6 + .3 * s.al * k * q), '@fly2': 1})
            elif k > 1 and v.get('run') == 'reach': P.update(TWO(.3 * s.al, s.sh - .1 * s.al + 3 * q, .75 * s.al))
            elif k > 1 and v.get('run') == 'back': P.update(ra=(38, 0, 12), la=(38, 0, -12))
            elif v.get('run') != 'stiff': P.update(ra=(arm * q - 4, 0, 4), la=(-arm * q - 4, 0, -4), rf=(-12 - arm * .4, 0, 0), lf=(-12 - arm * .4, 0, 0))
            P.pop('@fly2', None); F.append(P)
        loop(r, nm, T, *F)
    t = .8 + min(.5, s.H / 200); gait('walk', t, 1, 5, 18, .02 * hip); gait('run', t * .52, 1.7, 14 if s.H > 30 else 9, 34, .06 * hip)
    if len(s.arms) == 2 and s.hip and s.H > 40: loop(r, 'crawl', .9, *[B(FLY, L(80, 6 * q), H(5 * q, -72), R(-s.hip * .72 if s.g['j_body']['pivot'][1] > 8 else 0, .3 * s.H), dict(ra=(-96 - 26 * q, 0, 8), la=(-96 + 26 * q, 0, -8), rl=(18 * q, 0, 8), ll=(-18 * q, 0, -8))) for q in (1, 0, -1, 0)])
    else: loop(r, 'crawl', .8, *[B(FLY, R(-max(0, s.H - 32)), H(8 * q), root=(0, 0, 4 * q)) for q in (1, 0, -1, 0)])
    loop(r, 'idle', 3.2 if v['idle'] != 'twitch' else 4, *IDLE[v['idle']](s)); once(r, 'appear', 1.3, *APPEAR[v['appear']](s)); once(r, 'vanish', 1.0, *VANISH[v['vanish']](s), hold=True); once(r, 'omen', 1.5, *OMEN[v['omen']](s))
    once(r, 'startled', 1.5, (.08, B(s.WIDE, L(-20), R(0, 5)), 1), *[(.2 + i * .1, B(s.WIDE, L(-18), R(0, 5), H(9 * (-1) ** i))) for i in range(8)], (1.2, B(L(20), H(24, -12)), 1), (1.38, B(L(22), H(28, -12))))
    G2 = AT(.5, 1.2, 5); once(r, 'annihilate', 2.2, (.25, B(s.HIGH)), (.5, B(G2, L(8)), 1), *[(.65 + i * .14, B(AT(.5 + .1 * (i % 2), 1.2, 5 - i * .4), L(10 + i), H(20 * (-1) ** i, -4))) for i in range(7)], (1.72, B(DOWN(.9, 2, 5), L(30), R(0, -4)), 1), (2.0, B(DOWN(.9, 2, 5), L(34), H(20, -8))))
    LIFE[s.k] = lambda: three(FID[v['fid']](s), GLO[v['glo']](s), DIE[v['die']](s))

# ------------------------------------------------ 共通の技。体つきに合わせて fit が形を変える
A2 = lambda up, f=1.1, g=4, dy=0, **k: B(AT(up, f, g, dy), L(8), **k)
SHARED = {
 'rend': lambda s: combo('rend', s.SW(1), s.SW(-1, 16)),
 'lunge': lambda s: combo('lunge', (B(s.LOW, L(20)), B(s.HIGH, L(18), R(4, -4), {'@rl': (0, 5, 10), '@ll': (0, 3, -10)})), (B(s.HIGH, R(2, -4)), s.SMASH)),
 'howl': lambda s: seq('howl', (6, B(s.CHEST, L(26))), (12, B(s.WIDE, L(-20), H(0, -16)), 1), *[(14 + i * 2, B(s.WIDE, L(-20), H(8 * (-1) ** i, -16))) for i in range(6)], (30, B(L(10)))),
 'jumpscare': lambda s: seq('jumpscare', (7, B(root_scl=(.04, 1.05, .04))), (12, B(root_scl=(.04, 1.05, .04))), (19, B(L(6), H(40))), (22, B(s.FACE, L(30), R(-3, -7)), 1), *shake(22, B(s.FACE, L(30), R(-3, -7)), 8)),
 'behind': lambda s: seq('behind', (8, B(root_scl=(.04, 1.05, .04)), 1), (13, B(L(16), H(40, -8))), (16, s.HIGH), (20, s.SMASH, 1), (24, s.SMASH)),
 'drop': lambda s: seq('drop', (8, B(FLY, R(34), root=(170, 0, 0)), 1), (13, B(FLY, R(34), root=(180, 0, 0), head=(0, 0, 30))), (20, B(s.SMASH, L(34), R(-.35 * s.hip)), 1), (25, B(s.SMASH, L(30), H(20, -14)))),
 'ram': lambda s: combo('ram', *[(B(L(30, 6 * q), R(0, 0), {'@rl': (0, 3, 9 * q), '@ll': (0, 0, -9 * q)}), B(L(44, -6 * q), H(0, 10), R(-2, -5), {'@rl': (0, 0, -9 * q), '@ll': (0, 3, 9 * q)}, ra=(34, 0, 10), la=(34, 0, -10))) for q in alt(4)]),
 'blood': lambda s: combo('blood', *[(B(s.CHEST, L(20)), B(s.WIDE, L(-10), H(12 * q, -10))) for q in alt(3)]),
 'gaze': lambda s: seq('gaze', (8, B(L(4), H(0, 24))), (14, B(L(20), H(0, -20)), 1), (24, B(L(24), H(26, -20))), (30, B(L(26), H(30, -20))), (34, B(s.WIDE, L(34), H(0, -24), R(0, -5)), 1), (39, B(s.WIDE, L(34), H(6, -24), R(0, -5)))),
 'swarm': lambda s: combo('swarm', *[(B(s.CHEST, L(14)), B(s.WIDE, L(4), H(14 * q))) for q in alt(4)]),
 'giant_bite': lambda s: seq('giant_bite', (8, B(L(-20), R(0, 5), H(0, -20))), (13, B(s.HIGH, L(-24), R(0, 5))), (18, B(s.BITE, L(42), H(0, -6)), 1), (22, B(s.BITE, L(40), H(24, 0))), (27, B(s.BITE, L(20), H(-24, -10)), 1)),
 'long_arm': lambda s: combo('long_arm', (s.W(1), B(SD(1, 0, 24, 38), L(14, -30))), (B(SD(1, 0, 22, 24), L(2)), s.X(-1))),
 'greet': lambda s: seq('greet', (6, B(SD(1, .5 * s.al, s.sh + .7 * s.al, 0), H(20))), *[(9 + i * 3, B(SD(1, (.5 + .2 * (-1) ** i) * s.al, s.sh + .7 * s.al, 0), H(22))) for i in range(4)], (22, B(s.W(1))), (26, B(s.X(1), L(20, -30)), 1), (29, s.X(1))),
 'dance': lambda s: seq('dance', *[(4 + i * 4, B(SD((-1) ** i, .5 * s.al, s.sh + .6 * s.al, 5), H(20 * (-1) ** i), root=(0, 90 * i, 8 * (-1) ** i), root_pos=(0, 2 * (i % 2), 0))) for i in range(5)], (22, B(s.WIDE, root=(0, 360, 0)), 1), (30, B(s.WIDE, H(30), root=(0, 360, 0))), (43, dict(root=(0, 360, 0)))),
 'flash': lambda s: seq('flash', (8, B(s.FACE, L(20))), (12, B(s.FACE, L(22), H(16, 0))), (14, B(s.WIDE, L(-14)), 1), (22, B(s.WIDE, L(-12), H(20)))),
 'frenzy': lambda s: combo('frenzy', *[s.SW(q, 14 + 5 * (i % 3)) for i, q in enumerate(alt(5))]),
 'blink': lambda s: seq('blink', *[f for i, q in enumerate(alt(3)) for t in [8 + 8 * i] for f in ((t - 3, B(root_scl=(.03, 1.05, .03))), (t, s.X(q), 1), (t + 2, s.X(q)))]),
 'shroud': lambda s: combo('shroud', *[(B(s.WIDE), B(A2(0, .6, 7), L(14 + 4 * i), H(10 * q, 0), R(-2, -3))) for i, q in enumerate(alt(3))]),
 'question': lambda s: seq('question', (8, H(34)), (14, B(H(40), L(10))), (24, B(H(44), L(14), s.CHEST)), (26, B(H(-40), L(14)), 1), (30, B(s.BITE, L(30)), 1), (35, s.BITE)),
 'drag': lambda s: combo('drag', (B(SD(1, 4, 10, 26), L(20)), B(SD(1, 6, 7, -22), L(18, 30))), *[(B(SD(1, 6, 7, -22), L(22, 30), {'@rl': (0, 3, 8 * q), '@ll': (0, 0, -8 * q)}), B(SD(1, 6, 9, -24), L(28, 24), H(0, -10), {'@rl': (0, 0, -8 * q), '@ll': (0, 3, 8 * q)})) for q in alt(2)]),
 'surgery': lambda s: combo('surgery', *[(B(SD(1, 6, 32, 14), SD(-1, 4, 26, 24), L(12), H(24)), B(SD(1, 1, 20 + 3 * i, 27), SD(-1, 4, 24, 24), L(16), H(24 - 10 * i))) for i in range(4)]),
 # 拘束
 'pin_down': lambda s: extra.bind('pin_down', s.HIGH, B(DOWN(.5, 5), L(34)), [B(DOWN(.5, 5, 4), L(38), H(0, 0, 20)), B(DOWN(.5, 3, 6), L(38), H(0, 0, -20))], B(DOWN(.5, 5), L(48), R(0, -3)), B(H(30, 10))),
 'throat': lambda s: extra.bind('throat', B(SD(1, 4, 30, 26), L(6, -12)), B(SD(1, 0, 42, 24), L(-4, -8)), [B(SD(1, 0, 46, 25), L(-8, -10), H(14)), B(SD(1, 0, 38, 24), L(2, -6), H(-14))], B(SD(1, 0, 36, 20), L(22, -6), R(0, -3)), B(H(26))),
 'head_vice': lambda s: extra.bind('head_vice', B(s.WIDE), A2(.2, .9, 6, 12), [A2(.2, .9, 3, 12, **H(18)), A2(.2, .9, 3, 12, **H(-18))], B(A2(.2, .9, 4, 12), L(30), R(0, -3)), B(H(0, 0, 24))),
 'back_hug': lambda s: extra.bind('back_hug', s.WIDE, B(TWO(3, 20, 14), L(18), R(-.1 * s.hip)), [B(TWO(-3, 21, 13), L(22), H(20)), B(TWO(-4, 19, 12), L(24), H(-20))], B(TWO(-3, 20, 13), L(34), R(0, -2)), B(H(34, 0))),
 'swallow': lambda s: extra.bind('swallow', B(s.WIDE, H(0, -20)), B(A2(.4, .5, 7), L(16)), [B(A2(.4, .4, 5), L(26), H(8)), B(A2(.6, .4, 6), L(10), H(-8))], B(A2(.4, .5, 6), L(36)), B(A2(.5, .4, 5), H(0, -24))),
 'ceiling': lambda s: extra.bind('ceiling', B(s.LOW), B(TWO(4, 50, 14), L(-6)), [B(TWO(4, 56, 12), L(-12), H(16)), B(TWO(4, 52, 12), L(-10), H(-16))], B(DOWN(.5, 4, 8), L(38), R(0, -3)), B(TWO(4, 58, 10), L(-16))),
 'wall_slam': lambda s: hits('wall_slam', (B(s.FRONT), A2(.3, 1, 5)), *[(B(A2(.3, 1, 5), L(0, 10 * q)), B(A2(.3, 1.2, 5), L(22, -10 * q), R(-1, -5))) for q in alt(2)], (B(A2(.6, .9, 5), L(-14)), B(TWO(6, 20, 32), L(28), R(0, -6)))),
 'puppet': lambda s: hits('puppet', (B(s.LOW), B(TWO(.4 * s.al, s.sh + .3 * s.al, .5 * s.al), L(-4))), (B(TWO(.4 * s.al, s.sh + .3 * s.al, .5 * s.al)), B(TWO(.6 * s.al, s.sh + .5 * s.al, .4 * s.al), H(20))), (B(TWO(.6 * s.al, s.sh + .5 * s.al, .4 * s.al), H(-20)), B(TWO(2, s.sh - .3 * s.al, .5 * s.al), L(18)))),
 'twitch_step': lambda s: seq('twitch_step', *[f for i, q in enumerate(alt(3)) for t in [8 + 8 * i] for f in ((t, B(L(8 + 6 * i, 0, 8 * q), H(36 * q, -4)), 1), (t + 5, B(L(8 + 6 * i, 0, 8 * q), H(36 * q, -4))))], (31, s.HIGH), (34, s.SMASH, 1), (38, s.SMASH)),
 'many_hands': lambda s: combo('many_hands', *[(B(s.LOW, H(0)), B(DOWN(1.2, 6 + 3 * i, 2), L(34), H(14 * q, -6))) for i, q in enumerate(alt(3))], (B(DOWN(1.2, 5, 2), L(38)), B(s.HIGH, H(0, -10)))),
 'circling': lambda s: seq('circling', *[(6 + 6 * i, B(s.LOW, YAW(-30 * q), H(18 * q, -10)), 1) for i, q in enumerate(alt(4))], (30, s.HIGH), (34, s.SMASH, 1), (39, s.SMASH)),
 'countdown': lambda s: seq('countdown', *[(10 + 10 * i, B(s.PT(1), H(-14 + 14 * i, 12)), 1) for i in range(3)], (37, B(root_scl=(.04, 1.05, .04))), (42, B(s.FACE, L(32), R(-3, -7)), 1), *shake(42, B(s.FACE, L(32), R(-3, -7)), 4)),
 # 残酷
 'limb_tear': lambda s: maul('limb_tear', s.WIDE, A2(.3, .9, 7), (B(SD(1, 8, 24, 24)), B(SD(1, 24, 30, 4), L(4, 26))), (B(SD(-1, 6, 24, 24)), B(SD(-1, 7, 26, 22), L(10, -10))), (B(SD(-1, 6, 24, 24)), B(SD(-1, 26, 32, 2), L(2, -30)))),
 'skinning': lambda s: maul('skinning', s.HIGH, B(DOWN(.6, 5), L(36)), *[(B(SD(q, 3, 7, 16)), B(SD(q, 12, 26, 14), L(26, 16 * q))) for q in alt(3)]),
 'gouge': lambda s: maul('gouge', s.WIDE, A2(.2, .8, 6, 12), (B(A2(.2, .9, 2, 12), H(16)), B(A2(.2, .8, 1, 12), L(18))), (B(A2(.2, .8, 1, 12), L(20)), B(TWO(12, 40, 10), L(-14)))),
 'disembowel': lambda s: maul('disembowel', s.HIGH, B(DOWN(.6, 5), L(36)), *[(B(SD(q, 2, 20, 16), L(24)), B(SD(q, 2, 4, 16), L(40, 8 * q))) for q in alt(2)], (B(TWO(2, 5, 15), L(40)), B(TWO(8, 34, 12), L(4)))),
 'fold_up': lambda s: maul('fold_up', s.WIDE, A2(.3, .9, 7), (B(TWO(7, 26, 22)), B(TWO(7, 14, 20), L(18))), (B(TWO(8, 24, 22)), B(TWO(2, 16, 20), L(22))), (B(TWO(2, 24, 20)), B(TWO(2, 5, 20), L(36)))),
 'wring_out': lambda s: maul('wring_out', s.FRONT, A2(.4, .9, 3), (B(RT(-3, 30, 24), LT(3, 20, 22)), B(RT(5, 30, 22), LT(-5, 20, 24), L(10, -16))), (B(TWO(3, 25, 23)), B(TWO(2, 25, 21), L(4))), (B(RT(5, 30, 22), LT(-5, 20, 24)), B(RT(-7, 32, 22), LT(7, 18, 24), L(14, 20)))),
 'jaw_rip': lambda s: maul('jaw_rip', s.FRONT, A2(.2, .8, 3, 12), (B(RT(-2, 32, 20), LT(2, 26, 20)), B(RT(-2, 35, 19), LT(2, 24, 21), L(14))), (B(RT(-2, 32, 20), LT(2, 27, 20)), B(RT(-6, 48, 10), LT(6, 10, 20), L(-6)))),
 'neck_turn': lambda s: maul('neck_turn', s.WIDE, A2(.1, .5, 5, 10), (B(RT(-5, 28, 14), LT(5, 28, 14), H(16)), B(RT(-3, 28, 20), LT(3, 28, 8), L(14, 10))), (B(RT(-4, 28, 18), LT(4, 28, 8)), B(RT(8, 30, 20), LT(-8, 28, 6), L(16, -26), H(-24)))),
 'eat_alive': lambda s: maul('eat_alive', s.HIGH, B(DOWN(.6, 6), L(34)), *[(B(L(24), H(8 * q, -20)), B(L(48), H(20 * q, 6), R(-2, -2))) for q in alt(4)]),
 'pull_apart': lambda s: maul('pull_apart', s.WIDE, A2(.6, 1, 5), (B(RT(-4, 34, 24), LT(4, 16, 24)), B(RT(-8, 44, 20), LT(8, 10, 22), L(2))), (B(TWO(4, 26, 24)), B(TWO(8, 27, 22), L(6))), (B(TWO(4, 24, 24)), B(TWO(24, 30, 8), L(-12)))),
 'burst_open': lambda s: maul('burst_open', s.FRONT, A2(.4, 1, 4), (B(TWO(2, 24, 24)), B(TWO(6, 24, 24), L(14))), (B(TWO(3, 24, 22)), B(TWO(9, 25, 23), L(10), H(14))), (B(TWO(2, 24, 22), L(20)), B(TWO(24, 34, 8), L(-16)))),
 'drain_dry': lambda s: maul('drain_dry', s.FRONT, B(A2(.2, .6, 5), L(22)), *[(B(L(16), H(6 * q, -6)), B(L(34), H(18 * q, 0), R(0, -2))) for q in alt(3)]),
 # 反撃・怯えた敵へ
 'thin_air': lambda s: hits('thin_air', (B(L(-10)), B(root_scl=(.03, 1.05, .03))), (B(root_scl=(.03, 1.05, .03)), s.X(1)), s.SW(-1)),
 'shatter': lambda s: hits('shatter', (s.CHEST, B(s.WIDE, root_scl=(.6, 1, .6))), (s.W(1), s.X(1)), (s.W(-1), s.X(-1)), (s.HIGH, s.SMASH)),
 'glare_back': lambda s: hits('glare_back', (B(H(0, 14)), B(L(20), H(0, -18))), (B(L(20), H(0, -18)), B(L(30), H(28, -20), R(0, -4))), (s.HIGH, s.SMASH)),
 'ink_burst': lambda s: hits('ink_burst', *[(B(s.CHEST, L(18 + 6 * i), R(-.1 * s.hip)), B(s.WIDE, L(-8 - 5 * i), H(14 * q, -6))) for i, q in enumerate(alt(3))]),
 'next_frame': lambda s: seq('next_frame', (6, B(s.PT(1), H(20)), 1), (12, B(s.PT(1), H(20))), (13, B(s.WIDE, H(-30)), 1), (19, B(s.WIDE, H(-30))), (20, B(s.HIGH, H(30)), 1), (27, B(s.HIGH, H(30))), (30, s.SMASH, 1), (35, s.SMASH)),
 'come_back_here': lambda s: hits('come_back_here', (B(SD(1, 6, 26, 34), L(16, -20)), B(SD(1, 4, 24, 14), L(-4, 20))), (B(SD(-1, 6, 26, 34), L(16, 20)), B(SD(-1, 4, 24, 14), L(-4, -20))), (s.HIGH, s.SMASH)),
 'all_around_you': lambda s: seq('all_around_you', *[f for i, q in enumerate(alt(4)) for t in [6 + 6 * i] for f in ((t, B(L(18, 0, 8 * q), H(26 * q, -10)), 1), (t + 4, B(L(20, 0, 8 * q), H(28 * q, -10))))], (30, s.W(1)), (33, B(s.X(1), L(22, -26)), 1), (37, s.X(1))),
 'on_pause': lambda s: hits('on_pause', (B(SD(1, .2 * s.al, s.sh + .4 * s.al, .5 * s.al)), s.PT(1)), s.SW(-1), s.SW(1), (s.HIGH, s.SMASH))}

# ------------------------------------------------ そのキャラだけの技と、連携技
K_ = lambda s, q=1, k=.28: {'@rl' if q > 0 else '@ll': (0, .02 * s.H, k * s.H * .5)}   # 片足を前へ
KNEEL = lambda s: B(R(-.42 * s.hip), L(24)); THIN = dict(root_scl=(.03, 1.05, .03)); SPIN = lambda y, *d, **k: B(*d, root=(0, y, 0), **k)
STEPS = lambda s, q, k=10: {'@rl': (0, 4 if q > 0 else 0, k * q), '@ll': (0, 0 if q > 0 else 4, -k * q)}
def rp(n, f): return [f(i, q) for i, q in enumerate(alt(n))]
OWN = {
 'virus_narrator': (dict(idle='sway', appear='peek', vanish='turn', omen='count', fid='look', glo='laugh', die='back'), lambda s: [
    hits('count_to_ten', *rp(9, lambda i, q: (B(s.PT(1), H(-10 * q, 6)), B(s.PT(1), SD(1, 3 + 3 * q, s.sh - .1 * s.al + 5, .8 * s.al), H(12 * q, 14), L(4 + 2 * i)))), (s.HIGH, s.SMASH)),
    hits('ready_or_not', (B(THIN), B(L(6, 0, -14), H(34), R(0, 0, 6))), (B(THIN), B(L(6, 0, 14), H(-34), R(0, 0, -6))), (B(THIN), B(s.X(1), L(26, -20)))),
    hits('i_see_you_there', (B(s.FACE, L(10)), B(s.PT(1), H(0, -6))), (B(s.PT(1), H(0, -6)), B(s.PT(-1), L(14, 8), H(20, -8))), (s.PT(1), B(s.PT(1), SD(1, 0, 26, 32), L(26, -10), R(0, -5)))),
    extra.bind('found_you', s.HIGH, A2(.8, .9, 5), [A2(.8, .9, 3, **H(24)), A2(.9, .9, 3, **H(-24))], B(A2(.8, .9, 4), L(26), R(0, -4)), B(H(0, 0, 0), L(2)))]),
 'virus_chaser': (dict(idle='breath', appear='thin', vanish='back', omen='lean', fid='neck', glo='laugh', die='face'), lambda s: [
    hits('fills_the_hallway', *rp(4, lambda i, q: (B(L(-6, 0, 4 * q)), B(L(14, 0, -4 * q), R(0, -8)))), (B(L(-22), R(0, 8)), B(L(30), R(0, -12)))),
    extra.bind('bitten_and_smiled_at', B(L(-26), R(4, 5)), B(L(22), R(0, -4)), [B(L(-14), R(2, 2), H(6)), B(L(30), R(0, -6), H(-6))], B(L(38), R(0, -8)), B(L(-20), R(2, 4))),
    hits('rolls_over_you', *rp(4, lambda i, q: (B(root=(90 * i + 45, 0, 0), root_pos=(0, .32 * s.H * (1 if i % 2 == 0 else 1.1), 0), **FLY), B(FLY, root=(90 * i + 90, 0, 0), root_pos=(0, [.5, .98, .5, 0][i] * s.H, [-.5, 0, .5, 0][i] * s.H)))), (B(root=(330, 0, 0), root_pos=(0, 10, 4), **FLY), B(FLY, root=(384, 0, 0), root_pos=(0, 0, -8))), end=B(FLY, root=(360, 0, 0))),
    hits('every_way_out', *rp(3, lambda i, q: (B(THIN), B(L(8 + 4 * i), H(10 * q), R(0, -4 * i)))), (B(THIN), B(L(34), R(0, -10))))]),
 'virus_door': (dict(idle='still', appear='slide', vanish='back', omen='tilt', fid='hands', glo='arms', die='side', run='reach'), lambda s: [
    hits('four_knocks', *rp(3, lambda i, q: (B(SD(1, 6, s.sh + 4, .35 * s.al), H(16 * q)), B(SD(1, 6, s.sh, .7 * s.al), L(8), H(16 * q)))), (B(s.HIGH, L(-20)), B(s.SMASH, L(34), R(-2, -8)))),
    extra.bind('pulled_through', B(SD(1, 4, 26, 32), L(16, -20)), A2(.1, .8, 4), [B(A2(.1, .7, 4), L(-10, 14), {'@rl': (0, 0, -9)}), B(A2(.1, .7, 4), L(-14, -14), {'@ll': (0, 0, -9)})], B(A2(.1, .8, 4), L(28)), B(A2(.2, .6, 4), L(-16))),
    hits('wave_hello', *rp(2, lambda i, q: (B(SD(1, .75 * s.al, s.sh + .6 * s.al, 0), H(24)), B(SD(1, .25 * s.al, s.sh + .7 * s.al, 4), H(-20)))), (B(SD(1, .9 * s.al, s.sh, -8), L(-4, 40)), B(SD(1, -14, 20, 24), L(14, -44)))),
    hits('slammed_in_the_door', *rp(2, lambda i, q: (B(SD(1, 24, 26, 16), L(0, 24)), B(SD(1, 2, 22, 26), L(14, -20)))), (B(SD(1, 26, 28, 10), L(-6, 34)), B(TWO(2, 21, 28), L(24, -10), R(0, -4))))]),
 'virus_corner': (dict(idle='still', appear='slide', vanish='turn', omen='tilt', fid='hands', glo='back', die='melt'), lambda s: [
    hits('round_the_corner', (B(L(0, 0, -16), H(20), R(0, 0, 10)), B(L(6, 0, -20), H(34), R(0, 0, 14))), (B(LT(.8 * s.al, s.sh + 14, 0), L(-4, -34)), B(LT(-6, 22, 28), L(14, 40)))),
    hits('just_peeking', *rp(3, lambda i, q: (B(THIN), B(L(4, 0, 18 * q), H(-30 * q), R(0, 0, -8 * q)))), (B(LT(20, 50, 0), L(-10)), B(LT(0, 20, 28), L(26), R(0, -8)))),
    hits('fingers_along_the_wall', *rp(4, lambda i, q: (B(LT(20 - 3 * i, s.sh + 10, 8 + 4 * i), L(4)), B(LT(20 - 3 * i, s.sh - 2, 12 + 4 * i), L(8 + 3 * i), H(12 * q)))), (B(LT(14, 60, 6), L(-14)), B(LT(0, 14, 28), L(30), R(0, -5)))),
    extra.bind('dragged_round_the_corner', B(LT(10, 30, 26), L(10)), B(LT(0, 22, 18), L(10)), [B(LT(8, 22, 8), L(4, -24), R(0, 3)), B(LT(12, 24, 4), L(0, -34), R(0, 5))], B(LT(0, 24, 18), L(28)), B(LT(8, 24, 10), H(30)))]),
 'virus_window': (dict(idle='twitch', appear='peek', vanish='sink', omen='jitter', fid='freeze', glo='laugh', die='side'), lambda s: [
    hits('do_not_look_at_the_window', (B(R(-10), H(0, 10)), B(L(6), H(30))), (B(L(6), H(-34)), B(L(10), H(-36, 0, 10))), (B(L(-14), R(0, 8)), B(L(30), H(0, 14), R(0, -12)))),
    hits('breaks_the_glass', (B(H(0, -10)), B(H(0, 14), R(0, -4))), *rp(2, lambda i, q: (B(L(-8, 16 * q), H(20 * q)), B(L(16, -20 * q), H(-24 * q, 10), R(0, -6)))), (B(L(-20), R(2, 5)), B(L(30), R(-2, -10)))),
    hits('good_game', (B(L(-6), H(0, -20)), B(L(-10), H(20, -26))), (B(L(-16), H(-20, -24), R(0, 6)), B(L(34), H(0, 16), R(0, -10))), end=B(L(20), H(30, 0))),
    hits('horns_like_a_gate', *rp(3, lambda i, q: (B(L(8), H(0, 26), STEPS(s, q, 12)), B(L(22), H(0, 34), STEPS(s, -q, 12), R(2, -5)))), (B(L(30), H(0, 40), R(-4, 2)), B(L(-24), H(0, -36), R(3, -6))))]),
 'virus_behind': (dict(idle='twitch', appear='turn', vanish='back', omen='lean', fid='neck', glo='over', die='face'), lambda s: [
    hits('look_behind', *rp(3, lambda i, q: (B(THIN), B(L(20 + 5 * i), H(34 * q, -12)))), (B(s.HIGH), B(s.SMASH, L(34)))),
    hits('only_when_unseen', *rp(4, lambda i, q: (B(L(10), STEPS(s, q, 6)), B(s.PT(q) if i > 1 else {}, L(12 + 3 * i, 8 * q), STEPS(s, -q, 8), H(16 * q, -8)))), (B(s.FACE, L(-10)), B(DOWN(1.2, 2, 18), L(30), R(0, -6)))),
    hits('cave_goes_dark', (B(s.HIGH), B(s.CHEST, L(26))), s.SW(1), (s.W(-1), B(s.X(-1), L(22, 34)))),
    hits('four_limbs_one_leap', (B(s.LOW, L(34)), B(s.HIGH, L(20), R(6, -4), STEPS(s, 1, 12))), (B(s.HIGH, R(4, 0)), s.SMASH), (B(s.LOW, L(44), H(0, 34)), B(L(-22), H(0, -34), R(2, -5), TWO(16, 10, 10))))]),
 'virus_nopah': (dict(idle='breath', appear='rise', vanish='thin', omen='jitter', fid='neck', glo='arms', die='melt'), lambda s: [
    hits('six_shapes', s.SW(1), (s.HIGH, s.SMASH), (B(L(-14), H(0, -10)), B(L(16), K_(s), TWO(16, 40, 0))), (s.WIDE, B(TWO(-3, 22, 26), L(18), H(20))), (B(s.CHEST, L(30)), B(s.WIDE, SPIN(180))), (B(s.HIGH, SPIN(360)), B(s.SMASH, SPIN(360), L(36))), end=B(s.SMASH, SPIN(360))),
    hits('arms_under_the_floor', (s.HIGH, B(DOWN(.8, 6, 1), L(34))), (B(DOWN(.8, 6, 6), L(32)), B(DOWN(.9, 9, 0), L(40), H(18, -10))), (B(DOWN(.8, 4, 0), L(44)), B(s.HIGH, L(-18)))),
    hits('you_cannot_stop_me', (B(KNEEL(s), s.CHEST), B(s.WIDE, L(-14), H(0, -20))), (B(s.CHEST, L(30), H(20)), B(s.WIDE, SPIN(0), L(20), R(0, -5)))),
    extra.bind('the_last_shape', s.WIDE, B(A2(1.3, 1.1, 6), L(0)), [B(A2(1.3, 1.1, 3), H(30)), B(A2(1.5, 1, 5), L(-10), H(-30))], B(A2(1.2, 1, 5), L(18), R(0, -4)), B(A2(1.5, .9, 5), H(0, -10)))]),
 'virus_horned': (dict(idle='sway', appear='rise', vanish='sink', omen='lean', fid='neck', glo='over', die='side', run='back'), lambda s: [
    hits('fights_with_its_own_arm', *rp(4, lambda i, q: (B(RT(-18 * q, 60, -6), LT(8, 30, 6), L(-6, 28 * q)), B(RT(8 * q, 18, 28), LT(8, 30, 6), L(18, -28 * q)))), (B(TWO(3, 74, -4), L(-20)), B(TWO(2, 6, 28), L(38), R(-3, -6)))),
    hits('neck_like_a_flail', *rp(2, lambda i, q: (B(L(20, 34 * q), neck=(20, 0, 30 * q)), B(L(30, -40 * q), neck=(40, 0, -40 * q), root_pos=(0, 0, -4)))), (B(L(-24), neck=(-40, 0, 0)), B(L(38), neck=(56, 0, 0), root_pos=(0, -4, -5)))),
    hits('hooked_and_ploughed', (B(L(20), neck=(50, 0, 0)), B(L(36), neck=(60, 0, 0), root_pos=(0, -5, -4))), *rp(2, lambda i, q: (B(L(36), STEPS(s, q, 10), neck=(60, 0, 0)), B(L(42, 8 * q), STEPS(s, -q, 10), neck=(64, 0, 0), root_pos=(0, -6, -6)))), (B(L(44), neck=(66, 0, 0)), B(s.WIDE, L(-26), neck=(-46, 0, 0)))),
    hits('across_the_field', (B(DOWN(.9, 4, 14), L(24, 20)), B(TWO(6, 44, 30), L(-4, -30))), (B(THIN), B(TWO(6, 44, 30), L(-4, 30))), (B(s.HIGH), B(s.SMASH, L(36))))]),
 'virus_white': (dict(idle='breath', appear='slide', vanish='back', omen='lean', fid='look', glo='eat', die='side'), lambda s: [
    hits('one_limb_at_a_time', (B(L(-10), R(2, 4)), B(L(16), H(0, 16), R(-3, -8))), *rp(3, lambda i, q: (B(L(16), H(24 * q, 20), R(0, -8)), B(L(-8, 22 * q), H(-40 * q, -20), R(2, 3))))),
    hits('white_gallop', *rp(4, lambda i, q: (B(L(-12 * q), R(4, 0), STEPS(s, q, 14)), B(L(12 * q), R(0, -5), STEPS(s, -q, 14), H(0, 20)))), (B(L(-26), R(6, 4)), B(L(24), R(-2, -8), H(0, 24)))),
    extra.bind('whiskers_like_ropes', B(L(-8), H(0, -24)), B(L(8), H(0, 6)), [B(L(4), H(28, 0), R(0, 3)), B(L(4), H(-28, 0), R(0, 5))], B(L(24), H(0, 10), R(0, -8)), B(L(-10), H(0, -20), R(0, 6))),
    hits('branches_on_its_back', *rp(3, lambda i, q: (B(L(-6), H(0, -10)), B(L(24), H(0, 30), R(-4, -3, 0), root=(0, 0, 8 * q)))), (B(L(14), R(-10)), B(L(-20), R(8, -4), H(0, -20))))]),
 'virus_tormentor': (dict(idle='twitch', appear='drop', vanish='up', omen='arms', fid='hands', glo='eat', die='fold'), lambda s: [
    hits('six_hands', *rp(5, lambda i, q: (B(SD(q, 24, 40 + 4 * i, 0), L(-2, 20 * q)), B(SD(q, 0, 12 + 5 * i, 27), L(12, -20 * q), H(10 * q)))), (s.HIGH, B(s.SMASH, L(30)))),
    hits('eats_the_bird_first', (B(RT(-14, s.sh, .5 * s.al), L(8)), B(RT(-10, s.H * .8, .3 * s.al), L(-8), H(0, -20))), *rp(2, lambda i, q: (B(RT(-24, s.sh + 14, -10), L(-6, 26), H(16 * (i % 2))), B(RT(0, 28, 30), L(14, -26)))), (B(s.HIGH, L(-16)), B(TWO(3, 20, 30), L(26), R(0, -4)))),
    hits('throws_the_tall_one', (s.FRONT, A2(1.8, 1, 5)), (B(TWO(6, 78, 0), L(-22)), B(TWO(6, 40, 34), L(22), R(0, -4))), (B(s.CHEST, L(-6)), B(s.PT(1), L(10), H(30)))),
    extra.bind('passed_from_hand_to_hand', s.WIDE, A2(.8, 1.1, 5), [B(RT(-20, 34, 14), LT(10, 40, 14), L(4, 24)), B(RT(-10, 40, 14), LT(20, 34, 14), L(4, -24)), B(A2(1.1, 1, 4), L(-6), H(20))], B(A2(.9, .9, 4), L(24), R(0, -4)), B(A2(1.2, .9, 5), L(-10)))]),
 'virus_darkness': (dict(idle='breath', appear='turn', vanish='sink', omen='tilt', fid='hands', glo='back', die='face'), lambda s: [
    hits('takes_off_the_mask', (B(RT(-4, s.H * .85, .35 * s.al), L(2)), B(RT(-10, .3 * s.H, .5 * s.al), L(10), H(0, 10))), (B(RT(-10, 8, 14), L(-14), H(0, -10)), B(s.BITE, L(30))), (B(L(14), H(-30)), B(s.X(-1), L(20, 10)))),
    hits('nobody_came_to_find_me', *rp(3, lambda i, q: (B(s.CHEST, L(20), H(0, 24)), B(s.FACE, L(26), H(8 * q, 30), root=(0, 0, 4 * q)))), (B(THIN), B(TWO(2, 24, 26), L(28), R(0, -6)))),
    hits('a_place_without_light', (s.HIGH, B(DOWN(1.2, 10, 2), L(30))), *rp(3, lambda i, q: (B(DOWN(1, 12, 4), L(24)), B(DOWN(1.4, 6 + 4 * i, 1), L(34), H(20 * q, -10)))), (s.HIGH, s.SMASH)),
    hits('the_mask_does_it', *rp(3, lambda i, q: (B(RT(-20, 50, -6), L(-4, 26)), B(RT(-2 - 8 * (i % 2), 34 + 6 * i, 30), L(10, -20), H(14 * q)))), (B(RT(-14, 70, 0), L(-14)), B(RT(0, 26, 34), L(20, -20), R(0, -4))))]),
 'virus_headless': (dict(idle='still', appear='turn', vanish='thin', omen='tilt', fid='freeze', glo='back', die='stand', run='stiff'), lambda s: [
    hits('its_head_falls_off', (B(H(40)), B(head=(70, 0, 40), head_pos=(0, -.3 * s.H, -14))), *rp(2, lambda i, q: (B(head=(120, 60 * q, 0), head_pos=(4 * q, -.72 * s.H, -20)), B(head=(80, -40 * q, 30), head_pos=(0, -.68 * s.H, -28)))), (B(head=(160, 0, 0), head_pos=(0, -.6 * s.H, -20)), B(head=(40, 0, 0), head_pos=(0, -.62 * s.H, -30), body=(12, 0, 0)))),
    hits('falls_like_a_post', (B(root=(-8, 0, 0)), B(root=(-10, 0, 3), head=(0, 0, 20))), (B(FLY, root=(20, 0, 0)), B(FLY, root=(86, 0, 0), root_pos=(0, 4, 6))), end=B(FLY, root=(82, 0, 0), root_pos=(0, 5, 6))),
    hits('arms_never_move', *rp(3, lambda i, q: (B(root=(0, 0, 10 * q), root_pos=(-8 * q, 0, 4)), B(root=(10, 0, -12 * q), root_pos=(5 * q, 0, -8)))), (B(root=(-16, 0, 0), root_pos=(0, 0, 8)), B(root=(24, 0, 0), root_pos=(0, 0, -12)))),
    hits('standing_in_your_hall', *rp(2, lambda i, q: (B(H(0)), B(H(20 * q)))), (B(H(0, -14)), B(L(38), H(0, -30), R(0, -12))))]),
 'virus_skull': (dict(idle='breath', appear='drop', vanish='up', omen='lean', fid='crouch', glo='over', die='melt'), lambda s: [
    hits('perched_above', (B(s.LOW, L(20)), B(FLY, R(46), L(30), H(24, 10))), (B(FLY, R(40), L(-10)), B(s.SMASH, L(30), R(-.2 * s.hip))), (s.W(1), B(s.X(1), L(20, -30)))),
    hits('takes_the_head', (s.HIGH, B(TWO(5, 30, 26), L(14))), (B(TWO(5, 30, 26), H(-20)), B(RT(-7, 30, 22), LT(7, 30, 28), L(14, 14), H(20))), (B(TWO(5, 30, 26), H(20)), B(RT(-7, 30, 28), LT(7, 30, 22), L(14, -14), H(-20))), (B(TWO(4, 28, 24), L(24)), B(TWO(4, 60, 10), L(-14), H(0, -20)))),
    hits('rises_slowly', (B(s.LOW, R(-.3 * s.hip)), B(s.LOW, L(34), R(-.45 * s.hip), H(0, -24))), (B(s.HIGH, L(-18), R(2)), B(s.SMASH, L(38), R(-3, -8)))),
    hits('beak_and_bone', *rp(3, lambda i, q: (B(L(-16), H(0, -26)), B(L(30, 6 * q), H(6 * q, 30), R(-2, -5)))), (B(L(-26), H(0, -34), R(0, 4)), B(L(40), H(0, 40), R(-4, -7))))]),
 'virus_runner': (dict(idle='twitch', appear='rise', vanish='back', omen='arms', fid='look', glo='arms', die='face', run='reach'), lambda s: [
    extra.bind('grab_and_run', s.FRONT, A2(.5, 1.2, 5), [B(A2(.5, 1.1, 4), L(20, 8), STEPS(s, 1, 14)), B(A2(.5, 1.1, 4), L(20, -8), STEPS(s, -1, 14))], B(A2(.5, 1.1, 4), L(28), R(0, -4)), B(A2(.6, 1, 4), L(-10))),
    hits('walks_on_its_fingers', *rp(4, lambda i, q: (B(SD(q, 12, 40, 10), SD(-q, 12, 2, 12), L(14)), B(SD(q, 8, 2, 28), SD(-q, 12, 2, 2), L(24, -10 * q), R(0, -3)))), (B(TWO(4, 60, 10), L(-10)), B(TWO(3, 2, 27), L(38), R(-2, -5)))),
    hits('left_and_right', (B(DOWN(1.2, 4), L(26)), B(A2(1, 1.2, 4), L(0))), (B(TWO(5, 64, 6), L(-8, -20)), B(RT(-26, 5, 14), LT(-16, 5, 18), L(24, 34))), (B(TWO(5, 64, 6), L(-8, 20)), B(RT(16, 5, 18), LT(26, 5, 14), L(24, -34))), (B(TWO(5, 72, -4), L(-20)), B(TWO(5, 20, 34), L(26), R(0, -5)))),
    hits('pale_face_lowers', (B(H(0, -10)), B(L(22), neck=(30, 0, 0), head=(-30, 0, 20))), (B(L(10), neck=(10, 0, 0), head=(-30, 0, -20)), B(s.BITE, L(28), neck=(34, 0, 0))), (B(s.BITE, L(30), neck=(34, 0, 20)), B(s.BITE, L(6), neck=(-14, 0, -20), head=(0, 0, 24))))]),
 'virus_red_mask': (dict(idle='sway', appear='thin', vanish='turn', omen='tilt', fid='sing', glo='laugh', die='fold', run='back'), lambda s: [
    hits('laughs_first', (B(s.CHEST, L(16)), B(s.CHEST, L(-16), H(16))), (B(s.CHEST, L(12), H(-16)), B(s.X(1))), (B(THIN), B(TWO(3, 24, 27), L(26), H(30, -10), R(0, -4)))),
    hits('the_mask_comes_off', (B(s.FACE, L(14), H(0, 20)), B(s.FACE, L(20), H(0, 28))), (B(s.FACE, L(24), H(0, 34)), B(s.WIDE, L(-22), H(0, -24))), (B(s.WIDE, L(-18), H(20, -20)), B(s.WIDE, L(24), H(-20, -20), R(0, -6)))),
    hits('fingers_like_wet_string', *rp(4, lambda i, q: (B(SD(q, 10, 34, 30), L(8, -10 * q)), B(SD(q, 6, 30, 10), L(-4, 16 * q), H(14 * q)))), (s.HIGH, B(TWO(2, 16, 27), L(28), R(0, -4)))),
    hits('red_waltz', *rp(4, lambda i, q: (B(TWO(14, s.sh, 12), SPIN(90 * i - 30), H(12 * q)), B(TWO(22, s.sh - 4, 12), SPIN(90 * i + 40), H(-14 * q), R(1)))), (B(s.HIGH, SPIN(350)), B(s.SMASH, SPIN(360), L(26))), end=B(s.SMASH, SPIN(360)))]),
 'virus_protest_gray': (dict(idle='sway', appear='drop', vanish='sink', omen='arms', fid='sing', glo='hop', die='side'), lambda s: [
    hits('hit_with_the_sign', *rp(2, lambda i, q: (B(sign=(-40, 0, 20 * q), body=(-6, 14 * q, 0), head=(0, 0, 10 * q)), B(sign=(84, 0, 0), body=(16, -8 * q, 0), root_pos=(0, 0, -4)))), (B(sign=(-60, 0, 0), body=(-16, 0, 0), root_pos=(0, 5, 3)), B(sign=(100, 0, 0), body=(28, 0, 0), root_pos=(0, 0, -6)))),
    hits('chanting_in_step', *rp(5, lambda i, q: (B(R(3), {'@rl' if q > 0 else '@ll': (0, 3, 1)}, sign=(0, 0, 14 * q)), B(R(0), sign=(0, 0, -16 * q), head=(-12, 0, 14 * q), root=(0, 0, 5 * q))))),
    hits('sit_in', (B(L(10), R(-2)), B(FLY, R(10, -4), root=(-14, 0, 0), sign=(-20, 0, 0))), (B(FLY, R(12)), B(R(-4, -4), L(4), sign=(10, 0, 20))), (B(R(1, -4), sign=(-20, 0, -10)), B(R(-5, -4), L(8), H(24), sign=(20, 0, -20))))]),
 'virus_protest_skull': (dict(idle='twitch', appear='peek', vanish='up', omen='jitter', fid='look', glo='hop', die='fold'), lambda s: [
    hits('the_whole_flock', *rp(5, lambda i, q: (B(R(0, 2), L(-8), sign=(-30, 0, 10 * q)), B(R(3, -5), L(22, 14 * q), STEPS(s, q, 3), sign=(40, 0, -10 * q))))),
    hits('sign_through_the_foot', (B(R(4), sign=(-20, 0, 0), body=(-10, 0, 0)), B(R(-1, -4), sign=(60, 0, 0), body=(30, 0, 0))), *rp(2, lambda i, q: (B(L(-10), H(0, -16), sign=(60, 0, 0)), B(L(32), H(10 * q, 16), R(0, -4), sign=(60, 0, 0))))),
    hits('flattened_and_back', (B(R(1), L(-10)), B(root_scl=(1.1, .08, 1.1))), (B(root_scl=(1.1, .06, 1.1)), B(FLY, R(12), root_scl=(.8, 1.1, .8), sign=(-50, 0, 0))), (B(R(4), sign=(-60, 0, 0)), B(L(28), R(0, -5), sign=(90, 0, 0))))]),
 'virus_protest_horn': (dict(idle='breath', appear='slide', vanish='sink', omen='lean', fid='crouch', glo='hop', die='back'), lambda s: [
    hits('horn_pecks', *rp(4, lambda i, q: (B(L(-6), H(0, -14)), B(L(22, 6 * q), H(0, 26), R(0, -4)))), (B(L(30), H(0, 40), R(-2)), B(L(-20), H(0, -34), R(4, -3)))),
    hits('spinning_sign', *rp(4, lambda i, q: (B(SPIN(180 * i + 20), sign=(30, 0, -50)), B(SPIN(180 * i + 150), sign=(40, 0, -70), root_pos=(0, 1.5, 0)))), (B(SPIN(690), sign=(-30, 0, -40)), B(SPIN(720), sign=(90, 0, 0), root_pos=(0, 0, -5))), end=B(SPIN(720), sign=(80, 0, 0))),
    hits('eggs_of_protest', *rp(4, lambda i, q: (B(L(16), R(-1), SPIN(150)), B(L(-14, 0, 8 * q), R(2), SPIN(180), H(0, 0, 40 * q)))), end=B(SPIN(180), H(0, 0, 50)))]),
 'virus_devourer': (dict(idle='breath', appear='rise', vanish='sink', omen='lean', fid='crouch', glo='eat', die='face'), lambda s: [
    extra.bind('grab_lift_chew', s.FRONT, B(A2(1.6, .9, 4), L(-2)), [B(A2(1.5, .7, 4), L(12), H(16)), B(A2(1.7, 1, 4), L(-6), H(-16)), B(A2(1.5, .7, 4), L(14), H(-10))], B(A2(1.6, .7, 4), L(20)), B(A2(1.8, .8, 4), L(-14))),
    hits('mouth_like_a_well', *rp(3, lambda i, q: (B(s.WIDE, L(-4), H(0, -20)), B(TWO(14, 20, 24), L(10 + 3 * i), H(10 * q, -24)))), (B(s.WIDE, L(-24), H(0, -26)), B(s.BITE, L(40), H(0, 8)))),
    hits('nothing_in_its_eyes', (B(H(0, 20)), B(L(28), H(0, -26), R(0, -3))), (B(L(30), H(30, -26)), B(s.X(1), L(20, -24), H(30, -14)))),
    hits('ploughing_arms', *rp(3, lambda i, q: (B(SD(q, 30, 8, 10), L(20, 24 * q)), B(SD(q, -8, 6, 26), L(26, -26 * q), STEPS(s, q, 6), R(0, -4)))), (B(DOWN(1, 4, 2), L(38)), B(s.HIGH, L(-14))))]),
 'virus_yelling': (dict(idle='still', appear='slide', vanish='thin', omen='jitter', fid='hands', glo='laugh', die='back'), lambda s: [
    hits('scream_in_your_face', (B(s.CHEST, L(-20), H(0, -24)), B(TWO(12, 26, 20), L(34), R(0, -7))), *rp(3, lambda i, q: (B(TWO(12, 28, 20), L(28), H(10 * q, -12), R(0, -6)), B(TWO(13, 24, 20), L(38), H(-10 * q, -14), R(0, -8))))),
    hits('the_other_head_warns', (B(H(0, 0, -30)), B(L(4), H(-20, 0, -40), hn=(0, 30, 24))), (B(L(-6, 24), hn=(-20, 0, 0)), B(L(24, 30), hn=(40, 0, 0), root_pos=(0, 0, -6))), (B(L(-10, -10), hn=(-30, 0, 0)), B(s.X(-1), L(26, 24), hn=(50, 0, -20)))),
    hits('antidote', (B(RT(-14, s.sh + 6, 6), L(-6, 20)), B(RT(0, 26, 27), LT(5, 28, 22), L(16, -14))), (B(LT(20, 50, 0), L(-8, -20)), B(s.X(-1)))),
    hits('quiet_then_loud', (B(RT(-1, s.H * .85, .3 * s.al), L(2)), B(RT(-1, s.H * .86, .3 * s.al), L(8), H(16, -4))), (B(s.CHEST, L(26), H(0, 10)), B(s.WIDE, L(-20), H(0, -24))), (B(s.WIDE, L(-10)), B(s.WIDE, L(26), H(14, -20), R(0, -7))))]),
 'virus_great_horned': (dict(idle='breath', appear='rise', vanish='sink', omen='arms', fid='look', glo='arms', die='face'), lambda s: [
    hits('sickening_roar', *rp(4, lambda i, q: (B(s.CHEST, L(20), neck=(16, 0, 0)), B(s.WIDE, L(-16, 0, 6 * q), H(20 * q, -20), neck=(-24, 0, 0))))),
    hits('down_but_never_out', (B(L(-16), R(0, 5)), B(DOWN(.8, 12, 2), L(40), R(-.45 * s.hip), H(0, 20))), (B(DOWN(.8, 12, 2), L(44), R(-.45 * s.hip), neck=(40, 0, 0)), B(s.WIDE, L(-20), neck=(-44, 0, 0), root_pos=(0, 3, -6))), (s.HIGH, s.SMASH)),
    hits('all_arms_down', *rp(4, lambda i, q: (B(SD(q, 16, s.sh + .5 * s.al, 6), L(-4, 14 * q)), B(SD(q, 4, 5 + 4 * i, 27), L(22, -14 * q)))), (B(s.HIGH, L(-18)), B(DOWN(1.2, 8, 1), L(40), R(-4, -6)))),
    extra.bind('carried_to_the_horns', s.LOW, A2(2, 1.2, 5), [B(A2(2.3, 1, 4), L(-4), neck=(30, 0, 0)), B(A2(2.1, 1.2, 5), L(-10), neck=(-20, 0, 0))], B(A2(2, 1, 5), L(16), neck=(20, 0, 0)), B(A2(2.5, 1, 4), L(-14)))]),
 'virus_poor': (dict(idle='scared', appear='slide', vanish='turn', omen='count', fid='look', glo='over', die='side'), lambda s: [
    hits('lookout', *rp(2, lambda i, q: (B(L(0, 0, 0)), B(L(-6, 0, 12 * q), root=(0, 30 * q, 0)))), (B(L(-16), R(0, 4)), B(L(24), R(0, -10)))),
    hits('he_would_die_without_me', (B(THIN), B(L(-14), R(0, -3), root=(0, 0, 6))), (B(L(-20), R(0, 4)), B(L(16), R(0, -9))), (B(L(-24, 20), R(0, 5)), B(L(26, -20), R(0, -12)))),
    hits('the_one_long_arm', (B(L(-8, 26)), B(L(18, -26), R(0, -6))), (B(L(-4, -20), R(0, 4)), B(L(10, 24), R(0, 2))), (B(L(-26), R(6, 2)), B(L(34), R(0, -8)))),
    hits('a_small_gift', (B(L(-6), R(-2, 0)), B(L(20), root=(0, 0, 4))), (B(L(-20), root=(0, 0, -10)), B(L(32), R(0, -12))))]),
 'virus_original': (dict(idle='still', appear='thin', vanish='thin', omen='tilt', fid='freeze', glo='back', die='stand'), lambda s: [
    hits('antivirus_dose', (B(L(-4)), B(L(14), root=(0, 14, 4))), *rp(2, lambda i, q: (B(L(-10, 20 * q)), B(L(18 + 6 * i, -20 * q), R(0, -8))))),
    hits('the_head_in_its_hand', *rp(3, lambda i, q: (B(L(0, 0, -4 * q)), B(L(6 + 3 * i), root=(0, 8 * q, 8 * q)))), (B(L(-14, -40), R(0, 4)), B(L(24, 40), R(0, -9)))),
    extra.bind('fingers_close_like_a_cage', B(L(-14), R(0, 4)), B(L(12), R(0, -6)), [B(L(16, 10), R(0, -8)), B(L(16, -10), R(0, -8))], B(L(28), R(0, -10)), B(L(4), R(0, -4))),
    hits('the_first_survivor', *rp(3, lambda i, q: (B(THIN), B(L(14, 16 * q), R(0, -7)))), (B(THIN), B(L(28), R(0, -12))))]),
 'virus_luster': (dict(idle='scared', appear='slide', vanish='back', omen='jitter', fid='cower', glo='hop', die='back'), lambda s: [
    hits('please_do_not_hurt_me', (B(L(10), R(-4, 4)), B(L(26), R(-10, 6), root=(0, 0, 8))), *rp(3, lambda i, q: (B(L(-12, 24 * q), R(2, 3)), B(L(16 + 4 * i, -24 * q), R(0, -8), root=(0, 0, 8 * q))))),
    hits('glowing_and_bursting', *rp(3, lambda i, q: (B(L(12), R(-4)), B(L(-6), R(3 + 3 * i, 0, 2 * q), root=(0, 0, 7 * q)))), (B(L(24), R(-8), root_scl=(.7, .8, .7)), B(L(-20), R(8)))),
    hits('scared_flailing', *rp(5, lambda i, q: (B(L(0, 30 * q), root=(0, 0, 10 * q)), B(L(12, -30 * q), R(3 * (i % 2), -5), root=(0, 0, -10 * q)))), (B(L(-20), R(0, 5)), B(L(26), R(0, -10)))),
    hits('here_take_it', (B(L(-4), R(-2)), B(L(18), R(-4), root=(0, 30, 0))), *rp(2, lambda i, q: (B(L(-22, 24 * q), R(2, 4)), B(L(22, -24 * q), R(4 * i, -6)))))]),
 'virus_combined': (dict(idle='twitch', appear='rise', vanish='sink', omen='jitter', fid='neck', glo='eat', die='melt'), lambda s: [
    hits('three_mouths', (B(L(-10), H(20)), B(s.BITE, L(24), H(0, 10))), (B(L(-6, 20), sk=(-30, 0, 0)), B(L(16, 30), R(0, -6), sk=(60, 0, 20))), (B(L(-6, -20), hang=(-30, 0, 0)), B(L(16, -20), R(0, -6), hang=(70, 0, -20))), (B(s.HIGH, L(-20)), B(s.SMASH, L(30), sk=(50, 0, 0), hang=(60, 0, 0)))),
    extra.bind('combined_to_survive', s.WIDE, B(A2(.3, .5, 6), L(6)), [B(TWO(-4, 22, 12), L(12), H(20), sk=(40, 0, 0)), B(TWO(-5, 24, 10), L(16), H(-20), hang=(40, 0, 0))], B(A2(.3, .5, 4), L(26)), B(TWO(-3, 24, 11), H(30))),
    hits('the_one_that_hangs', (B(s.PT(1), hang=(-20, 0, 0)), B(s.PT(1), L(6), hang=(30, 0, 40))), *rp(2, lambda i, q: (B(L(-6, 34 * q), hang=(20, 0, 70 * q)), B(L(14, -40 * q), R(0, -5), hang=(80, 0, -60 * q))))),
    hits('under_the_robe', *rp(3, lambda i, q: (B(s.HIGH, R(4)), B(DOWN(1, 10, 4), L(20 + 4 * i), R(-3), H(12 * q)))), (B(s.CHEST, L(30), R(-5)), B(s.WIDE, L(-20), R(4))))]),
 'virus_cave': (dict(idle='breath', appear='drop', vanish='up', omen='lean', fid='look', glo='eat', die='side'), lambda s: [
    hits('the_tail_has_a_face', (B(L(4), H(20)), B(L(18), H(0, 10), R(0, -5))), (B(LT(26, 40, -10), L(0, -14)), B(LT(4, 24, 28), L(8, 20))), (B(L(-6), H(-20)), B(L(20), H(10, 12), R(0, -6))), (B(LT(20, 60, -6), L(-10)), B(LT(0, 14, 28), RT(0, 20, 26), L(24), R(0, -4)))),
    hits('along_the_ceiling', (B(s.LOW, L(16)), B(FLY, R(50), root=(180, 0, 0), head=(-30, 0, 20))), (B(FLY, R(46), root=(180, 0, 0), head=(20, 0, -20)), B(s.SMASH, L(24), R(-.2 * s.hip))), (s.HIGH, s.SMASH)),
    hits('if_it_were_not_for_me', (B(L(10), H(0, 20)), B(L(4), H(-30, 0, 40), head2=(20, 0, 20))), (B(L(-6), head2=(-30, 0, 0), neck2=(-20, 0, 0)), B(L(16), R(0, -6), head2=(20, 0, 0), neck2=(50, 0, 0))), (s.W(1), B(s.X(1), neck2=(40, 0, 0)))),
    hits('two_minds', *rp(4, lambda i, q: (B(L(0, 10 * q), H(0, -20), neck2=(-20, 0, 0)), B(L(12, -14 * q), H(0, 24, 20) if q > 0 else {}, R(0, -3), neck2=(50, 0, 0) if q < 0 else (0, 0, 0)))), (B(s.HIGH, L(-16)), B(s.SMASH, neck2=(50, 0, 0))))]),
 'virus_wounded': (dict(idle='scared', appear='peek', vanish='sink', omen='lean', fid='cower', glo='over', die='face', run='reach'), lambda s: [
    hits('one_last_yell', (B(LT(-2, s.sh - 6, 8), L(24), R(-.1 * s.hip)), B(LT(-2, s.sh - 6, 8), L(-14), H(0, -24))), *rp(2, lambda i, q: (B(LT(-2, s.sh - 6, 8), L(20)), B(LT(20, s.sh, 10), L(-20 + 30 * i), H(12 * q, -20), R(0, -4 * i))))),
    hits('betrayal', (B(H(20)), B(LT(4, s.sh - 6, 24), L(6), H(16))), (B(LT(18, 50, -8), L(-4, -24)), B(LT(0, 24, 27), L(16, 20))), (B(LT(0, 24, 20), L(6)), B(LT(10, 36, 10), L(-6, -10), H(-24)))),
    hits('bleeding_charge', *rp(3, lambda i, q: (B(LT(2, 28, 24), L(20), STEPS(s, q, 14)), B(LT(1, 26, 30), L(28, 0, 6 * q), STEPS(s, -q, 14), R(0, -5)))), (B(LT(14, 50, 0), L(-6, -26)), B(s.X(-1), L(26, 26)))),
    hits('falls_and_gets_up', (B(L(20), R(-.2 * s.hip)), B(LT(8, 3, 16), L(44), R(-.5 * s.hip), H(0, 14))), (B(LT(10, 4, 14), L(40), R(-.5 * s.hip)), B(LT(0, 4, 27), L(48), R(-.45 * s.hip))), (B(LT(8, 60, 4), L(-10)), s.X(-1, 16)))]),
 'virus_final': (dict(idle='breath', appear='rise', vanish='sink', omen='arms', fid='hands', glo='arms', die='melt'), lambda s: [
    hits('tremble', *rp(4, lambda i, q: (B(s.HIGH, R(6)), B(DOWN(1.2, 10 + 2 * i, 6), L(22), H(10 * q))))),
    hits('stones_from_the_sky', *rp(5, lambda i, q: (B(SD(q, 16, s.sh + .7 * s.al, 6), L(-8), H(14 * q, -16)), B(SD(q, 6, 24, 36), L(12, -10 * q)))), (s.HIGH, s.SMASH)),
    hits('every_block_you_break', *rp(2, lambda i, q: (B(DOWN(1, 10, 8), L(18)), B(TWO(16, 40 + 12 * i, 28), L(-4), H(14 * q)))), (B(TWO(24, 40, 24), L(-8)), B(TWO(1, 26, 28), L(22), R(0, -5)))),
    hits('king_of_the_storm', *rp(3, lambda i, q: (B(THIN), B(SD(q, 12, s.sh + .8 * s.al, 6), L(-6), H(16 * q, -14)))), (B(s.HIGH, L(-14)), B(TWO(4, 24, 32), L(20), R(0, -4)))),
    extra.bind('rises_from_the_ground', B(FLY, R(-.6 * s.H)), A2(1.6, 1.3, 5), [B(A2(1.8, 1.2, 4), H(24)), B(A2(1.7, 1.3, 5), L(-6), H(-24))], B(A2(1.6, 1.2, 5), L(14), R(0, -4)), B(A2(1.9, 1.1, 4), L(-10)))]),
 'virus_tall_one': (dict(idle='scared', appear='slide', vanish='turn', omen='tilt', fid='hands', glo='hop', die='stand'), lambda s: [
    hits('the_bird_on_my_shoulder', *rp(2, lambda i, q: (B(SD(q, 6, 16, -2), L(-6, 16 * q)), B(SD(q, 1, 17, 9), L(8, -20 * q)))), s.SW(1)),
    hits('thrown_and_still_standing', (B(L(20), R(-2)), B(FLY, R(12, -4), root=(60, 0, 0), ra=(-160, 0, 0), la=(-160, 0, 0))), (B(FLY, R(12, -4), root=(80, 0, 0)), B(FLY, R(4, -6), root=(96, 0, 0), ra=(-170, 0, 10), la=(-170, 0, -10))), (B(L(20), R(-2)), s.X(-1))),
    hits('knees_and_shins', *rp(4, lambda i, q: (B(L(-6, 10 * q), {'@rl' if q > 0 else '@ll': (0, 2, -4)}), B(L(-10, -10 * q), R(0, -3), {'@rl' if q > 0 else '@ll': (0, 5, 8)}))), (B(L(-14), {'@rl': (0, 4, -5)}), B(L(-16), R(1, -5), {'@rl': (0, 7, 9)})))]),
 'virus_bird': (dict(idle='twitch', appear='drop', vanish='up', omen='jitter', fid='look', glo='hop', die='side'), lambda s: [
    hits('horns_bigger_than_me', *rp(3, lambda i, q: (B(L(-8), H(0, -10), R(0, 3)), B(L(16), H(0, 24), R(1, -7)))), (B(L(24), R(-1, 5), H(0, 20)), B(L(-14), H(0, -24), R(4, -10)))),
    hits('will_not_be_eaten', (B(L(10), R(-1)), B(FLY, R(3), root=(-30, 0, 0))), *rp(3, lambda i, q: (B(R(3), root=(-20, 30 * q, 0)), B(R(1), H(30 * q, 30), root=(30, -30 * q, 20 * q))))),
    hits('peck_storm', *rp(6, lambda i, q: (B(L(-14), H(0, -20)), B(L(30), H(0, 30), R(0, -3), root=(0, 20 * q, 0)))))])}

G_ = lambda s, up, f=1.1, g=4: A2(up, f, g)
PAIRS = {   # 連携技。時刻は DuoMoves.java が正
 'duo_hide_and_seek': (lambda s: (*rp(4, lambda i, q: (B(s.PT(1), H(-10 * q)), B(s.PT(1), L(4 + 4 * i), H(16 * q, 12)))), (s.HIGH, s.SMASH)), lambda s: (*rp(4, lambda i, q: (B(L(-4)), B(L(6 + 3 * i), H(8 * q), R(0, -2 * i)))), (B(L(-24), R(0, 8)), B(L(34), R(0, -12))))),
 'duo_no_way_out': (lambda s: ((B(SD(1, 6, s.sh, .4 * s.al)), B(SD(1, 6, s.sh, .7 * s.al), L(8))), s.SW(1), s.SW(-1), (B(s.HIGH, L(-18)), B(s.SMASH, L(32), R(0, -6)))), lambda s: ((B(H(0, -10)), B(H(30))), (B(L(-14), R(0, 6)), B(L(20), R(0, -9))), (B(L(-10, 20)), B(L(18, -20), R(0, -7))), (B(L(-20), R(3, 6)), B(L(32), H(0, 20), R(0, -10))))),
 'duo_never_both': (lambda s: ((B(H(0)), B(L(4, 0, -16), H(34), R(0, 0, 8))), *rp(3, lambda i, q: (B(LT(20, 50 + 4 * i, 0), L(-4, -20)), B(LT(0, 20, 28), L(14, 20), H(12 * q))))), lambda s: ((B(THIN), B(L(26), H(30, -14))), *rp(2, lambda i, q: s.SW(q)), (s.HIGH, B(s.SMASH, L(34))))),
 'duo_torn_apart': (lambda s: ((s.WIDE, G_(s, .7, 1)), *rp(2, lambda i, q: (G_(s, .7, .9), B(G_(s, .7, .8), L(-16, 14 * q), R(0, 5)))), (G_(s, .7, .9), B(TWO(8, 40, 34), L(12)))), lambda s: ((B(L(-8)), B(L(14), H(0, 14), R(0, -6))), *rp(2, lambda i, q: (B(L(14), H(0, 20), R(0, -6)), B(L(-12, 14 * q), H(-34 * q, -14), R(2, 6)))), (B(L(20), H(0, 24), R(0, -8)), B(L(-22), H(0, -30), R(3, 7))))),
 'duo_dinner_time': (lambda s: ((s.FRONT, G_(s, .9, 1.2)), *rp(2, lambda i, q: (B(G_(s, .9, 1), L(-6)), B(G_(s, .9, .8), L(20), H(20 * q)))), (B(G_(s, 1.3, .8), L(-18)), B(TWO(6, 34, 34), L(24)))), lambda s: rp(4, lambda i, q: (B(L(-14), H(0, -20), R(2)), B(L(30), H(16 * q, 30), root=(0, 30 * q, 0))))),
 'duo_monster_fight': (lambda s: (*rp(3, lambda i, q: (B(s.CHEST, L(16)), B(s.WIDE, L(10 + 5 * i), H(20 * q)))), (s.HIGH, B(s.BITE, L(30)))), lambda s: ((s.FRONT, G_(s, 1.2, 1)), *rp(2, lambda i, q: (B(G_(s, 1.3, 1), L(-8)), B(G_(s, 1.2, .7), L(20), H(18 * q)))), (B(G_(s, 1.3, .8), L(-14)), B(s.SMASH, L(28))))),
 'duo_who_took_my_head': (lambda s: ((B(H(30)), B(head=(60, 0, 30), head_pos=(0, -.1 * s.H, -8))), *rp(2, lambda i, q: (B(head=(100, 0, 0), head_pos=(0, .1 * s.H, 6)), B(head=(160, 0, 0), head_pos=(0, -.5 * s.H, -28), body=(14, 0, 0)))), (B(root=(-14, 0, 0)), B(root=(24, 0, 0), root_pos=(0, 0, -10)))), lambda s: ((s.HIGH, B(TWO(5, 30, 26), L(14))), *rp(2, lambda i, q: (B(TWO(5, 30, 24), H(-20 * q)), B(RT(-6, 30, 24 - 4 * q), LT(6, 30, 24 + 4 * q), L(14, 14 * q), H(20 * q)))), (B(TWO(4, 30, 22), L(24)), B(TWO(4, 56, 10), L(-14))))),
 'duo_brought_to_the_mask': (lambda s: ((s.WIDE, G_(s, .8, 1.2)), *rp(2, lambda i, q: (B(G_(s, .8, 1.2), L(16), STEPS(s, q, 14)), B(G_(s, .8, 1.2), L(20, 8 * q), STEPS(s, -q, 14), R(0, -4)))), (B(G_(s, 1, 1), L(-12)), B(TWO(6, 12, 30), L(26)))), lambda s: ((B(s.CHEST, L(12)), B(s.CHEST, L(-14), H(20))), *rp(2, lambda i, q: (B(s.WIDE, L(6), H(10 * q)), B(s.X(q)))), (B(s.HIGH, L(-14)), B(TWO(3, 24, 27), L(30), R(0, -5))))),
 'duo_protest_march': (lambda s: rp(5, lambda i, q: (B(R(3), sign=(-40, 0, 10), root=(0, 0, 5 * q)), B(R(0, -4), sign=(84, 0, 0), body=(16, 0, 0), root=(0, 0, -5 * q)))), lambda s: rp(5, lambda i, q: (B(R(0, 2), sign=(-50, 0, -10), head=(0, 0, 14 * q)), B(R(2, -4), sign=(90, 0, 0), body=(20, 0, 0), head=(0, 0, -14 * q))))),
 'duo_on_the_shoulders': (lambda s: rp(4, lambda i, q: (B(L(-6), {'@rl' if q > 0 else '@ll': (0, 2, -4)}), B(L(-12, -8 * q), R(0, -3), {'@rl' if q > 0 else '@ll': (0, 6, 9)}))), lambda s: (*rp(3, lambda i, q: (B(L(-12), H(0, -20), sign=(-30, 0, 0)), B(L(28), H(8 * q, 30), sign=(70, 0, 0)))), (B(L(34), H(0, 40)), B(L(-22), H(0, -34), R(4))))),
 'duo_loudest_of_all': (lambda s: rp(4, lambda i, q: (B(s.CHEST, L(20), H(0, 10)), B(s.WIDE, L(-14 + 10 * i), H(12 * q, -22), R(0, -2 * i)))), lambda s: (*rp(3, lambda i, q: (B(s.CHEST, L(16)), B(s.WIDE, L(-12), H(14 * q, -20), neck=(-20, 0, 0)))), (B(DOWN(1, 10, 4), L(40), neck=(40, 0, 0)), B(s.WIDE, L(-20), neck=(-44, 0, 0), root_pos=(0, 2, -6))))),
 'duo_those_who_survived': (lambda s: ((B(L(-6)), B(L(14), root=(0, 0, 5))), *rp(2, lambda i, q: (B(L(-10, 20 * q)), B(L(16, -20 * q), R(0, -7)))), (B(L(-20), R(0, 5)), B(L(28), R(0, -11)))), lambda s: ((B(L(4)), B(L(-8), root=(0, 0, 12))), *rp(2, lambda i, q: (B(L(-8, -20 * q)), B(L(18, 20 * q), R(0, -7)))), (B(L(-22), R(4, 4)), B(L(30), R(0, -11))))),
 'duo_forgive_me': (lambda s: (*rp(3, lambda i, q: (B(L(8), R(-2)), B(L(-4), R(2 + 3 * i, 0, 2 * q), root=(0, 0, 6 * q)))), (B(L(22), R(-6), root_scl=(.75, .85, .75)), B(L(-18), R(8)))), lambda s: ((B(LT(10, 34, 20), L(6)), B(LT(0, 24, 26), L(12))), *rp(2, lambda i, q: (B(LT(14, 50, 0), L(-6, -22)), B(LT(0, 18 + 6 * i, 27), L(16, 20)))), (B(LT(4, 26, 22), L(-8)), B(LT(0, 22, 28), L(28), R(0, -5))))),
 'duo_five_heads': (lambda s: (*rp(4, lambda i, q: (B(L(-10), sk=(-30, 0, 0), hang=(-20, 0, 0)), B(L(18, 14 * q), R(0, -5), **({'sk': (60, 0, 10), 'hang': (0, 0, 0)} if i % 2 else {'hang': (70, 0, 0), 'sk': (0, 0, 0)})))), (B(s.HIGH, L(-16)), B(s.SMASH, L(30), sk=(50, 0, 0), hang=(60, 0, 0)))), lambda s: (*rp(4, lambda i, q: (B(L(-6), H(0, -20), neck2=(-20, 0, 0)), B(L(16, 10 * q), R(0, -5), H(0, 24 if q > 0 else 0), neck2=(50, 0, 0) if q < 0 else (0, 0, 0)))), (B(LT(20, 50, -6), L(-10)), B(LT(0, 16, 28), L(24), neck2=(50, 0, 0))))),
 'duo_two_nopahs': (lambda s: ((s.WIDE, G_(s, .8, 1.1)), *rp(2, lambda i, q: (B(G_(s, .9, 1.1), H(-20 * q)), B(G_(s, .8, 1, 3), L(10), H(24 * q)))), (B(G_(s, 1.1, 1), L(-12)), B(s.WIDE, L(-20), R(0, 5)))), lambda s: (*rp(3, lambda i, q: (B(s.HIGH, R(4)), B(DOWN(1.3, 10, 8), L(18), H(12 * q)))), (B(s.HIGH, L(-14)), B(TWO(4, 22, 34), L(22), R(0, -4)))))}

def build(a):
    kid, Rig = a; s = N(Rig, kid); words(s); v, own = OWN[kid]; basics(s, v); ids = extra.MORE[kid]; mine = {m[0]: m for m in own(s)}; o = {}
    for x in ids:
        if x in SHARED: o[x] = SHARED[x](s)
        elif x in mine: o[x] = mine[x]
        else:
            a, b = next((p, q) for d, p, q in extra.PAIR if d == x); f = PAIRS[x][0 if a == kid else 1]; o[x] = hits(x, *f(s))
    assert not set(mine) - set(ids), set(mine) - set(ids); add(s.r, *o.values()); s.finish(); return kid
def make(Rig):
    if not SRC: print('アドオンが無いので、virus_ の30種は今ある動きのまま'); return
    assert set(OWN) == set(KINDS), set(OWN) ^ set(KINDS)
    with Pool() as p: [None for _ in p.imap_unordered(build, [(k, Rig) for k in KINDS])]
