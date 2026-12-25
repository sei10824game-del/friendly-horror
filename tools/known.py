"""実在のホラーキャラクターのモーション。元のモーションがあるものは待機・移動にそのまま使い、技だけを新しく付ける。"""
import json, os
from extra import *
GEO = f'{HERE}/../src/main/resources/assets/friendlyhorror/geo'
A = lambda p, y=0, q=0: dict(ra=(p, y, q), la=(p, -y, -q))          # 両腕。y が負で内側へ閉じる
FA = lambda p, q=0: dict(rf=(p, 0, -q), lf=(p, 0, q))                # 両ひじ
LEG = lambda p, k=0, q=0: dict(rl=(p, 0, q), ll=(p, 0, -q), rs=(k, 0, 0), ls=(k, 0, 0))
STEP = lambda q, p=36: dict(rl=(-p * q, 0, 0), ll=(p * q, 0, 0), rs=(20 + 20 * q, 0, 0), ls=(20 - 20 * q, 0, 0))
B = lambda *d, **k: {**{a: b for x in d for a, b in x.items()}, **k}
alt = lambda n: [(-1) ** i for i in range(n)]
def rig(Rig, k, scale=1.0, bones=None, z=False, arms=0):
    """arms=元の形の腕が、最初から前へ上がっている角度。その分だけ振り上げを減らす。"""
    if bones is None:
        n = [b['name'] for b in json.load(open(f'{GEO}/{k}.geo.json'))['minecraft:geometry'][0]['bones']]; j = [b for b in n if b.startswith('j_')]; bones = {b[2:]: b for b in j} or {b: b for b in n}
    r = Rig(k, bones, z, scale)
    if arms:
        put = r.add; low = lambda v: (v[0] + arms * min(1, -v[0] / 60), v[1], v[2]) if v[0] < 0 else v
        r.add = lambda n, L, fr, **o: put(n, L, [(f[0], {j: low(v) if j in ('ra', 'la') else v for j, v in f[1].items()}, *f[2:]) for f in fr], **o)
    return r
def paced(r, new, old, k):
    """元のモーションを k 倍の長さにして別の動きに使う。"""
    a = r.an[old]; t = lambda c: {str(round(float(x) * k, 4)): v for x, v in c.items()} if isinstance(c, dict) and all(re.fullmatch(r'[\d.]+', x) for x in c) else c
    r.an[new] = {'loop': True, 'animation_length': a['animation_length'] * k, 'bones': {b: {c: t(v) for c, v in ch.items()} for b, ch in a['bones'].items()}}
def follow(r, fn):
    """風船や裾のように、体の動きに合わせて決まる関節を足す。fn(関節名→前後の角度)"""
    put = r.add; r.add = lambda n, L, fr, **o: put(n, L, [(f[0], {**fn(lambda j: f[1].get(j, (0, 0, 0))[0]), **f[1]}, *f[2:]) for f in fr], **o)
def done(r, still=None):
    """still=どの動きでも保つ関節。首は必ず書く(書かないと視線の回転が積み重なる)。"""
    r.shared()
    for n, a in r.an.items():
        for b, v in (still or {}).items(): a['bones'].setdefault(b, v)
        a['bones'].setdefault(r.b['head'], {}).setdefault('rotation', [0, 0, 0])
    r.save()

# ------------------------------------------------ 共有技の人型版
kneel = lambda low: B(A(low, -8), LEG(-66, 112, 12), root_pos=(0, -6, 0), body=(54, 0, 0), head=(-26, 0, 0))
KNEEL = kneel(-74)
UP = B(A(-126, -14), body=(-8, 0, 0), head=(-16, 0, 0))
GRIP = B(A(-92, -12), body=(8, 0, 0), head=(2, 0, 0))
EMB = B(A(-80, -34), FA(-6, 30), body=(14, 0, 0), head=(10, 0, 0))
LOW = B(A(-24, 0, 26), LEG(-58, 88), root_pos=(0, -5, 3), body=(36, 0, 0), head=(-30, 0, 0))
def face(k=1.7, lean=24, z=-6, **o): return B(A(-34, 0, 54), dict(head=(-lean * .7, 0, 0), head_scl=(k, k, k), body=(lean, 0, 0), root_pos=(0, 0, z)), **o)
def human(low=-74):
    """low=ひざをついた時の腕の角度。腕の長い体は、大きく上げないと手が床にめり込む。"""
    KNEEL = kneel(low)
    return dict(
        pin_down=lambda n: bind(n, B(LOW, A(-150, 0, 20)), KNEEL, [B(ra=(-150, 0, 10), body=(48, 16, 0)), B(la=(-150, 0, -10), body=(48, -16, 0))], B(KNEEL, head_scl=(1.7, 1.7, 1.7), head=(-60, 0, 0), body=(66, 0, 0)), dict(head=(-6, 0, 50))),
        throat=lambda n: bind(n, B(A(-88, 0), body=(6, 0, 0)), UP, [B(A(-122, -26), head=(-10, 0, 22)), B(A(-132, -26), head=(-10, 0, -22))], face(1.7, 26), dict(head=(-24, 0, 34))),
        head_vice=lambda n: bind(n, B(A(-70, 46), head=(8, 0, 0)), B(A(-104, -8), body=(4, 0, 0)), [B(A(-104, -30), body=(10, 0, 0), head=(6, 0, 26)), B(A(-104, -36), body=(14, 0, 0), head=(6, 0, -26))], face(1.9, 18), dict(head=(12, 0, 44))),
        back_hug=lambda n: bind(n, B(A(-60, 54), head=(-10, 0, 0)), EMB, [B(A(-80, -46), body=(20, 0, 0), head=(18, 26, 34)), B(A(-80, -46), body=(20, 0, 0), head=(18, -26, -34))], face(1.6, 30, -4), dict(head=(10, 0, 58))),
        swallow=lambda n: bind(n, B(A(-60, 0, 60), head=(-34, 0, 0), jaw=(40, 0, 0), root_scl=(1.15, 1.05, 1.15)), B(A(-92, -20), body=(34, 0, 0), head=(-14, 0, 0), head_scl=(1.8, 1.8, 1.8), jaw=(30, 0, 0)), [dict(head=(8, 0, 12), head_scl=(2.1, 2.1, 2.1), jaw=(4, 0, 0)), dict(head=(-20, 0, -12), head_scl=(1.7, 1.9, 1.7), jaw=(46, 0, 0))], B(A(-20, 0, 60), body=(-14, 0, 0), head=(-34, 0, 0), head_scl=(1.35, 1.35, 1.35), jaw=(60, 0, 0)), dict(head=(24, 0, 0), head_scl=(2.2, 2.2, 2.2), jaw=(0, 0, 0))),
        ceiling=lambda n: bind(n, B(A(-90, 10), LEG(-20, 40), root_pos=(0, -3, 0)), B(A(-172, -6), body=(-12, 0, 0), head=(-46, 0, 0), root_pos=(0, 4, 0)), [B(A(-172, -16), root_pos=(0, 7, 0), head=(-52, 0, 26))], B(A(-36, -6), LEG(-40, 70), body=(48, 0, 0), head=(-40, 0, 0), head_scl=(1.5, 1.5, 1.5), root_pos=(0, -4, 0)), dict(head=(-56, 0, -26))),
        wall_slam=lambda n: combo(n, *[(B(A(-84, -10), STEP(s), body=(-12, 0, 0)), B(A(-92, -10), STEP(-s), body=(24, 0, 0), head=(-14, 0, 0), root_pos=(0, 0, -4))) for s in alt(3)], (B(A(-160, 0, 12), body=(-18, 0, 0), head=(-20, 0, 0)), B(A(-44, -10), LEG(-24, 40), body=(40, 0, 0), head=(-20, 0, 0), root_pos=(0, -2, -5)))),
        puppet=lambda n: seq(n, (6, B(A(-96, 30), head=(10, 0, 0))), (12, B(ra=(-150, 0, 16), la=(-104, 0, -16), head=(10, 0, 24)), 1), (18, B(ra=(-104, 20, 16), la=(-150, -20, -16), head=(10, 0, -24), body=(0, 14, 0))), (24, B(ra=(-150, -20, 16), la=(-104, 20, -16), head=(10, 0, 24), body=(0, -14, 0)), 1), (34, B(A(-172, 0, 10), body=(-12, 0, 0), head=(-26, 0, 0))), (40, B(A(-24, 0, 6), body=(34, 0, 0), head=(-10, 0, 0)), 1), (44, B(A(-24, 0, 10), body=(30, 0, 0), head=(0, 0, 30)))),
        twitch_step=lambda n: combo(n, *[(B(STEP(s), head=(0, 0, 0)), B(STEP(s), ra=(-30 - 50 * (s > 0), 0, 20), la=(-30 - 50 * (s < 0), 0, -20), body=(14, 26 * s, 12 * s), head=(-6, -20 * s, 46 * s))) for s in alt(3)], (B(A(-150, 30), body=(-12, 0, 0), head=(-10, 0, 40)), B(A(-60, -34), body=(36, 0, 0), head=(-20, 0, 0), root_pos=(0, 0, -5)))),
        many_hands=lambda n: seq(n, (5, B(A(-164, 0, 14), body=(-14, 0, 0), head=(-20, 0, 0))), (10, B(KNEEL, A(low + 8, 4)), 1), *[(t, B(KNEEL, A(low + 8 - 16 * (i % 2), 4), body=(60 + 8 * (i % 2), 0, 0), head=(-20, 0, 24 * (-1) ** i))) for i, t in enumerate((15, 20, 25, 30))], (34, B(KNEEL, A(low + 4, 10), body=(66, 0, 0))), (38, B(A(-168, 0, 26), body=(-18, 0, 0), head=(-30, 0, 0), root_pos=(0, 2, 0)), 1)),
        circling=lambda n: combo(n, *[(B(LOW, STEP(s), body=(26, 0, 0)), B(LOW, STEP(-s), A(-40, 0, 40), body=(30, 0, 16 * s), head=(-24, 40 * s, 14 * s))) for s in alt(4)], (B(LOW, A(-150, 20)), B(A(-66, -30), LEG(-20, 30), body=(40, 0, 0), head=(-26, 0, 0), root_pos=(0, 0, -6)))),
        countdown=lambda n: combo(n, *[(B(ra=(-60, 20, 10), rf=(-60, 0, 0), head=(6, 0, 10 * s)), B(ra=(-92, 0, 0), head=(6, 0, 20 * s), body=(2 + 3 * i, 0, 0))) for i, s in enumerate(alt(len(HITS[n][1]) - 1))], (B(A(-160, 20), body=(-16, 0, 0), head=(-26, 0, 0)), face(1.7, 34))))
