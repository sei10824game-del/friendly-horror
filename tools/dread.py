"""Crawling Dread が無い時の独自デザイン4体のモーション(基本・合間・反撃・技)。技の時刻は Java が正。"""
from life import *
from cruel import maul

# 肩(x, y, z), 上腕, 前腕, 腰の軸(y, z), 腕の元の向き(0=垂れている, 90=前へ伸びている)
ARM = dict(hauler=((16, 24.6, -6), 17, 23, (16, 10), 90), pickett=((13, 35, -1), 18, 16, (14, 6), 0), tangle=((9.4, 30, -3), 11, 18, (24, 0), 0), true_form=((48, 152, 10), 72, 74, (150, 60), 0))
def hands(k, y, z, lean=0, gap=3, drop=0, hi=False, only=None):
    """両手(only='r'/'l' なら片手)が、足元から高さ y・前 z(px) の所へ届く腕の角度。lean=腰のかがみ, drop=沈み, hi=ひじを上へ張る。"""
    (sx, sy, sz), a, b, (py, pz), rest = ARM[k]; f = math.radians(lean); dy, dz = sy - py, sz - pz
    sy, sz = py + dy * math.cos(f) + dz * math.sin(f) - drop, pz + dz * math.cos(f) - dy * math.sin(f); o = {}
    for s, n in ((-1, 'r'), (1, 'l')):
        if only and n != only: continue
        X, Y, Z = s * (gap - sx), y - sy, -z - sz; w = 1 if Z <= 0 else -1; D = min(math.sqrt(X * X + Y * Y + Z * Z), a + b - .5); D = max(D, abs(a - b) + .5)
        th = w * math.atan2(math.hypot(X, Z), -Y); be = math.acos((a * a + D * D - b * b) / (2 * a * D)); el = math.pi - math.acos((a * a + b * b - D * D) / (2 * a * b)); q = 1 if hi else -1
        o[n + 'a'] = (round(rest - math.degrees(th + q * be) - lean, 1), round(-math.degrees(math.atan2(w * X, -w * Z)), 1), 0); o[n + 'f'] = (round(q * math.degrees(el) - rest, 1), 0, 0)
    return {**o, 'body': (lean, 0, 0), 'root_pos': (0, -drop, 0)}
def gait(k, front, back, y, up, lean, gap, drop, *over, hi=False):
    """両手だけで這う歩み。着いた手は地面に置いたまま体の下を後ろへ流れ、浮いた手が前へ出る。over=右手が前・右手が下・左手が前・左手が下 の時の体。"""
    def P(n, y, z): o = hands(k, y, z, lean=lean, gap=gap, drop=drop, hi=hi, only=n); return {**o, n + 'h': (round(-(lean + o[n + 'a'][0] + o[n + 'f'][0]), 1), 0, 0)}
    mid = (front + back) / 2; F = [('r', 'l', front, back, 0), ('r', 'l', mid, mid, up), ('l', 'r', front, back, 0), ('l', 'r', mid, mid, up)]
    return [B(P(a, y, za), P(b, y + u, zb), o) for (a, b, za, zb, u), o in zip(F, over)]
at = lambda k, up, fwd, **o: hands(k, (up + .95) * 16, (fwd + .3) * 16, **o)      # ExtraMoves の「高さ・前」で捕まえている相手の胴
W = lambda p, n, q, k=8: {f'{p}{i + 1}': (0, k * q * (-1) ** i, 0) for i in range(n)}   # 引きずる綱のうねり

