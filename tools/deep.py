"""The Midnight Lurker / The Deep Void / Creatures of Petrichor の12体のモーション(基本・合間・反撃・技)。技の時刻は Java が正。
姿勢は、元MODの立ち姿からのずれで書く。手・口・足は角度ではなく届かせたい点('@…')で書き、関節の角度は計算で求める。"""
import numpy as np
from life import *
from cruel import maul

def T4(p, r, o=(0, 0, 0)):
    """geo.json の骨1本の変換(描画空間は x が反転)。"""
    a, b, c = math.radians(-r[0]), math.radians(-r[1]), math.radians(r[2]); ca, sa, cb, sb, cc, sc = math.cos(a), math.sin(a), math.cos(b), math.sin(b), math.cos(c), math.sin(c)
    M = np.array([[cb * cc, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa, 0], [cb * sc, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa, 0], [-sb, cb * sa, cb * ca, 0], [0, 0, 0, 1.]]); q = np.array([-p[0], p[1], p[2]])
    M[:3, 3] = q - M[:3, :3] @ q + (-o[0], o[1], o[2]); return M
def key0(ch, t):
    """動き ch の時刻 t(秒)での値。"""
    if not isinstance(ch, dict) or not all(re.fullmatch(r'[\d.]+', k) for k in ch): return first(ch)
    ks = sorted((float(k), v) for k, v in ch.items()); g = lambda v: v if isinstance(v, list) else v.get('vector') or first(v['post'])
    for (a, u), (b, w) in zip(ks, ks[1:]):
        if a <= t <= b: return [round(x + (y - x) * (t - a) / (b - a), 3) for x, y in zip(g(u), g(w))]
    return g(ks[0][1] if t < ks[0][0] else ks[-1][1])
LIMB = dict(r=('ra', 'rf'), l=('la', 'lf'), rl=('rl', 'rs'), ll=('ll', 'ls'), rx=('rx', 'rxf'), lx=('lx', 'lxf'))
SWAP = {**{f'{a}{x}': f'{b}{x}' for a, b in ('rl', 'lr') for x in ('a', 'f', 'h', 'l', 's', 'x', 'xf')}, 'r': 'l', 'l': 'r', 'rib_r': 'rib_l', 'rib_l': 'rib_r', 'horn_r': 'horn_l', 'horn_l': 'horn_r', 'ext_r': 'ext_l', 'ext_l': 'ext_r'}
def mr(p):
    """左右反転。"""
    o = {}
    for k, v in p.items():
        a = k[:1] == '@'; j, *t = (k[1:] if a else k).split('_pos'); n = ('@' if a else '') + SWAP.get(j, j) + ('_pos' if t else ''); o[n] = v if v is None or not isinstance(v, tuple) else (-v[0], *v[1:]) if a or t else (v[0], -v[1], -v[2])
    return o

class D:
    """元MODの骨格1体。plant=何も書かなければ地面に着いたままにする手足, heads=首の関節の並び, stand=立ち姿にする (動き, 秒)。"""
    def __init__(s, Rig, k, pre, imp, stand=('idle', 0), heads=None, plant=('rl', 'll'), soft=.03):
        g = json.load(open(f'{GEO}/{k}.geo.json'))['minecraft:geometry'][0]['bones']; s.g = {b['name']: b for b in g}; s.src = json.load(open(f'{HERE}/mit/{k}.animation.json')); s.r0 = {}; s.k, s.pre, s.plant, s.soft, s.memo = k, pre, plant, soft, {}
        s.r = Rig(k, {b[2:]: b for b in s.g if b.startswith('j_')}); s.put = s.r.add; s.r.add = s.add; s.taken = set(imp)
        s.base = {b: {c: key0(v, stand[1]) for c, v in ch.items() if c != 'scale'} for b, ch in s.src[pre + stand[0]]['bones'].items() if b in s.g}
        s.limb = {n: [j for j in js if 'j_' + j in s.g] for n, js in {**LIMB, **(heads or {})}.items() if 'j_' + js[0] in s.g}; s.path, s.tip, s.sole = {}, {}, {}
        for n, js in s.limb.items():
            b = 'j_' + js[-1]; up = []
            while b in s.g: up.insert(0, b); b = s.g[b].get('parent')
            s.path[n] = up; I = np.linalg.inv(s.fk(up, {})); s.tip[n] = I @ s.end(n, 'j_' + js[-1]); s.sole[n] = I @ s.pts.T if n in s.plant and n[1:] else None
        s.rest = {n: s.where(n, {}) for n in s.limb}; s.rest.update({n: (q[0], max(0, (s.fk(s.path[n], {}) @ s.sole[n])[1].min()), q[2]) for n, q in s.rest.items() if s.sole[n] is not None}); s.r.imp(k, {a: pre + b for a, b in imp.items() if isinstance(b, str)}); [paced(s.r, a, *b) for a, b in imp.items() if not isinstance(b, str)]
    def m(s, b, P):
        j = s.g[b]; q = s.base.get(b, {}); r = [x + y for x, y in zip(j.get('rotation', (0, 0, 0)), q.get('rotation', (0, 0, 0)))]; o = q.get('position', (0, 0, 0))
        if b.startswith('j_'): r, o = [x + y for x, y in zip(P[b[2:]], s.r0.get(b, (0, 0, 0)))] if P.get(b[2:]) else r, P.get(b[2:] + '.position') or o
        return T4(j.get('pivot', (0, 0, 0)), r, o)
    def fk(s, up, P):
        M = np.eye(4)
        for b in up: M = M @ s.m(b, P)
        return M
    def end(s, n, last):
        """手足や口の先: その関節から一番遠い角の集まりの中心。"""
        if n not in 'rl' and n not in LIMB:   # 頭は、一番大きい箱の前面の下寄り(口もと)
            kin = [last]; [kin.append(b) for b in s.g if s.g[b].get('parent') in kin and not re.search('jaw|tongue|mask|ext_', b)]; b, c = max(((b, c) for b in kin for c in s.g[b].get('cubes', [])), key=lambda q: np.prod(q[1]['size'])); up, d = [], b
            while d in s.g: up.insert(0, d); d = s.g[d].get('parent')
            o, z = c['origin'], c['size']; return s.fk(up, {}) @ (T4(c.get('pivot', (0, 0, 0)), c['rotation']) if c.get('rotation') else np.eye(4)) @ np.array([-(o[0] + z[0] / 2), o[1] + z[1] * .3, o[2], 1])
        kin = [last]; [kin.append(b) for b in s.g if s.g[b].get('parent') in kin]; pts = []
        for b in kin:
            up, c = [], b
            while c in s.g: up.insert(0, c); c = s.g[c].get('parent')
            M = s.fk(up, {})
            for c in s.g[b].get('cubes', []):
                C = M @ T4(c.get('pivot', (0, 0, 0)), c['rotation']) if c.get('rotation') else M; pts += [C @ np.array([-(c['origin'][0] + x * c['size'][0]), c['origin'][1] + y * c['size'][1], c['origin'][2] + z * c['size'][2], 1]) for x in (0, 1) for y in (0, 1) for z in (0, 1)]
        p0 = s.fk(s.path[n], {}) @ np.array([-s.g[last]['pivot'][0], s.g[last]['pivot'][1], s.g[last]['pivot'][2], 1]); s.pts = np.array(pts); d = [np.linalg.norm(q - p0) for q in pts]; far = np.mean([q for q, e in zip(pts, d) if e > max(d) - 2.5], 0)
        return p0 + (far - p0) * (1 if n not in 'rl' else .8)
    def where(s, n, P):
        """手足の先の位置 (左右, 高さ, 前)。右が負。"""
        q = s.fk(s.path[n], P) @ s.tip[n]; return (-q[0], q[1], -q[2])
    def ik(s, n, P, to):
        """手足 n の先が to へ届く関節の角度。曲げは小さく、ひじは前・ひざは後ろへ折れる方を選ぶ。"""
        js = s.limb[n]; up = s.path[n]; i = up.index('j_' + js[0]); A = s.fk(up[:i], P); k = (n, tuple(np.round(A[:3].ravel(), 2)), tuple(np.round(to, 1)))
        if k in s.memo: return s.memo[k]
        seg = []; M = np.eye(4)
        for b in up[i:]:
            if b[2:] in js: seg.append((M, s.g[b]['pivot'], s.r0.get(b, (0, 0, 0)))); M = np.eye(4)
            else: M = M @ s.m(b, P)
        sole = M @ s.sole[n] if s.sole[n] is not None else None; tail = M @ s.tip[n]; goal = np.array([-to[0], to[1], -to[2]]); leg = n[1:] in ('l', 'x'); head = n not in LIMB; V = [(a, c) for a in range(len(js)) for c in ((0, 1) if head else (0, 1, 2) if a == 0 else (0,))]; W = np.array([1 if c == 0 else 1.5 for _, c in V])
        def f(x):
            R = [[0, 0, 0] for _ in js]
            for (a, c), v in zip(V, x): R[a][c] = v
            M = A
            for (C, p, z), r in zip(seg, R): M = M @ C @ T4(p, [a + b for a, b in zip(r, z)])
            bad = 0 if head or len(js) < 2 else max(0, -x[-1] - 12 if leg else x[-1] - 12)
            E = (M @ tail)[:3] - goal
            if sole is not None: E[1] = (M[:3] @ sole)[1].min() - goal[1]   # 足は、一番低い角が地面に付くように
            return np.concatenate([E, x * W * s.soft, [bad * .5]])
        best = None
        for z in ([0] * len(V),) if head else ([0] * len(V), [-70, 0, 0] + [40 if leg else -50] * (len(js) - 1)) + (() if leg else ([-140, 0, 0] + [-30] * (len(js) - 1),)):
            x = np.array(z, float); e = f(x); lam = .01
            for _ in range(40):
                J = np.array([(f(x + d) - e) / .5 for d in np.eye(len(x)) * .5]).T; H = J.T @ J; step = np.linalg.solve(H + lam * np.diag(np.diag(H) + 1e-6), -J.T @ e); step *= min(1, 30 / max(1, abs(step).max())); y = f(x + step)
                if y @ y < e @ e: done_ = e @ e - y @ y < 1e-4; x, e, lam = x + step, y, lam * .4
                else: done_ = lam > 1e4; lam *= 6
                if done_: break
            if best is None or e @ e < best[0] - .5: best = (e @ e, x)
        R = {j: [0, 0, 0] for j in js}
        for (a, c), v in zip(V, best[1]): R[js[a]][c] = round(float((v + 180) % 360 - 180), 1)
        s.memo[k] = {j: tuple(v) for j, v in R.items()}; return s.memo[k]
    def solve(s, P):
        P = dict(P); aim = {k[1:]: P.pop(k) for k in list(P) if k[0] == '@'}; fly = aim.pop('fly', None); zero = lambda v: not v or not any(v)
        for n, js in s.limb.items():
            foot = n in s.plant; to = aim.get(n)
            if foot and not fly and (n[1:] or all(zero(P.get(j)) for j in js)):
                if to is None and all(zero(P.get(b[2:])) and zero(P.get(b[2:] + '.position')) for b in s.path[n] if b[2:] not in js): P.update({j: (0, 0, 0) for j in js}); continue
                to = to if to is not None and n in 'rl' else [a + b for a, b in zip(s.rest[n], to or (0, 0, 0))]
            if to is not None: P.update(s.ik(n, {k: v for k, v in P.items() if k not in js}, to))
        return P
    def add(s, name, L, frames, **o):
        F = [(f[0], s.solve(f[1]), *f[2:]) for f in frames]; ks = {k for f in F for k in f[1]}; zero = lambda k: (1, 1, 1) if k.endswith('.scale') else (0, 0, 0)
        ks = [k for k in ks if any(max(abs(a - b) for a, b in zip(f[1].get(k, zero(k)), zero(k))) > .05 for f in F)] or ['head']
        s.put(name, L, [(f[0], {k: f[1].get(k, zero(k)) for k in sorted(ks)}, *f[2:]) for f in F], **o)
    def take(s, name, old, *mp, over=None, L=None):
        """元MODの動きを技に使う。mp=(元の秒, 技の tick) の並び。元の動きの当たる瞬間を、技の当たる瞬間へ合わせる。old をリストにすると、つないで1つにする。"""
        part = [(old, mp)] if isinstance(old, str) else old; L = L or (HITS[name][0] if name in HITS else part[-1][1][-1][1]); bones = {}
        for old, mp in part:
            x, y = [q[0] for q in mp], [q[1] / 20 for q in mp]; mp_ = list(zip(x, y))
            for b in s.g:
                for c in ('rotation', 'position'):
                    v = s.src[s.pre + old]['bones'].get(b, {}).get(c)
                    if v is None:
                        if not any(c in s.src[s.pre + q]['bones'].get(b, {}) for q, _ in part): continue
                        v = [0, 0, 0]
                    if not isinstance(v, dict) or not all(re.fullmatch(r'[\d.]+', k) for k in v): v = {'0.0': {'vector': first(v)}}
                    out = {round(float(np.interp(float(t), x, y)), 4): (w if isinstance(w, list) else w.get('vector') or first(w['post'])) for t, w in v.items() if x[0] < float(t) < x[-1]}; out.update({round(b, 4): key0(v, a) for a, b in mp_})
                    bones.setdefault(b, {}).setdefault(c, {}).update({str(t): {'vector': w, 'easing': 'easeInOutSine'} for t, w in sorted(out.items())})
        s.r.an[name] = {'loop': 'hold_on_last_frame' if name in ('fall', 'vanish') else False, 'animation_length': L / 20, 'bones': bones}; s.taken.add(name)
        if over: s.add('_', L / 20, [(f[0] / 20, {K(k): v for k, v in f[1].items()}, *f[2:]) for f in over], hold=True); bones.update(s.r.an.pop('_')['bones'])
    def done(s, still=None):
        """自作の動きには、元の立ち姿を全身へ敷く。"""
        r = s.r; done(r, still)
        for n, a in r.an.items():
            if n in s.taken or n in ('stalk', 'freeze') and 'walk' in s.taken: continue
            for b, ch in s.base.items():
                for c, v in ch.items():
                    if any(v): a['bones'].setdefault(b, {}).setdefault(c, v)
        r.dump()
AT = lambda up, fwd, gap=3, dy=0, **o: {'@r': (-gap, (up + .95) * 16 + dy, (fwd + .3) * 16), '@l': (gap, (up + .95) * 16 + dy, (fwd + .3) * 16), **o}   # 立たせて捕まえている相手の胴(dy=12 で頭)
DOWN = lambda fwd, gap=4, y=6, dz=0, **o: {'@r': (-gap, y, (fwd + .3) * 16 + dz), '@l': (gap, y, (fwd + .3) * 16 + dz), **o}                          # 床に押さえた相手
RT = lambda x, y, z, **o: {'@r': (x, y, z), **o}; LT = lambda x, y, z, **o: {'@l': (x, y, z), **o}; TWO = lambda gap, y, z, **o: {'@r': (-gap, y, z), '@l': (gap, y, z), **o}
def SW(side, y=20, z=27, x=0, up=42, back=-4, lean=12, tw=24, out=16, **o):
    """片手の振り: (構え, 打つ形)。体のひねりと踏み込みを含む。"""
    a = RT(-out, up, back, body=(-4, tw, 0), head=(0, -tw * .7, 0)); b = RT(x, y, z, body=(lean, -tw, 0), head=(-lean * .6, tw * .8, 0), root_pos=(0, 0, -3), **o); return (a, b) if side == 'r' else (mr(a), mr(b))
def crawl(s, y, pitch=78, head=-70, z=20, reach=9, gap=8, L=.9, thigh=62, **o):
    """四つんばい: 手は地面をつかんで後ろへ流れ、浮いた手が前へ出る。"""
    F = [B({'@fly': 1}, RT(-gap, 1 + u1, z + reach * a), LT(gap, 1 + u2, z - reach * a), body=(pitch, 6 * a, 0), head=(head, -6 * a, 0), root_pos=(0, -y, 0), rl=(thigh + 20 * a, 0, 10), ll=(thigh - 20 * a, 0, -10), rs=(30 - 22 * a, 0, 0), ls=(30 + 22 * a, 0, 0), **o) for a, u1, u2 in ((1, 0, 0), (0, 0, 5), (-1, 0, 0), (0, 5, 0))]; loop(s.r, 'crawl', L, *F)
ONB = lambda y=3, **o: B({'@fly': 1}, root=(-88, 0, 0), root_pos=(0, y, 0), **o); ONF = lambda y=3, **o: B({'@fly': 1}, root=(88, 0, 0), root_pos=(0, y, 0), **o)   # あお向け・うつ伏せに倒れた姿