# ------------------------------------------------ 共有技の四足版。body を負に倒すと前脚が上がる
def beast():
    REAR = B(A(-46, 0), body=(-38, 0, 0), head=(20, 0, 0), jaw=(30, 0, 0)); ON = B(ra=(-34, 0, 10), la=(-34, 0, -10), body=(-6, 0, 0), head=(38, 0, 0), jaw=(26, 0, 0), root_pos=(0, -1, -4), rl=(-14, 0, 0), ll=(-14, 0, 0))
    BIG = B(A(-30, 0, 16), body=(-20, 0, 0), head=(14, 0, 0), head_scl=(1.6, 1.6, 1.6), jaw=(56, 0, 0), root_pos=(0, 0, -4))
    return dict(
        pin_down=lambda n: bind(n, REAR, ON, [dict(ra=(-70, 0, 10), head=(50, 0, 22), jaw=(4, 0, 0)), dict(la=(-70, 0, -10), head=(50, 0, -22), jaw=(4, 0, 0))], BIG, dict(head=(30, 0, 40), jaw=(8, 0, 0))),
        circling=lambda n: combo(n, *[(B(ra=(30 * s, 0, 0), la=(-30 * s, 0, 0), rl=(-30 * s, 0, 0), ll=(30 * s, 0, 0), root_pos=(0, -1, 0)), B(ra=(-30 * s, 0, 0), la=(30 * s, 0, 0), rl=(30 * s, 0, 0), ll=(-30 * s, 0, 0), root=(0, 0, 12), head=(8, 46, 0), jaw=(10, 0, 0))) for s in alt(4)], (B(root_pos=(0, -3, 5), body=(12, 0, 0), head=(-20, 0, 0)), B(REAR, body=(-24, 0, 0), root_pos=(0, 2, -8), jaw=(60, 0, 0)))),
        twitch_step=lambda n: combo(n, *[(dict(head=(0, 0, 0)), B(ra=(-40 * s, 0, 14), la=(40 * s, 0, -14), body=(0, 10 * s, 8 * s), head=(-6, -30 * s, 54 * s), jaw=(24, 0, 0))) for s in alt(3)], (B(root_pos=(0, -3, 4), body=(10, 0, 0)), B(REAR, root_pos=(0, 1, -7), jaw=(56, 0, 0)))),
        swallow=lambda n: bind(n, B(REAR, jaw=(64, 0, 0)), B(body=(-10, 0, 0), head=(-10, 0, 0), head_scl=(1.6, 1.6, 1.6), jaw=(40, 0, 0)), [dict(head=(-30, 0, 10), jaw=(6, 0, 0)), dict(head=(-6, 0, -10), jaw=(48, 0, 0))], B(BIG, head=(-26, 0, 0), head_scl=(1.3, 1.3, 1.3)), dict(head=(-44, 0, 0), head_scl=(1.9, 1.8, 1.7), jaw=(0, 0, 0))),
        wall_slam=lambda n: combo(n, *[(B(rl=(30, 0, 0), ll=(30, 0, 0), ra=(20, 0, 0), la=(20, 0, 0), head=(20, 0, 0)), B(rl=(-30, 0, 0), ll=(-30, 0, 0), ra=(-30, 0, 0), la=(-30, 0, 0), head=(-20, 0, 10 * s), root_pos=(0, 0, -5))) for s in alt(3)], (REAR, B(body=(14, 0, 0), head=(-16, 0, 0), root_pos=(0, -1, -6), jaw=(40, 0, 0)))))
def share(r, pool):
    ids = re.search(r'case "%s" -> List\.of\((.*?)\n            (?:case|//|default)' % r.name, JAVA, re.S)[1].rstrip()
    for n in re.findall(r'\b([A-Z][A-Z_]{4,})\b(?=[,)])', ids.split('\n')[-1]): r.add(*pool[n.lower()](n.lower()))

HUNT = B(LEG(-14, 24), body=(12, 0, 0), head=(-8, 0, 0))
def rake(n, k=1.0, **e):
    """左右交互の爪。最後は両腕。"""
    h = HITS[n][1]; fr = [(B(ra=(-150 * k, 40, 20), body=(-4, 34, 0), **e), B(ra=(-40, -50, 0), body=(20, -34, 0), head=(-8, 20, 0), **e)), (B(la=(-150 * k, -40, -20), body=(-4, -34, 0), **e), B(la=(-40, 50, 0), body=(20, 34, 0), head=(-8, -20, 0), **e))]
    return combo(n, *[fr[i % 2] for i in range(len(h) - 1)], (B(A(-164 * k, 0, 20), body=(-16, 0, 0), head=(-18, 0, 0), **e), B(A(-36, -26), body=(36, 0, 0), head=(-20, 0, 0), root_pos=(0, 0, -4), **e)))
def dash(n, lean=40, **e):
    """突進: 踏み込みごとに脚を入れ替える。"""
    return combo(n, *[(B(STEP(s, 40), A(30, 0, 14), body=(lean, 0, 0), head=(-lean * .8, 0, 0), **e), B(STEP(-s, 40), A(40, 0, 18), body=(lean + 6, 0, 0), head=(-lean * .8, 0, 6 * s), root_pos=(0, 0, -3), **e)) for s in alt(len(HITS[n][1]))])

def pale_hound(Rig, CAVE):
    r = rig(Rig, 'pale_hound', bones=CAVE, z=True); r.common(44, False); a = 'animation.pale_hound.'; r.imp('pale_hound', {'idle': a + 'calm_idle', 'walk': a + 'calm_move', 'run': a + 'new_run', 'crawl': a + 'crawl'})
    once(r, 'appear', 1.1, (0, B(LOW, root_pos=(0, -30, 0), head=(20, 0, 0))), (.5, B(LOW, root_pos=(0, -8, 0))), (.75, B(A(20, 0, 40), body=(-16, 0, 0), head=(-30, 0, 0), jaw=(50, 0, 0)), 1))
    add(r, rake('rake_frenzy', jaw=(24, 0, 0)),
        combo('arrow_quill', *[(B(ra=(-190, 0, 24), rf=(-120, 0, 0), body=(-6, 26, 0), head=(6, 0, 20), jaw=(20, 0, 0)), B(ra=(-70, -16, 0), rf=(-6, 0, 0), body=(26, -30, 0), head=(-12, 20, 0))) for _ in range(3)]),
        seq('hunger_howl', (8, B(A(20, 0, 20), body=(38, 0, 0), head=(30, 0, 0))), (14, B(A(30, 0, 50), body=(-20, 0, 0), head=(-60, 0, 0), jaw=(46, 0, 0)), 1), *[(17 + i * 2, B(A(30, 0, 54), body=(-22, 0, 0), head=(-62, 0, 6 * (-1) ** i), jaw=(50, 0, 0))) for i in range(5)], (28, B(A(-40, 0, 50), body=(34, 0, 0), head=(-20, 0, 0), jaw=(56, 0, 0)), 1), (36, B(A(-30, 0, 40), body=(26, 0, 0), jaw=(20, 0, 0)))),
        dash('blizzard_dash', 58, jaw=(34, 0, 0)),
        bind('cold_den', B(LOW, A(-150, 10)), B(kneel(-104), jaw=(20, 0, 0)), [dict(head=(20, 0, 24), jaw=(-6, 0, 0), body=(62, 0, 0)), dict(head=(-20, 0, -24), jaw=(50, 0, 0), body=(50, 0, 0))], B(kneel(-104), head=(-60, 0, 0), head_scl=(1.5, 1.5, 1.5), jaw=(60, 0, 0)), dict(head=(-10, 0, 40), jaw=(4, 0, 0))))
    share(r, human(-104)); r.save()

def smiler(Rig):
    r = rig(Rig, 'smiler', 1.2, arms=38); r.common(44, False); r.imp('smiler', {'idle': 'idle', 'run': 'run'}); paced(r, 'walk', 'run', 1.7); r.crawl(-14)
    once(r, 'appear', 1.2, (0, B(root_scl=(1, .02, 1))), (.5, B(root_scl=(1.2, .05, 1.2))), (.8, B(A(-60, 0, 50), root_scl=(.8, 1.2, .8), head_scl=(1.3, 1.3, 1.3)), 1))
    add(r, rake('hooked_fingers'),
        seq('wide_grin', (6, dict(head=(30, 0, 0), body=(10, 0, 0))), (10, dict(head=(-6, 0, 0), head_scl=(1.35, 1.35, 1.35), body=(16, 0, 0)), 1), (20, dict(head=(-6, 0, 26), head_scl=(1.5, 1.4, 1.5), body=(20, 0, 0))), (26, B(A(-60, 0, 50), head=(-14, 0, 0), head_scl=(2, 1.8, 2), body=(30, 0, 0)), 1), *shake(26, B(A(-60, 0, 50), head=(-14, 0, 0), head_scl=(2, 1.8, 2), body=(30, 0, 0)), 6)),
        combo('lights_off', (B(A(-150, 0, 40), body=(-10, 0, 0)), B(A(-60, -20), body=(30, 0, 0), head=(20, 0, 0))), *[(B(A(-70, 30), head=(-30, 0, 0), body=(-8, 0, 0)), B(A(-90, -24), head=(16, 0, 20 * s), body=(34, 0, 0), head_scl=(1.4, 1.4, 1.4))) for s in alt(3)]),
        combo('teeth_rush', *[(B(STEP(s), A(30, 0, 20), body=(44, 0, 0), head=(-44, 0, 0)), B(STEP(-s), A(36, 0, 24), body=(50, 0, 0), head=(-30, 0, 10 * s), head_scl=(1.2, 1.2, 1.2), root_pos=(0, 0, -3))) for s in alt(3)], (B(A(-20, 30), body=(10, 0, 0), head=(-50, 0, 0), head_scl=(1.3, 1.3, 1.3)), B(A(-50, -20), body=(46, 0, 0), head=(-6, 0, 0), head_scl=(1.7, 1.7, 1.7), root_pos=(0, 0, -6)))),
        bind('do_not_blink', B(A(-30, 0, 20), head=(0, 0, 0)), B(A(-104, -10), head=(4, 0, 0), body=(6, 0, 0)), [dict(head=(4, 0, 20), body=(12, 0, 0), head_scl=(1.2, 1.2, 1.2)), dict(head=(4, 0, -30), body=(18, 0, 0), head_scl=(1.4, 1.4, 1.4))], face(2.2, 26, -8), dict(head=(10, 0, 0), head_scl=(1.5, 1.5, 1.5), body=(20, 0, 0))))
    share(r, human()); done(r)