def hauler(Rig):
    r = Rig('hauler', {k: k for k in 'root body neck head jaw ra rf rh la lf lh c1 c2 c3 d1 d2 d3 d4'.split()}); H = lambda *a, **o: at('hauler', *a, **o)
    T = lambda q, k=8: {**W('c', 3, q, k), **W('d', 4, -q, k)}
    RE = lambda a=26, b=30: dict(ra=(-a, 10, 0), rf=(-b, 0, 0), la=(a * .5, 6, 0), lf=(b * .7, 0, 0)); G = lambda q, a=26, b=30: RE(a, b) if q > 0 else mir(RE(a, b))      # 片手を前へ、もう片手で体を引く
    BD = lambda q, x, y, z, **o: B(T(q, o.pop('w', 8)), body=(x, y, z), **o)
    loop(r, 'idle', 3.8, B(T(1, 3), jaw=(5, 0, 0)), B(T(0), jaw=(12, 0, 0), body=(-3, 0, 1.5), neck=(-4, 0, 0), head=(3, 9, 3), root_pos=(0, -.8, 0)), B(T(-1, 3), jaw=(5, 0, 0)), B(T(0), jaw=(10, 0, 0), body=(-2, 0, -1.5), head=(3, -9, -3), root_pos=(0, -.8, 0)))
    loop(r, 'walk', 1.7, *gait('hauler', 33, 9, 1.6, 9, 3, 16, 0, BD(1, 3, 7, 3, head=(-2, -7, -3)), BD(0, 0, 0, -3, root_pos=(0, 1.6, -1), jaw=(8, 0, 0)), BD(-1, 3, -7, -3, head=(-2, 7, 3)), BD(0, 0, 0, 3, root_pos=(0, 1.6, -1), jaw=(8, 0, 0)), hi=True))
    loop(r, 'run', .76, *gait('hauler', 38, 4, 1.6, 15, 6, 17, 0, BD(1, 6, 12, 6, w=16, head=(-10, -12, -6), jaw=(26, 0, 0)), BD(0, -6, 0, -6, root_pos=(0, 4.5, -2), jaw=(12, 0, 0)), BD(-1, 6, -12, -6, w=16, head=(-10, 12, 6), jaw=(26, 0, 0)), BD(0, -6, 0, 6, root_pos=(0, 4.5, -2), jaw=(12, 0, 0)), hi=True))
    loop(r, 'crawl', 1.2, *gait('hauler', 38, 14, 1.6, 6, 2, 20, 17, *[BD(q, 2, 6 * q, 2 * q, neck=(26, 0, 0), head=(-24, -6 * q, 0), jaw=(14, 0, 0)) for q in (1, .3, -1, -.3)], hi=True))
    UPR = dict(ra=(-96, 24, 0), rf=(-40, 0, 0)); SW = B(UPR, body=(-8, 24, 8), head=(0, -20, 0)); HT = B(ra=(-8, -34, 0), rf=(-24, 0, 0), body=(8, -26, -6), head=(-6, 22, 0), jaw=(18, 0, 0))
    BOTH = B(A(-104, 18), FA(-46), body=(-26, 0, 0), neck=(-10, 0, 0), head=(16, 0, 0), root_pos=(0, 5, 3), jaw=(30, 0, 0)); SLAM = B(A(6, -10), FA(-24), body=(10, 0, 0), neck=(12, 0, 0), head=(-8, 0, 0), root_pos=(0, -3, -4), jaw=(6, 0, 0))
    once(r, 'appear', 1.3, (0, dict(root_pos=(0, -58, 0))), (.4, B(ra=(-60, 0, 0), rf=(-40, 0, 0), root_pos=(0, -40, 0))), (.6, B(ra=(-4, 0, 0), la=(-60, 0, 0), lf=(-40, 0, 0), root_pos=(0, -30, 0), body=(-20, 0, 10)), 1), (.85, B(A(-4), body=(-24, 0, 0), root_pos=(0, -12, 0), jaw=(30, 0, 0)), 1), (1.1, B(SLAM), 1))
    once(r, 'vanish', 1.0, (.35, B(A(-30, 20), body=(-14, 0, 0), root_pos=(0, -10, 2))), (1.0, B(A(-90, 0), FA(0), body=(-30, 0, 0), root_pos=(0, -66, 6)), 1), hold=True)
    once(r, 'omen', 1.5, (.3, B(UPR, body=(0, 10, 4))), (.42, B(ra=(-2, 0, 0), body=(4, -6, -3), root_pos=(0, -1, 0)), 1), (.8, B(mir(UPR), body=(0, -10, -4))), (.92, B(la=(-2, 0, 0), body=(4, 6, 3), root_pos=(0, -1, 0)), 1), (1.25, B(head=(-6, 0, 20), jaw=(30, 0, 0))))
    once(r, 'startled', 1.5, (.08, B(BOTH, jaw=(44, 0, 0))), *[(.2 + i * .1, B(BOTH, head=(10, 0, 9 * (-1) ** i), jaw=(40, 0, 0))) for i in range(8)], (1.2, B(SLAM), 1))
    once(r, 'annihilate', 2.2, (.3, H(1.2, 2.2, gap=16)), *[(.5 + i * .15, B(H(1.2, 2.2, gap=9 - i), jaw=(8 * i, 0, 0), head=(0, 0, 8 * (-1) ** i))) for i in range(6)], (1.6, B(H(1.2, 2.2, gap=0), body=(6, 0, 0), jaw=(50, 0, 0), neck=(14, 0, 0)), 1), (1.9, B(SLAM)))
    GR = H(1.2, 2.2, gap=5); LB_ = H(1, 2, gap=6)
    add(r, combo('bucket_swipe', (SW, HT), (mir(SW), mir(HT))),
        combo('dead_weight', (BOTH, SLAM), (B(A(-20, 0), FA(-40), root_pos=(0, 1, -7), body=(-6, 0, 0)), B(A(24, -14), FA(30), root_pos=(0, -4, -10), body=(13, 0, 0), neck=(16, 0, 0), jaw=(36, 0, 0)))),
        combo('haul_in', (B(ra=(-20, 40, 0), rf=(60, 0, 0), body=(-4, 28, 0)), B(ra=(-20, -14, 0), rf=(-86, 0, 0), body=(6, -22, 0), root_pos=(0, 0, -5), head=(0, 18, 0))), (B(ra=(20, 10, 0), rf=(20, 0, 0), body=(-10, 20, 0), neck=(-20, 0, 0), jaw=(40, 0, 0)), B(A(10, 16), FA(10), body=(14, 0, 0), neck=(26, 0, 0), head=(-10, 0, 0), root_pos=(0, -1, -9), jaw=(2, 0, 0)))),
        combo('plow_through', *[(B(G(-s, 44, 50), T(-s, 18), root_pos=(0, 5, 0), body=(-8, 0, 8 * s)), B(G(s, 44, 50), T(s, 18), root_pos=(0, -2, -6), body=(10, 12 * s, 0), head=(-8, -8 * s, 0), jaw=(30, 0, 0))) for s in alt(5)]),
        combo('thud_behind_you', *[(B(UPR if s > 0 else mir(UPR), body=(0, 10 * s, 4 * s), head=(20, 0, 0)), B({'ra' if s > 0 else 'la': (-2, 0, 0)}, body=(4, -4 * s, 0), root_pos=(0, -1.5, 0), head=(24, 0, 6 * s))) for s in alt(3)], (BOTH, SLAM)),
        combo('steam_vent', *[(B(body=(-12 - 3 * i, 0, 0), neck=(-14, 0, 0), jaw=(4, 0, 0)), B(body=(10, 0, 4 * s), neck=(20, 0, 0), head=(-6, 16 * s, 0), jaw=(48, 0, 0), root_pos=(0, -2, -2))) for i, s in enumerate(alt(3))]),
        bind('slow_crush', B(A(-46, 34), FA(-30), body=(-8, 0, 0), jaw=(30, 0, 0)), B(GR, neck=(6, 0, 0)), [B(H(1.2, 2.2, gap=3), root=(0, 0, 3)), B(H(1.2, 2.2, gap=1), root=(0, 0, -3), jaw=(18, 0, 0)), B(H(1.2, 2.2, gap=-1), jaw=(30, 0, 0))], B(GR, neck=(24, 0, 0), head=(-14, 0, 0), jaw=(50, 0, 0)), dict(neck=(-12, 0, 0), head=(10, 0, 16))),
        bind('under_the_bulk', BOTH, B(H(-.7, 1.8, gap=12), body=(16, 0, 0), root_pos=(0, -5, -8), neck=(18, 0, 0)), [dict(body=(20, 0, 7), root_pos=(0, -6, -9)), dict(body=(20, 0, -7), root_pos=(0, -6, -9))], B(H(-.7, 1.8, gap=14), body=(16, 0, 0), root_pos=(0, -5, -6), neck=(40, 0, 0), head=(-10, 0, 0), jaw=(46, 0, 0)), dict(neck=(-10, 0, 0))),
        seq('porthole', (4, dict(root_pos=(0, -30, 0), body=(-20, 0, 0))), (8, B(A(-20, -20), FA(-30), root_pos=(0, -10, -4), neck=(10, 0, 0)), 1), (24, B(A(-20, -20), FA(-30), root_pos=(0, -6, -5), neck=(14, 0, 0), head=(0, 0, 24))), (30, B(A(-30, 30), body=(8, 0, 0), neck=(20, 0, 0), jaw=(50, 0, 0), root_pos=(0, 0, -7)), 1), *shake(30, B(A(-30, 30), body=(8, 0, 0), neck=(20, 0, 0), jaw=(50, 0, 0), root_pos=(0, 0, -7)), 8, 'head', 5)),
        maul('limbs_like_branches', B(A(-46, 34), FA(-30), body=(-8, 0, 0)), LB_,
            (B(LB_, body=(0, 6, 0)), B(LB_, ra=(-30, 50, 0), rf=(-30, 0, 0), body=(0, 22, 6), jaw=(24, 0, 0))), (B(LB_, body=(0, -6, 0)), B(LB_, la=(-30, -50, 0), lf=(-30, 0, 0), body=(0, -22, -6), jaw=(24, 0, 0))),
            (B(H(1.3, 2, gap=10)), B(H(1, 2, gap=1), jaw=(40, 0, 0))), (B(H(1.9, 1.8, gap=5), body=(-12, 0, 0), jaw=(10, 0, 0)), B(H(-.4, 2, gap=5), body=(12, 0, 0), root_pos=(0, -3, -4), jaw=(44, 0, 0)))),
        hits('dents_nothing', (B(body=(0, 0, 0)), B(body=(-5, 0, 3), head=(0, 0, -14), root_pos=(0, 0, 1))), (SW, B(HT, ra=(6, -14, 0), rf=(-10, 0, 0))), (B(BOTH, body=(-30, 0, 0)), SLAM)),
        hits('no_wall_is_enough', *[(B({n + 'a': (-60, 0, 0), n + 'f': (-10, 0, 0)}, body=(-6, 14 * s, 0)), B({n + 'a': (-24, -6 * s, 0), n + 'f': (-70, 0, 0)}, body=(8, -14 * s, 0), root_pos=(0, 0, -5), head=(0, 10 * s, 0), jaw=(16, 0, 0))) for n, s in zip('rlr', alt(3))], (B(BOTH, root_pos=(0, 6, 6)), B(SLAM, root_pos=(0, -2, -12), jaw=(50, 0, 0)))))
    LIFE['hauler'] = lambda: three([(10, B(head=(10, 34, 0), neck=(6, 8, 0))), (24, B(head=(10, 38, 14), neck=(6, 8, 0), jaw=(16, 0, 0))), (34, B(head=(10, -34, 0), neck=(6, -8, 0))), (44, B(head=(10, -38, -14), neck=(6, -8, 0), jaw=(20, 0, 0)))],
        [(6, BOTH), (10, SLAM, 1), (16, BOTH), (20, SLAM, 1), (28, B(BOTH, body=(-30, 0, 0), jaw=(50, 0, 0))), (34, B(BOTH, body=(-30, 0, 0), jaw=(44, 0, 0), head=(16, 0, 12)))],
        [(6, B(ra=(30, 40, 0), rf=(40, 0, 0), body=(4, 0, 14), head=(0, 0, 20))), (14, B(A(30, 60), FA(50), root_pos=(0, -5, 0), body=(6, 0, 10), jaw=(40, 0, 0)), 1), (22, B(A(20, 70), FA(60), root_pos=(0, -7, -3), body=(8, 0, 16), neck=(34, 0, 0), head=(10, 0, 30), jaw=(50, 0, 0)), 1)])
    done(r)