def midnight_lurker(Rig):
    s = D(Rig, 'midnight_lurker', '', dict(idle='idle_normal', walk='walking_normal', run='running_chase_normal'), ('idle_normal', 0), heads=dict(h=['head'])); r = s.r; J = lambda a: dict(jaw=(a, 0, 0))
    crawl(s, 14, 84, -78, 22, 8, 7, L=.7)
    STARE = B(TWO(9, 6, 8), body=(24, 0, 0), head=(-18, 0, 0)); LOOM = B(TWO(12, 30, 12), body=(18, 0, 0), head=(-8, 0, 24), root_pos=(0, 0, -4), **J(40))
    once(r, 'appear', 1.3, (0, B({'@fly': 1}, root_pos=(0, -46, 0))), (.45, B({'@fly': 1}, TWO(9, 2, 9), root_pos=(0, -30, 0), body=(30, 0, 0), head=(-20, 0, 0)), 1), (.8, B(TWO(10, 4, 14), root_pos=(0, -7, 0), body=(46, 0, 0), head=(-30, 0, 20))), (1.0, B(TWO(10, 6, 10), root_pos=(0, -2, 0), body=(20, 0, 0), head=(-10, 0, 20))), (1.12, B(body=(4, 0, 0), head=(0, 0, 0)), 1))
    once(r, 'vanish', 1.0, (.2, B(TWO(8, 16, 14), body=(10, 0, 0), head=(6, 0, 22))), (.4, B(TWO(8, 16, 14), body=(12, 0, 0), head=(6, 0, 26))), (1.0, B({'@fly': 1}, A(-176), root_pos=(0, -52, 0), head=(-20, 0, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.1, STARE, 1), (.6, STARE), (.66, B(STARE, head=(-18, 0, 30)), 1), (1.0, B(STARE, head=(-18, 0, 34))), (1.06, B(STARE, head=(-18, 0, -30)), 1), (1.35, B(STARE, head=(-18, 0, -34))))
    once(r, 'startled', 1.5, (.08, B(TWO(18, 40, 6), body=(-18, 0, 0), head=(-10, 0, 0), root_pos=(0, 0, 4), **J(60)), 1), *[(.2 + i * .1, B(TWO(18, 40 + (i % 2), 6), body=(-16, 0, 0), head=(-10, 0, 14 * (-1) ** i), root_pos=(0, 0, 4), **J(54))) for i in range(8)], (1.2, B(STARE, **J(20)), 1))
    once(r, 'annihilate', 2.2, (.25, B(TWO(12, 34, 20), body=(4, 0, 0))), (.5, B(TWO(5, 30, 22), body=(10, 0, 0), head=(4, 0, 0)), 1), *[(.6 + i * .15, B(TWO(5, 30, 22), body=(12, 0, 0), head=(6, 0, 16 * (-1) ** i), **J(10 * i))) for i in range(6)], (1.6, B(TWO(3, 22, 20), body=(34, 0, 0), root_pos=(0, -3, -4), **J(70)), 1), (1.9, B(TWO(3, 22, 20), body=(36, 0, 0), root_pos=(0, -3, -4), **J(10))))
    H1, H2 = DOWN(.9, 3), DOWN(.9, 5, 9); PIN_ = B(H1, body=(52, 0, 0), root_pos=(0, -9, -4), head=(-20, 0, 0)); GT = B(AT(.5, 1.3, 5), body=(14, 0, 0), root_pos=(0, 0, -3)); N4 = B(AT(.4, 1.3, 4, 11), body=(14, 0, 0), root_pos=(0, 0, -3))
    add(r, combo('gaunt_claws', SW('r'), SW('l'), (B(TWO(12, 52, 2), body=(-10, 0, 0), **J(20)), B(TWO(4, 12, 26), body=(32, 0, 0), root_pos=(0, -3, -4), **J(40)))),
        combo('void_gateway', (B(RT(-8, 40, 8), body=(-4, 10, 0)), B(RT(-2, 5, 22), LT(9, 10, 6), body=(26, -10, 0), root_pos=(0, -4, 0))), (B(TWO(8, 6, 14), body=(30, 0, 0), root_pos=(0, -6, 0)), B(TWO(8, 14, 20), body=(20, 0, 0), root_pos=(0, -4, 0), **J(20))), (B({'@fly': 1}, TWO(8, 20, 10), root_pos=(0, -40, 0), head=(-20, 0, 0)), B(TWO(9, 50, 12), body=(-8, 0, 0), head=(-14, 0, 0), root_pos=(0, 2, -4), **J(56)))),
        combo('toying_with_you', *[(B(TWO(8, 7, 6), body=(10, 0, 0), head=(0, 0, 26 * q)), B(RT(-9, 7, 12) if q > 0 else LT(9, 7, 12), body=(18, 8 * q, 0), head=(-10, 0, 32 * q), root_pos=(0, 0, -2))) for q in alt(3)], (B(TWO(14, 44, 0), body=(-12, 0, 0), **J(50)), B(TWO(2, 24, 26), body=(24, 0, 0), root_pos=(0, 0, -6), **J(70)))),
        combo('phantom_lurkers', *[(B(TWO(8, 10, 8), root=(0, 70 * q, 0), head=(0, 0, 0)), B(TWO(8, 14, 14), root=(0, 100 * q, 0), body=(10, 0, 0), head=(0, -60 * q, 20 * q), **{'@fly': 1})) for q in alt(3)], (B(TWO(16, 36, 4), body=(-10, 0, 0), **J(30)), B(TWO(5, 26, 24), body=(24, 0, 0), root_pos=(0, 0, -4), **J(60)))),
        combo('torches_die', (B(RT(-10, 30, 18), body=(0, 0, 0)), B(RT(-10, 32, 20), rh=(-50, 0, 0), head=(0, 0, 14))), (B(LT(10, 30, 18), body=(0, 0, 0)), B(TWO(10, 32, 20), rh=(-50, 0, 0), lh=(-50, 0, 0), head=(0, 0, -14), body=(4, 0, 0))), (B(RT(-14, 50, 2), body=(-8, 26, 0)), B(RT(2, 14, 28), body=(28, -26, 0), root_pos=(0, -2, -5), head=(-10, 20, 0), **J(40)))),
        combo('stun_shockwave', (B(TWO(3, 30, 8), body=(26, 0, 0), head=(24, 0, 0), root_pos=(0, -4, 0)), B(TWO(20, 34, 4), body=(-16, 0, 0), head=(-20, 0, 0), root_pos=(0, 1, 0), **J(60))), (B(TWO(4, 24, 10), body=(20, 0, 0), head=(20, 0, 0), root_pos=(0, -4, 0)), B(TWO(22, 28, 6), body=(-10, 0, 0), head=(-16, 0, 14), root_pos=(0, 1, 0), **J(70)))),
        combo('doors_mean_nothing', *[(B({'@rl': (0, 4, 8 * q), '@ll': (0, 0, -8 * q)}, TWO(9, 16, 4), body=(40, 0, 0), head=(-30, 0, 0), root_pos=(0, -4, 0)), B({'@rl': (0, 0, -8 * q), '@ll': (0, 4, 8 * q)}, RT(-7, 26, 24) if q > 0 else LT(7, 26, 24), body=(46, 12 * q, 0), head=(-34, 0, 10 * q), root_pos=(0, -4, -4), **J(30))) for q in alt(4)], (B(TWO(8, 40, 6), body=(-8, 0, 0)), B(TWO(7, 26, 27), body=(30, 0, 0), root_pos=(0, -2, -7), **J(50)))),
        bind('pinned_at_midnight', B(TWO(10, 30, 24), body=(10, 0, 0), **J(30)), PIN_, [B(PIN_, DOWN(.9, 2, 4), body=(58, 0, 0), root_pos=(0, -11, -4)), B(PIN_, DOWN(.9, 3, 8), head=(-20, 0, 24))], B(PIN_, body=(70, 0, 0), head=(-34, 0, 0), root_pos=(0, -13, -4), **J(80)), B(PIN_, head=(-10, 0, 34))),
        bind('into_the_gateway', B(TWO(10, 30, 22), body=(6, 0, 0)), GT, [B(GT, AT(.5, 1.3, 2), body=(20, 0, 0), root_pos=(0, -3, -2)), B(GT, AT(.5, 1.3, 7), body=(16, 0, 0), head=(0, 0, 20))], B(GT, body=(30, 0, 0), root_pos=(0, -6, -2), **J(76)), B(GT, head=(0, 0, 30))),
        seq('snap_stare', (3, B(body=(10, 0, 0), head=(30, 0, 0))), (8, STARE, 1), (20, STARE), (21, B(STARE, head=(-18, 0, 30))), (28, B(STARE, head=(-18, 0, 34))), (32, B(LOOM, head=(-14, 0, 0), body=(34, 0, 0), root_pos=(0, -2, -7), **J(80)), 1), *shake(32, B(LOOM, head=(-14, 0, 0), body=(34, 0, 0), root_pos=(0, -2, -7), **J(80)), 7)),
        maul('jaw_like_mine', B(TWO(10, 36, 22), body=(2, 0, 0)), N4, (B(RT(-4, 38, 24)), B(RT(0, 26, 25), **J(30))), (B(RT(-3, 34, 25), body=(6, 0, 0)), B(RT(0, 14, 22), body=(30, 0, 0), root_pos=(0, -4, -4), **J(60))), (B(N4, TWO(2, 34, 25)), B(RT(0, 6, 18), LT(2, 40, 24), body=(36, 0, 0), root_pos=(0, -6, -4), head=(-14, 0, 0), **J(84)))),
        hits('only_stunned', (B(body=(0, 0, 0)), B(TWO(8, 8, 4), body=(30, 0, 14), head=(30, 0, 20), root_pos=(0, -4, 2))), (B(TWO(3, 14, 10), body=(30, 0, 0), head=(26, 0, 0), root_pos=(0, -5, 0)), B(TWO(22, 32, 2), body=(-14, 0, 0), head=(-18, 0, 0), **J(70))), (B(RT(-16, 48, 0), body=(-6, 28, 0)), B(RT(1, 24, 28), body=(20, -28, 0), head=(-6, 22, 0), root_pos=(0, 0, -5), **J(50)))),
        hits('seven_stages', *[(B(TWO(9, 7, 6), body=(6, 0, 0), head=(0, 0, 10 * q)), B(TWO(9, 7 + 5 * i, 8 + 4 * i), body=(8 + 6 * i, 0, 0), head=(-6 - 4 * i, 0, 14 * q), **J(12 * i))) for i, q in enumerate(alt(4))], (B(TWO(10, 34, 14), body=(4, 0, 0), **J(40)), B(TWO(4, 34, 24), body=(38, 0, 0), head=(-26, 0, 0), root_pos=(0, -2, -7), **J(84)))))
    LIFE['midnight_lurker'] = lambda: three([(3, STARE, 1), (16, STARE), (18, B(STARE, head=(-18, 50, 0)), 1), (28, B(STARE, head=(-18, 54, 0))), (30, B(STARE, head=(-18, -50, 0)), 1), (42, B(STARE, head=(-18, -54, 20), **J(20)))],
        [(8, B(TWO(10, 5, 18), body=(48, 0, 0), root_pos=(0, -7, 0), head=(-10, 0, 0))), (18, B(TWO(10, 5, 18), body=(50, 0, 0), root_pos=(0, -8, 0), head=(-6, 0, 34), **J(30))), (24, B(TWO(14, 30, 4), body=(-10, 0, 0), head=(-24, 0, 0), **J(70)), 1), (34, B(TWO(14, 28, 4), body=(-10, 0, 0), head=(-24, 0, 10), **J(66)))],
        [(4, B(TWO(6, 30, 14), body=(20, 0, 0), head=(20, 0, 0), **J(50))), (10, B(TWO(8, 3, 14), body=(50, 0, 0), root_pos=(0, -12, 0), head=(10, 0, 0), **J(30)), 1), (18, B(TWO(8, 4, 16), body=(56, 0, 0), root_pos=(0, -13, 0), head=(-40, 0, 20), **J(80))), (26, B({'@fly': 1}, A(-160, 0, 14), root=(70, 0, 0), root_pos=(0, -46, -8), head=(-30, 0, 0), **J(80)), 1)])
    s.done()

def omineye(Rig):
    s = D(Rig, 'omineye', '', dict(idle='idle', walk='walk', run='run'), heads=dict(h=['head'])); r = s.r; M = lambda a: dict(jaw=(a, 0, 0), jaw2=(-a * .5, 0, 0))   # 腹の口の、下の歯と上の歯
    crawl(s, 8, 66, -54, 22, 8, 12, L=1.0, thigh=80)
    s.take('appear', 'emerge', (.3, 0), (1.5, 9), (3.7, 17), (6.64, 26), L=26); s.take('vanish', 'dig', (0, 0), (1.5, 6), (4.52, 20), L=20)
    BIGE = B(TWO(18, 30, 4), body=(-10, 0, 0), head=(6, 0, 0), **M(30)); GLARE = B(body=(20, 0, 0), head=(-14, 0, 0), root_pos=(0, 0, -3)); UP = B(TWO(8, 50, 8), body=(-14, 0, 0), head=(-6, 0, 0), **M(34)); SM = B(TWO(6, 6, 22), body=(38, 0, 0), head=(-24, 0, 0), root_pos=(0, -3, -4))
    once(r, 'omen', 1.5, (.4, B(GLARE, head=(-14, 0, 14))), (.5, B(GLARE, head=(-14, 40, 0)), 1), (.9, B(GLARE, head=(-14, 40, 0))), (.98, B(GLARE, head=(-14, -40, 0)), 1), (1.3, B(GLARE, head=(-14, 0, 0), **M(26))))
    once(r, 'startled', 1.5, (.08, BIGE, 1), *[(.2 + i * .1, B(BIGE, head=(6, 0, 9 * (-1) ** i), **M(30 if i % 2 else 10))) for i in range(8)], (1.2, SM, 1))
    once(r, 'annihilate', 2.2, (.3, B(TWO(16, 24, 18), body=(-4, 0, 0), **M(30))), (.55, B(TWO(8, 22, 18), body=(4, 0, 0), **M(36)), 1), *[(.7 + i * .14, B(TWO(8, 22, 16), body=(4 + 4 * (i % 2), 0, 0), root_pos=(0, 0, -2 * (i % 2)), **M(2 if i % 2 else 38))) for i in range(7)], (1.75, B(TWO(5, 20, 12), body=(14, 0, 0), head=(20, 0, 0), **M(0)), 1), (2.0, B(TWO(5, 20, 12), body=(14, 0, 0), head=(-10, 0, 0), **M(0))))
    HU = B(AT(.4, .9, 9), body=(4, 0, 0), **M(30)); EY = B(AT(1.5, 1.5, 6), body=(-4, 0, 0), root_pos=(0, 0, -4), head=(4, 0, 0))
    s.take('belly_roar', 'roar', (0, 0), (1.2, 15), (1.85, 22), (2.4, 36), (4.2, 56)); s.take('up_through_the_floor', [('dig', ((0, 0), (1.5, 6), (4.52, 17))), ('emerge', ((.7, 21), (3.6, 28), (4.6, 36), (6.64, 48)))])
    add(r, combo('wide_swat', SW('r', 20, 18, -4, 34, -4, 8, 40), SW('l', 20, 18, -4, 34, -4, 8, 40, **M(26))),
        combo('it_sees_you', (B(body=(6, 0, 0), head=(10, 0, 0)), B(GLARE, body=(12, 0, 0))), (B(GLARE, head=(-14, 0, 12)), B(GLARE, body=(20, 0, 0), head=(-18, 0, 22), root_pos=(0, 0, -5))), (B(GLARE, head=(-14, 0, -12)), B(GLARE, TWO(14, 16, 10), body=(32, 0, 0), head=(-28, 0, 0), root_pos=(0, -2, -8), **M(34)))),
        combo('back_pipes', *[(B(TWO(12, 10, 8), body=(6, 0, 0), root_pos=(0, 0, 0)), B(TWO(12, 6, 12), body=(30 + 4 * i, 0, 5 * q), head=(-10, 0, -6 * q), root_pos=(0, -3 - i, -2), **M(16))) for i, q in enumerate(alt(4))]),
        combo('two_fists', (B(RT(-10, 50, 4), body=(-8, 14, 0)), B(RT(-3, 8, 22), body=(30, -10, 0), root_pos=(0, -2, -3), head=(-18, 0, 0))), (B(LT(10, 50, 4), body=(-8, -14, 0)), B(LT(3, 8, 22), body=(30, 10, 0), root_pos=(0, -2, -3), head=(-18, 0, 0))), (UP, SM)),
        combo('shoulder_first', *[(B({'@rl': (0, 4, -5 * q), '@ll': (0, 0, 5 * q)}, RT(4, 24, 16), body=(24, -40, 0), head=(0, 34, 0)), B({'@rl': (0, 0, 5 * q), '@ll': (0, 4, -5 * q)}, RT(4, 24, 16), body=(30, -46, 4 * q), head=(-6, 40, 0), root_pos=(0, -1, -5), **M(20))) for q in alt(4)]),
        bind('belly_teeth', B(TWO(16, 28, 16), body=(-6, 0, 0), **M(40)), HU, [B(HU, AT(.4, .8, 7), body=(8, 0, 0), root_pos=(0, 0, -3), **M(0)), B(HU, AT(.4, .9, 9), body=(0, 0, 0), **M(36))], B(HU, AT(.4, .8, 6), body=(12, 0, 0), head=(26, 0, 0), root_pos=(0, 0, -4), **M(0)), B(HU, body=(-6, 0, 0), head=(16, 0, 14), **M(42))),
        bind('held_to_the_eye', B(TWO(14, 24, 18), body=(10, 0, 0)), EY, [B(EY, AT(1.5, 1.4, 3), head=(4, 0, 12)), B(EY, AT(1.5, 1.4, 4), head=(4, 0, -12), body=(0, 0, 0))], B(EY, AT(1.4, 1.2, 4), head=(0, 0, 0), body=(8, 0, 0), **M(36)), B(EY, head=(2, 0, 20))),
        seq('one_eye_open', (4, B(TWO(6, 34, 12), body=(8, 0, 0), head=(20, 0, 0))), (8, B(TWO(5, 40, 14), body=(10, 0, 0), head=(16, 0, 0)), 1), (24, B(TWO(5, 40, 14), body=(10, 0, 0), head=(16, 0, 10))), (33, B(TWO(20, 34, 4), GLARE, body=(30, 0, 0), head=(-26, 0, 0), root_pos=(0, -1, -8), **M(40)), 1), *shake(33, B(TWO(20, 34, 4), GLARE, body=(30, 0, 0), head=(-26, 0, 0), root_pos=(0, -1, -8), **M(40)), 7, a=6)),
        maul('bitten_at_the_waist', B(TWO(16, 28, 16), body=(-6, 0, 0), **M(40)), HU, (B(HU, AT(.4, 1, 9), **M(44)), B(HU, AT(.4, .7, 7), body=(8, 0, 0), root_pos=(0, 0, -3), **M(0))), (B(HU, **M(20)), B(HU, AT(.4, .7, 7), body=(8, 0, 6), root_pos=(0, 0, -4), **M(0))), (B(HU, AT(.8, .9, 6, 8), **M(42)), B(HU, AT(.1, 1, 6, 8), body=(20, 0, 0), root_pos=(0, 0, -4), **M(0))), (B(HU, AT(.4, .9, 9), body=(-8, 0, 0), **M(48)), B(HU, AT(.9, 1.1, 7, 10), body=(-12, 0, 0), head=(-10, 0, 0), root_pos=(0, 0, 2), **M(0)))),
        hits('slow_blink', (B(body=(0, 0, 0)), B(TWO(5, 40, 12), body=(12, 0, 0), head=(22, 0, 0))), (B(TWO(5, 40, 12), body=(12, 0, 0), head=(22, 0, 0)), B(TWO(18, 26, 6), GLARE, head=(-16, 0, 0))), (UP, B(SM, **M(30)))),
        hits('the_pupil_follows', *[(B(GLARE, body=(8, 0, 0), head=(-6, 30 * q, 0)), B(GLARE, body=(14 + 5 * i, 0, 0), head=(-12, -36 * q, 8 * q), root_pos=(0, 0, -2 * i))) for i, q in enumerate(alt(3))], (UP, SM)))
    LIFE['omineye'] = lambda: three([(10, B(head=(0, 50, 0))), (22, B(head=(0, 54, 10))), (26, B(head=(0, -50, 0)), 1), (38, B(head=(0, -54, -10))), (46, B(GLARE, **M(24)))],
        [(8, B(TWO(10, 4, 18), body=(34, 0, 0), head=(0, 0, 0), root_pos=(0, -3, 0))), (18, B(TWO(10, 4, 18), body=(36, 0, 0), head=(6, 0, 24), root_pos=(0, -3, 0))), (24, BIGE, 1), (36, B(BIGE, head=(6, 0, 10), **M(40)))],
        [(4, B(TWO(5, 40, 10), body=(14, 0, 0), head=(20, 0, 0))), (12, B(TWO(8, 5, 18), body=(30, 0, 0), root_pos=(0, -7, 0), head=(16, 0, 10)), 1), (17, B(TWO(8, 4, 18), body=(34, 0, 0), root_pos=(0, -8, 0), head=(10, 0, -14))), (25, ONF(9, ra=(-174, 0, 10), la=(-174, 0, -10), head=(-20, 0, 0), **M(30)), 1)])
    s.done()

def obfuscated(Rig):
    s = D(Rig, 'obfuscated', '', dict(idle='idle', walk='walk', run='run'), heads=dict(h=['head'])); r = s.r
    crawl(s, 16, 80, -66, 24, 9, 8, L=.8)
    HARK = B(body=(10, 0, 10), head=(6, 24, 34), root_pos=(0, 0, -2)); SCR = B(TWO(20, 44, 4), body=(-14, 0, 0), head=(-34, 0, 0)); JIT = lambda q: dict(body=(4, 0, 6 * q), head=(0, 0, -30 * q))
    once(r, 'appear', 1.3, (0, B({'@fly': 1}, root_pos=(0, -50, 0))), (.3, B({'@fly': 1}, TWO(7, 5, 12), root_pos=(0, -40, 0))), (.6, B(TWO(9, 1, 18), root_pos=(0, -10, 0), body=(50, 0, 0), head=(-20, 0, 40)), 1), (.9, B(HARK, root_pos=(0, -3, 0))), (1.1, B(HARK, head=(6, -24, -34)), 1))
    once(r, 'vanish', 1.0, (.2, B(TWO(4, 40, 9), body=(6, 0, 0), head=(10, 0, 0))), (.5, B(TWO(4, 40, 9), body=(8, 0, 0), head=(14, 0, 16))), (1.0, B({'@fly': 1}, A(-150, -10), root_pos=(0, -54, 0), head=(20, 0, 30)), 1), hold=True)
    once(r, 'omen', 1.5, (.35, HARK), (.7, HARK), (.76, B(HARK, body=(10, 0, -10), head=(6, -24, -34)), 1), (1.1, B(HARK, body=(10, 0, -10), head=(6, -24, -36))), (1.18, B(body=(14, 0, 0), head=(-8, 0, 0)), 1), (1.35, B(body=(14, 0, 0), head=(-8, 0, 0))))
    s.take('startled', 'screech', (.1, 0), (.34, 3), (2.0, 24), (2.4, 30), L=30)
    once(r, 'annihilate', 2.2, (.3, HARK), (.6, B(TWO(6, 38, 22), body=(8, 0, 0)), 1), (1.0, B(TWO(4, 38, 24), body=(14, 0, 0), head=(6, 0, 24))), *[(1.1 + i * .1, B(TWO(4 + i, 38, 23), body=(14, 0, 0), head=(6, 0, 24 * (-1) ** i))) for i in range(5)], (1.65, B(TWO(18, 30, 18), body=(20, 0, 0), head=(-30, 0, 0), root_pos=(0, -2, -4)), 1), (1.9, B(TWO(18, 28, 16), body=(18, 0, 0), head=(-10, 0, 30), root_pos=(0, -2, -4))))
    MO = B(AT(.5, .9, 3, 12), body=(12, 0, 0), root_pos=(0, 0, 0), head=(6, 0, 0)); EA = B(AT(.6, 1.3, 6), body=(28, 10, 10), head=(4, 40, 24), root_pos=(0, -1, -4)); TH = B(AT(.6, 1.3, 4, 10), body=(10, 0, 0), root_pos=(0, 0, -2))
    s.take('blind_screech', 'screech', (0, 0), (.34, 10), (1.2, 26), (2.0, 38), (2.4, 48))
    add(r, combo('comb_fingers', SW('r', 22, 30, 2, 50, 0, 14, 30), SW('l', 22, 30, 2, 50, 0, 14, 30), (B(TWO(14, 54, 6), body=(-8, 0, 0), head=(0, 0, 20)), B(TWO(3, 14, 28), body=(30, 0, 0), head=(-10, 0, -20), root_pos=(0, -2, -4)))),
        combo('whoever_moves', (B(HARK, head=(0, 10, 10)), HARK), (B(HARK, head=(0, 0, 0)), mr(HARK)), (B(RT(-14, 52, -4), body=(-6, 34, 0), head=(0, -20, 0)), B(RT(3, 20, 32), body=(26, -34, 0), head=(-10, 30, 0), root_pos=(0, -1, -6)))),
        combo('out_of_focus', *[(B(TWO(7, 12, 8), JIT(-q)), B(B(RT(0, 26, 28)) if q > 0 else LT(0, 26, 28), JIT(q), body=(14, -20 * q, 6 * q), root_pos=(2 * q, 0, -3))) for q in alt(3)], (B(TWO(16, 40, 4), JIT(1)), B(TWO(2, 24, 30), body=(20, 0, 0), head=(-6, 0, 40), root_pos=(0, 0, -5)))),
        combo('your_name_is_gone', (B(RT(-8, 36, 16), body=(0, 0, 0)), B(RT(-2, 38, 24), body=(8, 0, 0), head=(4, 0, 12))), (B(RT(2, 38, 26), body=(8, -10, 0)), B(RT(-12, 36, 22), body=(8, 12, 0), head=(4, 0, -12))), (B(TWO(8, 40, 20), body=(4, 0, 0)), B(TWO(1, 36, 14), body=(16, 0, 0), head=(24, 0, 0)))),
        combo('hollow_chest', *[(B(TWO(5, 26, 18), body=(6, 0, 0)), B(TWO(18, 28, 8), body=(-12, 0, 0), head=(-16, 0, 14 * q), root_pos=(0, 0, 1))) for q in alt(2)], (B(TWO(20, 30, 10), body=(-14, 0, 0), head=(-20, 0, 0)), B(TWO(0, 24, 20), body=(26, 0, 0), head=(-6, 0, 0), root_pos=(0, -1, -5)))),
        combo('tapping_closer', *[(B(RT(-8, 30, 14) if q > 0 else LT(8, 30, 14), body=(6, 0, 0)), B(RT(-5, 6, 24) if q > 0 else LT(5, 6, 24), body=(24, 0, 6 * q), head=(-6, 0, -28 * q), root_pos=(0, -3, -2))) for q in alt(3)], (B(TWO(14, 48, 6), body=(-6, 0, 0)), B(TWO(3, 20, 30), body=(26, 0, 0), head=(-12, 0, 0), root_pos=(0, -1, -6)))),
        bind('fingers_over_mouth', B(TWO(12, 40, 20), body=(2, 0, 0)), MO, [B(MO, AT(.5, .8, 2, 10), body=(16, 0, 0), head=(8, 0, 18)), B(MO, AT(.5, .8, 2, 13), body=(10, 0, 0), head=(8, 0, -18))], B(MO, body=(20, 0, 0), head=(10, 0, 30)), B(MO, AT(.5, .9, 1, 8), body=(26, 0, 0), head=(0, 0, 0), root_pos=(0, 0, 0))),
        bind('ear_to_your_heart', B(TWO(14, 34, 24), body=(6, 0, 0)), EA, [B(EA, body=(30, 10, 10), head=(4, 40, 28)), B(EA, body=(27, 10, 10), head=(4, 40, 20))], B(EA, body=(32, 12, 12), head=(4, 44, 30)), B(AT(.6, 1.3, 3), body=(20, 0, 0), head=(-10, 0, 0), root_pos=(0, 0, -5))),
        seq('no_eyes_needed', (4, B(TWO(4, 42, 9), body=(8, 0, 0), head=(14, 0, 0))), (8, B(HARK, head=(6, 24, 40)), 1), (22, B(HARK, head=(6, 24, 44))), (24, B(HARK, head=(6, -24, -40)), 1), (28, B(HARK, head=(6, -24, -40))), (31, B(TWO(20, 40, 8), body=(30, 0, 0), head=(-26, 0, 0), root_pos=(0, -2, -6)), 1), *shake(31, B(TWO(20, 40, 8), body=(30, 0, 0), head=(-26, 0, 0), root_pos=(0, -2, -6)), 8, a=14)),
        maul('where_the_sound_comes_from', B(TWO(12, 42, 24), body=(4, 0, 0)), TH, (B(TH, head=(4, 30, 24)), B(TH, RT(-1, 36, 25), head=(6, 34, 34))), (B(TH, RT(-3, 40, 25)), B(TH, RT(0, 35, 24), body=(16, 0, 0), head=(8, 0, 0))), (B(TH, RT(0, 34, 26), body=(18, -8, 0)), B(TH, RT(-16, 44, 4), LT(2, 34, 26), body=(-8, 30, 0), head=(-10, -20, 20)))),
        hits('heard_you_swing', (B(body=(0, 0, 0)), B(HARK, body=(-14, 0, 16), root_pos=(-3, 0, 3))), (B(LT(14, 48, 0), body=(-4, -28, 0)), B(LT(0, 26, 30), body=(18, 26, 0), root_pos=(0, 0, -4), head=(0, -20, -24))), (B(TWO(14, 52, 4), body=(-8, 0, 0)), B(TWO(3, 16, 28), body=(30, 0, 0), root_pos=(0, -2, -4), head=(-10, 0, 30)))),
        hits('your_heart_is_loud', *[(B(HARK if q > 0 else mr(HARK), head=(6, 0, 0)), B(HARK if q > 0 else mr(HARK), body=(14 + 5 * i, 0, 10 * q), root_pos=(0, -i, -2 - 2 * i))) for i, q in enumerate(alt(3))], (B(RT(-10, 50, 8), LT(4, 36, 24), body=(-4, 20, 0)), B(RT(1, 22, 28), LT(3, 36, 24), body=(24, -20, 0), head=(6, 10, 10), root_pos=(0, -1, -4)))))
    LIFE['obfuscated'] = lambda: three([(8, HARK), (20, HARK), (22, mr(HARK), 1), (34, mr(HARK)), (40, B(TWO(5, 34, 16), body=(8, 0, 0), head=(20, 0, 0))), (46, B(TWO(5, 32, 17), body=(8, 0, 0), head=(20, 0, 10)))],
        [(8, B(TWO(8, 4, 24), body=(46, 0, 0), head=(-10, 40, 20), root_pos=(0, -6, 0))), (22, B(TWO(8, 4, 24), body=(48, 0, 0), head=(-10, 44, 26), root_pos=(0, -6, 0))), (27, SCR, 1), (36, B(SCR, head=(-34, 0, 12)))],
        [(4, B(TWO(5, 44, 6), body=(-10, 0, 0), head=(-20, 0, 0))), (10, B(TWO(4, 42, 10), body=(20, 0, 0), head=(26, 0, 0), root_pos=(0, -4, 0))), (17, B(TWO(8, 2, 22), body=(54, 0, 0), head=(10, 0, 30), root_pos=(0, -14, 0)), 1), (26, B({'@fly': 1}, A(-70, 0, 20), root=(0, 0, 86), root_pos=(0, 4, 0), body=(40, 0, 0), head=(20, 0, 20), rl=(-60, 0, 0), ll=(-50, 0, 0)), 1)])
    s.done()

def void_stalker(Rig):
    RB_ = lambda a: dict(rib_r=(0, -a, 0), rib_l=(0, a, 0))   # 肋骨を開く
    s = D(Rig, 'void_stalker', 'animation.stalker_', dict(idle='idle', walk='walk', run='aggressive', crawl='crouchFast'), heads=dict(h=['neck', 'head'])); r = s.r
    s.take('appear', 'digOut', (0, 0), (1.1, 11), (2.4, 19), (3.92, 26), L=26); s.take('vanish', 'hide', (0, 0), (1.0, 8), (1.75, 20), L=20)
    LOW = B(TWO(9, 6, 24), body=(20, 0, 0), hip=(10, 0, 0), neck=(-14, 0, 0), head=(-10, 0, 0), root_pos=(0, -9, 0)); TALL = B(TWO(20, 50, 12), body=(-14, 0, 0), neck=(-10, 0, 0), head=(6, 0, 0), **RB_(30)); RAKE = lambda q: SW('r' if q > 0 else 'l', 20, 32, 2, 66, 6, 14, 26)
    once(r, 'omen', 1.5, (.5, B(LOW, head=(-10, 0, 24))), (1.0, B(LOW, head=(-10, 0, 28))), (1.08, B(LOW, head=(-10, 0, -22)), 1), (1.3, B(LOW, head=(-10, 0, -24), **RB_(20))))
    once(r, 'startled', 1.5, (.1, TALL, 1), *[(.2 + i * .1, B(TALL, head=(6, 0, 10 * (-1) ** i), **RB_(24 + 12 * (i % 2)))) for i in range(8)], (1.2, LOW, 1))
    HG = B(AT(1.2, 1.8, 3), body=(-6, 0, 0), neck=(6, 0, 0), head=(6, 0, 0)); RI = B(AT(1, .8, 8, 4), body=(-4, 0, 0), neck=(14, 0, 0), head=(20, 0, 0), **RB_(50))
    once(r, 'annihilate', 2.2, (.3, B(TWO(10, 28, 32), body=(16, 0, 0))), (.6, B(HG, neck=(10, 0, 0)), 1), *[(.75 + i * .13, B(HG, AT(1.2, 1.7 - .1 * i, 3), neck=(12, 0, 0), head=(8, 0, 12 * (-1) ** i), **RB_(8 * i))) for i in range(6)], (1.65, B(RI, **RB_(4)), 1), (1.9, B(RI, neck=(24, 0, 0), **RB_(0))))
    s.take('dig_you_out', 'digOut', (.2, 14), (1.1, 28), (2.4, 38), (3.92, 48), over=None)
    dg = s.r.an.pop('dig_you_out'); add(r, seq('dig_you_out', (6, B(LOW, TWO(8, 1, 28))), (10, B({'@fly': 1}, TWO(8, 1, 28), root_pos=(0, -30, 0), body=(40, 0, 0), head=(10, 0, 0))), (14, B({'@fly': 1}, A(-150), root_pos=(0, -80, 0)), 1), (22, B({'@fly': 1}, A(-150), root_pos=(0, -80, 0))), (28, B(TWO(8, 66, 12), body=(-8, 0, 0), root_pos=(0, 3, -4), neck=(-10, 0, 0), head=(-10, 0, 0), **RB_(30)), 1), (34, B(TWO(10, 60, 16), body=(-6, 0, 0), neck=(6, 0, 0), head=(6, 0, 0), **RB_(20)))))
    add(r, combo('scythe_claw', RAKE(1), RAKE(-1), (B(TWO(14, 72, 6), body=(-12, 0, 0), head=(-6, 0, 0)), B(TWO(4, 8, 32), body=(36, 0, 0), hip=(8, 0, 0), neck=(-16, 0, 0), head=(-12, 0, 0), root_pos=(0, -6, -4)))),
        combo('call_of_the_void', *[(B(TWO(16, 40, 26), body=(4, 0, 0), **RB_(10)), B(TWO(8, 36, 12), body=(-10, 0, 0), neck=(-8, 0, 0), head=(-4, 0, 12 * q), **RB_(36))) for q in alt(3)], (B(TWO(20, 50, 10), body=(-14, 0, 0), **RB_(50)), B(TWO(3, 24, 32), body=(26, 0, 0), neck=(-6, 0, 0), root_pos=(0, -3, -6), **RB_(0)))),
        combo('put_out_the_light', (B(RT(-10, 50, 26), body=(0, 0, 0)), B(RT(-8, 40, 30), body=(10, 0, 0), head=(10, 0, 10))), (B(LT(10, 50, 26), body=(0, 0, 0)), B(TWO(8, 40, 30), body=(10, 0, 0), head=(10, 0, -10))), (B(TWO(8, 34, 16), body=(24, 0, 0), head=(26, 0, 0), root_pos=(0, -5, 0)), B(TWO(24, 44, 8), body=(-12, 0, 0), neck=(-6, 0, 0), head=(0, 0, 0), **RB_(40)))),
        combo('faster_than_light', *[(B({'@rl': (0, 8, 14 * q), '@ll': (0, 0, -14 * q)}, TWO(10, 26, 4), body=(30, 0, 0), neck=(-14, 0, 0), head=(-14, 0, 0), root_pos=(0, -5, 0)), B({'@rl': (0, 0, -14 * q), '@ll': (0, 8, 14 * q)}, RT(-4, 24, 34) if q > 0 else LT(4, 24, 34), body=(34, -14 * q, 0), neck=(-16, 0, 0), head=(-14, 10 * q, 0), root_pos=(0, -6, -5))) for q in alt(4)], (B(TWO(16, 60, 4), body=(-6, 0, 0)), B(TWO(3, 18, 34), body=(32, 0, 0), neck=(-14, 0, 0), root_pos=(0, -4, -8), **RB_(20)))),
        combo('souls_in_my_ribs', *[(B(RT(-6, 34, 36) if q > 0 else LT(6, 34, 36), body=(14, 0, 0), **RB_(16)), B(RT(-3, 44, 14) if q > 0 else LT(3, 44, 14), body=(-4, 10 * q, 0), head=(14, 0, -8 * q), **RB_(44))) for q in alt(4)]),
        combo('over_the_wall', (B(LOW, root_pos=(0, -14, 2)), B({'@fly': 1}, TWO(10, 90, 14), root_pos=(0, 16, -4), body=(-6, 0, 0), rl=(-30, 0, 0), ll=(20, 0, 0), rs=(50, 0, 0), ls=(60, 0, 0))), (B({'@fly': 1}, TWO(12, 90, 6), root_pos=(0, 18, -4), body=(-14, 0, 0), rl=(-60, 0, 0), ll=(-50, 0, 0), rs=(70, 0, 0), ls=(70, 0, 0)), B(TWO(10, 1, 30), body=(38, 0, 0), hip=(10, 0, 0), neck=(-24, 0, 0), head=(-14, 0, 0), root_pos=(0, -13, -4)))),
        bind('hung_on_the_claw', B(RT(-6, 18, 34), body=(16, -16, 0)), HG, [B(HG, AT(1.35, 1.7, 2), body=(-10, 0, 0), head=(6, 0, 12)), B(HG, AT(1.1, 1.8, 3), body=(-2, 0, 0), head=(6, 0, -12))], B(HG, neck=(22, 0, 0), head=(6, 0, 16)), B(HG, neck=(30, 0, 0), head=(-6, 0, 0), **RB_(30))),
        bind('closing_ribs', B(TWO(18, 40, 26), body=(-4, 0, 0), **RB_(60)), RI, [B(RI, AT(1, .7, 7, 4), **RB_(6)), B(RI, **RB_(40))], B(RI, neck=(24, 0, 0), head=(26, 0, 12), **RB_(10)), B(RI, neck=(34, 0, 0), head=(20, 0, 0), **RB_(0))),
        seq('two_white_eyes', (4, B(LOW, root_pos=(0, -14, 2))), (8, B(LOW, root_pos=(0, -12, 2)), 1), (24, B(LOW, root_pos=(0, -12, 2), head=(-10, 0, 26))), (32, B(TWO(18, 44, 18), body=(20, 0, 0), neck=(10, 0, 0), head=(-14, 0, 0), root_pos=(0, 0, -8), **RB_(44)), 1), *shake(32, B(TWO(18, 44, 18), body=(20, 0, 0), neck=(10, 0, 0), head=(-14, 0, 0), root_pos=(0, 0, -8), **RB_(44)), 7)),
        maul('harvest_of_souls', B(RT(-6, 18, 34), body=(16, -16, 0)), HG, (B(HG, RT(-14, 50, 10), body=(-6, 24, 0)), B(HG, RT(-1, 36, 34), LT(4, 44, 32), body=(4, -14, 0))), (B(HG, RT(-1, 36, 34), **RB_(20)), B(HG, RT(-2, 46, 16), LT(4, 42, 32), body=(-8, 10, 0), head=(16, 0, 0), **RB_(44))), (B(HG, RT(-4, 46, 32), body=(4, 0, 0)), B(HG, RT(-24, 40, 12), LT(4, 42, 32), body=(-6, 34, 0), head=(0, -20, 0))), (B(HG, RT(-2, 38, 34)), B(HG, RT(-2, 50, 14), LT(4, 42, 32), body=(-12, 6, 0), head=(20, 0, 10), **RB_(56)))),
        hits('the_dark_closes', (B(body=(0, 0, 0)), B(TWO(5, 36, 16), body=(22, 0, 0), head=(26, 0, 0), root_pos=(0, -6, 2))), (B(RAKE(1)[0]), B(RAKE(1)[1])), (B(TWO(22, 60, 4), body=(-12, 0, 0), **RB_(50)), B(TWO(2, 22, 30), body=(24, 0, 0), root_pos=(0, -2, -6), **RB_(0)))),
        hits('run_for_the_light', *[(B({'@rl': (0, 6, 8 * q)}, LOW), B({'@ll': (0, 0, 8 * q)}, LOW, head=(-10, 0, 18 * q), root_pos=(0, -7, -4))) for q in alt(3)], (B(TWO(14, 70, 6), body=(-10, 0, 0)), B(TWO(3, 16, 32), body=(34, 0, 0), neck=(-12, 0, 0), root_pos=(0, -5, -6), **RB_(30)))))
    LIFE['void_stalker'] = lambda: three([(10, B(TWO(10, 20, 24), body=(6, 0, 0), head=(20, 0, 0))), (22, B(RT(-3, 44, 18), body=(0, 0, 0), head=(16, 0, 14))), (32, B(RT(-3, 42, 20), body=(0, 0, 0), head=(16, 0, 20), **RB_(24))), (40, B(head=(-6, 40, 0), neck=(-6, 0, 0)))],
        [(9, B(TWO(8, 4, 28), body=(30, 0, 0), neck=(10, 0, 0), head=(6, 0, 0), root_pos=(0, -12, 0))), (17, B(TWO(6, 40, 16), body=(-4, 0, 0), head=(16, 0, 0), **RB_(50))), (22, B(TWO(6, 40, 14), body=(-6, 0, 0), head=(10, 0, 0), **RB_(0)), 1), (34, B(TALL, head=(-10, 0, 10)))],
        [(5, B(TWO(14, 50, 14), body=(-14, 0, 0), head=(-20, 0, 0), **RB_(40))), (13, B(TWO(8, 6, 26), body=(26, 0, 0), root_pos=(0, -14, 0), head=(20, 0, 0), **RB_(20)), 1), (19, B(TWO(8, 4, 30), body=(34, 0, 0), root_pos=(0, -16, 0), neck=(20, 0, 0), head=(20, 0, 20))), (27, B({'@fly': 1}, A(-150), root=(60, 0, 0), root_pos=(0, -60, -10), head=(-10, 0, 0), **RB_(50)), 1)])
    s.done()

def soul_weaver(Rig):
    s = D(Rig, 'soul_weaver', 'animation.fallenWeaver_', dict(idle='idle', walk='walk', run='aggressive', crawl=('run', 1.6)), heads=dict(h=['neck', 'neck1', 'neck2', 'head'])); r = s.r; r.an['crawl']['bones']['j_root'] = {'position': [0, -28, 0]}   # 天井が低ければ、半ば地面に沈んで這う
    RD = lambda q, a=40: dict(s0=(14 * q, 0, 0), s1=(-14 * q, 0, 0), a0=(-a - 30 * q, 0, 0), a1=(-a + 30 * q, 0, 0), a2=(-a + 30 * q, 0, 0), a3=(-a - 30 * q, 0, 0)); JW = lambda a: dict(ext_r=(0, -a, 0), ext_l=(0, a, 0))   # 背の骸骨のもがきと、左右に開く顎
    REAR = B(TWO(30, 66, 30), body=(-24, 0, 0), neck=(-16, 0, 0), neck1=(-10, 0, 0), **RD(1, 90)); SLAM = B(TWO(14, 1, 46), body=(16, 0, 0), root_pos=(0, -6, -4), neck=(-6, 0, 0), **RD(-1))
    once(r, 'appear', 1.3, (0, B({'@fly': 1}, root_pos=(0, -96, 0))), (.4, B({'@fly': 1}, TWO(16, 2, 44), root_pos=(0, -60, 0), body=(10, 0, 0))), (.8, B(TWO(16, 1, 46), root_pos=(0, -16, 0), body=(20, 0, 0), neck=(20, 0, 0), head=(20, 0, 0), **RD(1)), 1), (1.05, B(TWO(18, 20, 44), root_pos=(0, -4, 0), head=(-10, 0, 16), **RD(-1))), (1.18, B(head=(0, 0, 0)), 1))
    once(r, 'vanish', 1.0, (.3, B(TWO(14, 1, 44), body=(16, 0, 0), root_pos=(0, -12, 0), neck=(16, 0, 0), **RD(1))), (1.0, B({'@fly': 1}, A(-40), root_pos=(0, -100, 0), neck=(10, 0, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.35, B(neck=(-14, 0, 0), head=(6, 0, 22), **RD(1))), (.8, B(neck=(-14, 0, 0), head=(6, 0, 26), **RD(-1))), (.9, B(neck=(-14, 0, 0), head=(6, 0, -24), **RD(1)), 1), (1.3, B(neck=(-6, 0, 0), head=(0, 0, -26), **JW(16), **RD(-1))))
    once(r, 'startled', 1.5, (.1, REAR, 1), *[(.2 + i * .1, B(REAR, RD((-1) ** i, 100), head=(10, 0, 10 * (-1) ** i), **JW(20))) for i in range(8)], (1.2, SLAM, 1))
    HO = B(AT(.3, 2.2, 6), body=(4, 0, 0), neck=(6, 0, 0), **RD(0)); FL = B(DOWN(2.4, 8), {'@h': (0, 24, 42)}, body=(16, 0, 0), root_pos=(0, -7, 0), **RD(0))
    once(r, 'annihilate', 2.2, (.3, B(TWO(22, 40, 40), body=(-10, 0, 0))), (.55, HO, 1), *[(.7 + i * .15, B(HO, RD((-1) ** i, 60), {'@r': (-6 + 5 * (-1) ** i, 24, 40), '@l': (6 + 5 * (-1) ** i, 16, 40)}, neck=(8, 0, 0), head=(6, 0, 12 * (-1) ** i))) for i in range(6)], (1.7, B(HO, TWO(26, 34, 30), body=(-14, 0, 0), **JW(24), **RD(1, 100)), 1), (1.95, B(HO, TWO(26, 32, 30), body=(-12, 0, 0), **RD(-1))))
    PLL = lambda q, k=0: (B(RT(-8, 24, 50) if q > 0 else LT(8, 24, 50), RD(q), body=(6, 0, 0), neck=(4, 0, 0)), B(RT(-20, 36, 18) if q > 0 else LT(20, 36, 18), RD(-q), body=(-6, 8 * q, 0), neck=(-4, 0, 0), head=(8, 0, 10 * q)))   # 糸をたぐる
    s.take('fall', 'death', (0, 0), (.6, 5), (1.62, 12), (2.2, 19), (2.84, 24), (3.4, 30), L=30)
    add(r, combo('bone_fingers', *[(B(RT(-26, 62, 14) if q > 0 else LT(26, 62, 14), body=(-8, 16 * q, 0)), B(RT(2, 14, 42) if q > 0 else LT(-2, 14, 42), RD(q), body=(12, -16 * q, 0), root_pos=(0, -2, -5))) for q in alt(2)]),
        combo('threads_of_souls', PLL(1), PLL(-1), PLL(1), (B(TWO(8, 26, 52), body=(8, 0, 0), **RD(1)), B(TWO(24, 42, 14), body=(-16, 0, 0), neck=(-10, 0, 0), **JW(18), **RD(-1, 90)))),
        combo('ring_of_flames', (REAR, SLAM), *[(B(REAR, body=(-14, 0, 0), **RD(q, 90)), B(SLAM, body=(14 + 2 * i, 0, 5 * q), **RD(-q, 90))) for i, q in enumerate(alt(3))]),
        combo('the_riders_reach', *[(B(body=(4, 0, 0), s0=(-20, 0, 0), s1=(-20, 0, 0), a0=(40, 0, 0), a1=(40, 0, 0), a2=(40, 0, 0), a3=(40, 0, 0)), B(TWO(18, 4, 42), body=(24, 0, 0), root_pos=(0, -7, -5), neck=(16, 20 * q, 0), s0=(40, 0, 0), s1=(44, 0, 0), a0=(-120 - 20 * q, 0, 0), a1=(-120 + 20 * q, 0, 0), a2=(-110 + 20 * q, 0, 0), a3=(-110 - 20 * q, 0, 0))) for q in alt(4)]),
        combo('belly_to_the_ground', *[(B(RT(-20, 12, 56) if q > 0 else LT(20, 12, 56), RD(q), body=(18, 0, 6 * q), root_pos=(0, -14, 0), neck=(-10, 0, 0)), B(RT(-20, 1, 36) if q > 0 else LT(20, 1, 36), RD(-q), body=(20, 0, -6 * q), root_pos=(0, -16, -6), neck=(-14, 0, 0), **JW(14))) for q in alt(4)], (B(TWO(16, 2, 46), body=(26, 0, 0), root_pos=(0, -16, 0), neck=(20, 0, 0)), B(TWO(20, 50, 44), body=(-14, 0, 0), neck=(-24, 0, 0), root_pos=(0, 2, -5), **JW(24)))),
        combo('sermon_of_the_mask', (B(TWO(20, 34, 36), body=(-6, 0, 0)), B(TWO(40, 60, 16), body=(-22, 0, 0), neck=(-8, 0, 0), neck2=(14, 0, 0), head=(20, 0, 0), **RD(1, 80))), (B(TWO(40, 62, 16), body=(-22, 0, 0), neck=(-8, 0, 0), neck2=(14, 0, 0), head=(20, 0, 20)), B(TWO(42, 66, 14), body=(-24, 0, 0), neck=(-8, 0, 0), neck2=(16, 0, 0), head=(20, 0, -20), **RD(-1, 90))), (B(TWO(44, 74, 12), body=(-28, 0, 0), neck=(-14, 0, 0)), B(TWO(10, 14, 48), body=(10, 0, 0), neck=(6, 0, 0), head=(10, 0, 0), root_pos=(0, -4, -4), **JW(26), **RD(1)))),
        combo('soul_volley', *[(B(TWO(18, 24, 36), neck=(-20, 0, 0), neck1=(-14, 0, 0), head=(-20, 0, 0), body=(-6, 0, 0)), B({'@h': (6 * q, 40, 62)}, TWO(18, 20, 40), body=(8, 0, 0), root_pos=(0, 0, -3), **JW(26), **RD(q))) for q in alt(3)]),
        bind('woven_in', B(TWO(24, 40, 46), body=(-6, 0, 0), **RD(1, 80)), HO, [B(HO, {'@r': (6, 26, 40), '@l': (-6, 14, 40)}, RD(1), head=(8, 0, 12)), B(HO, {'@r': (6, 14, 40), '@l': (-6, 26, 40)}, RD(-1), head=(8, 0, -12))], B(HO, {'@h': (0, 40, 34)}, TWO(12, 26, 40), **RD(1)), B(HO, TWO(26, 24, 26), {'@h': (0, 36, 42)}, body=(-4, 0, 0), **JW(28), **RD(-1, 90))),
        bind('under_the_mask', B(REAR), FL, [B(FL, {'@h': (0, 14, 42)}, RD(1)), B(FL, {'@h': (0, 20, 44)}, RD(-1), **JW(20))], B(FL, {'@h': (0, 12, 42)}, body=(20, 0, 0), root_pos=(0, -9, 0), **RD(1)), B(FL, {'@h': (0, 9, 42)}, body=(20, 0, 0), root_pos=(0, -9, 0), **JW(26), **RD(-1))),
        seq('red_face_in_the_dark', (4, B(TWO(10, 30, 34), neck=(-24, 0, 0), neck1=(-20, 0, 0), head=(26, 0, 0))), (8, B(TWO(10, 30, 34), neck=(-26, 0, 0), neck1=(-22, 0, 0), head=(26, 0, 18)), 1), (28, B(TWO(10, 30, 34), neck=(-28, 0, 0), neck1=(-24, 0, 0), head=(26, 0, -14))), (33, B({'@h': (0, 30, 52)}, TWO(30, 30, 38), body=(12, 0, 0), root_pos=(0, -3, -6), **JW(30), **RD(1, 90)), 1), *shake(33, B({'@h': (0, 30, 52)}, TWO(30, 30, 38), body=(12, 0, 0), root_pos=(0, -3, -6), **JW(30), **RD(1, 90)), 7)),
        maul('unravelled', B(TWO(24, 40, 46), body=(-6, 0, 0)), HO, (B(HO, {'@r': (-2, 30, 40)}), B(HO, {'@r': (-26, 44, 26)}, body=(0, 10, 0), **RD(1))), (B(HO, {'@l': (2, 16, 40)}), B(HO, {'@l': (28, 40, 24)}, body=(0, -10, 0), **RD(-1))), (B(HO, TWO(3, 24, 42)), B(HO, TWO(26, 46, 18), body=(-10, 0, 0), neck=(-4, 0, 0), **RD(1, 80))), (B(HO, {'@r': (6, 28, 40), '@l': (-6, 12, 40)}), B(HO, {'@r': (-30, 30, 30), '@l': (30, 26, 30)}, {'@h': (0, 34, 40)}, body=(-4, 0, 0), **JW(24), **RD(-1, 90)))),
        hits('bound_to_me', (B(body=(0, 0, 0)), B(RT(-14, 44, 30), body=(-10, 14, 0), head=(0, 0, 16), **RD(1))), PLL(1), PLL(-1), (B(TWO(26, 60, 26), body=(-12, 0, 0)), B(TWO(4, 16, 42), {'@h': (0, 30, 44)}, body=(12, 0, 0), root_pos=(0, -3, -5), **JW(20), **RD(1)))),
        hits('a_loose_thread', PLL(1), PLL(-1), PLL(1), PLL(-1), (B(TWO(20, 34, 36), neck=(-20, 0, 0), body=(-8, 0, 0)), B(TWO(8, 18, 40), {'@h': (0, 26, 44)}, body=(12, 0, 0), root_pos=(0, -4, -5), **JW(28), **RD(-1, 90)))))
    LIFE['soul_weaver'] = lambda: three([(10, B(RT(-6, 50, 40), LT(6, 42, 40), neck2=(14, 0, 0), head=(20, 0, 10), **RD(1))), (18, B(RT(6, 42, 40), LT(-6, 50, 40), neck2=(14, 0, 0), head=(20, 0, -10), **RD(-1))), (26, B(RT(-6, 50, 40), LT(6, 42, 40), neck2=(14, 0, 0), head=(20, 0, 10), **RD(1))), (36, B(RT(6, 42, 40), LT(-6, 50, 40), neck2=(14, 0, 0), head=(20, 0, -10), **RD(-1)))],
        [(9, B({'@h': (0, 14, 44)}, TWO(10, 4, 44), body=(16, 0, 0), root_pos=(0, -7, 0))), (18, B({'@h': (0, 12, 44)}, TWO(16, 26, 30), body=(16, 0, 0), root_pos=(0, -7, 0), **JW(20))), (25, REAR, 1), (36, B(REAR, RD(-1, 100), head=(0, 0, 14)))], [(28, SLAM)])[:2]
    s.done()

def masked_hunter(Rig):
    s = D(Rig, 'masked_hunter', 'animation.hunterTrue_', dict(idle='idle', walk='walk', run='aggressive'), heads=dict(h=['neck', 'head'])); r = s.r
    loop(r, 'crawl', 1.1, *[B(RT(-13, 1 + (6 if q < 0 else 0), 34 + 8 * q), LT(13, 1 + (6 if q > 0 else 0), 34 - 8 * q), {'@rl': (-6, 0, -8 * q), '@ll': (6, 0, 8 * q)}, root_pos=(0, -18, 0), body=(36, 4 * q, 0), neck=(-22, 0, 0), head=(-14, 0, 0)) for q in (1, .2, -1, -.2)])
    LOW = B(TWO(14, 1, 26), body=(22, 0, 0), root_pos=(0, -8, 0), neck=(-20, 0, 0), head=(-10, 0, 0)); TALL = B(TWO(20, 60, 24), body=(-26, 0, 0), chest=(-12, 0, 0), neck=(-6, 0, 0), head=(20, 0, 0))
    s.add('appear', 1.3, [(f[0] / 20, {K(k): v for k, v in f[1].items()}, *(['easeInQuad'] if len(f) > 2 else [])) for f in [(0, B({'@fly': 1}, root_pos=(0, 74, 0), body=(30, 0, 0))), (9, B({'@fly': 1}, root_pos=(0, 2, 0), body=(10, 0, 0)), 1), (12, B(TWO(14, 1, 26), body=(26, 0, 0), root_pos=(0, -11, 0), head=(20, 0, 0)), 1), (18, B(TWO(14, 1, 26), body=(24, 0, 0), root_pos=(0, -10, 0), neck=(-20, 0, 0), head=(-10, 0, 22))), (26, dict(head=(0, 0, 0)))]])
    once(r, 'vanish', 1.0, (.3, B(LOW, root_pos=(0, -12, 0), head=(0, 0, 20))), (1.0, B({'@fly': 1}, A(-110), root_pos=(0, 96, -14), body=(-20, 0, 0), rl=(20, 0, 0), ll=(40, 0, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.4, B(TALL, TWO(12, 30, 16))), (.8, B(TALL, TWO(12, 30, 16), head=(20, 0, 24))), (.88, B(TALL, TWO(12, 30, 16), head=(20, 0, -24)), 1), (1.3, B(TALL, TWO(12, 30, 16), head=(24, 0, -26))))
    once(r, 'startled', 1.5, (.1, TALL, 1), *[(.2 + i * .1, B(TALL, head=(10, 0, 12 * (-1) ** i))) for i in range(8)], (1.2, LOW, 1))
    HO = B(AT(1, 2.2, 4), body=(4, 0, 0), neck=(4, 0, 0)); FL = B(DOWN(1.6, 6), {'@h': (0, 24, 30)}, body=(26, 0, 0), root_pos=(0, -9, 0)); CUT = lambda x, dz, **o: B(FL, {'@r': (x, 8, 30 + dz)}, **o)
    once(r, 'annihilate', 2.2, (.3, B(TWO(16, 40, 40), body=(0, 0, 0))), (.55, HO, 1), (.9, B(HO, head=(10, 0, 20))), *[(1.05 + i * .13, B(HO, {'@r': (-3 + 3 * (-1) ** i, 34 - 4 * i, 40)}, body=(8, 0, 0))) for i in range(4)], (1.65, B({'@h': (0, 26, 40)}, TWO(18, 20, 36), body=(16, 0, 0), root_pos=(0, -3, -3)), 1), (1.9, B(TALL, TWO(18, 44, 24))))
    HK = lambda q: (B(RT(-24, 60, 10) if q > 0 else LT(24, 60, 10), body=(-10, 18 * q, 0)), B(RT(3, 14, 36) if q > 0 else LT(-3, 14, 36), body=(14, -18 * q, 0), root_pos=(0, -2, -5), neck=(-8, 0, 0)))
    TH = lambda q: (B(RT(-14, 58, 4) if q > 0 else LT(14, 58, 4), body=(-10, 14 * q, 0)), B(RT(-4, 34, 46) if q > 0 else LT(4, 34, 46), body=(8, -14 * q, 0), root_pos=(0, 0, -3)))
    add(r, combo('hooked_hands', HK(1), HK(-1), (B(TWO(20, 64, 14), body=(-16, 0, 0)), B(TWO(4, 10, 36), body=(22, 0, 0), root_pos=(0, -5, -5), neck=(-14, 0, 0)))),
        combo('step_on_it', (B(LOW, RT(-6, 8, 36)), B(LOW, RT(-6, 1, 40), body=(28, 0, 0), root_pos=(0, -10, 0))), (B(LOW, TWO(16, 14, 34)), B(LOW, TWO(2, 10, 36), head=(-10, 0, 16))), HK(1)),
        combo('throwing_knives', TH(1), TH(-1), TH(1), TH(-1)),
        combo('spike_garden', *[(B(RT(-12, 50, 26) if q > 0 else LT(12, 50, 26), body=(-6, 0, 0)), B(RT(-8, 1, 32 + 3 * i) if q > 0 else LT(8, 1, 32 + 3 * i), body=(24, 0, 0), root_pos=(0, -8, -2 - i), neck=(-16, 0, 0))) for i, q in enumerate(alt(4))], (TALL, B(TWO(9, 1, 44), body=(30, 0, 0), root_pos=(0, -10, -6), neck=(-22, 0, 0)))),
        combo('scream_of_the_prey', (B(LOW, neck=(10, 0, 0), head=(20, 0, 0)), B(TWO(18, 20, 4), body=(-22, 0, 0), chest=(-14, 0, 0), neck=(-24, 0, 0), head=(-34, 0, 0))), *[(B(TWO(18, 20, 4), body=(-20, 0, 0), neck=(-20, 0, 0), head=(-30, 0, 8 * q)), B(TWO(22, 26, 2), body=(-26, 0, 0), chest=(-14, 0, 0), neck=(-24, 0, 0), head=(-34, 0, 14 * q))) for q in alt(2)]),
        combo('single_antler', *[(B(LOW, neck=(14, 0, 0), head=(24, 24 * q, 0)), B(LOW, neck=(16, 10 * q, 0), head=(10, -20 * q, 20 * q), root_pos=(0, -9, -7))) for q in alt(2)], (B(LOW, {'@h': (0, 12, 32)}, root_pos=(0, -12, 2)), B(TWO(16, 30, 30), body=(-20, 0, 0), neck=(-20, 0, 0), head=(-34, 0, 20), root_pos=(0, 0, -6)))),
        combo('tree_to_tree', *[(B({'@fly': 1}, A(-60), root_pos=(-10 * q, 10, 4), body=(10, 0, 10 * q), rl=(30, 0, 0), ll=(30, 0, 0)), B(RT(2, 18, 38) if q > 0 else LT(-2, 18, 38), body=(18, -16 * q, 0), root_pos=(0, -7, -5), neck=(-10, 0, 0))) for q in alt(3)], (B({'@fly': 1}, A(-80), root_pos=(0, 14, 4), body=(-10, 0, 0), rl=(30, 0, 0), ll=(40, 0, 0)), B(TWO(5, 14, 38), body=(26, 0, 0), root_pos=(0, -9, -6), neck=(-18, 0, 0)))),
        bind('dragged_to_the_cabin', B(LOW, RT(-6, 14, 38)), B(RT(-3, 6, 32), LT(14, 14, 10), body=(16, -14, 0), root_pos=(0, -5, 0)), [B(RT(-3, 9, 28), LT(16, 16, 4), {'@rl': (0, 0, -8)}, body=(4, -26, 0), root_pos=(0, -3, 3), neck=(0, 30, 0), head=(0, 20, 0)), B(RT(-3, 6, 34), LT(16, 12, 8), {'@ll': (0, 0, -8)}, body=(16, -20, 0), root_pos=(0, -6, 0), neck=(0, 20, 0), head=(0, 20, 14))], B(FL, body=(30, 0, 0)), B(FL, {'@h': (0, 16, 30)}, body=(30, 0, 0), root_pos=(0, -11, 0))),
        bind('worth_mounting', B(TWO(16, 24, 42), body=(12, 0, 0)), HO, [B(HO, body=(0, 10, 0), neck=(4, 14, 0), head=(4, 14, 18)), B(HO, body=(0, -10, 0), neck=(4, -14, 0), head=(4, -14, -18))], B(HO, {'@h': (0, 40, 36)}, head=(0, 0, 24)), B(HO, {'@r': (-2, 44, 40), '@l': (3, 26, 40)}, body=(-8, 0, 0))),
        seq('not_a_tree', (4, B(TALL, TWO(26, 70, 0))), (8, B(TALL, TWO(28, 74, -2), head=(20, 0, 0)), 1), (28, B(TALL, TWO(28, 74, -2), head=(24, 0, 20))), (34, B({'@h': (0, 27, 44)}, TWO(22, 30, 40), body=(12, 0, 0), root_pos=(0, -4, -6)), 1), *shake(34, B({'@h': (0, 27, 44)}, TWO(22, 30, 40), body=(12, 0, 0), root_pos=(0, -4, -6)), 7)),
        maul('field_dressing', B(LOW, TWO(12, 20, 36)), FL, (CUT(-2, -9), CUT(-2, 10, body=(30, 0, 0))), (CUT(2, 6), B(FL, {'@r': (-20, 34, 14)}, body=(14, 20, 0), head=(0, 0, 14))), (B(FL, TWO(2, 8, 34)), B(FL, TWO(18, 18, 22), body=(18, 0, 0))), (CUT(3, -12, body=(30, 0, 0)), B(FL, {'@r': (-22, 42, 8)}, body=(4, 24, 0), root_pos=(0, -6, 2), head=(10, -20, 0)))),
        hits('returned_with_thanks', (B(body=(0, 0, 0)), B(RT(-4, 34, 12), body=(-8, 0, 8), head=(24, 0, 0), root_pos=(0, -2, 3))), TH(1), HK(-1)),
        hits('run_little_deer', *[(B(LOW, body=(26, 0, 0)), B(LOW, RT(-14, 1, 36) if q > 0 else LT(14, 1, 36), head=(-10, 0, 20 * q), root_pos=(0, -9 - i, -3 * i))) for i, q in enumerate(alt(3))], (B(LOW, {'@h': (0, 14, 34)}, root_pos=(0, -13, 2)), B(TWO(16, 34, 34), body=(-18, 0, 0), neck=(-20, 0, 0), head=(-30, 0, 18), root_pos=(0, 0, -6)))))
    LIFE['masked_hunter'] = lambda: three([(10, B(LOW, RT(-6, 1, 34), head=(16, 0, 0))), (20, B(LOW, RT(-4, 28, 34), head=(20, 0, 0))), (30, B(LOW, RT(-4, 28, 34), head=(20, 0, 20))), (36, B(TWO(12, 14, 16), body=(-10, 0, 0), neck=(-14, 30, 0), head=(0, 20, 0)), 1), (46, B(TWO(12, 14, 16), body=(-10, 0, 0), neck=(-14, -30, 0), head=(0, -20, 0)))],
        [(9, CUT(-2, -6)), (14, CUT(-2, 8), 1), (19, CUT(2, -6)), (26, B(RT(-6, 72, 24), body=(-16, 0, 0), chest=(-10, 0, 0), head=(-10, 0, 0)), 1), (36, B(RT(-6, 74, 24), body=(-18, 0, 0), chest=(-10, 0, 0), head=(-14, 0, 12)))],
        [(5, B(TALL, TWO(20, 40, 20), head=(-10, 0, 0))), (12, B(LOW, root_pos=(0, -14, 0), neck=(10, 0, 0), head=(20, 0, 0)), 1), (18, B(LOW, RT(-14, 1, 40), root_pos=(0, -15, 0), head=(0, 0, 24))), (26, B({'@fly': 1}, A(-60), root=(0, 0, 84), root_pos=(0, 6, 0), rl=(-20, 0, 0), ll=(10, 0, 0), head=(20, 0, 20)), 1)])
    s.done()

def false_hydra(Rig):
    s = D(Rig, 'false_hydra', 'animation.falseHydra_', dict(idle='idle'), heads=dict(h=['neck', 'neck2', 'head'], h1=['n1', 'h1'], h2=['n2', 'h2'], h3=['n3', 'h3'], h4=['n4', 'h4']), plant=('rx', 'lx')); r = s.r
    MO = lambda a, *w: {k: v for i in (w or range(5)) for k, v in ((('jaw', (a * .6, 0, 0)), ('up', (-a * .4, 0, 0))) if i == 0 else ((f'j{i}', (a * .6, 0, 0)), (f'u{i}', (-a * .4, 0, 0))))}; SWAY = lambda q, k=8: dict(neck=(0, k * q, 0), n1=(0, -k * q, 0), n2=(k * .6 * q, k * q, 0), n3=(-k * .5 * q, -k * q, 0), n4=(0, k * q, k * .5 * q), head=(0, 0, k * q), h1=(0, 0, -k * q), h3=(0, 0, k * q), chest=(0, 0, k * .3 * q))
    HD = lambda c, *t: {('@h' if i == 0 else f'@h{i}'): (c[0] + d[0], c[1] + d[1], c[2] + d[2]) for i, d in enumerate(t) if d}; ALL5 = ((0, 11, -4), (-10, 4, -3), (10, 4, -3), (8, -6, 0), (-8, -6, 0))   # 五つの口を、点 c のまわりへ(原作どおり2倍で描くので、相手は半分の大きさに見える)
    PULL = lambda q, z=50, y=1: B(RT(-27, y + (8 if q < 0 else 0), z - 12 * (q > 0)) if q else {}, LT(27, y + (8 if q > 0 else 0), z - 12 * (q < 0)), {'@rx': (0, 5 if q > 0 else 0, 8 * q), '@lx': (0, 5 if q < 0 else 0, -8 * q)})
    loop(r, 'walk', 2.0, B(PULL(1), SWAY(1), root_pos=(0, 0, -2)), B(PULL(0), SWAY(0), root_pos=(0, 2, 0), body=(2, 0, 0)), B(PULL(-1), SWAY(-1), root_pos=(0, 0, -2)), B(PULL(0), SWAY(0), root_pos=(0, 2, 0), body=(2, 0, 0)))
    loop(r, 'run', .9, B(PULL(1, 54), SWAY(1, 14), MO(20), body=(6, 0, 4), root_pos=(0, -2, -4)), B(PULL(0, 54), SWAY(0), MO(6), root_pos=(0, 5, 0)), B(PULL(-1, 54), SWAY(-1, 14), MO(20), body=(6, 0, -4), root_pos=(0, -2, -4)), B(PULL(0, 54), SWAY(0), MO(6), root_pos=(0, 5, 0)))
    loop(r, 'crawl', 1.6, *[B({'@fly': 1}, PULL(q, 50), HD((0, 18, 46), (0, 6, 0), (-20, 0, -14), (20, 0, -14), (12, -10, 0), (-12, -10, 0)), root_pos=(0, -30, 2 * q), body=(0, 0, 3 * q)) for q in (1, 0, -1, 0)])
    s.take('appear', 'out', (.2, 0), (2, 26), L=26); s.take('vanish', 'dig', (0, 0), (1.8, 20), L=20); s.take('startled', 'scream', (.1, 0), (.55, 4), (1.3, 24), (1.75, 30), L=30); s.take('fall', 'death', (.4, 0), (1.7, 12), (2.1, 20), (3, 30), L=30)
    once(r, 'omen', 1.5, (.35, B(SWAY(1, 14), n1=(0, 0, 0), head=(0, 0, 24))), (.8, B(SWAY(1, 14), head=(0, 0, 26), h1=(0, 0, 26), h2=(0, 0, 26), h3=(0, 0, 26), h4=(0, 0, 26))), (.9, B(head=(0, 0, -24), h1=(0, 0, -24), h2=(0, 0, -24), h3=(0, 0, -24), h4=(0, 0, -24)), 1), (1.3, B(head=(0, 0, -24), h1=(0, 0, -24), h2=(0, 0, -24), h3=(0, 0, -24), h4=(0, 0, -24), **MO(30))))
    C = (0, 23, 38); HO = B(AT(.5, 2.1, 5), HD(C, *ALL5), MO(14)); LO = (0, 11, 30); HL = B(TWO(14, 6, 30), HD(LO, *ALL5), MO(14)); N = [k for k in ('@h', '@h1', '@h2', '@h3', '@h4')]
    def tug(i, k=1, C=C, HO=HO):
        """i 番目の頭が、くわえたまま引きちぎる。"""
        d = ((0, 20, -10), (-18, 7, -8), (18, 7, -8), (16, -8, -6), (-16, -8, -6))[i]; return B(HO, {N[i]: tuple(a + b * (1 + k * .5) for a, b in zip(C, d))}, MO(0, i), chest=(0, (0, 6, -6, -5, 5)[i], 0))
    once(r, 'annihilate', 2.2, (.3, B(TWO(24, 40, 50), HD((0, 50, 44), *ALL5), MO(40))), (.55, HL, 1), *[(.75 + i * .16, tug(i, 1, LO, HL)) for i in range(5)], (1.7, B(HL, HD((0, 40, 40), *[tuple(2 * x for x in d) for d in ALL5]), MO(0), body=(-6, 0, 0)), 1), (1.95, B(HD((0, 44, 40), *[tuple(2 * x for x in d) for d in ALL5]), MO(10))))
    SING = B(HD((0, 52, 34), (0, 14, 0), (-20, 4, -16), (20, 4, -16), (12, -14, 0), (-12, -14, 0)), MO(40)); BIG = B(TWO(24, 22, 34), HD((0, 15, 32), *ALL5), MO(44), body=(6, 0, 0), root_pos=(0, 0, -5))
    s.take('neck_sweep', 'sweep', (0, 0), (.95, 19), (1.3, 26), (1.75, 36)); s.take('arms_from_below', 'arms', (0, 0), (.43, 10), (.8, 18), (1.1, 31), (1.5, 40)); s.take('forgotten_song', 'scream', (0, 0), (.5, 12), (1.25, 38), (1.75, 48)); s.take('five_heads_down', 'volley', (0, 0), (1.2, 17), (1.6, 25), (2.6, 38), (3.0, 49), (3.5, 58))
    s.take('skewer_arms', 'poke', (.3, 0), (1.0, 14), (1.2, 21), (1.4, 28), (1.6, 37), (2.5, 50)); s.take('thrown_boulder', 'shoot', (0, 0), (.9, 12), (1.4, 26), (1.6, 31), (2.25, 46)); s.take('where_did_it_go', [('dig', ((0, 0), (1.7, 17))), ('out', ((.5, 24), (1.75, 32), (2, 48)))])
    add(r, bind('sing_you_empty', B(TWO(20, 23, 42), SING), B(AT(.5, 2.1, 4), SING), [B(AT(.5, 2.1, 3.5), SING, SWAY(1, 0), chest=(0, 5, 0), body=(0, 0, 3), **MO(16)), B(AT(.5, 2.1, 5), SING, chest=(0, -5, 0), body=(0, 0, -3), **MO(44))], B(AT(.5, 2.1, 4), HD((0, 30, 34), *[tuple(1.5 * x for x in d) for d in ALL5]), MO(4)), B(AT(.5, 2.1, 4), HD((0, 27, 37), *ALL5), MO(44)), j='chest'),
        bind('tug_between_heads', B(HD((0, 38, 34), *[tuple(1.6 * x for x in d) for d in ALL5]), MO(44)), HO, [tug(1), tug(2), tug(4)], B(HO, HD((0, 28, 36), *[tuple(1.4 * x for x in d) for d in ALL5]), MO(30)), B(tug(0), MO(0)), j='chest'),
        seq('who_is_missing', (4, B(SWAY(0), HD((0, 30, 20), (0, 20, 0), (-20, 6, -10), (20, 6, -10), (14, -10, 0), (-14, -10, 0)))), (8, B(HD((0, 34, 24), (0, 20, 0), (-20, 6, -10), (20, 6, -10), (14, -10, 0), (-14, -10, 0)), SWAY(0)), 1), (20, B(HD((0, 34, 24), (0, 20, 0), None, (20, 6, -10), (14, -10, 0), (-14, -10, 0)), n1=(40, 0, 0), h1=(40, 0, 0))), (30, B(HD((0, 40, 26), (0, 20, 0), None, None, (14, -10, 0), (-14, -10, 0)), n1=(40, 0, 0), h1=(40, 0, 0), n2=(40, 0, 0), h2=(40, 0, 0))), (35, BIG, 1), *shake(35, BIG, 8, j='chest', a=4)),
        maul('shared_meal', B(HD((0, 38, 34), *[tuple(1.6 * x for x in d) for d in ALL5]), MO(44)), HO, *[(B(HO, MO(30, i)), tug(i, 1.4)) for i in (4, 3, 1, 2, 0)]),
        hits('you_never_hit_me', (B(chest=(0, 0, 0)), B(HD((0, 58, 20), (0, 10, 0), (-22, 0, -8), (22, 0, -8), (14, -20, 0), (-14, -20, 0)), chest=(0, 0, 4))), (B(HD((0, 60, 24), (0, 10, 0), (-22, 0, -8), (22, 0, -8), (14, -20, 0), (-14, -20, 0)), MO(10)), B(HD((0, 60, 24), (0, 10, 0), (-22, 0, -8), (22, 0, -8), (14, -20, 0), (-14, -20, 0)), MO(34), chest=(0, 0, -4))), (B(TWO(30, 60, 40), SING), B(TWO(14, 6, 58), HD((0, 14, 38), *ALL5), MO(0), body=(8, 0, 0), root_pos=(0, 0, -4)))),
        hits('there_were_more_of_us', *[(B(HD((0, 44, 40), *[tuple(1.4 * x for x in d) for d in ALL5]), MO(20)), B(HO, {N[i]: (x, 10, 62)}, MO(0, i), chest=(4, -4 * (x > 0) + 4 * (x < 0), 0))) for i, x in ((1, -16), (2, 16), (0, 0))], (B(TWO(28, 56, 44), HD((0, 56, 38), *ALL5), MO(44), body=(-4, 0, 0)), B(TWO(8, 10, 32), HD((0, 14, 30), *ALL5), MO(0), body=(6, 0, 0), root_pos=(0, 0, -4)))))
    LIFE['false_hydra'] = lambda: three([(10, B(SWAY(1, 16), {'@h': (-14, 58, 30)}, {'@h1': (-24, 58, 18)}, MO(10, 0, 1))), (24, B(SWAY(1, 16), {'@h': (-12, 58, 32)}, {'@h1': (-22, 58, 20)}, MO(4, 0, 1))), (34, B({'@h2': (20, 40, 34), '@h3': (16, 42, 40)}, MO(24, 2, 3))), (44, B({'@h2': (22, 40, 32), '@h3': (18, 40, 38)}, MO(0, 2, 3)))],
        [(8, B(HD((0, 10, 52), (0, 6, 0), (-16, 0, -6), (16, 0, -6), (12, -6, 0), (-12, -6, 0)), body=(8, 0, 0), **MO(20))), (13, B(HD((0, 8, 52), (0, 6, 0), (-16, 0, -6), (16, 0, -6), (12, -6, 0), (-12, -6, 0)), body=(8, 0, 0), **MO(0))), (18, B(HD((0, 10, 52), (0, 6, 0), (-16, 0, -6), (16, 0, -6), (12, -6, 0), (-12, -6, 0)), body=(8, 0, 0), **MO(24))), (26, SING), (36, B(SING, chest=(0, 0, 5)))], [(28, SING)])[:2]
    s.done()

def maniac(Rig):
    s = D(Rig, 'maniac', 'animation.maniac_', dict(idle='idle', walk='walk', run='aggressive'), heads=dict(h=['head'])); r = s.r
    DUCK = lambda q: B({'@rl': (0, 3 if q > 0 else 0, 5 * q), '@ll': (0, 3 if q < 0 else 0, -5 * q)}, root_pos=(0, -9, 0), body=(46, 0, 4 * q), chest=(14, 0, 0), head=(-50, 0, 0), ra=(-30, 0, 0), la=(-50, 0, 0), gun=(-64, 0, 0)); loop(r, 'crawl', 1.0, DUCK(1), DUCK(0), DUCK(-1), DUCK(0))
    LAMP = B(LT(8, 40, 16), body=(6, 0, 0), head=(6, 0, 0)); BOW = B(head=(40, 0, 0), body=(10, 0, 0), chest=(8, 0, 0))
    once(r, 'appear', 1.3, (0, B(BOW, root_pos=(0, -9, 6), body=(30, 0, 0), gun=(-50, 0, 0))), (.4, B(BOW, root_pos=(0, -9, 6), body=(30, 0, 0), gun=(-50, 0, 0))), (.75, B(BOW, LT(9, 26, 16))), (1.0, B(LAMP, head=(30, 0, 0))), (1.1, B(LAMP, head=(-4, 0, 10)), 1))
    once(r, 'vanish', 1.0, (.3, B(LAMP)), (.45, B(LT(8, 34, 10), head=(20, 0, 0), body=(10, 0, 0)), 1), (1.0, B({'@fly': 1}, root_pos=(0, -54, 4), body=(20, 0, 0), head=(30, 0, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.4, LAMP), (.7, B(LAMP, LT(16, 38, 12), head=(6, -20, 10))), (1.0, B(LAMP, LT(0, 38, 18), head=(6, 14, -10))), (1.1, B(LAMP, head=(-6, 0, 0)), 1), (1.35, B(LAMP, head=(-6, 0, 14))))
    once(r, 'startled', 1.5, (.08, B(LT(16, 44, 8), RT(-14, 36, 14), body=(-16, 0, 0), head=(-10, 0, 0), root_pos=(0, 0, 3)), 1), *[(.2 + i * .1, B(LT(16, 44, 8), RT(-14, 36, 14), body=(-14, 0, 0), head=(-10, 0, 8 * (-1) ** i), root_pos=(0, 0, 3))) for i in range(8)], (1.2, BOW, 1))
    s.take('annihilate', [('reload', ((0, 0), (.6, 6), (2.14, 18), (2.4, 21))), ('shoot', ((.5, 26), (.8, 31), (.95, 33), (1.75, 44)))], L=44, over=[(0, dict(head=(0, 0, 0))), (24, dict(head=(0, 0, 0))), (28, dict(head=(8, 0, 14))), (31, dict(head=(0, 0, 0), body=(-8, 0, 0)), 1), (44, dict(head=(0, 0, 0)))])
    BUTT = lambda q: B(RT(-10, 34, 2), gun=(0, 120, 0), body=(-4, 28, 0), head=(0, -20, 0)); JAB = B(RT(0, 24, 24), gun=(-20, 150, 0), body=(14, -26, 0), head=(-6, 22, 0), root_pos=(0, 0, -4))
    FIRE = lambda t0, t, t1: ('shoot', ((.5, t0), (.8, t), (.92, t + 1), (1.3, t1))); KICK = B({'@rl': (3, 6, 18)}, body=(-6, 0, 0), head=(20, 0, 0), root_pos=(0, -1, 0)); DN = lambda y=0, **o: B(KICK, body=(16, 0, 0), chest=(14, y, 0), head=(4, 0, 0), **o)
    s.take('both_barrels', 'shoot', (0, 0), (.5, 7), (.8, 12), (.95, 14), (1.75, 36))
    s.take('click_clack', [('reload', ((0, 0), (.6, 9), (1.4, 19), (2.2, 29), (2.4, 32))), ('shoot', ((.5, 37), (.8, 43), (.95, 45), (1.75, 56)))])
    s.take('i_can_see_you', 'shoot', (0, 24), (.6, 29), (.8, 33), (.95, 35), (1.75, 46), over=[(0, {}), (6, LAMP), (10, B(LAMP, LT(14, 40, 14), head=(6, -18, 0))), (20, B(LAMP, LT(0, 38, 18), head=(6, 12, 8)), 1), (28, dict(head=(0, 0, 0))), (33, dict(body=(-4, 0, 0)), 1), (46, {})])
    s.take('walking_shot', [('shoot', ((0, 0), (.5, 5), (.8, 9), (.95, 11), (1.2, 13)))] + [FIRE(t - 4, t, t + 4) for t in (18, 27)] + [('shoot', ((.5, 33), (.8, 37), (.95, 39), (1.75, 48)))], over=[(0, {})] + [(t, B({'@rl': (0, 0, 6 * q), '@ll': (0, 0, -6 * q)}, head=(0, 0, 0))) for t, q in zip((9, 18, 27, 37), alt(4))] + [(48, {})])
    s.take('hat_tip', 'shoot', (0, 18), (.6, 23), (.8, 27), (.95, 29), (1.75, 40), over=[(0, {}), (8, B(LT(4, 40, 10), head=(16, 0, 0))), (12, B(LT(4, 38, 12), head=(34, 0, 0), body=(16, 0, 0)), 1), (18, B(LT(4, 40, 10), head=(6, 0, 0))), (24, dict(head=(0, 0, 0))), (27, dict(body=(-6, 0, 0), head=(-8, 0, 0)), 1), (40, {})])
    s.take('barrel_in_the_mouth', 'shoot', (0, 0), (.6, 8), (.7, 34), (.8, 41), (.95, 43), (1.75, 52), over=[(0, {}), (8, dict(body=(4, 0, 0), root_pos=(0, 0, 2))), (18, B(body=(10, 0, 0), root_pos=(0, 0, -2), head=(0, 0, 16)), 1), (24, B(body=(6, 0, 0), head=(0, 0, 18))), (28, B(body=(10, 0, 0), root_pos=(0, 0, -2), head=(0, 0, -16)), 1), (37, B(body=(4, 0, 0), head=(6, 0, 0))), (41, dict(body=(-10, 0, 0), root_pos=(0, 0, 3), head=(-6, 0, 0)), 1), (52, {})])
    s.take('one_knee_at_a_time', [('shoot', ((0, 0), (.5, 16), (.8, 22), (.95, 24), (1.2, 28))), ('shoot', ((.5, 31), (.8, 36), (.95, 38))), ('reload', ((.4, 42), (1.4, 47), (2.2, 51))), ('shoot', ((.5, 54), (.8, 58), (.95, 60), (1.75, 70)))], over=[(0, {}), (6, B(body=(-4, 0, 0), root_pos=(0, 0, 2))), (10, KICK, 1), (20, DN(6)), (22, B(DN(6), body=(8, 0, 0)), 1), (32, DN(-6)), (36, B(DN(-6), body=(8, 0, 0)), 1), (46, B(KICK, head=(30, 0, 0))), (55, B(DN(0), body=(24, 0, 0))), (58, B(DN(0), body=(14, 0, 0)), 1), (70, {})])
    add(r, combo('gun_butt', (BUTT(1), JAB), (B(RT(-14, 44, -2), gun=(0, 120, 0), body=(-10, 34, 0)), B(JAB, RT(2, 18, 25), body=(22, -30, 0), root_pos=(0, -1, -5)))),
        combo('lantern_swing', (B(LT(18, 26, 2), body=(0, -26, 0)), B(LT(-4, 22, 20), body=(10, 24, 0), head=(-4, -20, 0))), (B(LT(-8, 34, 12), body=(0, 30, 0)), B(LT(12, 20, 18), body=(10, -16, 0), head=(-4, 14, 0))), (B(LT(10, 50, 2), body=(-10, -16, 0)), B(LT(0, 12, 20), body=(28, 12, 0), head=(-14, 0, 0), root_pos=(0, -2, -4)))),
        bind('boot_on_the_chest', B({'@rl': (3, 14, 14)}, body=(-10, 0, 0), root_pos=(0, -1, 2)), KICK, [B(KICK, {'@rl': (3, 4, 18)}, RT(-6, 20, 18), gun=(60, 0, 0), body=(14, 0, 0), root_pos=(0, -2, -2)), B(KICK, {'@rl': (3, 5, 18)}, LT(6, 26, 20), body=(10, 0, 0), head=(20, 0, 16))], B(KICK, {'@rl': (3, 5, 18)}, RT(-4, 38, 6), body=(-4, 0, 0), head=(26, 0, 0)), B(KICK, {'@rl': (3, 4, 18)}, RT(-2, 16, 22), gun=(50, 0, 0), body=(28, 0, 0), root_pos=(0, -3, -2), head=(0, 0, 0))),
        seq('lantern_goes_out', (5, LAMP), (9, B(LAMP, LT(8, 36, 18), head=(12, 0, 0)), 1), (14, B(LT(9, 20, 10), head=(24, 0, 0), body=(10, 0, 0))), (28, B(LT(9, 20, 10), head=(24, 0, 0), body=(12, 0, 0))), (32, B(LT(8, 46, 14), RT(-12, 30, 12), body=(26, 0, 0), head=(-20, 0, 0), root_pos=(0, -1, -8)), 1), *shake(32, B(LT(8, 46, 14), RT(-12, 30, 12), body=(26, 0, 0), head=(-20, 0, 0), root_pos=(0, -1, -8)), 7)))
    s.take('point_blank', 'shoot', (.3, 0), (.5, 5), (.7, 13), (.75, 20), (.8, 24), (.95, 26), (1.75, 36), over=[(0, {}), (5, B(body=(-10, 20, 0), root_pos=(0, 0, 3), gun=(0, 40, 0)), 1), (13, B(body=(8, 0, 0), root_pos=(0, 0, -5)), 1), (20, B(body=(10, 0, 0), root_pos=(0, 0, -5), head=(0, 0, 14))), (24, dict(body=(-10, 0, 0), root_pos=(0, 0, 3)), 1), (36, {})])
    s.take('i_will_count_to_three', [('shoot', ((0, 0), (.5, 8))), ('reload', ((1.9, 20), (2.2, 26), (2.35, 28))), ('shoot', ((.6, 31), (.8, 34), (.95, 36), (1.75, 54)))], over=[(0, {}), (12, dict(head=(0, 0, 16)), 1), (22, dict(head=(0, 0, 18))), (26, dict(head=(0, 0, -16)), 1), (31, dict(head=(0, 0, 0))), (34, dict(body=(-12, 0, 0), root_pos=(0, 0, 3), head=(-8, 0, 0)), 1), (54, {})])
    LIFE['maniac'] = lambda: three([(10, B(RT(-4, 28, 14), head=(24, 0, 0), gun=(0, 40, 0))), (18, B(RT(-4, 28, 14), head=(26, 10, 0), gun=(30, 40, 0))), (26, B(RT(-4, 28, 14), head=(26, -10, 0), gun=(-20, 40, 0))), (34, LAMP), (44, B(LAMP, LT(14, 40, 14), head=(6, -20, 0)))],
        [(8, B(KICK, head=(30, 0, 0))), (18, B(KICK, LT(6, 24, 20), body=(14, 0, 0), head=(20, 0, 10))), (26, B(LT(4, 40, 10), head=(-10, 0, 0))), (34, B(LT(4, 38, 12), head=(34, 0, 0), body=(16, 0, 0)))],
        [(5, B(body=(-14, 0, 0), head=(-20, 0, 0), root_pos=(0, 0, 3), la=(-40, 0, -30))), (12, B(root_pos=(0, -10, 0), body=(20, 0, 0), head=(30, 0, 0)), 1), (18, B(root_pos=(0, -10, 0), body=(10, 0, 0), head=(-20, 0, 10))), (26, ONB(5, la=(0, 0, -60), ra=(0, 0, 40), head=(-10, 0, 20)), 1)])
    s.done()

def death_maw(Rig):
    s = D(Rig, 'death_maw', 'animation.deathMaw_', dict(idle='idle', walk='walk', run='aggressive', crawl=('walk', 1.2)), heads=dict(h=['neck', 'head'], h2=['neck', 'head2']), plant=('rl', 'll', 'rx', 'lx', 'r', 'l')); r = s.r; J = lambda a, b=None: dict(jaw=(a, 0, 0), jaw2=(a if b is None else b, 0, 0))
    r.an['crawl']['bones']['j_root'] = {'position': [0, -15, 0]}   # 天井が低ければ、二つの頭だけ地面から出して、泳ぐように進む
    TW = lambda a, b, y=0: dict(head=(a, y, 0), head2=(b, -y, 0)); ALLP = dict.fromkeys(('ra', 'la', 'rf', 'lf'), (0, 0, 0)); UP = B(TWO(20, 34, 40), body=(-22, 0, 0), root_pos=(0, 6, 4), **TW(-10, -10), **J(50)); FLAT = lambda y=-5, **o: B(root_pos=(0, y, -3), body=(6, 0, 0), **o)
    HOLE = B({'@fly': 1}, root_pos=(0, -58, 0)); HALF = B({'@fly': 1}, TWO(14, 1, 50), root_pos=(0, -26, 0))
    once(r, 'appear', 1.3, (0, HOLE), (.4, B(HALF, root_pos=(0, -44, 0))), (.6, B(HALF, J(30)), 1), (.9, B(HALF, TW(-10, 8), J(4))), (1.1, B(TWO(18, 1, 48), root_pos=(0, 5, 0), body=(-8, 0, 0), **J(40)), 1))
    once(r, 'vanish', 1.0, (.3, B(FLAT(-6), TW(6, 6))), (.45, B(HALF, J(10))), (.6, B(HALF, TW(0, 0, 14)), 1), (1.0, HOLE), hold=True)
    once(r, 'omen', 1.5, (.3, B(TW(-6, 0, 16), J(6))), (.7, B(TW(-6, 6, 20), J(26, 0))), (.8, B(TW(6, -6, -14), J(0, 26)), 1), (1.3, B(TW(6, -6, -16), J(4, 30))))
    once(r, 'startled', 1.5, (.1, UP, 1), *[(.2 + i * .1, B(UP, TW(-10 + 8 * (-1) ** i, -10 - 8 * (-1) ** i), J(50 if i % 2 else 10, 10 if i % 2 else 50))) for i in range(8)], (1.2, FLAT(-6), 1))
    C = lambda dy=0, dz=0, dx=0: {'@h': (3 + dx, 16 + dy, 31 + dz), '@h2': (-3 + dx, 18 + dy, 31 + dz)}; HO = B(AT(0, 2, 8), C(), J(16)); FL = B(DOWN(1.7, 9), {'@h': (4, 10, 28), '@h2': (-4, 11, 28)}, body=(6, 0, 0), root_pos=(0, -3, 0), **J(14))
    CH = lambda q, k=1: B(HO, {'@h': (3 + 6 * k * (q > 0), 16 + 2 * q, 31 - 5 * k * (q > 0)), '@h2': (-3 - 6 * k * (q < 0), 18 - 2 * q, 31 - 5 * k * (q < 0))}, J(2 if q > 0 else 40, 40 if q > 0 else 2), body=(0, 5 * q, 3 * q))
    once(r, 'annihilate', 2.2, (.3, B(UP, TWO(16, 30, 50))), (.55, HO, 1), *[(.7 + i * .14, CH((-1) ** i)) for i in range(7)], (1.75, B(HO, TW(-24, -24), J(60), body=(-10, 0, 0)), 1), (2.0, B(TW(-10, -10), J(0))))
    BT = lambda q: (B(TW(-20, -20), J(50 if q > 0 else 10, 10 if q > 0 else 50), root_pos=(0, 2, 5)), B(TW(6 if q > 0 else -8, -8 if q > 0 else 6), J(0 if q > 0 else 34, 34 if q > 0 else 0), root_pos=(0, -2, -7), body=(4, 8 * q, 0)))
    add(r, combo('two_mouths', BT(1), BT(-1), (B(UP, root_pos=(0, 5, 6)), B(FLAT(-3), TW(4, 4), J(0), root_pos=(0, -3, -9)))),
        combo('ground_opens', (HALF, HOLE), (B({'@fly': 1}, TWO(18, 60, 20), root_pos=(0, -40, 0), **TW(-60, -60), **J(70)), B({'@fly': 1}, TWO(20, 44, 34), root_pos=(0, -6, -4), body=(-30, 0, 0), **TW(-20, -20), **J(70))), (B(TWO(20, 44, 34), root_pos=(0, 4, 0), body=(-30, 0, 0), **TW(-20, -20), **J(70)), B(TWO(8, 6, 44), root_pos=(0, -2, -5), body=(6, 0, 0), **TW(10, 10), **J(0)))),
        combo('back_spines', *[(B(FLAT(-8), TW(10, 10)), B(root_pos=(0, 8 + i, 0), body=(8, 0, 6 * q), **TW(20, 20, 8 * q), **J(20))) for i, q in enumerate(alt(3))]),
        combo('skitter_rush', *[(B({'@rl': (0, 9, 8 * q), '@lx': (0, 9, 8 * q), '@ll': (0, 0, -8 * q), '@rx': (0, 0, -8 * q)}, J(20)), B({'@rl': (0, 0, -8 * q), '@lx': (0, 0, -8 * q), '@ll': (0, 9, 8 * q), '@rx': (0, 9, 8 * q)}, RT(-6, 8, 60) if q > 0 else LT(6, 8, 60), body=(0, 6 * q, 4 * q), root_pos=(0, -3, -5), **J(6, 40) if q > 0 else J(40, 6))) for q in alt(4)], (UP, B(TWO(6, 8, 46), FLAT(-4), TW(6, 6), J(0), root_pos=(0, -4, -9)))),
        combo('tongue_of_dust', *[(B(TW(4, 4), J(6)), B(TWO(30, 1, 40), TW(-14, -14, 10 * q), J(70), body=(-8, 0, 0), root_pos=(0, 3, 0))) for q in alt(2)], (B(TWO(30, 1, 40), TW(-20, -20), J(76), body=(-14, 0, 0), root_pos=(0, 4, 4)), B(FLAT(-3), TW(6, 6), J(0), root_pos=(0, -3, -9)))),
        combo('many_white_eyes', *[(B(FLAT(-8 - 2 * i), TW(4, 4)), B(root_pos=(0, 3 * i, -2 * i), body=(-4 * i, 0, 0), **TW(-6 - 4 * i, 6 + 4 * i, 14 * q), **J(16 * i, 8 * i))) for i, q in enumerate(alt(3))]),
        combo('elbow_drop', (FLAT(-10), B({'@fly': 1}, A(-40), root_pos=(0, 34, -4), body=(-14, 0, 0), rl=(0, 0, 24), rx=(0, 0, 24), ll=(0, 0, -24), lx=(0, 0, -24), **J(40))), (B({'@fly': 1}, TWO(16, 80, 20), root_pos=(0, 40, -4), body=(-24, 0, 0), rl=(0, 0, 24), rx=(0, 0, 24), ll=(0, 0, -24), lx=(0, 0, -24), **J(56)), B(TWO(20, 1, 48), FLAT(-7), TW(8, 8), J(10)))),
        bind('chewed_slowly', B(UP, TWO(14, 28, 48)), HO, [CH(1), CH(-1)], B(HO, TW(-10, -10), J(60), C(12, -4)), B(HO, J(0), C(2, 2), body=(6, 0, 0)), j='head'),
        bind('dragged_under', B(TWO(12, 14, 46), TW(-10, -10), J(30)), FL, [B(FL, DOWN(1.7, 7, 5, -4), J(2), body=(2, 0, 0), root_pos=(0, -7, 3)), B(FL, DOWN(1.7, 11), J(30), body=(8, 0, 0), root_pos=(0, -11, 0))], B(FL, {'@h': (4, 9, 28), '@h2': (-4, 10, 28)}, root_pos=(0, -13, 0), **J(56)), B(FL, {'@h': (4, 6, 29), '@h2': (-4, 7, 29)}, root_pos=(0, -14, 0), **J(0)), j='head'),
        seq('not_solid_ground', (4, B(HALF, root_pos=(0, -40, 0))), (8, B(HALF, root_pos=(0, -36, 0))), (20, B(HALF, root_pos=(0, -36, 0), **TW(0, 0, 16))), (28, B(HALF, root_pos=(0, -40, 0), **TW(0, 0, -16))), (33, B(TWO(24, 44, 40), body=(-16, 0, 0), root_pos=(0, 6, -10), **TW(-6, -6), **J(70)), 1), *shake(33, B(TWO(24, 44, 40), body=(-16, 0, 0), root_pos=(0, 6, -10), **TW(-6, -6), **J(70)), 7, j='head2', a=6)),
        maul('a_mouth_for_each_half', B(UP, TWO(14, 28, 48)), HO, (B(HO, J(30)), B(HO, {'@h': (4, 30, 26), '@h2': (-4, 6, 28)}, J(0), body=(0, 0, 0))), (B(HO, {'@h': (4, 28, 27), '@h2': (-4, 8, 28)}, J(4)), B(HO, {'@h': (14, 22, 26), '@h2': (-14, 14, 26)}, J(0), body=(0, 0, 8))), (B(HO, J(40)), B(HO, {'@h': (4, 10, 30), '@h2': (-4, 24, 24)}, J(0), body=(4, 0, -6))), (B(HO, J(50)), B(HO, {'@h': (18, 28, 22), '@h2': (-18, 4, 24)}, J(0), body=(-8, 0, 0), root_pos=(0, 3, 4)))),
        hits('bit_the_hand', (B(TW(-14, -14), J(50)), B(TW(2, -8), J(0, 40), root_pos=(0, 0, -7))), *[(B(TW(2, -8, 4 * q), J(0, 50), root_pos=(0, 1, -5)), B(TW(8, 4, 16 * q), J(0), root_pos=(0, 0, -2), body=(0, 12 * q, 6 * q))) for q in alt(2)], (B(UP), B(TW(-30, -30), J(10), body=(-10, -10, 0), root_pos=(0, 4, 2)))),
        hits('the_floor_is_hungry', *[(B(FLAT(-6 - 3 * i)), B(FLAT(-10 - 5 * i), TW(6, 6, 12 * q), J(20 + 10 * i), root_pos=(0, -10 - 6 * i, 0), **{'@fly': 1})) for i, q in enumerate(alt(3))], (B({'@fly': 1}, TWO(18, 60, 20), root_pos=(0, -44, 0), **TW(-60, -60), **J(76)), B({'@fly': 1}, TWO(18, 40, 38), root_pos=(0, 6, -4), body=(-30, 0, 0), **TW(-20, -20), **J(0)))))
    LIFE['death_maw'] = lambda: three([(10, B(TW(-6, 6, 20), J(10, 0))), (18, B(TW(6, -6, -10), J(40, 4))), (22, B(TW(10, -6, -14), J(0, 30)), 1), (30, B(TW(-10, -10, 0), J(0, 50))), (40, B(TW(4, 10, 14), J(6, 0)))],
        [(8, B(FLAT(-5), {'@h': (5, 6, 30), '@h2': (-5, 6, 30)}, J(30, 0))), (13, B(FLAT(-5), {'@h': (5, 6, 30), '@h2': (-5, 6, 30)}, J(0, 30)), 1), (18, B(FLAT(-5), {'@h': (5, 6, 30), '@h2': (-5, 6, 30)}, J(30, 0)), 1), (26, UP), (36, B(UP, J(20, 56)))],
        [(5, B(UP)), (12, B(FLAT(-6), TW(10, 10), J(30), body=(6, 0, 8)), 1), (18, B(FLAT(-8), TW(-10, 16), J(50, 10), body=(4, 0, -6))), (28, B({'@fly': 1}, A(-20), root_pos=(0, -58, 0), **TW(-30, -30), **J(60)), 1)])
    s.done()

def hollowed(Rig):
    s = D(Rig, 'hollowed', 'animation.hollowed_', dict(idle='idle', walk='walk', run=('walk', .5)), ('idle', 2.2), heads=dict(h=['neck', 'neck1', 'neck2', 'head'])); r = s.r
    crawl(s, 17, 60, 0, 52, 12, 12, L=1.2, thigh=66, **{'@h': (0, 20, 76)}); TREE = B(TWO(26, 92, 6), body=(-20, 0, 0), chest=(-14, 0, 0), neck=(-20, 0, 0), neck1=(-14, 0, 0), neck2=(-10, 0, 0))   # 枝を広げた木の姿
    once(r, 'appear', 1.3, (0, B({'@fly': 1}, TREE, root_pos=(0, -124, 0))), (.7, B({'@fly': 1}, TREE, root_pos=(0, -8, 0))), (.8, TREE), (1.05, B(TREE, TWO(20, 70, 20))), (1.18, B({'@h': (0, 66, 40)}, TWO(12, 30, 14)), 1))
    once(r, 'vanish', 1.0, (.35, TREE), (1.0, B({'@fly': 1}, TREE, root_pos=(0, -126, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.5, B(neck1=(0, 40, 0), neck2=(0, 30, 0), head=(10, 0, 20))), (1.0, B(neck1=(0, -40, 0), neck2=(0, -30, 0), head=(10, 0, -20))), (1.12, B(body=(8, 0, 0), neck=(10, 0, 0), head=(-10, 0, 0)), 1), (1.35, B(body=(8, 0, 0), neck=(10, 0, 0), head=(-10, 0, 14))))
    s.take('startled', 'scream', (.4, 0), (1.0, 5), (2.4, 24), (3, 30), L=30)
    HU = B(AT(1.1, 1.6, 4), body=(4, 0, 0)); LO = lambda y, z, x=0: {'@h': (x, y, z)}; VN = B(TWO(14, 60, 22), body=(6, 0, 0), chest=(6, 0, 0)); SLAM = B(TWO(8, 2, 34), body=(40, 0, 0), chest=(14, 0, 0), neck=(-20, 0, 0), root_pos=(0, -8, -4))
    once(r, 'annihilate', 2.2, (.35, B(TWO(14, 40, 40), body=(4, 0, 0))), (.6, B(HU, LO(50, 38)), 1), *[(.75 + i * .15, B(HU, LO(48 - i, 36), head=(0, 0, 0), chest=(0, 4 * (-1) ** i, 0))) for i in range(6)], (1.7, B(HU, TWO(20, 50, 24), body=(-10, 0, 0), chest=(-8, 0, 0)), 1), (1.95, B(TREE, TWO(20, 60, 20))))
    s.take('vines_out_of_the_ground', 'summonVines', (0, 0), (.44, 9), (1.25, 22), (1.5, 28), (1.62, 35), (2, 42)); s.take('empty_scream', 'scream', (0, 0), (.67, 8), (1.0, 12), (1.6, 28), (2.2, 40), (3, 54))
    BR = lambda q: (B(RT(-26, 84, 4) if q > 0 else LT(26, 84, 4), body=(-10, 20 * q, 0)), B(RT(4, 16, 36) if q > 0 else LT(-4, 16, 36), body=(26, -20 * q, 0), chest=(8, 0, 0), neck=(-12, 0, 0), root_pos=(0, -2, -4)))
    add(r, combo('branch_arms', BR(1), BR(-1)),
        combo('neck_whip', (B(LO(60, 20, -40), body=(6, 10, 0)), B(LO(26, 40, 24), body=(20, -20, 0), root_pos=(0, -3, 0))), (B(LO(40, 20, 44), body=(10, -20, 0)), B(LO(24, 40, -26), body=(20, 20, 0), root_pos=(0, -3, 0))), (B(TREE, body=(-24, 0, 0)), B(LO(6, 46), body=(30, 0, 0), chest=(6, 0, 0), root_pos=(0, -6, -4)))),
        combo('stand_like_a_tree', *[(TREE, B(TREE, chest=(-14, 4 * q, 4 * q), head=(10, 0, 14 * q))) for q in alt(2)], (B(TREE, TWO(20, 100, 10)), SLAM)),
        combo('hollow_inside', *[(B(TWO(8, 40, 16), body=(10, 0, 0), chest=(10, 0, 0)), B(TWO(28, 50, 8), body=(-14, 0, 0), chest=(-16, 0, 0), neck1=(-10, 14 * q, 0), head=(0, 0, 16 * q))) for q in alt(3)]),
        combo('falling_trunk', (B(TREE, TWO(12, 90, 0), body=(-26, 0, 0)), B(TWO(14, 4, 50), {'@h': (0, 5, 66)}, body=(64, 0, 0), chest=(6, 0, 0), root_pos=(0, -10, -6))), (B(TWO(14, 12, 48), {'@h': (0, 20, 64)}, body=(54, 0, 0), root_pos=(0, -8, -6)), B(TWO(14, 2, 50), {'@h': (0, 5, 66)}, body=(64, 0, 0), chest=(6, 0, 0), root_pos=(0, -11, -6)))),
        bind('lifted_by_the_vines', B(TWO(14, 12, 34), body=(20, 0, 0)), VN, [B(VN, TWO(18, 64, 18), LO(62, 40), chest=(6, 0, 4)), B(VN, TWO(10, 66, 26), LO(58, 40), chest=(6, 0, -4))], B(VN, TWO(20, 70, 14), LO(60, 36)), B(VN, TWO(16, 40, 36), LO(62, 44), body=(10, 0, 0))),
        bind('look_down_the_neck', B(TWO(16, 40, 34), body=(8, 0, 0)), HU, [B(HU, LO(56, 36), chest=(0, 0, 4)), B(HU, LO(52, 34), chest=(0, 0, -4))], B(HU, LO(50, 33), head=(0, 0, 0)), B(HU, LO(46, 32), body=(8, 0, 0))),
        seq('bends_down_to_you', (5, TREE), (9, B(TREE, head=(14, 0, 0)), 1), (22, B(TREE, TWO(16, 60, 10), LO(80, 44))), (30, B(TWO(14, 30, 12), LO(60, 50), body=(6, 0, 0))), (35, B(TWO(22, 30, 30), LO(28, 46), body=(26, 0, 0), chest=(4, 0, 0), root_pos=(0, -4, -5)), 1), *shake(35, B(TWO(22, 30, 30), LO(28, 46), body=(26, 0, 0), chest=(4, 0, 0), root_pos=(0, -4, -5)), 8, j='chest', a=4)),
        maul('hollow_like_me', B(TWO(16, 40, 34), body=(8, 0, 0)), HU, (B(HU, RT(-6, 52, 24), LO(56, 38)), B(HU, RT(0, 45, 28), LO(54, 36))), (B(HU, RT(-4, 24, 20), LO(56, 38)), B(HU, RT(0, 30, 34), LO(50, 34), body=(8, -8, 0))), (B(HU, RT(0, 30, 33), LO(50, 34)), B(HU, RT(-22, 38, 8), LO(58, 36), body=(-4, 20, 0))), (B(HU, LO(46, 33)), B(HU, TWO(5, 40, 30), LO(42, 32), chest=(6, 0, 0), body=(6, 0, 0)))),
        hits('something_knocks_back', *[(B(chest=(0, 0, 0)), B(chest=(-8, 0, 6 * q), body=(-6 - 2 * i, 0, 4 * q), head=(20, 0, 20 * q), root_pos=(0, 0, 2))) for i, q in enumerate(alt(3))], (B(TWO(8, 44, 14), chest=(16, 0, 0), body=(10, 0, 0)), B(TWO(32, 56, 14), chest=(-22, 0, 0), body=(-16, 0, 0), neck1=(-14, 0, 0)))),
        hits('every_tree_turns', *[(TREE, B(TREE, LO(76 - 8 * i, 30 + 6 * i, 14 * q), body=(-10 + 6 * i, 0, 0))) for i, q in enumerate(alt(3))], (B(TREE, TWO(22, 100, 8)), B(SLAM, LO(24, 48)))))
    LIFE['hollowed'] = lambda: three([(10, B(LO(70, 20, -36))), (20, B(LO(86, 8, 0), chest=(-6, 0, 0))), (30, B(LO(70, 20, 36))), (42, B(LO(60, 46, 0)))],
        [(9, B(LO(10, 44), body=(24, 0, 0), chest=(8, 0, 0), root_pos=(0, -6, 0))), (18, B(LO(10, 44), head=(0, 0, 0), body=(24, 0, 4), chest=(8, 0, 0), root_pos=(0, -6, 0))), (28, TREE), (36, B(TREE, chest=(-14, 6, 4)))],
        [(6, TREE), (12, B(TREE, body=(-10, 0, 6), root_pos=(0, 0, 2))), (22, B({'@fly': 1}, root=(84, 0, 6), root_pos=(0, 6, 0), body=(-20, 0, 0), chest=(-10, 0, 0), ra=(-150, 0, 20), la=(-150, 0, -20), neck=(-10, 0, 0)), 1), (26, B({'@fly': 1}, root=(82, 0, 6), root_pos=(0, 8, 0), body=(-20, 0, 0), chest=(-10, 0, 0), ra=(-150, 0, 20), la=(-150, 0, -20), neck=(-10, 0, 0))), (29, B({'@fly': 1}, root=(84, 0, 6), root_pos=(0, 6, 0), body=(-20, 0, 0), chest=(-10, 0, 0), ra=(-150, 0, 20), la=(-150, 0, -20), neck=(-10, 0, 0)), 1)])
    s.done()

def forsaken(Rig):
    s = D(Rig, 'forsaken', 'animation.forsaken_', dict(idle='idle', walk='walk', run='run'), heads=dict(h=['neck', 'head'], h2=['neck', 'head2']), plant=()); r = s.r
    L = lambda p, y=0, q=0, **o: B(root=(p, y, q), tail1=(-p, -y * .8, -q), root_pos=(0, abs(p) * -.05, 0), **o); TW = lambda q, k=8: dict(tail2=(0, 1.6 * k * q, 0), tail3=(0, -2 * k * q, 0)); J = lambda a, b=None: dict(jaw=(a, 0, 0), jaw2=(a if b is None else b, 0, 0))   # 体を前へ倒しても、尾は地面に残る
    HIDE = B(TWO(-6, 46, 26), neck=(20, 0, 0), head=(20, 0, 0), head2=(20, 0, 0)); OPEN = B(TWO(30, 56, 14), L(-16), neck=(-10, 0, 0), **J(40))
    loop(r, 'crawl', 1.0, *[B(L(34, 0, 0), {'@r': (-12, 1 + 6 * (q < 0) * abs(q), 44 + 8 * q), '@l': (12, 1 + 6 * (q > 0) * abs(q), 44 - 8 * q)}, neck=(-20, 0, 0), tail2=(0, 14 * q, 0), tail3=(0, -14 * q, 0)) for q in (1, 0, -1, 0)])
    s.take('appear', 'dig', (0, 0), (.44, 8), (1.1, 16), (2, 26), L=26); s.take('vanish', 'hideDig', (0, 0), (.9, 8), (2, 20), L=20)
    once(r, 'omen', 1.5, (.4, B(HIDE, TW(1))), (.8, B(HIDE, TW(-1), head2=(-10, 0, 0))), (.9, B(HIDE, TW(-1), head2=(-24, 0, 14)), 1), (1.3, B(HIDE, TW(1), head=(-20, 0, -14), head2=(-24, 0, 14))))
    once(r, 'startled', 1.5, (.1, OPEN, 1), *[(.2 + i * .1, B(OPEN, TW((-1) ** i), J(40 if i % 2 else 10, 10 if i % 2 else 40), head=(0, 0, 10 * (-1) ** i))) for i in range(8)], (1.2, HIDE, 1))
    HO = B(AT(.4, 1.5, 5), L(8), neck=(6, 0, 0)); ST = B(AT(.3, 1.3, 3), L(10), neck=(14, 0, 0), head=(6, 0, 0)); F2 = lambda a, b: {'@h': a, '@h2': b}
    once(r, 'annihilate', 2.2, (.3, B(TWO(18, 40, 36), L(0))), (.55, HO, 1), *[(.7 + i * .15, B(HO, TW((-1) ** i), F2((-4, 40 - 4 * (i % 2), 30 + 4 * (i % 2)), (5, 40 - 4 * (1 - i % 2), 30 + 4 * (1 - i % 2))), J(0 if i % 2 else 40, 40 if i % 2 else 0))) for i in range(6)], (1.7, B(OPEN), 1), (1.95, HIDE))
    CL = lambda q: (B(RT(-26, 60, 10) if q > 0 else LT(26, 60, 10), L(-8, 16 * q)), B(RT(4, 16, 40) if q > 0 else LT(-4, 16, 40), L(16, -12 * q), TW(-q)))
    s.take('swims_in_dirt', [('hideDig', ((0, 0), (.9, 6), (1.6, 12), (2, 16))), ('dig', ((0, 24), (.44, 28), (.89, 31), (1.3, 38), (2, 48)))], over=[(26, {}), (28, TWO(10, 40, 40)), (31, B(TWO(4, 30, 42), J(50)), 1), (36, B(TWO(8, 20, 38), J(10))), (48, {})])
    add(r, combo('bone_claws', CL(1), CL(-1), (OPEN, B(TWO(4, 10, 40), L(24), TW(1), J(20)))),
        combo('tail_lash', (B(L(6, 60), tail2=(0, 20, 0), tail3=(0, 20, 0), **HIDE), B({'@fly': 1}, root=(0, -110, 0), tail1=(0, -20, 0), tail2=(0, -24, 0), tail3=(0, -24, 0), neck=(0, 40, 0))), (B(root=(0, -170, 0), tail1=(0, -20, 0), tail2=(0, -24, 0), tail3=(0, -24, 0)), B(root=(0, -320, 0), tail1=(0, -24, 0), tail2=(0, -28, 0), tail3=(0, -28, 0), neck=(0, 30, 0), **J(20)))),
        combo('one_bites_one_screams', *[(B(L(4), TW(-q), neck=(-10, 0, 0), **J(40, 4)), B(L(14), TW(q), F2((-4, 26, 40), (8, 48, 24)), J(0, 10))) if q > 0 else (B(L(0), TW(-q), J(4, 10)), B(L(-6), TW(q), J(0, 60), neck=(-10, 0, 0), head=(20, 0, 0), head2=(-34, 0, 0))) for q in alt(4)]),
        combo('coiled_strike', (B(L(-24), TW(1, 16), neck=(24, 0, 0), **J(4)), B(L(-10), TW(-1, 16), neck=(10, 0, 0), root_pos=(0, 6, -4))), (B(L(-20), neck=(20, 0, 0)), B(TWO(10, 24, 44), L(30), F2((-4, 24, 48), (5, 24, 48)), J(6), root_pos=(0, 0, -7)))),
        combo('please_do_not_leave', *[(B(HIDE, TW(q)), B(RT(-6, 26, 46) if q > 0 else LT(6, 26, 46), L(10), TW(-q), neck=(10, 0, 0), head=(0, 0, 14 * q), head2=(0, 0, 14 * q))) for q in alt(2)], (B(TWO(10, 28, 46), L(10)), B(TWO(2, 26, 30), L(4), neck=(20, 0, 0), **J(50)))),
        combo('rib_rattle', *[(B(TWO(16, 34, 22), L(-4)), B(TWO(-4 if q > 0 else 6, 34, 24), L(0, 14 * q, 6 * q), TW(q, 12), neck=(0, 0, 14 * q), head=(0, 0, 10 * q), head2=(0, 0, -10 * q), **J(10))) for q in alt(4)]),
        bind('coil_and_two_faces', B(TWO(20, 40, 40), L(-4)), HO, [B(HO, AT(.4, 1.5, 3), TW(1, 14), F2((-9, 38, 32), (5, 44, 26))), B(HO, AT(.4, 1.5, 3), TW(-1, 14), F2((-4, 44, 26), (10, 38, 32)))], B(HO, F2((-10, 38, 32), (11, 38, 32)), J(4)), B(HO, F2((-7, 36, 33), (8, 36, 33)), J(44)), j='tail2'),
        bind('stay_with_me', B(TWO(18, 36, 34), L(-4)), ST, [B(ST, AT(.3, 1.2, 1), L(14), TW(1)), B(ST, AT(.3, 1.3, 4), L(8), TW(-1), head=(6, 0, 16), head2=(0, 0, 10))], B(ST, L(12), neck=(24, 0, 0), head=(10, 0, 20)), B(ST, L(12), neck=(14, 0, 0), **J(40)), j='tail2'),
        seq('the_other_head', (4, HIDE), (8, B(HIDE, head2=(-20, 0, 0)), 1), (18, B(HIDE, head2=(-24, 0, 20))), (28, B(HIDE, head2=(-24, 0, -20), jaw2=(20, 0, 0))), (34, B(TWO(24, 40, 30), L(20), F2((-5, 28, 46), (6, 30, 46)), J(50), root_pos=(0, 0, -5)), 1), *shake(34, B(TWO(24, 40, 30), L(20), F2((-5, 28, 46), (6, 30, 46)), J(50), root_pos=(0, 0, -5)), 7, j='tail2')),
        maul('two_heads_are_better', B(TWO(20, 40, 40), L(-4)), HO, (B(HO, J(4, 50)), B(HO, F2((-4, 46, 24), (7, 32, 32)), J(4, 0), TW(1))), (B(HO, {'@l': (2, 24, 32)}, F2((-4, 44, 26), (7, 32, 32))), B(HO, {'@l': (26, 34, 18)}, F2((-4, 44, 26), (18, 38, 24)), L(4, -14), TW(-1))), (B(HO, TWO(4, 32, 30), F2((-4, 40, 30), (6, 40, 28)), J(50, 4)), B(HO, TWO(4, 32, 28), F2((-12, 36, 28), (7, 46, 24)), J(0), L(0, 16, 8), TW(1)))),
        hits('cower_then_bite', (HIDE, B(HIDE, L(-10), TW(1, 12))), (B(HIDE, J(40, 0)), B(HIDE, L(16), F2((-4, 28, 42), (8, 44, 26)), J(0))), (B(L(0), J(0, 50)), B(TWO(12, 20, 38), L(18), F2((-6, 44, 28), (6, 26, 44)), J(10, 0)))))
    s.take('something_under_the_grass', [('hideDig', ((0, 0), (.9, 5), (2, 12))), ('dig', ((0, 34), (.44, 37), (.89, 41), (1.3, 45), (2, 52)))], over=[(12, {}), (16, dict(root_pos=(0, 5, -3))), (20, {}), (24, dict(root_pos=(0, 7, -3))), (28, {}), (32, dict(root_pos=(0, 9, -3))), (35, {}), (41, B(TWO(6, 34, 40), J(54)), 1), (46, B(TWO(8, 24, 36), J(0))), (52, {})])
    LIFE['forsaken'] = lambda: three([(8, B(HIDE, TW(1))), (18, B(HIDE, TW(-1), head2=(-20, 0, 0))), (26, B(TW(1), neck=(-6, 0, 0), head=(0, 40, 0), head2=(0, -40, 0))), (34, B(TW(-1), head=(0, -30, -10), head2=(0, 30, 10))), (42, HIDE)],
        [(9, B(TWO(12, 1, 44), L(26), F2((-5, 10, 48), (6, 14, 46)), J(20, 0))), (15, B(TWO(12, 1, 44), L(26), F2((-5, 14, 46), (6, 10, 48)), J(0, 20))), (22, OPEN, 1), (34, B(OPEN, TW(1, 14), J(10, 50)))],
        [(5, B(OPEN)), (12, B(TWO(10, 2, 46), L(34), neck=(10, 0, 0), **TW(1)), 1), (19, B(HIDE, L(40), TW(-1, 14))), (27, B(L(48), TW(1, 16), TWO(30, 1, 34), neck=(6, 0, 0), head=(10, 0, 20), head2=(4, 0, -10), **J(30)), 1)])
    s.done()

def wood_shade(Rig):
    s = D(Rig, 'wood_shade', 'animation.shade.', dict(idle='idle', walk='walk', run=('walk', .6)), heads=dict(h=['head'])); r = s.r
    crawl(s, 11, 74, -50, 24, 7, 11, L=.9, thigh=70); TREE = B(TWO(16, 50, -2), head=(0, 0, 0), horn_r=(0, 0, 0)); SAG = lambda q, k=8: dict(head=(0, 0, k * q), horn_r=(0, 0, -k * q), horn_l=(0, 0, k * q)); ROOT = B(TWO(9, 1, 18), body=(34, 0, 0), root_pos=(0, -4, -3), head=(-6, 0, 0)); ARMS = B(TWO(22, 46, 6), body=(-10, 0, 0), head=(-10, 0, 0), horn_r=(0, 0, 14), horn_l=(0, 0, -14))
    once(r, 'appear', 1.3, (0, B({'@fly': 1}, TREE, root_pos=(0, -54, 0), ra=(0, 0, 150), la=(0, 0, -150))), (.7, B(TREE, root_pos=(0, 0, 0))), (.85, B(TREE, SAG(1))), (1.0, B(ARMS, TWO(18, 30, 6)), 1), (1.15, B(head=(6, 0, -8))))
    once(r, 'vanish', 1.0, (.3, TREE), (1.0, B({'@fly': 1}, root_pos=(0, -56, 0), ra=(0, 0, 150), la=(0, 0, -150)), 1), hold=True)
    once(r, 'omen', 1.5, (.4, TREE), (.75, B(TREE, SAG(1, 12))), (.85, B(TREE, SAG(-1, 12)), 1), (1.1, B(TREE, SAG(-1, 12))), (1.2, B(TWO(12, 24, 16), body=(14, 0, 0), head=(-8, 0, 0)), 1), (1.35, B(TWO(12, 24, 16), body=(14, 0, 0), head=(-8, 0, 0))))
    once(r, 'startled', 1.5, (.08, ARMS, 1), *[(.2 + i * .1, B(ARMS, head=(-10, 0, 8 * (-1) ** i), horn_r=(0, 0, 14 + 10 * (i % 2)), horn_l=(0, 0, -14 - 10 * (i % 2)))) for i in range(8)], (1.2, ROOT, 1))
    HO = B(AT(.4, 1.3, 5), body=(10, 0, 0), root_pos=(0, 0, -5)); NO = B(AT(.9, 1.3, 3, 8), body=(4, 0, 0), root_pos=(0, 0, -5)); GR = B(AT(.5, 1.3, 5), body=(8, 0, 0), root_pos=(0, 0, -5))
    once(r, 'annihilate', 2.2, (.3, B(TWO(16, 34, 18), body=(0, 0, 0))), (.55, HO, 1), *[(.7 + i * .15, B(HO, TWO(6 - i, 20 + 2 * i, 24), SAG((-1) ** i, 10), body=(10 + i, 0, 0))) for i in range(6)], (1.7, B(ARMS), 1), (1.95, B(TREE)))
    s.take('bramble_swipe', 'attack', (0, 0), (.15, 6), (.36, 12), (.47, 19), (.7, 26), over=[(0, {}), (6, dict(body=(-6, 20, 0), root_pos=(0, 0, 2))), (12, dict(body=(14, -16, 0), root_pos=(0, 0, -5)), 1), (15, dict(body=(-2, -20, 0), root_pos=(0, 0, 0))), (19, dict(body=(18, 18, 0), root_pos=(0, 0, -6)), 1), (26, {})])
    FALLEN = lambda p, y: B({'@fly': 1}, root=(p, 0, 0), root_pos=(0, y, 0), ra=(-168, 0, 10), la=(-168, 0, -10), head=(-6, 0, 0)); W = lambda x, y, z: B(RT(-x, y, z))
    add(r, combo('roots_remember', *[(B(ROOT, body=(24, 0, 0), root_pos=(0, -2, -2)), B(ROOT, TWO(9 + i, 0, 18), SAG(q), body=(36 + 2 * i, 0, 0))) for i, q in enumerate(alt(3))], (ROOT, ARMS)),
        combo('a_tree_falls', (B(TREE, root=(-14, 0, 0), root_pos=(0, 0, 0)), FALLEN(84, 5)), (FALLEN(76, 5), FALLEN(85, 5))),
        combo('swarm_from_the_hollow', *[(B(TWO(5, 26, 10), body=(14, 0, 0)), B(TWO(18, 28, 8), SAG(q, 10), body=(-12, 6 * q, 0))) for q in alt(4)]),
        combo('antlers_like_branches', *[(B({'@rl': (0, 4, 5 * q)}, TWO(12, 12, -4), body=(24, 0, 0), head=(6, 0, 0)), B({'@ll': (0, 4, 5 * q)}, TWO(12, 12, -6), body=(40, 10 * q, 0), head=(16, 0, 12 * q), root_pos=(0, -1, -5))) for q in alt(3)], (B(TWO(12, 10, -4), body=(50, 0, 0), head=(20, 0, 0), root_pos=(0, -3, 0)), B(TWO(18, 40, 6), body=(-16, 0, 0), head=(-20, 0, 0), root_pos=(0, 1, -4)))),
        combo('the_forest_leans_in', *[(TREE, B(TREE, SAG(q, 12), root=(4 + 5 * i, 0, 5 * q), body=(6 * i, 0, 0))) for i, q in enumerate(alt(2))], (B(ARMS), B(TWO(12, 28, 20), body=(24, 0, 0), head=(-14, 0, 0), root_pos=(0, 0, -6)))),
        combo('splinter_burst', *[(B(TWO(3, 26, 9), body=(20, 0, 0), head=(16, 0, 0), root_pos=(0, -2, 0)), B(ARMS, TWO(22, 34 + 6 * i, 6), SAG(q))) for i, q in enumerate(alt(3))]),
        bind('made_into_a_tree', B(TWO(16, 34, 18), body=(-2, 0, 0)), HO, [B(HO, RT(-4, 10, 25), SAG(1)), B(HO, LT(4, 12, 25), SAG(-1))], B(HO, TWO(12, 34, 22), body=(2, 0, 0)), B(HO, TWO(10, 38, 24), body=(6, 0, 0), head=(-10, 0, 0), horn_r=(0, 0, 16), horn_l=(0, 0, -16))),
        bind('bough_noose', B(TWO(14, 44, 16), body=(-6, 0, 0)), NO, [B(NO, AT(1, 1.3, 1, 8), SAG(1)), B(NO, AT(1, 1.3, 1, 10), SAG(-1), body=(0, 0, 0))], B(NO, AT(1.1, 1.3, 1, 10), body=(-2, 0, 0), head=(6, 0, 12)), B(NO, AT(.8, 1.3, 1, 8), body=(10, 0, 0), head=(6, 0, 0))),
        seq('eyes_in_the_bark', (4, TREE), (9, TREE), (18, B(TREE, SAG(1, 4))), (27, B(TREE, SAG(-1, 4))), (33, B(TWO(20, 32, 14), body=(30, 0, 0), head=(-20, 0, 0), root_pos=(0, 0, -9), horn_r=(0, 0, 16), horn_l=(0, 0, -16)), 1), *shake(33, B(TWO(20, 32, 14), body=(30, 0, 0), head=(-20, 0, 0), root_pos=(0, 0, -9), horn_r=(0, 0, 16), horn_l=(0, 0, -16)), 7)),
        maul('grown_through', B(TWO(16, 34, 18), body=(-2, 0, 0)), GR, (B(GR, RT(-12, 10, 6), body=(2, 10, 0)), B(GR, RT(0, 24, 30), body=(14, -10, 0))), (B(GR, RT(0, 24, 28)), B(GR, RT(0, 34, 28), LT(4, 14, 26), SAG(1))), (B(GR, TWO(3, 26, 26)), B(GR, TWO(3, 40, 24), LT(3, 8, 24), body=(6, 0, 0))), (B(GR, RT(-4, 30, 26)), B(GR, RT(-22, 38, 10), LT(4, 22, 26), body=(-4, 18, 0), head=(-6, 0, 12)))),
        hits('stuck_in_the_trunk', (B(TREE, TWO(12, 20, 4)), B(TWO(12, 16, 4), body=(-10, 0, 8), root_pos=(0, 0, 2), **SAG(1))), (B(LT(20, 40, 0), body=(0, -20, 0)), B(LT(-4, 24, 24), body=(12, 20, 0), root_pos=(0, 0, -5))), (ARMS, B(TWO(5, 16, 24), body=(24, 0, 0), root_pos=(0, 0, -6), head=(-10, 0, 0)))),
        hits('lost_in_the_woods', *[(TREE, B(TREE, SAG(q, 10), root=(0, 30 * q, 0), body=(4 * i, 0, 0))) for i, q in enumerate(alt(3))], (B(TREE, TWO(12, 54, -4), body=(-10, 0, 0)), B(TWO(4, 18, 24), body=(26, 0, 0), root_pos=(0, 0, -6), head=(-10, 0, 0)))))
    LIFE['wood_shade'] = lambda: three([(10, B(TREE, TWO(14, 46, 0))), (20, B(TREE, SAG(1, 10))), (30, B(TREE, SAG(-1, 10))), (40, B(LT(6, 28, 16), body=(6, 0, 0), head=(12, 10, 0)))],
        [(9, ROOT), (18, B(ROOT, SAG(1))), (26, ARMS), (36, B(ARMS, SAG(-1), body=(-10, 0, 0)))],
        [(5, B(TREE, root=(-10, 0, 0))), (9, B(TREE, root=(-6, 0, 6))), (19, FALLEN(84, 5), 1), (22, FALLEN(78, 5)), (26, FALLEN(85, 5), 1)])
    s.done()
NEW = [midnight_lurker, omineye, obfuscated, void_stalker, soul_weaver, masked_hunter, false_hydra, maniac, death_maw, hollowed, forsaken, wood_shade]