def hound(Rig):
    r = rig(Rig, 'hound'); r.common(20, False); r.imp('hound', {'idle': 'idle', 'run': 'run'}); paced(r, 'walk', 'run', 2.0); paced(r, 'crawl', 'run', 1.6); r.an['crawl']['bones']['j_root'] = {'position': [0, -3, 0]}
    once(r, 'appear', 1.0, (0, dict(root_pos=(0, -18, 0), head=(-30, 0, 0))), (.5, dict(root_pos=(0, -6, 0), head=(-30, 0, 30))), (.8, B(A(-40), body=(-30, 0, 0), head=(-10, 0, 0)), 1)); beasts(r)
    add(r, combo('mauling', (B(ra=(-90, 0, 10), body=(-24, 0, 0)), B(ra=(-10, 0, -14), body=(4, -14, 0), head=(10, 0, 0))), (B(la=(-90, 0, -10), body=(-24, 0, 0)), B(la=(-10, 0, 14), body=(4, 14, 0), head=(10, 0, 0))), (B(A(-60), body=(-36, 0, 0), head=(-20, 0, 0)), B(body=(8, 0, 0), head=(30, 0, 24), root_pos=(0, 0, -4)))),
        seq('stare_down', (6, dict(root_pos=(0, -2, 0), body=(6, 0, 0), head=(-10, 0, 0))), (10, dict(head=(-6, 0, 0), head_scl=(1.2, 1.2, 1.2), body=(4, 0, 0)), 1), (18, dict(head=(-6, 0, 40), head_scl=(1.25, 1.25, 1.25), body=(2, 0, 0), ra=(-20, 0, 0))), (26, dict(head=(-6, 0, -40), head_scl=(1.3, 1.3, 1.3), body=(6, 0, 0), root_pos=(0, -2, 4))), (30, B(A(-50), body=(-30, 0, 0), head=(16, 0, 0), head_scl=(1.8, 1.8, 1.8), root_pos=(0, 0, -5)), 1), (36, B(A(-40), body=(-24, 0, 0), head=(16, 0, 10), head_scl=(1.6, 1.6, 1.6)))),
        combo('scrabble', *[(B(ra=(40 * s, 0, 0), la=(-40 * s, 0, 0), rl=(-40 * s, 0, 0), ll=(40 * s, 0, 0), root_pos=(0, -2, 0)), B(ra=(-40 * s, 0, 10), la=(40 * s, 0, -10), rl=(40 * s, 0, 0), ll=(-40 * s, 0, 0), body=(0, 8 * s, 6 * s), head=(-14, 0, 12 * s), root_pos=(0, 1, -3))) for s in alt(5)]),
        combo('hair_whip', (dict(head=(10, -60, -30), body=(0, -14, 0)), dict(head=(20, 60, 30), body=(0, 16, 6))), (dict(head=(10, 60, 30), body=(0, 14, 0)), dict(head=(20, -60, -40), body=(0, -16, -6)))),
        bind('drag_by_ankle', B(A(-30), body=(-10, 0, 0), head=(30, 0, 0)), dict(head=(40, 0, 0), body=(4, 0, 0), root_pos=(0, -1, 0)), [dict(head=(30, 30, 20), rl=(30, 0, 0), ll=(-30, 0, 0), ra=(30, 0, 0), la=(-30, 0, 0)), dict(head=(30, -30, -20), rl=(-30, 0, 0), ll=(30, 0, 0), ra=(-30, 0, 0), la=(30, 0, 0))], B(A(-40, 0, 14), body=(-22, 0, 0), head=(20, 0, 0), head_scl=(1.8, 1.8, 1.8), root_pos=(0, 0, -3)), dict(head=(10, 0, 40))))
    share(r, beast()); done(r)
def beasts(r):
    once(r, 'startled', 1.5, (.08, B(A(-60), body=(-34, 0, 0), head=(-20, 0, 0), jaw=(30, 0, 0))), *[(.2 + i * .1, B(A(-56), body=(-32, 0, 4 * (-1) ** i), head=(-18, 0, 12 * (-1) ** i), jaw=(26, 0, 0))) for i in range(8)], (1.25, dict(head=(10, 0, 30))))
    once(r, 'annihilate', 2.2, (.3, B(A(-60), body=(-40, 0, 0), jaw=(40, 0, 0))), *[(.5 + i * .15, B(A(-60), body=(-42, 0, 5 * (-1) ** i), head=(-14, 0, 20 * (-1) ** i), jaw=(50, 0, 0))) for i in range(6)], (1.6, B(A(-20), body=(8, 0, 0), head=(20, 0, 0), head_scl=(1.9, 1.9, 1.9), jaw=(4, 0, 0), root_pos=(0, 0, -8)), 1), (1.9, dict(head=(16, 0, 0), head_scl=(1.6, 1.6, 1.6), root_pos=(0, 0, -6))))

def skin_stealer(Rig):
    r = rig(Rig, 'skin_stealer', 1.05, arms=26); r.common(36, False); r.imp('skin_stealer', {'idle': 'idle', 'run': 'run'}); paced(r, 'walk', 'run', 2.0); r.crawl(-11)
    once(r, 'appear', 1.1, (0, B(root_scl=(1.2, .2, 1.2), head=(40, 0, 0))), (.4, B(A(-20, 0, 60), root_scl=(.8, 1.15, .8), head=(0, 0, 60))), (.7, B(A(-60, 0, 20), root_scl=(1.1, .95, 1.1), head=(-20, 0, -30)), 1))
    add(r, combo('tear_apart', (B(A(-60, 30), body=(4, 0, 0)), B(A(-90, -20), body=(24, 0, 0))), (B(A(-92, -24), body=(24, 0, 0)), B(A(-92, 50), body=(-6, 0, 0), head=(-16, 0, 14))), (B(A(-110, -26), body=(26, 0, 0)), B(A(-70, 70), body=(-14, 0, 0), head=(-26, 0, -14)))),
        seq('someone_you_know', (6, dict(head=(10, 0, 0))), (12, B(ra=(-150, 0, 10), rf=(-10, 0, 0), head=(0, 0, 24)), 1), (16, B(ra=(-150, 0, 34), head=(0, 0, 30))), (20, B(ra=(-150, 0, 0), head=(0, 0, 24))), (25, B(ra=(-150, 0, 34), head=(0, 0, -40))), (30, face(1.6, 30), 1), *shake(30, face(1.6, 30), 6)),
        combo('peel', *[(B(A(-96, -14), body=(20, 0, 0)), B(ra=(-70, 60, 20), la=(-100, 10, 0), body=(-4, 30 * s, 0), head=(0, 0, 20 * s))) for s in alt(2)], (B(A(-110, -20), body=(24, 0, 0)), B(A(-150, 40, 20), body=(-20, 0, 0), head=(-20, 0, 0)))),
        combo('clear_blood', (B(body=(-16, 0, 0), head=(-30, 0, 0), ra=(-40, -20, 0), la=(-40, 20, 0)), B(body=(34, 0, 0), head=(-6, 0, 0), ra=(20, 0, 40), la=(20, 0, -40))), (B(body=(-10, 0, 0), head=(-26, 0, 0)), B(body=(40, 0, 0), head=(-4, 0, 14), ra=(24, 0, 50), la=(24, 0, -50)))),
        bind('try_it_on', B(A(-100, 30), head=(10, 0, 0)), B(A(-96, -30), body=(20, 0, 0), head=(26, 0, 0)), [B(A(-150, -10), head=(30, 0, 14), body=(16, 0, 0)), B(A(-60, -30), head=(30, 0, -14), body=(26, 0, 0), root_pos=(0, -2, 0))], face(1.7, 22, head=(-16, 0, 20)), dict(head=(20, 0, 70), root_scl=(1.1, .95, 1.1))))
    share(r, human()); done(r)