def pickett(Rig):
    r = Rig('pickett', {k: k for k in 'root body head jaw hat ra rf rh la lf lh c1 c2 c3 d1 d2 d3 lamp'.split()}); H = lambda *a, **o: at('pickett', *a, **o)
    T = lambda q, k=10: {**W('c', 3, q, k), **W('d', 3, -q, k)}
    G = lambda q, a, lean, **k: B(T(q), ra=(-lean - a * q, 0, 0), la=(-lean + a * q, 0, 0), rf=(-14 * max(0, q), 0, 0), lf=(-14 * max(0, -q), 0, 0), body=(lean, 6 * q, 6 * q), head=(-lean * .9, -6 * q, -5 * q), **k)
    loop(r, 'idle', 3.4, B(T(1, 3), head=(0, 0, 4)), B(T(-1, 3), head=(0, 10, -5), body=(2, 0, 2), jaw=(5, 0, 0)), B(T(1, 3), head=(4, -8, 8), body=(0, 0, -1)))
    loop(r, 'walk', 1.2, *gait('pickett', 14, -6, 1.4, 7, 10, 13, 1.5, *[B(T(q), body=(10, 6 * q, 6 * q), head=(-9, -6 * q, -5 * q)) for q in (1, .3, -1, -.3)]))
    loop(r, 'run', .56, B(A(-74, 6), FA(-10), T(1, 16), body=(26, 0, 0), head=(-24, 0, 5), root_pos=(0, 0, 0), jaw=(18, 0, 0)), B(A(-30, 4), T(0), body=(14, 0, 0), head=(-14, 0, 0), root_pos=(0, -1, 0)), B(A(24, 4), FA(-20), T(-1, 16), body=(22, 0, 0), head=(-20, 0, -5), root_pos=(0, 5, 0), jaw=(26, 0, 0)))
    loop(r, 'crawl', 1.0, *gait('pickett', 52, 28, 1.4, 6, 64, 15, 8, *[B(T(q), body=(64, 0, 6 * q), head=(-56, 0, 7 * q), c1=(-56, 10 * q, 0), d1=(-56, -10 * q, 0), jaw=(10, 0, 0)) for q in (1, .3, -1, -.3)], hi=True))
    R_ = B(ra=(-150, 30, 10), body=(-6, 30, 0), head=(0, -20, 0)); RH = B(ra=(-52, -36, 0), rf=(-10, 0, 0), body=(20, -30, 0), head=(-10, 24, 0), jaw=(16, 0, 0)); UPP = B(A(-172, 0, 10), body=(-16, 0, 0), head=(-10, 0, 0), jaw=(30, 0, 0)); DWN = B(A(-60, -10), body=(38, 0, 0), head=(-26, 0, 0), root_pos=(0, -2, -3), jaw=(6, 0, 0))
    once(r, 'appear', 1.2, (0, dict(root_pos=(0, -64, 0))), (.4, B(A(-176, 0, 8), root_pos=(0, -44, 0))), (.6, B(A(-120, 0, 30), root_pos=(0, -28, 0)), 1), (.9, B(A(-20, 0, 14), body=(10, 0, 0), root_pos=(0, 2, 0), jaw=(30, 0, 0)), 1), (1.05, B(head=(0, 0, 26))))
    once(r, 'vanish', 1.0, (.35, B(A(-70, -10), body=(30, 0, 0), head=(-20, 0, 0))), (1.0, B(A(-176, 0, 8), body=(8, 0, 0), root_pos=(0, -70, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.3, dict(head=(0, 0, 30))), (.6, dict(head=(0, 0, 34), jaw=(24, 0, 0))), (.75, dict(head=(0, 0, 34), jaw=(0, 0, 0)), 1), (.9, dict(head=(0, 0, 34), jaw=(24, 0, 0))), (1.05, dict(head=(0, 0, 34), jaw=(0, 0, 0)), 1), (1.3, dict(head=(0, 0, -20))))
    J = lambda q: B(A(-128, 0, 34), body=(-18, 0, 0), head=(-10, 0, 10 * q), jaw=(20 + 14 * q, 0, 0), hat=(0, 0, 8 * q))
    once(r, 'startled', 1.5, (.08, J(1)), *[(.2 + i * .1, J((-1) ** i)) for i in range(8)], (1.2, dict(head=(0, 0, 30))))
    once(r, 'annihilate', 2.2, (.3, H(.4, 1.4, gap=14)), *[(.5 + i * .15, B(H(.4, 1.4, gap=8 - i), jaw=(30 if i % 2 else 4, 0, 0), head=(0, 0, 12 * (-1) ** i))) for i in range(6)], (1.6, B(H(.4, 1.4, gap=16), body=(12, 0, 0), jaw=(44, 0, 0)), 1), (1.9, B(head=(0, 0, 26))))
    ROPE = lambda q: {**{f'c{i}': (0, 26 * q, 0) for i in (1, 2, 3)}, **{f'd{i}': (0, 20 * q, 0) for i in (1, 2, 3)}}
    PASS = lambda s: B(G(s, 30, 40), c1=(-36, 0, 0), body=(44, 14 * s, 0), head=(-34, 30 * s, 0), root_pos=(0, -4, 0)); BIG = H(.5, 1.4, gap=5)
    add(r, combo('mallet_hands', (R_, RH), (mir(R_), mir(RH)), (UPP, DWN)),
        combo('open_cave_charge', *[(B(A(20, 6), FA(-20), T(-1, 14), body=(16, 0, 0), root_pos=(0, 5, 0)), B(A(-70, 6), T(1, 14), body=(28, 0, 6 * s), head=(-22, 0, 8 * s), root_pos=(0, -1, -4), jaw=(24, 0, 0))) for s in alt(4)], (UPP, B(DWN, root_pos=(0, -2, -8)))),
        seq('out_of_the_rock', (6, B(A(-170), body=(10, 0, 0), root_pos=(0, -66, 0)), 1), (11, B(A(-176), root_pos=(0, -66, 0))), (14, B(A(-176, 0, 14), body=(-8, 0, 0), root_pos=(0, 6, 0), jaw=(40, 0, 0)), 1), (19, B(UPP, root_pos=(0, 5, 2))), (23, DWN, 1), (28, DWN)),
        combo('sniff_sniff', *[(B(A(-20), body=(12, 0, 0), head=(-26, 14 * s, 0)), B(A(-40), body=(32, 0, 0), head=(-8, 10 * s, 14 * s), root_pos=(0, -1, -3))) for s in alt(3)], (B(A(-10, 0, 10), body=(-10, 0, 0), head=(-26, 0, 0), jaw=(46, 0, 0)), B(A(-56, -10), body=(40, 0, 0), head=(-16, 0, 0), root_pos=(0, -1, -8), jaw=(0, 0, 0)))),
        combo('trailing_rope', (B(ROPE(-1), root=(0, -40, 0), ra=(-20, 20, 0), body=(10, 0, 0)), B(ROPE(1), root=(0, 165, 0), A=0, ra=(-30, 0, 20), la=(-30, 0, -20), body=(14, 0, -10))), (B(ROPE(1), root=(0, 175, 0), body=(10, 0, 0)), B(ROPE(-1), root=(0, -30, 0), ra=(-30, 0, 20), la=(-30, 0, -20), body=(14, 0, 10), jaw=(24, 0, 0)))),
        combo('wrong_voice', *[(B(la=(-126, 46, 0), lf=(-70, 0, 0), head=(0, 0, 20 * s)), B(la=(-126, 46, 0), lf=(-70, 0, 0), head=(-10, 0, 26 * s), jaw=(34, 0, 0), body=(-4, 0, 0))) for s in alt(3)]),
        bind('hole_too_small', B(A(-150, 0, 20), body=(-10, 0, 0), jaw=(30, 0, 0)), B(H(-.6, 1.5, lean=42), head=(-20, 0, 0)), [B(H(-.6, 1.3, lean=46), head=(-26, 0, 12), jaw=(20, 0, 0)), B(H(-.6, 1.6, lean=40), head=(-14, 0, -12), jaw=(4, 0, 0))], B(H(-.6, 1.5, lean=34), head=(10, 0, 0), jaw=(46, 0, 0)), dict(head=(-40, 0, 0))),
        bind('big_smile', B(A(-100, 40), body=(-6, 0, 0)), BIG, [B(H(.5, 1.2, gap=4), head=(6, 0, 16)), B(H(.5, 1.1, gap=3), head=(8, 0, -16), jaw=(10, 0, 0))], B(H(.5, 1.1, gap=5), head=(10, 0, 0), jaw=(44, 0, 0)), dict(head=(4, 0, 30))),
        seq('behind_the_sign', (4, dict(root=(0, 180, 0))), (8, B(A(-10), root=(0, 180, 0)), 1), (24, B(A(-10), root=(0, 180, 0), head=(0, 0, 14))), (27, dict(root=(0, 60, 0))), (28, B(A(-96, 14), body=(20, 0, 0), jaw=(46, 0, 0)), 1), *shake(28, B(A(-96, 14), body=(20, 0, 0), jaw=(46, 0, 0)), 8, 'head', 7)),
        maul('half_like_me', B(A(-100, 40), body=(-6, 0, 0)), H(.3, 1.4, gap=5), (B(H(.5, 1.4, gap=5)), {**H(1, 1.4, gap=5, only='r'), **H(-.5, 1.4, gap=5, only='l'), 'body': (0, 0, 0), 'jaw': (20, 0, 0)}), ({**H(1, 1.4, gap=5, only='r'), **H(-.5, 1.4, gap=5, only='l'), 'head': (0, 0, 12)}, {**H(1.3, 1.4, gap=5, only='r'), **H(-.8, 1.4, gap=5, only='l'), 'body': (0, 0, 0), 'head': (0, 0, -12)}),
            ({**H(1, 1.4, gap=2, only='r'), **H(-.5, 1.4, gap=2, only='l'), 'body': (10, 0, 0)}, B(ra=(-120, 50, 30), rf=(-30, 0, 0), la=(-40, -50, -30), lf=(-20, 0, 0), body=(-14, 0, 0), head=(-20, 0, 0), jaw=(46, 0, 0)))),
        hits('splinter_laugh', (B(body=(-4, 0, 0)), B(body=(-18, 12, 0), head=(-20, 0, 24), jaw=(40, 0, 0), hat=(-10, 0, 14))), (B(A(-20, 0, 20), body=(6, 0, 0), jaw=(2, 0, 0)), B(A(-60, 0, 70), body=(-12, 0, 0), head=(-14, 0, -24), jaw=(44, 0, 0))), (R_, B(RH, root_pos=(0, 0, -4)))),
        hits('hide_and_seek', (PASS(-1), PASS(1)), (PASS(1), PASS(-1)), (B(A(-14), body=(14, 0, 0), head=(-10, 0, 0)), B(A(-14), body=(14, 0, 0), head=(-10, 0, 34))), (B(A(-20), body=(20, 0, 0), head=(-12, 0, 34), root_pos=(0, -4, 3)), B(A(-90, 20), body=(26, 0, 0), head=(-14, 0, 0), jaw=(48, 0, 0), root_pos=(0, 0, -6)))))
    LIFE['pickett'] = lambda: three([(8, B(ra=(-150, 40, 0), rf=(-50, 0, 0), head=(6, 0, 0))), *[(12 + i * 5, B(ra=(-150, 40, 0), rf=(-50 - 14 * (i % 2), 0, 0), hat=(-8 * (i % 2), 0, 0), head=(6, 0, 0))) for i in range(4)], (36, B(head=(0, 0, 24), jaw=(16, 0, 0)))],
        [(6, B(A(-90, 50), body=(-4, 0, 0))), *[(9 + i * 4, B(A(-86, -14 if i % 2 else 34), body=(-4, 0, 5 * (-1) ** i), head=(0, 0, 14 * (-1) ** i), jaw=(24 * (i % 2), 0, 0))) for i in range(6)], (36, B(head=(0, 0, 30)))],
        [(6, B(ra=(30, 0, 40), body=(4, 0, -16), head=(0, 0, 20))), (13, B(A(-60, 0, 60), body=(60, 0, -20), root_pos=(0, -5, 0), jaw=(30, 0, 0)), 1), (22, B(A(-100, 0, 70), body=(78, 0, -10), root_pos=(0, -9, 0), head=(20, 40, 0), hat=(40, 0, 30), jaw=(50, 0, 0)), 1)])
    done(r)

def tangle(Rig):
    r = Rig('tangle', {k: k for k in 'root body head eye ant r1a r1b l1a l1b r2a r2b l2a l2b ra rf rh la lf lh'.split()}); H = lambda *a, **o: at('tangle', *a, **o)
    def L(q=0, a=20, up=16, sp=0):
        """四本の脚。対角の2本ずつを前後に運ぶ。sp=外への張り。"""
        o = {}
        for n, s, d in (('r1', 1, 1), ('l2', -1, 1), ('l1', -1, -1), ('r2', 1, -1)):
            g = d * q; o[n + 'a'] = (0, -s * a * g, s * (up * max(0, g) + sp)); o[n + 'b'] = (0, 0, -s * (up * .7 * max(0, g) + sp))
        return o
    E = lambda x=0, y=0, k=1: dict(eye_pos=(x, y, 0), eye_scl=(1, k, 1)); ARMS = lambda q=0: dict(ra=(6 * q, 0, 6), rf=(-14, 0, 0), rh=(10 * q, 0, 0), la=(-6 * q, 0, -6), lf=(-14, 0, 0), lh=(-10 * q, 0, 0))
    loop(r, 'idle', 3.6, B(L(), ARMS(1), E(0)), B(L(), ARMS(-1), E(2, 1), head=(0, 6, 3), root_pos=(0, -1, 0)), B(L(), ARMS(1), E(2, 1, .1)), B(L(), ARMS(-1), E(-2.4, -1), head=(3, -6, -3), root_pos=(0, .6, 0)))
    loop(r, 'walk', .9, B(L(1), ARMS(1), head=(2, 0, 4)), B(L(0), ARMS(0), root_pos=(0, 1, 0)), B(L(-1), ARMS(-1), head=(2, 0, -4)), B(L(0), ARMS(0), root_pos=(0, 1, 0)))
    loop(r, 'run', .36, *[B(L(q, 34, 30), A(-50 + 30 * q, 0, 20), FA(-30), E(0, 0), head=(10, 5 * q, 8 * q), body=(8, 0, 0), root_pos=(0, 1 + q, 0), ant=(-20, 0, 0)) for q in (1, -1)])
    loop(r, 'crawl', .7, *[B(L(q, 24, 10, 14), ARMS(q), root_pos=(0, -8, 0), head=(4, 0, 5 * q), ant=(-70, 0, 0)) for q in (1, -1)])
    UPL = lambda k=1: B(L(0, sp=24 * k), root_pos=(0, 8 * k, 0)); LOWW = lambda k=1: B(L(0, sp=-14 * k), root_pos=(0, -9 * k, 0))
    once(r, 'appear', 1.2, (0, B(LOWW(1.4), E(k=.02), root_pos=(0, 60, 0))), (.4, B(L(0, sp=30), E(k=.02), root_pos=(0, 24, 0), root=(0, 0, 14)), 1), (.6, B(LOWW(), E(k=.02)), 1), (.8, B(L(), E(k=.02))), (.86, B(L(), E(k=1.1), head=(0, 0, 10))), (1.05, B(L(), E(2), head=(0, 0, -6))))
    once(r, 'vanish', 1.0, (.3, B(L(), E(k=.04))), (.5, B(LOWW(), E(k=.04)), 1), (1.0, B(L(0, sp=40), E(k=.02), root_pos=(0, 74, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.2, B(E(k=.05))), (.26, B(E(k=1), head=(0, 0, 14))), (.5, B(E(k=.05), head=(0, 0, 14))), (.56, B(E(k=1), head=(0, 0, -14))), (1.1, B(E(0, 0, 1.1), head=(6, 0, -14), body=(4, 0, 0))), (1.3, B(E(0, 0, 1.1), head=(6, 0, 0))))
    SPR = lambda q: B(UPL(), A(-150, 0, 44), FA(-20), E(1.5 * q, 0, 1.15), head=(-10, 0, 9 * q), ant=(0, 0, 14 * q))
    once(r, 'startled', 1.5, (.08, SPR(1)), *[(.2 + i * .1, SPR((-1) ** i)) for i in range(8)], (1.2, B(LOWW(.6), head=(10, 0, 0))))
    once(r, 'annihilate', 2.2, (.3, B(H(.8, 1.4, gap=12), UPL(.5))), *[(.5 + i * .15, B(H(.8, 1.4, gap=7 - i), E(0, 0, 1 + .1 * (-1) ** i), head=(0, 0, 10 * (-1) ** i))) for i in range(6)], (1.6, B(UPL(), A(-60, 60), head=(8, 0, 0), E=0), 1), (1.9, B(LOWW(.5))))
    WB = B(ra=(-150, 40, 20), rf=(-40, 0, 0), rh=(-40, 0, 0), body=(-4, 22, 0), head=(0, -16, 0)); WH = B(ra=(-84, -26, 0), rf=(6, 0, 0), rh=(8, 0, 0), body=(8, -20, 0), head=(0, 16, 0), root_pos=(0, 0, -2)); CLAP = lambda k: B(A(-90, k), FA(-10), head=(-4, 0, 0))
    CO = H(.8, 1.4, gap=2); HANG = H(1.9, 1, gap=2)
    add(r, combo('wire_whip', (WB, WH), (mir(WB), mir(WH)), (WB, WH), (B(A(-160, 20, 10), FA(-40), body=(-10, 0, 0), root_pos=(0, 3, 0)), B(A(-74, -20), body=(14, 0, 0), root_pos=(0, -3, -4)))),
        combo('cymbal_crash', (CLAP(70), B(CLAP(-24), E(0, 0, .3), root_pos=(0, -2, 0))), (B(CLAP(80), UPL(.6)), B(CLAP(-26), LOWW(.6), E(0, 0, .2), head=(10, 0, 0)))),
        combo('glitch_step', *[(B(L(s, 30, 30), root=(0, 0, 16 * s), root_pos=(5 * s, 2, 0), eye_scl=(1, .1, 1)), B(L(-s, 30, 20), root=(0, 0, -10 * s), root_pos=(-3 * s, -3, 0), head=(0, 30 * s, 14 * s))) for s in alt(3)], (B(A(-160, 30), body=(-10, 0, 0), root_pos=(0, 4, 3)), B(A(-80, -22), body=(16, 0, 0), root_pos=(0, -2, -6), head=(8, 0, 0)))),
        seq('ceiling_drop', (5, LOWW(1.2)), (8, B(UPL(), A(-170), root_pos=(0, 10, 0)), 1), (16, B(L(0, sp=34), A(-170, 0, 20), root_pos=(0, 50, 0), root=(0, 0, 180), head=(20, 0, 0))), (19, B(L(0, sp=34), A(-170, 0, 20), root_pos=(0, 50, 0), root=(0, 0, 180), head=(34, 0, 12))), (22, B(L(0, sp=34), A(-150, 0, 40), root_pos=(0, 26, 0), root=(0, 0, 40))), (24, B(LOWW(1.2), A(-40, 0, 50), head=(14, 0, 0)), 1), (29, B(LOWW(.6)))),
        combo('live_wire', *[(B(CO, head=(0, 0, 0)), B(H(.8, 1.4 + .1 * i, gap=1), E(0, 0, .3 if i % 2 else 1.1), head=(-6, 0, 12 * s), ant=(0, 0, 24 * s), root_pos=(0, .8 * s, 0))) for i, s in enumerate(alt(4))]),
        seq('no_signal', (8, B(E(k=.05), body=(-6, 0, 0), root_pos=(0, 3, 0))), (12, B(E(0, 0, 1.1), head=(8, 0, 0), root_pos=(0, 4, -2), ant=(20, 0, 0)), 1), *[(15 + i * 3, B(E(0, 0, 1.1), root_pos=(0, 4, -2), head=(8, 0, 4 * (-1) ** i))) for i in range(4)], (28, B(E(k=.05), A(-100, 40), head=(14, 0, 0), root_pos=(0, 0, -5)), 1), (33, B(E(k=.05), head=(10, 0, 0)))),
        bind('constrict', B(A(-110, 50), body=(-6, 0, 0)), CO, [B(H(.8, 1.4, gap=0), head=(4, 0, 8)), B(H(.8, 1.4, gap=-2), head=(4, 0, -8), root_pos=(0, -1, 0)), B(H(.8, 1.3, gap=-3), head=(8, 0, 12), root_pos=(0, -2, 0)), B(H(.8, 1.2, gap=-4), head=(10, 0, -12), root_pos=(0, -3, 0))], B(H(.8, 1.2, gap=2), head=(6, 0, 0), eye_scl=(1.1, 1.1, 1)), dict(eye_scl=(1, .06, 1), head=(0, 0, 20))),
        bind('hung_by_the_neck', B(A(-170, 20), root_pos=(0, 4, 0)), B(HANG, UPL(.6)), [B(HANG, UPL(.9), head=(-10, 0, 10)), B(HANG, UPL(.3), head=(-10, 0, -10))], B(HANG, UPL(.4), head=(-12, 0, 0), eye_scl=(1.1, 1.1, 1)), dict(head=(-20, 0, 24))),
        seq('on_every_channel', (4, B(E(k=.02), LOWW())), (8, B(E(k=.02), UPL(.4), head=(6, 0, 0)), 1), (20, B(E(k=.02), UPL(.4), head=(8, 0, 6))), (24, B(E(k=.02), UPL(.4), head=(8, 0, 6))), (28, B(UPL(.6), A(-120, 50), E(0, 0, 1.12), head=(10, 0, 0), root_pos=(0, 5, -6)), 1), *shake(28, B(UPL(.6), A(-120, 50), E(0, 0, 1.12), head=(10, 0, 0), root_pos=(0, 5, -6)), 9)),
        maul('pulled_tight', B(A(-110, 50), body=(-6, 0, 0)), H(.5, 1.3, gap=4), (B(ra=(-96, -10, 0), body=(4, -8, 0)), B(ra=(-60, 56, 20), rf=(-50, 0, 0), body=(-6, 24, 0), head=(0, -14, 10))), (B(la=(-96, 10, 0), body=(4, 8, 0)), B(la=(-60, -56, -20), lf=(-50, 0, 0), body=(-6, -24, 0), head=(0, 14, -10))),
            (H(.5, 1.3, gap=3), {**H(1.7, 1.3, gap=2, only='r'), **H(-.6, 1.3, gap=2, only='l'), 'root_pos': (0, 4, 0)}), ({**H(1.3, 1.2, gap=1), 'head': (6, 0, 0)}, B(H(1.4, .8, gap=6), body=(-12, 0, 0), head=(-10, 0, 24), eye_scl=(1.1, 1.1, 1)))),
        hits('cut_one_wire', (B(body=(0, 0, 0)), B(ra=(-10, 60, 30), body=(-8, 14, 0), head=(0, 0, -20), eye_scl=(1, .3, 1))), *[(B(A(-120, 40 * s), root=(0, -30 * s, 0)), B(A(-70, -50 * s), FA(10), root=(0, 36 * s, 0), head=(0, 0, 14 * s), root_pos=(0, 2, 0))) for s in alt(2)], (B(A(-170, 20), UPL(.6), body=(-10, 0, 0)), B(A(-60, 40, 30), LOWW(.8), head=(12, 0, 0)))),
        hits('outside_the_window', *[(B(L(), eye_scl=(1, .1, 1)), B(L(), head=(0, 0, 10 * s), eye_scl=(1, 1.1, 1), ant=(0, 0, 0))) for s in alt(2)], (B(eye_scl=(1, .03, 1), root_pos=(0, 3, 4), ra=(-140, 30, 0), la=(-140, -30, 0)), B(H(.6, 1.2, gap=0), head=(8, 0, 0), root_pos=(0, 0, -4)))))
    LIFE['tangle'] = lambda: three([(6, B(E(2.6))), (12, B(E(-2.6))), (18, B(E(0, 1.6))), (22, B(E(0, 0, .04))), (25, B(E(0, 0, 1))), (32, B(head=(0, 40, 0), ant=(0, 0, 16))), (40, B(head=(0, -40, 0), ant=(0, 0, -16)))],
        [(5, CLAP(60)), *[(8 + i * 4, B(CLAP(-22 if i % 2 == 0 else 50), root_pos=(0, 2 * (i % 2), 0), head=(0, 0, 10 * (-1) ** i))) for i in range(7)], (37, B(E(0, 0, 1.1)))],
        [(4, B(E(k=.3), L(0, sp=20), head=(0, 0, 20))), (8, B(E(k=1.1), root=(0, 0, -14))), (13, B(E(k=.05), L(0, sp=30), root=(0, 0, 24), root_pos=(0, -14, 0), A=0), 1), (20, B(E(k=.02), L(0, sp=40), A(20, 0, 60), root=(0, 0, 40), root_pos=(0, -18, 0), head=(0, 0, 14), ant=(0, 0, 50)), 1)])
    done(r)

def true_form(Rig):
    r = Rig('true_form', {k: k for k in 'root body neck head jaw chain hook ra rf rh la lf lh rl rs ll ls'.split()}); H = lambda *a, **o: at('true_form', *a, **o)
    LG = lambda n, a, b: {n[0] + n[1]: (a, 0, 0), n[0] + ('f' if n[1] == 'a' else 's'): (b, 0, 0)}
    def S_(q, a=15, b=22):
        """対角の2本を運ぶ歩み。上げる脚は膝を折る。"""
        o = {}
        for n, d in (('ra', 1), ('ll', 1), ('la', -1), ('rl', -1)): o.update(LG(n, -a * d * q - (b * .5 if d * q > 0 else 0), b if d * q > 0 else 0))
        return o
    HK = lambda q: dict(chain=(6 * q, 0, 8 * q), hook=(4 * q, 0, 6 * q)); LOWB = lambda k=1: B(*[LG(n, -22 * k, 44 * k) for n in ('ra', 'la', 'rl', 'll')], root_pos=(0, -11 * k, 0))
    loop(r, 'idle', 5.0, B(HK(.6), jaw=(5, 0, 0)), B(HK(-.6), jaw=(14, 0, 0), neck=(4, 0, 0), head=(4, 10, 3)), B(HK(.6), jaw=(5, 0, 0)), B(HK(-.6), jaw=(12, 0, 0), neck=(4, 0, 0), head=(4, -10, -3)))
    loop(r, 'walk', 2.6, *[x for q in (1, -1) for x in (B(S_(q), HK(q), body=(0, 0, 2.5 * q), head=(2, 6 * q, -2 * q)), B(S_(0), HK(0), root_pos=(0, 2, 0), jaw=(8, 0, 0)))])
    loop(r, 'run', 1.3, *[x for q in (1, -1) for x in (B(S_(q, 24, 40), HK(2 * q), body=(3, 0, 4 * q), neck=(8, 0, 0), head=(0, 6 * q, -4 * q), jaw=(22, 0, 0)), B(S_(0), HK(0), root_pos=(0, 5, 0), jaw=(12, 0, 0)))])
    loop(r, 'crawl', 2.0, *[B(LOWB(2), {('ra' if q > 0 else 'la'): (-66, 0, 0)}, HK(q), neck=(30, 0, 0), head=(-20, 0, 3 * q)) for q in (1, -1)])
    UPF = dict(ra=(-104, 14, 0), rf=(24, 0, 0)); LF = B(UPF, body=(-7, 0, 5), neck=(10, 0, 0)); STP = lambda n='r', y=8, z=44, lean=9: B(hands('true_form', y, z, lean=lean, gap=6, hi=True, only=n), neck=(18, 0, 0), head=(-4, 0, 0), jaw=(18, 0, 0))
    REAR = B(A(-110, 20), FA(10), body=(-18, 0, 0), neck=(-6, 0, 0), head=(6, 0, 0), jaw=(40, 0, 0)); POUND = B(hands('true_form', 8, 50, lean=10, gap=16, hi=True), neck=(20, 0, 0), jaw=(10, 0, 0))
    once(r, 'appear', 1.3, (0, dict(root_pos=(0, -215, 0))), (.5, B(ra=(-120, 0, 0), rf=(30, 0, 0), root_pos=(0, -120, 0))), (.75, B(A(-60, 0), FA(50), root_pos=(0, -60, 0), neck=(-20, 0, 0), jaw=(30, 0, 0)), 1), (1.05, B(LOWB(.4), jaw=(40, 0, 0), neck=(10, 0, 0)), 1))
    once(r, 'vanish', 1.0, (.35, B(LOWB(1.4), neck=(20, 0, 0))), (1.0, B(LOWB(2), root_pos=(0, -220, 0)), 1), hold=True)
    once(r, 'omen', 1.5, (.35, B(LF)), (.5, STP(), 1), (.9, B(neck=(24, 0, 0), head=(6, 20, 0), jaw=(20, 0, 0))), (1.3, B(neck=(24, 0, 0), head=(6, -20, 0), jaw=(30, 0, 0))))
    once(r, 'startled', 1.5, (.1, REAR), *[(.2 + i * .1, B(REAR, head=(6, 0, 6 * (-1) ** i))) for i in range(8)], (1.2, POUND, 1))
    HO = H(7.2, 3, gap=10); once(r, 'annihilate', 2.2, (.3, B(H(0, 3, gap=20, lean=8), neck=(14, 0, 0))), (.7, B(HO)), *[(.8 + i * .12, B(H(7.2, 3, gap=8 - 2 * i), jaw=(10 * i, 0, 0), head=(0, 0, 5 * (-1) ** i))) for i in range(5)], (1.6, B(H(8.2, 3.4, gap=4), neck=(16, 0, 0), jaw=(54, 0, 0)), 1), (1.9, B(jaw=(0, 0, 0), neck=(6, 0, 0))))
    FL = B(H(0, 2, gap=10, lean=12, hi=True), neck=(26, 0, 0), head=(-4, 0, 0))
    add(r, combo('mountain_step', (LF, STP('r')), (mir(LF), STP('l'))),
        combo('palm_from_the_sky', (B(ra=(-150, 0, 0), rf=(10, 0, 0), body=(-10, 0, 4), neck=(16, 0, 0), head=(4, 0, 0)), STP('r', 4, 48, 12)), (B(LF, body=(6, 12, 0)), B(STP('r', 4, 30, 14), body=(14, -10, 0), jaw=(40, 0, 0)))),
        combo('scoop', (B(LF, body=(6, 0, 0)), B(STP('r', 2, 56, 14))), (B(STP('r', 10, 30, 14), body=(16, 8, 0)), B(ra=(-150, 26, 0), rf=(-10, 0, 0), body=(-10, -8, 6), neck=(-6, 0, 0), head=(-10, 0, 10), jaw=(44, 0, 0)))),
        combo('dig_them_out', *[(B(STP(n, 34, 34, 12)), B(STP(n, -10, 48, 16), neck=(30, 0, 0))) for n in 'rl'], (B(POUND, body=(16, 0, 0)), B(A(-120, 30), FA(-10), body=(-10, 0, 0), neck=(18, 0, 0), jaw=(40, 0, 0)))),
        combo('ground_boom', (REAR, POUND), *[(B(A(-86, 10), FA(20), body=(-4, 0, 0)), B(POUND, body=(12, 0, 4 * s))) for s in alt(2)]),
        combo('roar_over_the_hills', (B(LOWB(.6), neck=(30, 0, 0), head=(20, 0, 0)), B(neck=(-24, 0, 0), head=(-26, 0, 0), jaw=(60, 0, 0), body=(-6, 0, 0))), (B(neck=(-24, 0, 0), head=(-26, 0, 8), jaw=(56, 0, 0), body=(-6, 0, 0)), B(neck=(20, 0, 0), head=(-10, 0, 0), jaw=(60, 0, 0), body=(6, 0, 0), root_pos=(0, 0, -8)))),
        combo('stride_over', *[(B(S_(-s, 10, 50), HK(-s), root_pos=(0, 5, 0)), B(S_(s, 26, 14), HK(2 * s), body=(3, 0, 5 * s), neck=(16, 0, 0), jaw=(16, 0, 0), root_pos=(0, -2, -6))) for s in alt(4)]),
        bind('lifted_to_the_mouth', B(H(0, 3, gap=24, lean=10, hi=True), neck=(20, 0, 0)), HO, [B(H(7.2, 3, gap=6), jaw=(20, 0, 0), head=(6, 0, 6)), B(H(7.6, 3.2, gap=5), jaw=(40, 0, 0), head=(8, 0, -6))], B(H(7.2, 3, gap=8), neck=(14, 0, 0), head=(16, 0, 0), jaw=(62, 0, 0)), dict(jaw=(50, 0, 0), neck=(6, 0, 0))),
        bind('shoe_sized', B(REAR, neck=(12, 0, 0)), FL, [B(FL, root=(0, 0, 2), root_pos=(0, -3, 0)), B(FL, root=(0, 0, -2), root_pos=(0, -4, 0))], B(FL, neck=(40, 0, 0), head=(6, 0, 0), jaw=(56, 0, 0)), dict(neck=(30, 0, 0), head=(0, 0, 14))),
        seq('sky_goes_dark', (6, B(LOWB(.5), neck=(16, 0, 0))), (10, B(LOWB(1), neck=(44, 0, 0), head=(20, 0, 0)), 1), (28, B(LOWB(1.4), neck=(54, 0, 0), head=(26, 0, 8))), (35, B(LOWB(1.8), neck=(60, 0, 0), head=(14, 0, 0), jaw=(64, 0, 0)), 1), *shake(35, B(LOWB(1.8), neck=(60, 0, 0), head=(14, 0, 0), jaw=(64, 0, 0)), 9, 'head', 4)),
        maul('eaten_feet_first', B(H(0, 3, gap=24, lean=10, hi=True), neck=(20, 0, 0)), HO, *[(B(H(7.8, 3.6, gap=7), jaw=(56, 0, 0), neck=(6, 0, 0), head=(8, 0, 0)), B(H(7.6, 3.8, gap=7), jaw=(2, 0, 0), neck=(12, 0, 0), head=(12, 0, 8 * s))) for s in alt(3)], (B(H(8.2, 3.8, gap=7), jaw=(62, 0, 0), neck=(4, 0, 0)), B(H(6.8, 3.4, gap=12), jaw=(0, 0, 0), neck=(-16, 0, 0), head=(-10, 0, -10)))),
        hits('you_are_an_ant', (B(body=(0, 0, 0)), B(neck=(28, 0, 0), head=(12, 0, 16), jaw=(10, 0, 0))), (B(LF, neck=(26, 0, 0)), B(STP('r', 6, 40, 12), neck=(28, 0, 0))), (B(STP('r', 14, 26, 10), body=(10, 16, 0)), B(ra=(-70, -40, 0), rf=(20, 0, 0), body=(8, -14, 0), neck=(24, 0, 0), jaw=(30, 0, 0)))),
        hits('no_place_to_hide', *[(B(mir(LF) if s < 0 else LF, neck=(26, 0, 0), head=(6, 24 * s, 0)), B(STP('l' if s < 0 else 'r', 8, 40, 9), neck=(30, 0, 0), head=(4, -16 * s, 0))) for s in alt(3)], (REAR, B(POUND, neck=(36, 0, 0), jaw=(56, 0, 0)))))
    LIFE['true_form'] = lambda: three([(14, B(neck=(-10, 0, 0), head=(0, 34, 0), jaw=(10, 0, 0))), (30, B(neck=(-10, 0, 0), head=(0, -34, 0), jaw=(16, 0, 0))), (42, B(neck=(20, 0, 0), head=(6, 0, 12)))],
        [(8, REAR), (13, POUND, 1), (24, B(neck=(-24, 0, 0), head=(-26, 0, 0), jaw=(60, 0, 0))), (34, B(neck=(-24, 0, 0), head=(-26, 0, 10), jaw=(56, 0, 0)))],
        [(7, B(LG('ra', -30, 70), body=(4, 0, -8), head=(0, 0, 20))), (15, B(LOWB(2.4), body=(4, 0, -12), root_pos=(0, -60, 0), neck=(20, 0, 0), jaw=(50, 0, 0)), 1), (23, B(LOWB(3), body=(2, 0, -8), root_pos=(0, -96, 0), neck=(54, 0, 0), head=(10, 0, 26), jaw=(60, 0, 0)), 1)])
    done(r)
NEW = [hauler, pickett, tangle, true_form]