def partygoer(Rig):
    r = rig(Rig, 'partygoer', 1.1); follow(r, lambda p: dict(string=(-p('la') - p('lf') - p('body') - p('root'), 0, 0))); r.common(40, False); bal = lambda q: dict(balloon=(4, 0, 14 * q))
    loop(r, 'idle', 3.2, B(bal(1), A(2, 0, 6), head=(0, 0, 12), body=(2, 0, 2)), B(bal(-1), A(-4, 0, 10), head=(0, 0, -12), body=(4, 0, -2)))
    r.walk(1.0, 30, 0, 4, armbase=-20, extra=lambda i, q, u: {'ra': (-34 + 12 * q, 0, 14), 'la': (-34 - 12 * q, 0, -14), 'rf': (-40, 0, 0), 'lf': (-40, 0, 0), 'head': (0, 0, 12 * q)}); r.walk(.5, 48, 0, 12, 'run', 50, 1.4, extra=lambda i, q, u: {'ra': (-100, 0, 30 + 12 * q), 'la': (-100, 0, -30 + 12 * q), 'rf': (-20, 0, 0), 'lf': (-20, 0, 0), 'head': (-8, 0, 16 * q)}); r.crawl(-13)
    once(r, 'appear', 1.2, (0, dict(root_pos=(0, -46, 0), la=(-170, 0, 0))), (.5, dict(root_pos=(0, -30, 0), la=(-170, 0, 0))), (.85, dict(root_pos=(0, 3, 0), ra=(-160, 0, 40), la=(-160, 0, -40), head=(0, 0, 20)), 1))
    CL = lambda k: dict(claw_r_scl=(1, 1, k), claw_l_scl=(1, 1, k), flap_r=(0, 100, 0), flap_l=(0, -100, 0))
    add(r, combo('sucker_slap', (B(ra=(-90, 80, 0), body=(0, 30, 0)), B(ra=(-90, -50, 0), body=(8, -30, 0), head=(0, 0, 14))), (B(la=(-90, -80, 0), body=(0, -30, 0)), B(la=(-90, 50, 0), body=(8, 30, 0), head=(0, 0, -14))), (B(A(-160, 10), body=(-12, 0, 0)), B(A(-56, -20), body=(26, 0, 0), head=(-10, 0, 0)))),
        seq('balloon_gift', (6, dict(la=(-60, 0, 0), body=(6, 0, 0))), (10, dict(la=(-96, 0, 0), body=(16, 0, 0), head=(0, 0, 20)), 1), (22, dict(la=(-150, 0, -10), ra=(-60, 0, 0), rf=(-60, 0, 0), head=(-26, 0, -20))), (30, dict(la=(-160, 0, -10), ra=(-140, 0, 10), rf=(-30, 0, 0), head=(-36, 0, 0))), (34, dict(la=(-60, 0, -40), balloon_scl=(.01, .01, .01), ra=(-110, 0, 0), body=(10, 0, 0), head=(-10, 0, 30)), 1), (40, dict(la=(-30, 0, -20), balloon_scl=(.01, .01, .01), head=(0, 0, -30)))),
        combo('chest_claws', *[(B(CL(.5), A(-20, 0, 60), body=(-14, 0, 0), head=(0, 0, 10 * s)), B(CL(1.5), A(-10, 0, 74), body=(16, 14 * s, 0), claw_r=(10 * s, 16, 0), claw_l=(-10 * s, -16, 0), head=(-10, 0, 14 * s))) for s in alt(4)]),
        seq('join_the_fun', (8, B(A(-60, 30), LEG(-10, 20), root_pos=(0, -2, 0))), (14, B(A(-170, 0, 24), LEG(0, 60), root_pos=(0, 5, 0), head=(0, 0, 20)), 1), *[(18 + i * 4, B(ra=(-150 + 40 * (i % 2), 0, 30), la=(-110 - 40 * (i % 2), 0, -30), root_pos=(0, 3 * (i % 2), 0), root=(0, 0, 8 * (-1) ** i), head=(0, 0, 24 * (-1) ** i), body=(0, 20 * (-1) ** i, 0))) for i in range(2)], (30, B(A(-90, 60), body=(12, 0, 0), head=(-10, 0, 0), head_scl=(1.4, 1.4, 1.4)), 1), (38, B(A(-80, 50), head=(0, 0, 20)))),
        bind('party_hug', B(A(-88, 60), body=(-6, 0, 0)), B(A(-80, -20), FA(-10, 64), body=(12, 0, 0), head=(6, 0, 12)), [B(CL(.9), body=(18, 10, 0), head=(6, 0, -20)), B(CL(.9), body=(18, -10, 0), head=(6, 0, 24))], face(1.8, 22, -5), dict(head=(4, 0, 50))))
    share(r, human()); hide = {'rotation': [0, 0, 0], 'scale': [1, 1, .01]}
    done(r, {'claw_r': hide, 'claw_l': hide})

def faceling(Rig):
    r = rig(Rig, 'faceling'); r.common(32, False)
    loop(r, 'idle', 4.4, B(A(2, 0, 3), head=(6, 0, 0)), B(ra=(-70, -20, 0), rf=(-70, 0, 0), la=(2, 0, -3), head=(24, -8, 0)), B(ra=(-70, -20, 0), rf=(-74, 0, 0), la=(2, 0, -3), head=(24, -8, 8)), B(A(2, 0, 3), head=(4, 14, 0)))  # 腕時計を見るまね
    r.walk(1.0, 28, 22, 2, bend=24); r.walk(.5, 46, 44, 12, 'run', 50, 1); r.crawl(-10)
    once(r, 'appear', 1.0, (0, dict(root=(0, 180, 0), head=(10, 0, 0))), (.5, dict(root=(0, 180, 0), head=(4, 0, 0))), (.75, dict(root=(0, 0, 0), head=(4, 0, 20)), 1))
    PRESS = B(A(-112, -10), FA(-20), body=(10, 0, 0), head=(8, 0, 0))
    add(r, combo('clock_out', (B(ra=(-70, 30, 0), rf=(-100, 0, 0), body=(0, 26, 0)), B(ra=(-92, -10, 0), rf=(0, 0, 0), body=(8, -26, 0))), (B(la=(-70, -30, 0), lf=(-100, 0, 0), body=(0, -26, 0)), B(la=(-92, 10, 0), lf=(0, 0, 0), body=(8, 26, 0))), (B(LEG(0), rl=(20, 0, 0), rs=(80, 0, 0), body=(6, 0, 0)), B(rl=(-86, 0, 0), rs=(6, 0, 0), body=(-20, 0, 0), ra=(20, 0, 24), la=(-30, 0, -24)))),
        seq('whose_face', (8, B(A(-100, -16), FA(-78), head=(14, 0, 0), body=(10, 0, 0))), (12, B(A(-100, -16), FA(-82), head=(16, 0, 0), body=(12, 0, 0)), 1), (24, B(A(-100, -16), FA(-82), head=(16, 0, 10), body=(12, 0, 0))), (30, face(1.9, 26, -5, **A(-60, 0, 80)), 1), *shake(30, face(1.9, 26, -5, **A(-60, 0, 80)), 7)),
        combo('daily_routine', (dict(ra=(-60, 0, 0), rf=(-60, 0, 0)), dict(ra=(-86, 0, 0), rf=(-20, 0, 0), body=(10, -10, 0), head=(4, 0, 0))), (dict(head=(20, 0, 0)), B(A(-60, -10), FA(-40), body=(24, 0, 0), head=(-10, 0, 0))), (dict(la=(-60, 0, 0), lf=(-90, 0, 0), head=(16, 10, 0)), dict(la=(-96, 0, 0), lf=(0, 0, 0), body=(6, 14, 0), head=(0, 0, 0))), (B(A(-150), body=(-10, 0, 0)), B(A(-50, -14), body=(32, 0, 0), head=(-14, 0, 24)))),
        combo('all_of_us', *[(B(ra=(-100, 20, 0), la=(-100, -20, 0), body=(-6, 0, 0)), B(ra=(-96, 0, 0), la=(-96, 0, 0), body=(6, 18 * s, 0), head=(0, 18 * s, 0), **STEP(s, 20))) for s in alt(3)], (B(A(-160), body=(-14, 0, 0), head=(-20, 0, 0)), B(A(-60, -20), body=(30, 0, 0), head=(-12, 0, 0), root_pos=(0, 0, -4)))),
        bind('no_face_left', B(A(-96, 20), FA(-10)), PRESS, [dict(ra=(-104, -20, 0), la=(-118, 0, 0), head=(10, 0, 20), body=(14, 6, 0)), dict(ra=(-118, 0, 0), la=(-104, 20, 0), head=(10, 0, -20), body=(14, -6, 0))], face(1.9, 20, -4), dict(head=(20, 0, 0), body=(16, 0, 0))))
    share(r, human()); done(r)

def clump(Rig):
    r = rig(Rig, 'clump'); r.common(40, False); r.imp('clump', {'idle': 'animation.idle', 'run': 'animation.run'}); paced(r, 'walk', 'run', 1.4); paced(r, 'crawl', 'run', 1.2); r.an['crawl']['bones']['j_root'] = {'position': [0, -5, 0], 'scale': [1.1, .8, 1.1]}
    M = lambda k: dict(jaw=(16 * k, 0, 0), jaw_pos=(0, -3 * k, 0), jaw2=(-14 * k, 0, 0), jaw2_pos=(0, 3 * k, 0)); H = lambda k: dict(hands_scl=(k, k, k))
    ALL = lambda p, q=0: B(A(p, 0, q), rl=(p * .6, 0, q), ll=(p * .6, 0, -q), r2=(p * .8, 0, q), l2=(p * .8, 0, -q))
    once(r, 'appear', 1.2, (0, B(H(.1), root_scl=(.6, .1, .6))), (.5, B(H(.5), root_scl=(1.3, .5, 1.3))), (.85, B(H(1.4), M(1), root_scl=(.9, 1.2, .9), body=(-14, 0, 0)), 1))
    once(r, 'startled', 1.5, (.08, B(H(.6), ALL(-30, 20), body=(-24, 0, 0))), *[(.2 + i * .1, B(H(.6 + .1 * (i % 2)), body=(-20, 0, 8 * (-1) ** i), tail=(0, 0, 20 * (-1) ** i))) for i in range(8)], (1.25, B(H(1.1), body=(6, 0, 0))))
    once(r, 'annihilate', 2.2, (.3, B(H(1.5), M(1.2), body=(-30, 0, 0))), *[(.5 + i * .15, B(H(1.5 + .2 * (i % 2)), M(1 + .4 * (i % 2)), body=(-26, 0, 8 * (-1) ** i))) for i in range(6)], (1.6, B(H(.7), M(0), body=(30, 0, 0), root_scl=(1.3, 1.2, 1.3), root_pos=(0, 0, -8)), 1), (1.9, B(H(.8), M(.6), body=(20, 0, 0), root_scl=(1.2, 1.1, 1.2))))
    CH = lambda k: B(M(k), body=(-16, 0, 0), hands_scl=(1.1, 1.1, 1.1), la=(-60, 30, 0), ra=(-60, -30, 0))
    add(r, combo('limb_storm', *[(B(H(.8), ALL(20 * s, 10), body=(0, 20 * s, 0)), B(H(1.35), ALL(-46 * s, 24), M(.4), body=(4, -40 * s, 8 * s))) for s in alt(5)], (B(H(.6), root_scl=(1.1, .8, 1.1)), B(H(1.7), M(1), root_scl=(.95, 1.15, .95), body=(-6, 0, 0)))),
        seq('longest_limb', (6, B(la=(40, 0, -20), body=(0, -26, 0))), (10, B(la=(-88, 14, 0), la_scl=(1, 4.2, 1), body=(8, 14, 0), root_pos=(0, 0, -2)), 1), (14, B(M(1), la=(-88, 14, 0), la_scl=(1, 1.6, 1), body=(-6, 0, 0))), (19, B(M(0), la=(-60, 30, 0), body=(24, 0, 0), root_scl=(1.1, 1, 1.15), root_pos=(0, 0, -5)), 1), (22, B(M(.9), body=(10, 0, 0))), (26, B(M(0), body=(16, 0, 0)))),
        seq('roll_over', (5, B(H(.8), root_pos=(0, -4, 3))), *[(8 + i * 4.25, B(H(.9), M(.3), ALL(-40, -10), body=(90 * (i + 1), 0, 0), root_pos=(0, 3, 0))) for i in range(4)], (26, B(H(1.3), M(1), body=(360, 0, 0), root_pos=(0, -1, -3)), 1), (30, B(H(1.1), M(.5), body=(360, 0, 0)))) ,
        combo('hand_forest', *[(B(H(.7), ALL(-60, 20), body=(-16, 0, 0), root_pos=(0, 3, 0)), B(H(.25), ALL(-10, 30), body=(18, 0, 0), root_pos=(0, -5, 0), root_scl=(1.15, .85, 1.15))) for _ in range(3)], (B(H(.2), root_pos=(0, -7, 0)), B(H(1.6), M(1), body=(-12, 0, 0), root_pos=(0, 4, 0)))),
        bind('teeth_at_center', B(M(1.2), la=(-88, 20, 0), la_scl=(1, 2.6, 1), ra=(-88, -20, 0), ra_scl=(1, 2.6, 1), body=(-14, 0, 0)), CH(.6), [B(M(0), H(.85), body=(-6, 0, 10)), B(M(1.2), H(1.1), body=(-20, 0, -10))], B(M(1.6), H(1.7), A(-20, 0, 60), body=(-10, 0, 0), root_scl=(1.35, 1.3, 1.35)), dict(**M(0), **H(.7)), 'body'),
        bind('swallow', B(M(1.6), body=(-24, 0, 0), root_scl=(1.1, 1.1, 1.1)), B(M(1.2), body=(8, 0, 0), root_scl=(1.2, 1.1, 1.2)), [B(M(0), body=(14, 0, 0), root_scl=(1.3, .95, 1.3)), B(M(1.2), body=(2, 0, 8), root_scl=(1.15, 1.15, 1.15))], B(M(1.7), H(1.4), body=(-16, 0, 0), root_scl=(1.1, 1.2, 1.1)), dict(**M(0), root_scl=(1.4, .85, 1.4)), 'body'),
        combo('many_hands', *[(B(H(1), body=(-10, 0, 0)), B(H(1.5), body=(10, 16 * s, 8 * s), **M(.4))) for s in alt(3)], (B(H(.4), root_pos=(0, -5, 0)), B(H(1.8), M(1), body=(-10, 0, 0), root_pos=(0, 4, 0)))),
        bind('pin_down', B(ALL(-70), body=(-34, 0, 0), root_pos=(0, 5, 0)), B(ALL(-20, 20), body=(26, 0, 0), root_pos=(0, 2, -4)), [B(M(1), ra=(-70, 0, 0), body=(30, 0, 10)), B(M(0), la=(-70, 0, 0), body=(34, 0, -10))], B(M(1.7), H(1.5), body=(30, 0, 0), root_scl=(1.2, 1.2, 1.2), root_pos=(0, 4, -2)), dict(**M(0), body=(20, 0, 0)), 'body'),
        combo('wall_slam', *[(B(ALL(30), body=(-14, 0, 0)), B(ALL(-30), body=(20, 0, 6 * s), root_pos=(0, 0, -4))) for s in alt(3)], (B(H(.8), body=(-34, 0, 0), root_pos=(0, 4, 3)), B(H(1.4), M(1), body=(30, 0, 0), root_pos=(0, -2, -6)))))
    r.shared(); r.b['head'] = r.b['body']; done(r)

def confusing_dweller(Rig):
    r = rig(Rig, 'confusing_dweller', 1.4); r.common(74, False); r.imp('confusing_dweller', {'idle': 'idle', 'run': 'walk'}); paced(r, 'walk', 'run', 2.0); r.crawl(-16)
    once(r, 'appear', 1.3, (0, dict(root_pos=(0, -52, 0), root_scl=(.7, 1, .7))), (.6, dict(root_pos=(0, -36, 0), head=(0, 0, 30))), (.95, B(A(-160, 0, 20), root_pos=(0, 0, 0), head=(-20, 0, -20)), 1))
    HORN = B(A(-20, 0, 30), LEG(-10), body=(40, 0, 0), head=(50, 0, 0))
    add(r, combo('horn_rake', (dict(body=(10, 30, 0), head=(40, 30, 0)), dict(body=(36, -26, 0), head=(50, -30, -20))), (dict(body=(30, -30, 0), head=(50, -30, 0)), dict(body=(36, 26, 0), head=(50, 30, 20))), (HORN, B(A(-10, 0, 40), body=(-18, 0, 0), head=(-30, 0, 0)))),
        combo('wrong_way', *[(dict(head=(0, 0, 0)), B(ra=(-96 if s > 0 else -10, 0, 20), la=(-96 if s < 0 else -10, 0, -20), body=(6, 40 * s, 0), head=(0, 60 * s, 40 * s), root_scl=(1.1, .95, 1.1))) for s in alt(3)], (B(A(-170, 0, 16), body=(-10, 0, 0)), B(A(-40, -16), body=(36, 0, 0), head=(-16, 0, 40)))),
        combo('left_ghosts', *[(B(A(-60, 0, 10), root_scl=(1, 1, 1)), B(A(-100, 0, 60), body=(-8, 0, 0), head=(-12, 0, 24 * s), root_scl=(.8, 1.08, .8))) for s in alt(3)], (B(A(-150, 0, 60), head=(-30, 0, 0), body=(-14, 0, 0)), B(A(-80, -24), body=(30, 0, 0), head=(0, 0, 0)))),
        seq('darkness_near', (8, B(A(-30, -20), body=(26, 0, 0), head=(40, 0, 0))), (14, B(A(-40, 0, 90), body=(-10, 0, 0), head=(-20, 0, 0)), 1), (22, B(A(-50, 0, 100), body=(-14, 0, 0), head=(-20, 0, 40), root_scl=(1.1, 1.05, 1.1))), (28, B(A(-90, 0, 70), body=(24, 0, 0), head=(6, 0, 0), head_scl=(1.5, 1.5, 1.5)), 1), (34, B(A(-60, 0, 50), body=(16, 0, 0), head=(6, 0, -30), head_scl=(1.2, 1.2, 1.2)))),
        bind('horn_cradle', HORN, B(A(-150, -8), body=(6, 0, 0), head=(10, 0, 0)), [dict(body=(6, 26, 8), head=(20, 0, 22)), dict(body=(6, -26, -8), head=(20, 0, -22))], B(A(-30, 0, 40), LEG(-20), body=(48, 0, 0), head=(-34, 0, 0), head_scl=(1.6, 1.6, 1.6), root_pos=(0, -4, 0)), dict(body=(-16, 0, 0), head=(-20, 0, 0))))
    share(r, human()); done(r)

def howler(Rig):
    r = rig(Rig, 'howler', 1.4); r.common(68, False); a = 'animation.model.'; r.imp('howler', {'idle': a + 'stand', 'walk': a + 'walk', 'run': a + 'run'}); r.crawl(-22)
    once(r, 'appear', 1.3, (0, B(LEG(-90, 150), root_pos=(0, -28, 0), body=(80, 0, 0))), (.6, B(LEG(-70, 120), root_pos=(0, -18, 0), body=(60, 0, 0), head=(-30, 0, 30))), (1.0, B(A(20, 0, 30), body=(-10, 0, 0), head=(-24, 0, 0)), 1))
    RIB = lambda k: dict(rib_r=(0, 90 * k, 0), rib_l=(0, -90 * k, 0))
    add(r, rake('long_arms', .9),
        seq('howl_through', (8, B(A(20, 0, 10), body=(40, 0, 0), head=(20, 0, 0))), (12, B(RIB(.8), A(30, 0, 40), body=(-18, 0, 0), head=(-60, 0, 0)), 1), *[(15 + i * 3, B(RIB(.6 + .3 * (i % 2)), A(30, 0, 44), body=(-20, 0, 0), head=(-62, 0, 8 * (-1) ** i))) for i in range(6)], (38, B(RIB(1), A(-40, 0, 60), body=(26, 0, 0), head=(-30, 0, 0), head_scl=(1.4, 1.4, 1.4)), 1), (43, B(body=(14, 0, 0), head=(-10, 0, 0)))),
        combo('long_strides', *[(B(STEP(s, 60), A(40, 0, 10), body=(40, 0, 0), head=(-34, 0, 0)), B(STEP(-s, 64), A(56, 0, 20), body=(48, 0, 0), head=(-40, 0, 10 * s), root_pos=(0, 2, -4))) for s in alt(4)]),
        combo('three_red_eyes', *[(dict(head=(30, 0, 0), body=(6, 0, 0)), dict(head=(-4, 0, 14 * s), head_scl=(1.2, 1.2, 1.2), body=(16, 0, 0), ra=(20, 0, 20), la=(20, 0, -20))) for s in alt(2)], (B(A(-20, 0, 20), head=(-40, 0, 0), body=(-14, 0, 0)), B(A(30, 0, 40), head=(6, 0, 0), head_scl=(1.6, 1.6, 1.6), body=(34, 0, 0)))),
        bind('rib_cage', B(RIB(1.1), A(-70, 50), body=(-10, 0, 0)), B(RIB(-.1), A(-84, -40), body=(10, 0, 0), head=(26, 0, 0)), [B(RIB(.4), body=(4, 0, 0), head=(30, 0, 24)), B(RIB(-.2), body=(16, 0, 0), head=(30, 0, -24))], B(RIB(1.2), face(1.6, 20, -4)), B(RIB(-.2), head=(44, 0, 0), body=(20, 0, 0))))
    share(r, human()); done(r)

def banshee(Rig):
    r = rig(Rig, 'banshee'); r.common(36, False); a = 'animation.model.'; r.imp('banshee', {'idle': a + 'breathe', 'walk': a + 'walk', 'run': a + 'charge', 'crawl': a + 'charge'})
    once(r, 'appear', 1.2, (0, dict(root_pos=(0, 40, 0), root_scl=(.3, 1.6, .3))), (.6, dict(root_pos=(0, 10, 0), root_scl=(.7, 1.2, .7), head=(30, 0, 0))), (.9, B(A(-60, 0, 60), head=(-20, 0, 0)), 1))
    FL = dict(root_pos=(0, 4, 0)); SC = B(A(-30, 0, 100), FL, body=(-14, 0, 0), head=(-14, 0, 0), head_scl=(1.3, 1.5, 1.3), hair=(50, 0, 0))
    add(r, combo('shroud_lash', (B(FL, ra=(-90, 80, 0), body=(0, 40, 0)), B(FL, ra=(-90, -60, 0), body=(10, -40, 0), rl=(30, 0, 10), ll=(30, 0, 10))), (B(FL, la=(-90, -80, 0), body=(0, -40, 0)), B(FL, la=(-90, 60, 0), body=(10, 40, 0), rl=(30, 0, -10), ll=(30, 0, -10))), (B(FL, A(-90, 80), root=(0, 0, 0)), B(FL, A(-90, -30), root=(0, 360, 0), body=(20, 0, 0)))),
        seq('keening', (6, B(FL, A(-140, -20), head=(30, 0, 0), body=(20, 0, 0))), (10, SC, 1), *[(12 + i * 3, B(SC, head=(-14, 0, 10 * (-1) ** i), hair=(50 + 14 * (i % 2), 0, 0), root_pos=(0, 4 + i * .4, 0))) for i in range(8)], (36, B(SC, head_scl=(1.6, 1.9, 1.6), body=(20, 0, 0), head=(-10, 0, 0)), 1), (41, B(SC, body=(10, 0, 0)))),
        combo('black_tears', *[(B(FL, A(-150, -16), head=(20, 0, 0), body=(6, 0, 0)), B(FL, A(-120, -10), head=(34, 0, 12 * s), body=(18, 0, 0))) for s in alt(3)], (B(FL, A(-150, -16), head=(-30, 0, 0)), B(FL, A(-60, 0, 70), head=(-6, 0, 0), body=(24, 0, 0), head_scl=(1.3, 1.3, 1.3)))),
        combo('through_you', *[(B(FL, body=(20, 0, 0), rl=(20, 0, 0), ll=(20, 0, 0)), B(FL, A(40, 0, 20), body=(76, 0, 0), head=(-60, 0, 0), rl=(70, 0, 6), ll=(70, 0, -6), hair=(30, 0, 0), root_pos=(0, 6, -8), root=(0, 0, 14 * s))) for s in alt(4)]),
        seq('death_notice', (8, B(FL, ra=(-60, 0, 0), head=(20, 0, 0))), (12, B(FL, ra=(-92, 0, 0), head=(0, 0, 24), body=(4, 0, 0)), 1), (24, B(ra=(-92, 0, 0), head=(0, 0, -30), body=(4, 0, 0), root_pos=(0, 7, 0))), (37, B(ra=(-96, 0, 0), head=(20, 0, 0), body=(10, 0, 0), root_pos=(0, 9, 0))), (42, B(SC, head_scl=(2, 2.2, 2), body=(26, 0, 0), root_pos=(0, 0, -6)), 1), *shake(42, B(SC, head_scl=(2, 2.2, 2), body=(26, 0, 0), root_pos=(0, 0, -6)), 7)),
        bind('veil_wrap', B(FL, A(-60, 0, 100), root_scl=(1.3, 1, 1.3)), B(A(-80, -40), FL, body=(14, 0, 0), head=(24, 0, 0), rl=(-40, 0, 0), ll=(-40, 0, 0), root_scl=(1.2, 1.05, 1.2)), [dict(head=(30, 0, 30), root_scl=(1.05, 1.1, 1.05), body=(18, 10, 0)), dict(head=(30, 0, -30), root_scl=(1.3, 1, 1.3), body=(18, -10, 0))], B(SC, head_scl=(1.9, 2, 1.9), body=(20, 0, 0)), dict(head=(40, 0, 0), root_scl=(1, 1.15, 1))))
    share(r, human()); done(r)

def peeker(Rig):
    """腕だけで体を支える。元の待機姿勢(ひじを上げて手を地面につく)を全ての技の土台にする。"""
    r = rig(Rig, 'peeker'); r.common(38, False); a = 'animation.model.'; r.imp('peeker', {'idle': a + 'idle', 'walk': a + 'walk'}); paced(r, 'run', 'walk', .55); r.an['crawl'] = {**r.an['run'], 'bones': {**r.an['run']['bones'], 'j_root': {'position': [0, -7, 0]}}}
    stand = {b: {c: (v if not isinstance(v, dict) or 'vector' in v else v[min(v, key=float)]) for c, v in ch.items()} for b, ch in r.an['idle']['bones'].items()}
    # ra/la の (振り上げroll, 前へyaw)。外へ張った腕なので、前に出すのは yaw
    G = lambda fwd, up=0: dict(ra=(0, -fwd, -up), la=(0, fwd, up)); one = lambda s, fwd, up=0: {('ra' if s > 0 else 'la'): (0, -fwd * s, -up * s)}; E = lambda q: dict(rf=(0, 0, q), lf=(0, 0, -q))
    F = lambda k, **o: B(G(40, 10), dict(head_scl=(k, k, k), head=(6, 0, 0), body=(14, 0, 0), root_pos=(0, 2, -8)), **o)
    once(r, 'appear', 1.3, (0, B(root_pos=(0, -40, 0), **G(0, 0))), (.5, B(G(10, 30), root_pos=(0, -34, 0))), (.8, B(G(0, 10), root_pos=(0, -12, 0), head=(0, 0, 20))), (1.05, B(root_pos=(0, 3, 0), head=(0, 0, -20)), 1))
    once(r, 'startled', 1.5, (.08, B(G(-20, 30), root_pos=(0, 6, 5), head=(-20, 0, 0))), *[(.2 + i * .1, B(G(-20, 26), root_pos=(0, 5, 5), head=(-16, 0, 12 * (-1) ** i))) for i in range(8)], (1.25, dict(head=(8, 0, 30))))
    once(r, 'annihilate', 2.2, (.3, B(G(10, 50), root_pos=(0, 8, 0), head=(-20, 0, 0))), *[(.5 + i * .15, B(G(10, 50 + 6 * (i % 2)), root_pos=(0, 8, 0), head=(-16, 0, 20 * (-1) ** i))) for i in range(6)], (1.6, B(F(1.9), G(70, -10), root_pos=(0, 0, -8)), 1), (1.9, F(1.6)))
    for n, d in (('peek_l', 1), ('peek_r', -1)): loop(r, n, 3.2, B(G(20, 20), root_pos=(-6 * d, -8, 0), body=(0, 0, 10 * d), head=(0, 0, -20 * d)), B(G(24, 24), root_pos=(-8 * d, -5, 0), body=(0, 0, 14 * d), head=(6, 0, -34 * d)))
    HOLD = B(G(62, 6), E(10), dict(root_pos=(0, 3, -3), head=(8, 0, 0)))
    add(r, combo('long_reach', *[(B(one(s, 20, 60), root_pos=(0, 4, 0), body=(0, 20 * s, 0)), B(one(s, 80, -6), root_pos=(0, 0, -3), body=(10, -20 * s, 0), head=(0, 0, 16 * s))) for s in alt(2)], (B(G(20, 70), root_pos=(0, 6, 2), head=(-20, 0, 0)), B(G(76, -8), root_pos=(0, -4, -5), body=(16, 0, 0)))),
        combo('from_the_ledge', (B(G(30, 40), root_pos=(0, -10, 0)), B(G(70, 30), root_pos=(0, -26, 0))), (B(G(70, 50), root_pos=(0, -26, 0)), B(G(76, 10), root_pos=(0, -20, -3), head=(-20, 0, 0))), (B(G(60, 0), root_pos=(0, -20, 0), head=(-30, 0, 0)), B(F(1.4), G(50, 50), root_pos=(0, 6, -6)))),
        combo('only_watching', *[(dict(head=(0, 0, 0)), B(G(6, 6), head=(4, 0, 34 * s), head_scl=(1 + .15 * (i + 1),) * 3, root_pos=(0, 2 * i, -2 * i))) for i, s in enumerate(alt(2))], (B(root_pos=(0, 6, 4), head=(-14, 0, 0)), F(1.9))),
        combo('arm_gate', (B(G(-10, 30), root_pos=(0, 4, 3)), B(G(40, 10), root_pos=(0, 2, 0), head=(6, 0, 0))), (B(G(-20, 20), root_pos=(0, 5, 3), head=(-10, 0, 0)), B(G(88, 0), root_pos=(0, 0, -5), body=(16, 0, 0), head=(0, 0, 14)))),
        seq('behind_the_corner', (5, B(root_pos=(-14, -10, 0), body=(0, 0, 14))), (8, B(G(20, 20), root_pos=(-12, -4, 0), body=(0, 0, 20), head=(0, 0, -30))), (26, B(G(24, 24), root_pos=(-10, -2, 0), body=(0, 0, 24), head=(0, 0, -50))), (32, F(2), 1), *shake(32, F(2), 8)),
        bind('finger_cage', B(G(30, 40), root_pos=(0, 6, 0)), HOLD, [B(G(74, 0), E(20), head=(8, 0, 24)), B(G(80, 0), E(26), head=(8, 0, -24))], F(2), dict(head=(16, 0, 0), root_pos=(0, 8, 0))),
        bind('ceiling', B(G(40, 20)), B(G(50, 60), root_pos=(0, 8, 0), head=(-40, 0, 0)), [B(G(56, 66), root_pos=(0, 12, 0), head=(-44, 0, 26))], B(F(1.5), G(70, -8), root_pos=(0, -4, -6)), dict(head=(-46, 0, -26))),
        bind('back_hug', B(G(-10, 30), root_pos=(0, 4, 0)), HOLD, [B(G(84, 6), E(34), head=(14, 24, 30)), B(G(78, 6), E(26), head=(14, -24, -30))], F(1.8), dict(head=(10, 0, 60))),
        combo('twitch_step', *[(dict(head=(0, 0, 0)), B(one(s, 40, 30), one(-s, -20, 0), root_pos=(4 * s, 2, 0), body=(0, 16 * s, 12 * s), head=(0, 0, 50 * s))) for s in alt(3)], (B(G(-10, 50), root_pos=(0, 6, 4)), B(G(80, 0), root_pos=(0, 0, -7), body=(16, 0, 0), head_scl=(1.3, 1.3, 1.3)))))
    done(r, stand)

def scp_096(Rig):
    r = rig(Rig, 'scp_096', 1.15); r.common(40, False); HIDE = B(A(-62, -16), FA(-142), head=(26, 0, 0), body=(24, 0, 0))   # 両手で顔を覆う
    loop(r, 'idle', 3.0, B(HIDE, body=(24, 0, 2)), B(HIDE, body=(28, 0, -2), head=(34, 0, 4)), B(HIDE, body=(24, 4, 0)), B(HIDE, body=(29, 0, 2), head=(34, 0, -4)))
    r.walk(1.5, 22, 0, 0, bend=26, extra=lambda i, q, u: B(HIDE, body=(26, 0, 3 * q), head=(32, 0, 0))); r.walk(.42, 58, 0, 0, 'run', 74, 2, extra=lambda i, q, u: B(ra=(-110 + 40 * q, 0, 20), la=(-110 - 40 * q, 0, -20), rf=(-30, 0, 0), lf=(-30, 0, 0), body=(40, 8 * q, 0), head=(-34, 0, 8 * q), jaw=(54, 0, 0), jaw_scl=(1, 1.4, 1))); r.crawl(-15)
    OPEN = dict(jaw=(64, 0, 0), jaw_scl=(1.1, 1.9, 1.1), jaw_pos=(0, -1, 0)); SEAT = B(HIDE, LEG(-100, 130), root_pos=(0, -13, 0), body=(40, 0, 0))
    once(r, 'appear', 1.3, (0, B(SEAT, root_pos=(0, -13, 0))), (.6, B(SEAT, body=(46, 0, 0))), (1.0, B(HIDE, body=(10, 0, 0), head=(20, 0, 0))))
    BIG = B(face(1.6, 24, -5), OPEN)
    add(r, rake('shred', 1, **dict(jaw=(40, 0, 0))),
        seq('you_saw_my_face', (6, HIDE), (12, B(SEAT, LEG(-60, 90), root_pos=(0, -5, 0)), 1), *[(14 + i * 2, B(SEAT, LEG(-60, 90), root_pos=(0, -5, 0), body=(40 + 5 * (i % 2), 0, 4 * (-1) ** i))) for i in range(4)], (26, B(OPEN, A(-20, 0, 80), body=(-20, 0, 0), head=(-34, 0, 0)), 1), (30, B(OPEN, A(-20, 0, 86), body=(-22, 0, 0), head=(-36, 0, 12))), *[(t, B(OPEN, ra=(-150 if i % 2 else -50, 0, 10), la=(-50 if i % 2 else -150, 0, -10), body=(34, 20 * (-1) ** i, 0), head=(-26, 0, 0)), 1) for i, t in enumerate((34, 40))], (44, B(OPEN, A(-160, 0, 16), body=(-10, 0, 0), head=(-26, 0, 0))), (48, BIG, 1), (54, BIG)),
        dash('nothing_can_stop_it', 44, **OPEN),
        seq('crying', (6, HIDE), (12, SEAT, 1), *[(16 + i * 4, B(SEAT, body=(40 + 8 * (i % 2), 0, 5 * (-1) ** i), head=(34, 0, 0))) for i in range(5)], (36, B(OPEN, SEAT, A(-60, 0, 60), head=(-30, 0, 0), body=(20, 0, 0)), 1), (41, B(SEAT, body=(36, 0, 0)))),
        bind('four_times_wide', B(A(-90, 24), OPEN, body=(14, 0, 0), head=(-14, 0, 0)), B(A(-92, -10), FA(-20), body=(6, 0, 0), head=(-6, 0, 0), jaw=(16, 0, 0)), [B(OPEN, A(-92, -20), body=(16, 14, 0), head=(-8, 0, 18)), B(OPEN, A(-92, 0), body=(-4, -14, 0), head=(-8, 0, -18))], B(face(1.9, 26, -6), OPEN, jaw=(80, 0, 0), jaw_scl=(1.2, 2.6, 1.2)), B(HIDE, A(-92, -10), FA(-20), head=(10, 0, 0))))
    share(r, human(-104)); done(r)

def scp_049(Rig):
    r = rig(Rig, 'scp_049'); follow(r, lambda p: dict(skirt=(-p('body') + min(p('rl'), p('ll')) * .7, 0, 0), skirt2=(-p('body') + max(p('rl'), p('ll')) * .7, 0, 0))); r.common(36, False)
    loop(r, 'idle', 4.0, B(ra=(-40, -30, 0), rf=(-60, 0, 0), la=(0, 0, -4), head=(4, 0, 0)), B(ra=(-44, -30, 0), rf=(-66, 0, 0), la=(2, 0, -6), head=(8, 16, 10)), B(ra=(-40, -30, 0), rf=(-60, 0, 0), la=(0, 0, -4), head=(4, -14, -6)))
    r.walk(1.3, 20, 0, 3, bend=20, bob=.3, extra=lambda i, q, u: {'ra': (-40, -26, 0), 'rf': (-58, 0, 0), 'la': (8 * q, 0, -6), 'bag': (-8 * q, 0, 0)}); r.walk(.7, 34, 0, 14, 'run', 40, .8, extra=lambda i, q, u: {'ra': (-90, 0, 0), 'rf': (-6, 0, 0), 'la': (30 * q, 0, -10), 'bag': (-30 * q, 0, 0)}); r.crawl(-11)
    once(r, 'appear', 1.4, (0, dict(root=(0, 0, 0), root_scl=(.6, .05, .6))), (.6, dict(root_scl=(1.1, .9, 1.1), head=(40, 0, 0), body=(20, 0, 0))), (1.0, B(ra=(-60, -50, 0), rf=(-70, 0, 0), body=(24, 0, 0), head=(16, 0, 0))))   # お辞儀
    TABLE = B(KNEEL, FA(-10))
    add(r, seq('cold_touch', (6, dict(ra=(-60, 20, 0), rf=(-60, 0, 0), head=(0, 0, 12))), (9, dict(ra=(-92, 0, 0), rf=(0, 0, 0), body=(8, 0, 0), head=(0, 0, 14)), 1), (14, dict(ra=(-92, -8, 0), rf=(0, 0, 0), body=(8, 0, 0), head=(4, 0, -14))), (18, dict(ra=(-104, 0, 0), rf=(0, 0, 0), body=(24, 0, 0), head=(-6, 0, -20), root_pos=(0, 0, -3)), 1), (24, dict(ra=(-96, 0, 0), body=(18, 0, 0), head=(0, 0, -10)))),
        seq('diagnosis', (8, dict(ra=(-110, -30, 0), rf=(-90, 0, 0), head=(16, 0, 0))), (12, dict(ra=(-110, -30, 0), rf=(-94, 0, 0), head=(16, 0, 26), body=(14, 0, 0)), 1), (22, dict(ra=(-110, -30, 0), rf=(-94, 0, 0), head=(16, 0, -26), body=(20, 0, 0))), (30, dict(ra=(-96, 0, 0), rf=(0, 0, 0), la=(-20, 0, -30), head=(-10, 0, 0), body=(10, 0, 0), head_scl=(1.25, 1.25, 1.25)), 1), (38, dict(ra=(-96, 0, 0), head=(-6, 0, 14)))),
        combo('instruments', *[(dict(ra=(-110, 10 * s, 0), rf=(-60, 0, 0), body=(14, 0, 0), head=(16, 0, 0)), dict(ra=(-80, -20 * s, 0), rf=(-20, 0, 0), body=(24, 10 * s, 0), head=(14, 0, 12 * s), la=(-60, 30, 0), lf=(-40, 0, 0))) for s in alt(4)], (dict(ra=(-160, 0, 0), rf=(-30, 0, 0), body=(-6, 0, 0)), dict(ra=(-50, -10, 0), rf=(0, 0, 0), body=(34, 0, 0), head=(-10, 0, 0)))),
        seq('my_patients', (8, B(A(-40, 0, 10), FA(-60), body=(16, 0, 0), head=(26, 0, 0))), (14, B(A(-110, 0, 60), body=(-10, 0, 0), head=(-20, 0, 0)), 1), *[(18 + i * 4, B(A(-116 - 10 * (i % 2), 0, 60), body=(-12, 10 * (-1) ** i, 0), head=(-20, 0, 12 * (-1) ** i))) for i in range(3)], (32, B(A(-60, 0, 30), body=(18, 0, 0), head=(4, 0, 0), head_scl=(1.3, 1.3, 1.3)), 1), (40, B(A(-40, 0, 20), body=(10, 0, 0)))),
        combo('miasma', *[(dict(la=(-60, 0, -10), bag=(60, 0, 0), body=(0, 16 * s, 0)), dict(la=(-100, 20 * s, -6), bag=(100, 0, 40 * s), body=(10, -16 * s, 0), head=(6, 0, 10 * s))) for s in alt(3)], (dict(la=(-150, 0, 0), bag=(150, 0, 0), body=(-10, 0, 0)), dict(la=(-60, 0, 0), bag=(-20, 0, 0), body=(28, 0, 0), head=(-6, 0, 0)))),
        bind('operation', B(LOW, ra=(-150, 0, 0), la=(-90, 0, 0)), TABLE, [dict(ra=(-130, 10, 0), rf=(-50, 0, 0), head=(-14, 0, 18)), dict(ra=(-64, -14, 0), rf=(0, 0, 0), head=(-20, 0, -18), body=(62, 0, 0))], B(TABLE, head=(-58, 0, 0), head_scl=(1.6, 1.6, 1.6), body=(60, 0, 0)), dict(ra=(-170, 0, 0), rf=(-20, 0, 0), head=(-10, 0, 0))))
    share(r, human()); done(r)

def scp_106(Rig):
    r = rig(Rig, 'scp_106'); r.common(36, False); G = dict(jaw=(10, 0, 0))
    loop(r, 'idle', 4.0, B(G, A(-6, 0, 4), body=(20, 0, 0), head=(-10, 0, 8)), B(G, A(-10, 0, 6), body=(24, 0, 2), head=(-12, 0, -6), jaw=(18, 0, 0)))
    r.walk(1.5, 20, 0, 0, bend=16, bob=.2, extra=lambda i, q, u: B(G, ra=(-30 + 8 * q, 0, 6), la=(-14 - 8 * q, 0, -6), rf=(-30, 0, 0), lf=(-16, 0, 0), body=(22, 5 * q, 3 * q), head=(-12, 0, 6 * q))); r.walk(.85, 32, 0, 0, 'run', 30, .5, extra=lambda i, q, u: B(ra=(-90, 0, 8 + 6 * q), la=(-84, 0, -8 + 6 * q), rf=(-10, 0, 0), lf=(-10, 0, 0), body=(28, 6 * q, 0), head=(-18, 0, 8 * q), jaw=(24, 0, 0))); r.crawl(-10)
    once(r, 'appear', 1.5, (0, dict(root_pos=(0, -36, 0), ra=(-170, 0, 10), la=(-170, 0, -10))), (.5, dict(root_pos=(0, -26, 0), ra=(-120, 0, 20), la=(-170, 0, -10), head=(-30, 0, 0))), (.9, dict(root_pos=(0, -10, 0), ra=(-60, 0, 30), la=(-60, 0, -30), body=(50, 0, 0), head=(-40, 0, 0))), (1.25, dict(root_pos=(0, 0, 0), body=(24, 0, 0), jaw=(30, 0, 0))))
    once(r, 'vanish', 1.2, (.4, dict(root_pos=(0, -8, 0), body=(10, 0, 0), jaw=(20, 0, 0))), (1.2, B(A(-160, 0, 20), root_pos=(0, -40, 0), head=(-30, 0, 0)), 1), hold=True)
    add(r, combo('corrosion', (dict(ra=(-60, 30, 0), rf=(-50, 0, 0), body=(16, 20, 0)), B(G, ra=(-92, -6, 0), rf=(0, 0, 0), body=(26, -16, 0), head=(-14, 0, 14))), (dict(la=(-60, -30, 0), lf=(-50, 0, 0), body=(16, -20, 0)), B(G, la=(-92, 6, 0), lf=(0, 0, 0), body=(26, 16, 0), head=(-14, 0, -14))), (B(A(-130, 20), body=(6, 0, 0), jaw=(30, 0, 0)), B(A(-74, -30), body=(38, 0, 0), head=(-24, 0, 0), jaw=(6, 0, 0)))),
        seq('black_pool', (7, B(A(-130), body=(-6, 0, 0))), (12, B(KNEEL, A(-64), jaw=(20, 0, 0)), 1), *[(16 + i * 4, B(KNEEL, A(-64 - 8 * (i % 2), 10 * (i % 2)), root_pos=(0, -7 - i * .6, 0), head=(-34, 0, 16 * (-1) ** i), jaw=(24, 0, 0))) for i in range(5)], (37, B(A(-150, 0, 20), body=(6, 0, 0), head=(-30, 0, 0), jaw=(50, 0, 0)), 1)),
        seq('through_the_wall', (4, dict(body=(20, 0, 0))), (10, dict(root_scl=(.6, 1, .05), ra=(-90, 0, 0), la=(-90, 0, 0)), 1), (17, dict(root_scl=(.8, 1, .4), ra=(-100, 0, 10), la=(-100, 0, -10), head=(-10, 0, 20))), (23, B(A(-140, 20), body=(-8, 0, 0), head=(-20, 0, 0), jaw=(40, 0, 0), root_scl=(1, 1, 1))), (26, B(A(-60, -26), body=(40, 0, 0), head=(-26, 0, 0), jaw=(20, 0, 0), root_pos=(0, 0, -5), root_scl=(1, 1, 1)), 1), (32, B(A(-50, -26), body=(34, 0, 0), head=(-20, 0, 0), root_scl=(1, 1, 1)))),
        seq('old_smile', (6, dict(head=(30, 0, 0), body=(24, 0, 0))), (12, dict(head=(-20, 0, 0), body=(24, 0, 0), jaw=(30, 0, 0)), 1), (20, dict(head=(-20, 0, 40), body=(28, 0, 0), jaw=(16, 0, 0))), (28, dict(head=(-20, 0, 60), body=(30, 0, 0), jaw=(8, 0, 0))), (32, face(1.7, 34, -5, jaw=(52, 0, 0)), 1), *shake(32, face(1.7, 34, -5, jaw=(52, 0, 0)), 7)),
        bind('pocket_dimension', B(A(-140, 10), root_pos=(0, -16, 0)), B(KNEEL, root_pos=(0, -10, 0), jaw=(16, 0, 0)), [B(A(-60, -14), root_pos=(0, -13, 0), head=(-30, 0, 24), jaw=(34, 0, 0)), B(A(-84, -4), root_pos=(0, -16, 0), head=(-30, 0, -24), jaw=(8, 0, 0))], B(KNEEL, root_pos=(0, -6, 0), head=(-60, 0, 0), head_scl=(1.8, 1.8, 1.8), jaw=(56, 0, 0)), dict(root_pos=(0, -18, 0), head=(-40, 0, 0))))
    share(r, human()); done(r)

def scp_939(Rig):
    r = rig(Rig, 'scp_939'); r.common(28, False); gait = lambda s, p, k: B(ra=(-p * s, 0, 0), la=(p * s, 0, 0), rl=(p * s, 0, 0), ll=(-p * s, 0, 0), rf=(k * max(0, -s), 0, 0), lf=(k * max(0, s), 0, 0), rs=(-k * max(0, s), 0, 0), ls=(-k * max(0, -s), 0, 0))
    loop(r, 'idle', 3.4, dict(neck=(4, 14, 0), head=(6, 10, 6), jaw=(8, 0, 0)), dict(neck=(8, 0, 0), head=(10, 0, 0), jaw=(16, 0, 0), body=(1, 0, 0)), dict(neck=(4, -14, 0), head=(6, -10, -6), jaw=(8, 0, 0)), dict(neck=(-6, 0, 0), head=(-6, 0, 0), jaw=(20, 0, 0), body=(-2, 0, 0)))
    loop(r, 'walk', 1.1, B(gait(1, 24, 30), neck=(6, 4, 0), jaw=(8, 0, 0)), dict(root_pos=(0, .5, 0)), B(gait(-1, 24, 30), neck=(6, -4, 0), jaw=(8, 0, 0)), dict(root_pos=(0, .5, 0)))
    loop(r, 'run', .5, B(ra=(-52, 0, 0), la=(-44, 0, 0), rl=(44, 0, 0), ll=(36, 0, 0), body=(-8, 0, 0), jaw=(30, 0, 0), root_pos=(0, 3, 0)), B(ra=(38, 0, 0), la=(46, 0, 0), rf=(-20, 0, 0), lf=(-20, 0, 0), rl=(-46, 0, 0), ll=(-54, 0, 0), body=(10, 0, 0), neck=(-10, 0, 0), jaw=(16, 0, 0), root_pos=(0, -1, 0)))
    loop(r, 'crawl', .9, *[B(gait(s, 20, 20), root_pos=(0, -5, 0), ra=(-20 * s, 0, 34), la=(20 * s, 0, -34), rl=(20 * s, 0, 30), ll=(-20 * s, 0, -30), neck=(10, 0, 0)) for s in (1, -1)])
    once(r, 'appear', 1.1, (0, dict(root_pos=(0, -26, 0), neck=(-30, 0, 0))), (.5, dict(root_pos=(0, -10, 0), neck=(-30, 0, 0), jaw=(40, 0, 0))), (.8, B(A(-40), body=(-26, 0, 0), jaw=(60, 0, 0)), 1)); beasts(r)
    add(r, combo('lit_fangs', *[(dict(neck=(-20, 24 * s, 0), head=(-10, 0, 0), jaw=(56, 0, 0), body=(-6, 0, 0)), dict(neck=(20, -14 * s, 0), head=(10, 0, 14 * s), jaw=(0, 0, 0), root_pos=(0, 0, -4))) for s in alt(2)], (B(A(-40), body=(-28, 0, 0), jaw=(64, 0, 0)), dict(body=(8, 0, 0), neck=(16, 0, 0), jaw=(-2, 0, 0), root_pos=(0, 0, -6)))),
        seq('with_many_voices', (8, dict(root_pos=(0, -4, 0), neck=(20, 0, 0), ra=(-30, 0, 0), la=(-30, 0, 0), rl=(20, 0, 0), ll=(20, 0, 0))), *[(12 + i * 3, dict(root_pos=(0, -4, 0), neck=(16, 0, 0), head=(-20, 0, 24 * (-1) ** (i // 2)), jaw=(30 * (i % 2), 0, 0), ra=(-30, 0, 0), la=(-30, 0, 0), rl=(20, 0, 0), ll=(20, 0, 0))) for i in range(5)], (28, B(A(-46), body=(-24, 0, 0), neck=(10, 0, 0), jaw=(70, 0, 0), root_pos=(0, 2, -7)), 1), (36, dict(neck=(10, 0, 0), jaw=(10, 0, 0)))),
        seq('forgetful_breath', (7, dict(neck=(-40, 0, 0), head=(-10, 0, 0), body=(-8, 0, 0))), (12, dict(neck=(20, -24, 0), head=(-10, 0, 0), jaw=(56, 0, 0), body=(4, 0, 0)), 1), (20, dict(neck=(20, -6, 0), head=(-10, 0, 0), jaw=(60, 0, 0), body=(4, 0, 0))), (28, dict(neck=(20, 12, 0), head=(-10, 0, 0), jaw=(56, 0, 0), body=(4, 0, 0))), (36, dict(neck=(20, 28, 0), head=(-10, 0, 0), jaw=(62, 0, 0), body=(4, 0, 0))), (40, dict(jaw=(10, 0, 0)))),
        combo('the_pack', *[(B(gait(s, 40, 30), root=(0, 0, 10 * s), jaw=(50, 0, 0)), B(gait(-s, 40, 30), root=(0, 0, -10 * s), neck=(6, 30 * s, 0), head=(0, 0, 20 * s), jaw=(4, 0, 0), root_pos=(0, 1, -4))) for s in alt(4)]),
        seq('low_pounce', (5, B(ra=(-40, 0, 0), la=(-40, 0, 0), rl=(-30, 0, 0), ll=(-30, 0, 0), root_pos=(0, -5, 4), neck=(-10, 0, 0))), (9, B(A(-80), rl=(60, 0, 0), ll=(60, 0, 0), body=(-20, 0, 0), jaw=(60, 0, 0), root_pos=(0, 4, -3)), 1), (14, B(A(-90), rl=(66, 0, 0), ll=(66, 0, 0), body=(-10, 0, 0), jaw=(66, 0, 0), root_pos=(0, 5, -4))), (19, B(ra=(-30, 0, 20), la=(-30, 0, -20), body=(12, 0, 0), neck=(16, 0, 0), jaw=(6, 0, 0), root_pos=(0, -4, -4)), 1), (26, B(neck=(10, 0, 0), jaw=(20, 0, 0), root_pos=(0, -2, -2)))),
        bind('carried_off', dict(neck=(10, 0, 0), jaw=(64, 0, 0), root_pos=(0, 0, -4)), dict(neck=(-10, 0, 0), jaw=(24, 0, 0)), [dict(neck=(-10, 40, 0), head=(0, 0, 24), body=(0, 14, 0)), dict(neck=(-10, -40, 0), head=(0, 0, -24), body=(0, -14, 0))], B(A(-30, 0, 16), body=(-16, 0, 0), neck=(4, 0, 0), jaw=(76, 0, 0), head_scl=(1.6, 1.6, 1.6)), dict(neck=(-40, 0, 0), head=(-10, 0, 0))))
    share(r, beast()); done(r)

ALL = [smiler, hound, skin_stealer, partygoer, faceling, clump, confusing_dweller, howler, banshee, peeker, scp_096, scp_049, scp_106, scp_939]
