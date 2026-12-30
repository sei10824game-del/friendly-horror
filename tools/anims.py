"""全モーションの生成。姿勢は (前後pitch, ひねりyaw, 開きroll)。腕脚は pitch が負で前へ上がる。
   ここの打撃時刻(秒)は Kind.java の hits(tick/20) と対応させている。"""
import json, math, os, re
import extra, known, cruel, life, prey, sign, duo, dread, deep
HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.join(HERE, '../src/main/resources/assets/friendlyhorror/animations')
STD = {k: k for k in ('root body head jaw ra rf rh la lf lh rl rs ll ls mask sciss blade_a blade_b sickle hat skirt t1 t2 b1 tongue block').split()}
CAVE = dict(root='base', hip='lowerbody', body='upperbody', neck='neck', head='head', jaw='jaw', ra='rightupperarm', rf='rightlowerarm', rh='righthand', la='leftupperarm', lf='leftlowerarm', lh='lefthand', rl='upperrightleg', rs='lowerrightleg', ll='upperleftleg', ls='lowerleftleg')
FOG = dict(root='torso', body='bone', hip='body', neck='neck', head='h_head', jaw='h_jaw', ra='left_arm2', rf='bone9', la='left_arm', lf='bone2', rl='right_leg', rs='bone8', ll='left_leg', ls='bone7')
DEMON = dict(root='Body', body='torso', neck='neck', head='Head', ra='RightArm', rf='RightlArm', rh='Rhand', la='LeftArm', lf='LowerlArm', lh='Lhand', rl='RightLeg', rs='RightLower', ll='LeftLeg', ls='LeftLower')
STALK = dict(root='root', body='body', head='head', ra='arm_r', rf='forearm_r', rh='hand_r', la='arm_l', lf='forearm_l', lh='hand_l', rl='leg_r', rs='shin_r', ll='leg_l', ls='shin_l')

NECKS = {x.lower() for x in re.findall(r'Kind\.(\w+)', re.search(r'NECKS = .*?;', open(f'{HERE}/../src/main/java/com/friendlyhorror/Face.java', encoding='utf-8').read(), re.S)[0])}   # 首を伸ばしてよい怪物
def near(frames, reach=1, stiff=False):
    """怖がらせる時に頭や体を大きくしない。拡大した分は、敵の方へ突き出す動きに置き換える(敵の鼻先まで届かせるのは Client の Reach)。"""
    out = [(f[0], dict(f[1]), *f[2:]) for f in frames]; big = lambda j, v: max(v) if 'head' in j else min(v)
    for j in ('head', 'm_head', 'body', 'root'):
        if not any(big(j, f[1].get(j + '.scale', (1, 1, 1))) > 1.1 for f in out): continue
        for f in out:
            v = f[1].get(j + '.scale')
            if v is None: continue
            m = max(1, big(j, v)); L = reach * min(9, (m - 1) * 11); a = math.radians(sum(f[1].get(b, (0, 0, 0))[0] for b in ('root', 'body')[:{'root': 0, 'body': 1}.get(j, 2)])); x, y, z = f[1].get(j + '.position', (0, 0, 0))
            f[1][j + '.scale'] = tuple(min(1, c) for c in v) if 'head' in j else tuple(c / m for c in v); f[1][j + '.position'] = (x, y + L * math.sin(a), z - L * math.cos(a))
            if stiff and j != 'm_head': f[1][j + '.position'] = (x, y, z); f[1]['root.push'] = max(f[1].get('root.push', 0), min(6, L))   # 人の形をした体は、頭や胴だけを飛び出させず、体ごと踏み込む
    if any('root.push' in f[1] for f in out):
        for f in out: x, y, z = f[1].get('root.position', (0, 0, 0)); f[1]['root.position'] = (x, y, z - f[1].pop('root.push', 0))
    return out

# 元の大きさにすると手や口が敵の頭上を素通りする技だけ、腰と膝を曲げて届かせる。技=(腰, 膝, 股の高さpx)。値は「当たる瞬間に、変更前と同じだけ敵に近いこと」を満たす最小の曲げを計算で求め、実画面で見て直した
REACH = {
 'cave_dweller': dict(ceiling_snatch=(12, 0, 0), over_your_back=(24, 0, 0)),
 'goatman': dict(antler_toss=(36, 0, 0), hoof_pin=(12, 0, 0), bowed_head=(36, 0, 0)),
 'pale_hound': dict(rake_frenzy=(36, 0, 0), tug_of_war=(0, 50, 19.5), cornered=(12, 0, 0)),
 'howler': dict(long_arms=(12, 20, 28), rib_cage=(36, 20, 28), wall_slam=(24, 0, 0), throat=(36, 0, 0), swallow=(12, 0, 0), circling=(36, 0, 0), open_the_ribs=(48, 0, 0)),
 'banshee': dict(drink_the_years=(12, 0, 0)),
 'verity_demon': dict(face_to_face=(36, 0, 0), smile_hold=(24, 0, 0), wider_smile=(48, 0, 0), now_you_did_it=(12, 50, 27)),
 'giant_alex': dict(palm_sweep=(0, 35, 12), under_heel=(0, 20, 12), finger_flick=(24, 0, 0), like_a_fly=(0, 65, 12)),
 'parallel_stalker': dict(far_grab=(24, 20, 51), rift_step=(12, 65, 51), fold_crush=(36, 0, 0), afterimage=(36, 0, 0), fold_inside=(60, 0, 0), spine_bend=(48, 0, 0), four_of_me=(48, 0, 0), fold_you_flat=(48, 0, 0), paper_thin=(12, 50, 51)),
}
class Rig:
    def __init__(s, name, bones, z=False, k=1.0): s.name, s.b, s.z, s.k, s.an = name, bones, z, k, {}
    def rot(s, v): p, y, r = v; return [r, y, -p] if s.z else [p, y, r]        # zリグ: 根元が-90度回っている骨格
    def pos(s, v): x, y, z = v; return [round(c * s.k, 3) for c in ((z, y, -x) if s.z else (x, y, z))]
    def add(s, name, L, frames, loop=False, hold=False):
        ch = {}
        for fr in (frames if name == 'swell_blast' else near(frames, not s.name.startswith('rift_'), not s.name.startswith('rift_') and s.name not in NECKS)):   # 平たい体は常にこちらを向くので、前へ出すとカメラに迫ってしまう。膨らむのが技そのものなのは、爆発前の swell_blast だけ
            t, P = fr[0], fr[1]; ease = fr[2] if len(fr) > 2 else 'easeInOutSine'
            for j, v in P.items():
                j, kind = (j.split('.') + ['rotation'])[:2]
                if j not in s.b: continue
                val = s.rot(v) if kind == 'rotation' else s.pos(v) if kind == 'position' else list(v)
                ch.setdefault(s.b[j], {}).setdefault(kind, {})[t] = {'vector': [round(c, 3) for c in val], 'easing': ease}
        for c in ch.values():
            for kind, ks in c.items():
                z = [1, 1, 1] if kind == 'scale' else [0, 0, 0]
                if not loop: ks.setdefault(0.0, {'vector': z})
                if not hold and not loop: ks.setdefault(L, {'vector': z, 'easing': 'easeInOutSine'})
                if loop: ks.setdefault(L, ks[min(ks)]); ks.setdefault(0.0, ks[L])
                c[kind] = {str(round(t, 4)): ks[t] for t in sorted(ks)}
        s.an[name] = {'loop': True if loop else ('hold_on_last_frame' if hold else False), 'animation_length': L, 'bones': ch}
    def imp(s, src, mp):
        A = json.load(open(f'{HERE}/mit/{src}.animation.json'))
        for new, old in mp.items(): s.an[new] = {**A[old], 'loop': True}
    def shared(s):
        """全種共通で必要な4つ。その骨格に無い関節は add が無視する。"""
        tw = lambda t, i, **k: S(t, **{**k, 'head': (k['head'][0], 0, k['head'][2] + (7 if i % 2 else -7)), 'body': (k['body'][0], 0, 3 if i % 2 else -3)})
        if 'startled' not in s.an: s.add('startled', 1.5, [Q(0.08, root_pos=(0, 1, 5), body=(-26, 0, 0), head=(-22, 0, 0), ra=(-118, 0, 40), la=(-118, 0, -40), rf=(-50, 0, 0), lf=(-50, 0, 0), jaw=(34, 0, 0))]
            + [tw(0.2 + i * .1, i, root_pos=(0, 0, 5), body=(-24, 0, 0), head=(-20, 0, 0), ra=(-112, 0, 36), la=(-112, 0, -36), rf=(-50, 0, 0), lf=(-50, 0, 0), jaw=(30, 0, 0)) for i in range(7)] + [S(1.15, head=(12, 0, 34), body=(8, 0, 0), ra=(6, 0, 6), la=(6, 0, -6)), S(1.4, head=(14, 0, 36), body=(10, 0, 0))])
        if 'annihilate' not in s.an: s.add('annihilate', 2.2, [Q(0.25, ra=(-92, 14, 0), la=(-92, -14, 0), body=(22, 0, 0), head=(-14, 0, 0)), S(0.7, ra=(-128, 10, 0), la=(-128, -10, 0), rf=(-24, 0, 0), lf=(-24, 0, 0), body=(-10, 0, 0), head=(6, 0, 24))]
            + [S(0.8 + i * .1, ra=(-126 - 6 * (i % 2), 10, 0), la=(-126 - 6 * (i % 2), -10, 0), rf=(-28, 0, 0), lf=(-28, 0, 0), body=(-10, 3 * (-1) ** i, 0), head=(4, 0, 24 if i % 4 < 2 else -24), jaw=(6 * i, 0, 0)) for i in range(7)]
            + [Q(1.6, ra=(-60, -46, 0), la=(-60, 46, 0), rf=(-50, 0, 0), lf=(-50, 0, 0), body=(44, 0, 0), head=(-16, 0, 0), jaw=(40, 0, 0), root_scl=(1.12, .92, 1.12)), S(1.85, ra=(-40, -40, 0), la=(-40, 40, 0), body=(40, 0, 0), head=(-8, 0, 0), root_scl=(1, 1, 1))])
        for n, d in (('peek_l', 1), ('peek_r', -1)):
            if n not in s.an: s.add(n, 3.2, [S(0, root_pos=(-5 * d, 0, 0), root=(0, 0, 13 * d), head=(4, 0, -26 * d), body=(4, 0, 4 * d), **{'la' if d < 0 else 'ra': (-64, 0, 0), 'lf' if d < 0 else 'rf': (-40, 0, 0)}), S(1.1, root_pos=(-7 * d, 0, 0), root=(0, 0, 17 * d), head=(6, 0, -34 * d), body=(6, 0, 4 * d), **{'la' if d < 0 else 'ra': (-68, 0, 0), 'lf' if d < 0 else 'rf': (-46, 0, 0)}), S(2.7, root_pos=(-7 * d, 0, 0), root=(0, 0, 17 * d), head=(10, 0, -20 * d), body=(6, 0, 4 * d), **{'la' if d < 0 else 'ra': (-68, 0, 0), 'lf' if d < 0 else 'rf': (-46, 0, 0)})], loop=True)
    def bend(s, name, pitch=0, knee=0, hip=0, sink=0):
        """始まりと終わり以外で、腰を pitch 度かがめ、膝を knee 度曲げ、sink だけ沈む。背の高い体の手や口を、敵の高さまで届かせる。"""
        L, ch = s.an[name]['animation_length'], s.an[name]['bones']; drop = sink + hip * (1 - math.cos(math.radians(knee)))
        for j, kind, v in (('body', 'rotation', s.rot((pitch, 0, 0))), ('head', 'rotation', s.rot((-pitch * .7, 0, 0))), ('root', 'position', [0, -drop, 0]), *((j, 'rotation', s.rot((q, 0, 0))) for j, q in (('rl', -knee), ('ll', -knee), ('rs', 2 * knee), ('ls', 2 * knee)))):
            if j not in s.b or not any(v): continue
            c = ch.setdefault(s.b[j], {}); ks = c.get(kind) or {str(t): {'vector': [0, 0, 0], 'easing': 'easeInOutSine'} for t in (0.0, round(L * .2, 3), round(L * .8, 3), L)}
            c[kind] = {t: k if float(t) in (0, L) else {**k, 'vector': [round(a + b, 3) for a, b in zip(k['vector'], v)]} for t, k in ks.items()}
    def save(s):
        s.shared(); j = scares().get(s.name); s.add(*j) if j else None; [s.add(*e) for e in extra.EX.get(s.name, lambda: [])() + cruel.CR.get(s.name, lambda: [])()]; life.add_all(s); s.add(*prey.PREY[s.name]()[:3]) if s.name in prey.PREY else None; [s.add(*e[:3]) for m in (sign.SIGN, duo.DUO) for e in m.get(s.name, lambda: [])()]
        for a, (p, k, hip) in REACH.get(s.name, {}).items(): s.bend(a, p, k, hip)
        if s.name == 'white_enderman': [v['bones'].setdefault('block', {'scale': [0, 0, 0]}) for v in s.an.values()]   # 投げる時以外、ブロックは持たない
        s.dump()
    def dump(s): os.makedirs(OUT, exist_ok=True); json.dump({'format_version': '1.8.0', 'animations': s.an}, open(f'{OUT}/{s.name}.animation.json', 'w'), separators=(',', ':'))
    # --- 移動 ---
    def walk(s, L=1.0, leg=28, arm=22, lean=4, name='walk', bend=20, bob=0.4, armbase=0, extra=None):
        fr = []
        for i in range(5):
            q = [1, 0, -1, 0, 1][i]; up = [0, 1, 0, 1, 0][i]
            P = dict(rl=(-leg * q, 0, 0), ll=(leg * q, 0, 0), rs=(bend if i == 3 else max(0, -q) * bend * .6, 0, 0), ls=(bend if i == 1 else max(0, q) * bend * .6, 0, 0),
                     ra=(armbase + arm * q, 0, 3), la=(armbase - arm * q, 0, -3), rf=(-12 - 6 * up, 0, 0), lf=(-12 - 6 * up, 0, 0), body=(lean, 4 * q, 0), head=(-lean, -4 * q, 0)); P['root.position'] = (0, bob * up, 0)
            P.update(extra(i, q, up) if extra else {}); fr.append((L * i / 4, P))
        s.add(name, L, fr, loop=True)
    def crawl(s, y, L=0.9, body=78, head=-70, z=0):
        fr = []
        for i in range(5):
            q = [1, 0, -1, 0, 1][i]
            fr.append((L * i / 4, {'root.position': (0, y, z), 'body': (body, 5 * q, 0), 'head': (head, -5 * q, 0), 'ra': (-body - 25 * q, 0, 14), 'la': (-body + 25 * q, 0, -14), 'rf': (-14 + 10 * q, 0, 0), 'lf': (-14 - 10 * q, 0, 0), 'rl': (62 + 22 * q, 0, 8), 'll': (62 - 22 * q, 0, -8), 'rs': (20 - 14 * q, 0, 0), 'ls': (20 + 14 * q, 0, 0)}))
        s.add('crawl', L, fr, loop=True)
    def common(s, h, idle=True):
        k = h
        if idle: s.add('idle', 3.0, [(0, dict(body=(2, 0, 0), head=(4, 0, 0), ra=(2, 0, 3), la=(-2, 0, -3))), (1.5, dict(body=(4, 0, 0), head=(6, 6, 4), ra=(-2, 0, 5), la=(2, 0, -5)))], loop=True)
        s.add('omen', 1.5, [(0.35, dict(head=(8, 0, 28), body=(6, 0, 0), ra=(4, 0, 6), la=(4, 0, -6)), 'easeInQuad'), (0.8, dict(head=(8, 0, 30))), (0.86, dict(head=(8, 0, -26)), 'easeInQuad'), (1.3, dict(head=(10, 0, -28), body=(10, 0, 0)))])
        s.add('vanish', 1.0, [(0.25, dict(head=(20, 0, 0), body=(10, 0, 0))), (1.0, {'root.position': (0, -k, 0), 'root.scale': (0.7, 1.0, 0.7), 'head': (30, 0, 0), 'body': (20, 0, 0)}, 'easeInQuad')], hold=True)

S = lambda t, **k: (t, {a.replace('_pos', '.position').replace('_scl', '.scale'): v for a, v in k.items()})
Q = lambda t, **k: S(t, **k) + ('easeInQuad',)   # 振り下ろし用の加速

def herobrine():
    r = Rig('herobrine', STD); r.common(32); r.walk(0.9, 32, 0, 0, bob=.3); r.walk(0.5, 48, 40, 14, 'run', 45, 1)
    r.add('appear', 1.0, [S(0, root_pos=(0, 6, 0), head=(35, 0, 0), ra=(10, 0, 8), la=(10, 0, -8)), S(0.6, root_pos=(0, 5, 0), head=(35, 0, 0)), Q(0.8, root_pos=(0, 0, 0), head=(-8, 0, 0), rs=(20, 0, 0), ls=(20, 0, 0))])
    r.add('blink_slash', 1.2, [S(0.35, ra=(-165, 0, 20), rf=(-30, 0, 0), body=(-6, 32, 0), head=(4, -24, 0)), Q(0.5, ra=(-35, -30, 0), rf=(-8, 0, 0), body=(18, -34, 0), head=(-8, 28, 0)), S(0.65, la=(-150, 0, -24), lf=(-40, 0, 0), body=(6, -40, 0)), Q(0.8, la=(-35, 34, 0), lf=(-6, 0, 0), body=(20, 34, 0), head=(-10, -28, 0))])
    r.add('lightning', 1.5, [S(0.3, ra=(-176, 0, 6), body=(-10, 0, 0), head=(-28, 0, 0), la=(10, 0, -18)), S(0.8, ra=(-180, 0, 10), body=(-13, 0, 0), head=(-32, 0, 0), la=(14, 0, -24)), Q(0.9, ra=(-48, 0, 0), body=(20, 0, 0), head=(8, 0, 0), la=(26, 0, -12)), S(1.15, ra=(-44, 0, 0), body=(18, 0, 0), head=(4, 0, 0))])
    r.add('white_stare', 1.8, [Q(0.15, head=(0, 0, 32), body=(4, 0, 0)), S(0.4, head=(6, 0, 34), ra=(6, 0, 8), la=(6, 0, -8)), S(1.2, head=(14, 0, 34), body=(12, 0, 0)), Q(1.28, head=(-14, 0, -20), body=(-6, 0, 0)), Q(1.4, head=(24, 0, 0), body=(22, 0, 0), ra=(20, 0, 24), la=(20, 0, -24))])
    r.add('levitate_slam', 1.7, [S(0.3, ra=(-86, -12, 0), la=(-86, 12, 0), body=(6, 0, 0)), S(1.1, ra=(-148, -14, 0), la=(-148, 14, 0), body=(-12, 0, 0), head=(-26, 0, 0)), Q(1.3, ra=(-18, 0, 0), la=(-18, 0, 0), body=(32, 0, 0), head=(6, 0, 0), root_pos=(0, -1.5, 0), rs=(22, 0, 0), ls=(22, 0, 0), rl=(-14, 0, 0), ll=(-14, 0, 0))])
    r.add('flame_line', 1.4, [S(0.35, ra=(-160, 0, 16), rf=(-60, 0, 0), body=(-10, 20, 0)), Q(0.6, ra=(-62, 0, 0), rf=(0, 0, 0), body=(58, 0, 0), head=(-46, 0, 0), root_pos=(0, -4, 0), rl=(-62, 0, 0), rs=(80, 0, 0), ll=(20, 0, 0), ls=(64, 0, 0)), S(1.05, ra=(-60, 0, 0), body=(56, 0, 0), head=(-44, 0, 0), root_pos=(0, -4, 0), rl=(-62, 0, 0), rs=(80, 0, 0), ll=(20, 0, 0), ls=(64, 0, 0))]); r.save()

def cave():
    r = Rig('cave_dweller', CAVE, z=True); r.common(40, False); r.imp('cave_dweller', {'idle': 'animation.cave_dweller.calm_idle', 'walk': 'animation.cave_dweller.calm_move', 'run': 'animation.cave_dweller.new_run', 'crawl': 'animation.cave_dweller.crawl'})
    r.add('appear', 1.0, [S(0, root_pos=(0, 34, 0), root=(160, 0, 0), ra=(-150, 0, 10), la=(-150, 0, -10)), S(0.35, root_pos=(0, 30, 0), root=(160, 0, 0), jaw=(40, 0, 0)), Q(0.7, root_pos=(0, -5, 0), root=(0, 0, 0), body=(40, 0, 0), ra=(-40, 0, 20), la=(-40, 0, -20), rl=(-40, 0, 0), ll=(-40, 0, 0), rs=(60, 0, 0), ls=(60, 0, 0))])
    r.add('claw_rake', 1.1, [S(0.25, ra=(-170, 0, 24), rf=(-30, 0, 0), body=(-10, 24, 0), jaw=(20, 0, 0)), Q(0.4, ra=(-30, -26, 0), rf=(0, 0, 0), body=(28, -24, 0)), S(0.5, la=(-170, 0, -24), lf=(-30, 0, 0), body=(10, -28, 0), jaw=(34, 0, 0)), Q(0.65, la=(-30, 26, 0), lf=(0, 0, 0), body=(34, 24, 0), head=(-20, 0, 0))])
    r.add('pounce', 1.4, [S(0.35, root_pos=(0, -8, 3), body=(44, 0, 0), ra=(20, 0, 20), la=(20, 0, -20), rl=(-60, 0, 0), ll=(-60, 0, 0), rs=(90, 0, 0), ls=(90, 0, 0), head=(-30, 0, 0)), Q(0.55, root_pos=(0, 8, -4), body=(20, 0, 0), ra=(-168, 0, 14), la=(-168, 0, -14), rl=(40, 0, 0), ll=(54, 0, 0), rs=(20, 0, 0), ls=(30, 0, 0), jaw=(48, 0, 0)), Q(0.8, root_pos=(0, -9, -4), body=(62, 0, 0), ra=(-70, 0, 10), la=(-70, 0, -10), rl=(-60, 0, 0), ll=(-50, 0, 0), rs=(90, 0, 0), ls=(86, 0, 0), head=(-34, 0, 0), jaw=(50, 0, 0)), S(1.05, root_pos=(0, -8, -4), body=(58, 0, 0), jaw=(10, 0, 0))])
    r.add('neck_bite', 1.2, [S(0.3, ra=(-96, 26, 10), la=(-96, -26, -10), body=(-8, 0, 0), jaw=(56, 0, 0), head=(-20, 0, 0)), Q(0.58, ra=(-84, -28, 0), la=(-84, 28, 0), rf=(-40, 0, 0), lf=(-40, 0, 0), body=(40, 0, 0), head=(14, 0, 14), jaw=(56, 0, 0)), Q(0.62, jaw=(-6, 0, 0)), S(0.72, head=(14, 0, -22), body=(36, 8, 0)), S(0.82, head=(14, 0, 22), body=(38, -8, 0), jaw=(-6, 0, 0))])
    r.add('shriek', 1.5, [S(0.35, body=(38, 0, 0), head=(30, 0, 0), ra=(-20, 0, -4), la=(-20, 0, 4)), Q(0.5, body=(-22, 0, 0), head=(-24, 0, 0), jaw=(64, 0, 0), ra=(20, 0, 52), la=(20, 0, -52), rf=(-20, 0, 0), lf=(-20, 0, 0))] + [S(0.6 + i * .08, head=(-24 + (i % 2) * 6, 0, 7 if i % 2 else -7), jaw=(64 - (i % 2) * 10, 0, 0)) for i in range(8)])
    r.add('drag_dark', 2.0, [Q(0.5, ra=(-92, 0, 0), rf=(0, 0, 0), body=(34, -14, 0), head=(-20, 0, 0), jaw=(30, 0, 0)), S(0.7, ra=(46, 0, 8), body=(26, 42, 0), head=(-10, -20, 0), la=(-60, 0, 0)), S(1.1, ra=(54, 0, 12), body=(30, 36, 0), la=(-20, 0, 0)), S(1.5, ra=(46, 0, 8), body=(26, 42, 0), la=(-60, 0, 0)), Q(1.7, ra=(-70, 0, 0), body=(46, -20, 0), jaw=(50, 0, 0))]); r.save()

def goat():
    r = Rig('goatman', CAVE, z=True); r.common(40, False); r.imp('goatman', {'idle': 'animation.goatman.spotted', 'walk': 'animation.goatman.calm_move', 'run': 'animation.goatman.new_run', 'crawl': 'animation.goatman.crawl'})
    r.add('appear', 1.0, [S(0, root=(0, 160, 0), body=(20, 0, 0), head=(30, 0, 0)), S(0.45, root=(0, 160, 0), body=(24, 0, 0)), S(0.8, root=(0, 0, 0), body=(-10, 0, 0), head=(-24, 0, 16), jaw=(30, 0, 0))])
    fr = [S(0.4, root_pos=(0, -4, 5), body=(34, 0, 0), head=(52, 0, 0), ra=(20, 0, 10), la=(20, 0, -10), rl=(-20, 0, 0), ll=(30, 0, 0))]
    for i in range(5): q = 1 if i % 2 else -1; fr.append(S(0.55 + i * .15, root_pos=(0, -3, -3), body=(44, 0, 0), head=(58, 0, 0), ra=(30 * q, 0, 10), la=(-30 * q, 0, -10), rl=(-44 * q, 0, 0), ll=(44 * q, 0, 0), rs=(30, 0, 0), ls=(30, 0, 0)))
    r.add('horn_charge', 1.5, fr + [Q(1.27, head=(-30, 0, 0), body=(0, 0, 0))])
    r.add('antler_toss', 1.1, [S(0.35, body=(40, 0, 0), head=(56, 0, 0), root_pos=(0, -4, 2), rs=(30, 0, 0), ls=(30, 0, 0), rl=(-20, 0, 0), ll=(-20, 0, 0)), Q(0.52, body=(-24, 0, 0), head=(-52, 0, 0), root_pos=(0, 2, -3), ra=(20, 0, 24), la=(20, 0, -24)), S(0.7, body=(-20, 0, 0), head=(-46, 0, 0))])
    r.add('maul', 1.3, [S(0.25, ra=(-140, 0, 34), body=(0, 30, 0), jaw=(-20, 0, 0)), Q(0.4, ra=(-20, -30, 0), body=(20, -26, 0)), S(0.5, la=(-140, 0, -34), body=(4, -30, 0)), Q(0.65, la=(-20, 30, 0), body=(20, 26, 0)), S(0.8, head=(-34, 0, 0), jaw=(30, 0, 0), body=(-8, 0, 0)), Q(0.94, head=(24, 0, 0), jaw=(34, 0, 0), body=(34, 0, 0)), Q(0.98, jaw=(-34, 0, 0))])
    r.add('mimic_call', 2.0, [S(0.3, body=(-24, 0, 0), head=(-30, 0, 0), ra=(10, 0, -4), la=(10, 0, 4))] + [S(0.4 + i * .1, jaw=(26 if i % 2 else -26, 0, 0)) for i in range(13)] + [S(0.6, head=(-30, 0, 30)), S(1.0, head=(-26, 20, -30)), S(1.4, head=(-30, -20, 30), body=(-24, 0, 0))])
    r.add('quake_stomp', 1.4, [S(0.5, root=(-30, 0, 0), root_pos=(0, 5, 0), body=(-20, 0, 0), ra=(-130, 0, 20), la=(-130, 0, -20), head=(-10, 0, 0), jaw=(30, 0, 0)), Q(0.8, root=(14, 0, 0), root_pos=(0, -6, 0), body=(44, 0, 0), ra=(-60, 0, 14), la=(-60, 0, -14), head=(-30, 0, 0), rl=(-30, 0, 0), ll=(-30, 0, 0), rs=(50, 0, 0), ls=(50, 0, 0)), S(1.05, root=(12, 0, 0), root_pos=(0, -5, 0), body=(42, 0, 0), ra=(-58, 0, 14), la=(-58, 0, -14))]); r.save()

def fog():
    r = Rig('fog_man', FOG); r.common(46, False); r.imp('fog_man', {'idle': 'stare', 'run': 'crawl', 'crawl': 'crawl_2'}); r.walk(1.3, 24, 8, 8, armbase=4, bend=34)
    r.add('appear', 1.2, [S(0, root_pos=(0, -44, 0), ra=(-170, 0, 6), la=(-170, 0, -6)), S(0.5, root_pos=(0, -26, 0), ra=(-170, 0, 6), la=(-110, 0, -20), head=(-20, 0, 0)), S(0.95, root_pos=(0, 0, 0), ra=(-20, 0, 14), la=(-20, 0, -14), body=(16, 0, 0), jaw=(20, 0, 0))])
    r.add('long_swipe', 1.1, [S(0.32, ra=(-84, 74, 0), rf=(-10, 0, 0), body=(8, 40, 0), head=(0, -30, 0)), Q(0.5, ra=(-84, -58, 0), rf=(0, 0, 0), body=(16, -44, 0), head=(0, 34, 0), la=(24, 0, -16)), S(0.7, ra=(-60, -66, 0), body=(14, -46, 0))])
    r.add('fog_veil', 1.7, [S(0.4, body=(40, 0, 0), head=(30, 0, 0), ra=(-30, -20, 0), la=(-30, 20, 0), jaw=(0, 0, 0)), Q(0.7, body=(-18, 0, 0), head=(-22, 0, 0), ra=(-60, 0, 82), la=(-60, 0, -82), jaw=(38, 0, 0)), S(1.3, body=(-14, 0, 0), head=(-18, 0, 0), ra=(-40, 0, 96), la=(-40, 0, -96), jaw=(42, 0, 0))])
    r.add('crawl_lunge', 1.4, [S(0.35, root_pos=(0, -14, 5), body=(66, 0, 0), head=(-50, 0, 0), ra=(-40, 0, 20), la=(-40, 0, -20), rl=(-50, 0, 10), ll=(-50, 0, -10), rs=(110, 0, 0), ls=(110, 0, 0)), Q(0.7, root_pos=(0, -12, -8), body=(74, 0, 0), head=(-60, 0, 0), ra=(-168, 0, 8), la=(-168, 0, -8), rl=(54, 0, 0), ll=(64, 0, 0), rs=(20, 0, 0), ls=(24, 0, 0), jaw=(30, 0, 0)), Q(0.9, root_pos=(0, -13, -5), body=(70, 0, 0), ra=(-80, -20, 0), la=(-80, 20, 0), rl=(20, 0, 0), ll=(26, 0, 0), rs=(70, 0, 0), ls=(70, 0, 0), jaw=(0, 0, 0))])
    r.add('devour', 1.8, [S(0.35, ra=(-80, -14, 0), la=(-80, 14, 0), body=(22, 0, 0)), S(0.6, ra=(-118, -20, 0), la=(-118, 20, 0), rf=(-40, 0, 0), lf=(-40, 0, 0), body=(-10, 0, 0), jaw=(46, 0, 0), head=(-10, 0, 0))] + [Q(0.62 + i * .15, jaw=(2 if i % 2 else 46, 0, 0), head=(12 if i % 2 else -10, 0, 8 if i % 4 == 1 else -8)) for i in range(1, 7)] + [S(1.55, ra=(-112, -20, 0), la=(-112, 20, 0), body=(-6, 0, 0))])
    r.add('from_behind', 1.5, [Q(0.3, root_pos=(0, -46, 0), ra=(-170, 0, 0), la=(-170, 0, 0)), S(0.55, root_pos=(0, -46, 0), ra=(-175, -10, 0), la=(-175, 10, 0)), S(0.85, root_pos=(0, 0, 0), ra=(-176, -12, 0), la=(-176, 12, 0), body=(-14, 0, 0), jaw=(30, 0, 0)), Q(1.0, ra=(-44, -12, 0), la=(-44, 12, 0), body=(46, 0, 0), head=(-24, 0, 0))]); r.save()

def verity():
    r = Rig('verity', STD); bob = lambda y, **k: S(0, body_pos=(0, y, 0), **k)
    r.add('idle', 2.0, [S(0, body_pos=(0, 0, 0), body=(0, 0, 3)), S(1.0, body_pos=(0, 2, 0), body=(0, 0, -3), jaw=(6, 0, 0))], loop=True)
    r.add('walk', 0.8, [S(0, body_pos=(0, 0, 0), body=(8, 0, 0), body_scl=(1.08, .9, 1.08)), S(0.4, body_pos=(0, 4, 0), body=(14, 0, 0), body_scl=(.95, 1.08, .95))], loop=True)
    r.add('run', 0.45, [S(0, body_pos=(0, 0, 0), body=(18, 0, -6), body_scl=(1.12, .86, 1.12)), S(0.22, body_pos=(0, 6, 0), body=(24, 0, 6), body_scl=(.92, 1.12, .92))], loop=True)
    r.add('appear', 1.0, [S(0, body_scl=(0, 0, 0), body=(0, -360, 0)), (0.7, {'body.scale': (1.25, 1.25, 1.25), 'body': (0, 0, 0)}, 'easeOutBack'), S(0.8, tongue=(-20, 0, 0), jaw=(24, 0, 0))])
    r.add('vanish', 0.8, [(0.8, {'body.scale': (0, 0, 0), 'body': (0, 360, 0)}, 'easeInBack')], hold=True)
    r.add('omen', 1.5, [S(0.4, body=(0, 0, 24)), S(0.9, body=(20, 0, 24), body_scl=(1.1, 1.1, 1.1)), Q(1.0, body=(20, 0, -24)), S(1.3, body=(24, 0, -24))])
    r.add('bounce_tackle', 0.9, [S(0.25, body_scl=(1.35, .6, 1.35), body_pos=(0, -3, 3)), Q(0.45, body_scl=(.8, 1.1, 1.3), body_pos=(0, 5, -12), body=(300, 0, 0)), S(0.6, body_scl=(1.2, .8, 1.2), body_pos=(0, 2, -4), body=(360, 0, 0)), S(0.61, body=(0, 0, 0))])
    r.add('happy_song', 2.0, [x for i in range(4) for x in (S(0.3 + i * .4, body=(0, 0, 22 if i % 2 else -22), body_pos=(0, 3, 0), jaw=(8, 0, 0)), Q(0.5 + i * .4, body=(0, 0, 18 if i % 2 else -18), body_scl=(1.3, 1.3, 1.3), jaw=(34, 0, 0)), S(0.62 + i * .4, body_scl=(1, 1, 1)))])
    r.add('know_everything', 1.5, [S(0.2, body=(0, -20, 0), body_pos=(0, 2, 0)), (0.7, {'body': (0, 720, 0), 'body.position': (0, 8, 0), 'body.scale': (1.2, 1.2, 1.2)}, 'easeInOutCubic'), S(1.1, body=(16, 720, 0), body_pos=(0, 7, 0), tongue=(-24, 0, 0)), S(1.5, body=(0, 720, 0))])
    r.add('helper_heal', 1.5, [S(0.3, body=(24, 0, 0)), S(0.5, body=(-14, 0, 0), body_pos=(0, 3, 0)), S(0.75, body=(24, 0, 0), body_scl=(1.2, 1.2, 1.2), jaw=(20, 0, 0)), S(1.0, body=(-10, 0, 0), body_pos=(0, 4, 0))]); r.save()

def demon():
    r = Rig('verity_demon', DEMON); r.common(52); r.walk(1.2, 26, 16, 10, bend=30); r.walk(0.5, 50, 0, 32, 'run', 50, 1.2, armbase=-70); r.crawl(-20)
    r.add('appear', 1.2, [S(0, root_pos=(0, -30, 0), root_scl=(.3, .2, .3), body=(80, 0, 0)), S(0.4, root_pos=(0, -18, 0), root_scl=(.8, .5, .8), body=(80, 0, 0), ra=(-120, 0, 60), la=(-120, 0, -60)), S(0.8, root_pos=(0, 0, 0), root_scl=(1, 1, 1), body=(40, 0, 0), head=(-30, 0, 40), ra=(-30, 0, 40), la=(-30, 0, -40)), Q(0.95, head=(-20, 0, -30), body=(10, 0, 0))])
    r.add('twin_slash', 1.0, [S(0.22, ra=(-150, 0, 30), la=(20, 0, -10), body=(0, 34, 0)), Q(0.35, ra=(-20, -34, 0), body=(24, -30, 0)), S(0.45, la=(-150, 0, -30), body=(4, -34, 0)), Q(0.6, la=(-20, 34, 0), body=(26, 30, 0), head=(-16, 0, 0))])
    r.add('grab_throw', 1.75, [Q(0.5, ra=(-88, 0, 0), body=(28, -18, 0), head=(-20, 0, 0)), S(0.85, ra=(-160, 0, 12), body=(-16, 20, 0), head=(-20, 0, 14)), S(1.05, ra=(-190, 20, 20), body=(-24, 40, 0)), Q(1.2, ra=(-40, -20, 0), body=(38, -40, 0), head=(-20, 0, 0), la=(40, 0, -20))])
    r.add('window_leap', 1.3, [S(0.35, root_pos=(0, -10, 4), body=(50, 0, 0), head=(-44, 0, 0), ra=(-70, 0, 34), la=(-70, 0, -34), rl=(-60, 0, 12), ll=(-60, 0, -12), rs=(100, 0, 0), ls=(100, 0, 0)), Q(0.6, root_pos=(0, 8, -4), body=(34, 0, 0), ra=(-176, 0, 20), la=(-176, 0, -20), rl=(46, 0, 0), ll=(20, 0, 0), rs=(30, 0, 0), ls=(60, 0, 0)), Q(0.76, root_pos=(0, -8, -4), body=(60, 0, 0), ra=(-60, 0, 0), la=(-60, 0, 0), rl=(-60, 0, 0), ll=(-30, 0, 0), rs=(90, 0, 0), ls=(80, 0, 0), head=(-40, 0, 0)), S(1.0, root_pos=(0, -7, -3), body=(54, 0, 0))])
    r.add('feast', 1.8, [S(0.4, root_pos=(0, -16, 0), body=(70, 0, 0), ra=(-74, 0, 14), la=(-74, 0, -14), rl=(-66, 0, 12), ll=(-66, 0, -12), rs=(128, 0, 0), ls=(128, 0, 0), head=(-20, 0, 0))] + [Q(0.45 + i * .15, head=(26 if i % 2 else -22, 0, 12 * (-1) ** (i // 2)), body=(78 if i % 2 else 64, 0, 0)) for i in range(1, 8)] + [S(1.55, root_pos=(0, -16, 0), ra=(-74, 0, 14), la=(-74, 0, -14), rl=(-66, 0, 12), ll=(-66, 0, -12), rs=(128, 0, 0), ls=(128, 0, 0))]); r.save()

def stalker():
    r = Rig('parallel_stalker', STALK, k=2); r.common(50); r.walk(1.3, 24, 10, 6, bend=26); r.walk(0.6, 48, 46, 20, 'run', 60, 1.2); r.crawl(-20)
    r.add('appear', 1.0, [S(0, root_scl=(0.02, 1.3, 1), head=(0, 0, 60)), S(0.45, root_scl=(0.3, 1.1, 1), head=(0, 0, 60), ra=(-20, 0, 40), la=(-20, 0, -40)), (0.75, {'root.scale': (1.1, 1, 1), 'head': (6, 0, -20)}, 'easeOutBack')])
    r.add('far_grab', 1.6, [S(0.25, ra=(20, 0, 10), body=(-6, 24, 0)), Q(0.5, ra=(-88, 0, 0), ra_scl=(1, 1.7, 1), rf=(0, 0, 0), rf_scl=(1, 1.5, 1), body=(24, -20, 0), head=(-16, 0, 14)), S(1.0, ra=(-96, 0, 0), ra_scl=(1, 1, 1), rf=(-70, 0, 0), rf_scl=(1, 1, 1), body=(0, 10, 0)), Q(1.2, ra=(-20, 0, 0), rf=(0, 0, 0), body=(44, -10, 0), head=(-20, 0, 0))])
    r.add('rift_scream', 1.7, [S(0.4, ra=(-130, -24, 0), la=(-130, 24, 0), rf=(-70, 0, 0), lf=(-70, 0, 0), body=(24, 0, 0), head=(24, 0, 0))] + [Q(0.6 + i * .1, head=(-22, 0, 16 if i % 2 else -16), head_scl=(1.1, 1.35, 1.1)) for i in range(8)] + [S(0.6, body=(-16, 0, 0), ra=(-140, 0, 40), la=(-140, 0, -40)), S(1.35, body=(-12, 0, 0), ra=(-130, 0, 50), la=(-130, 0, -50))])
    fr = []
    for i, t in enumerate((0.4, 0.7, 1.0)): s = 1 if i % 2 else -1; a = ('la', 'ra')[i % 2 == 0]; fr += [S(t - .16, root_scl=(0.05, 1.1, 1), **{a: (-130, 40 * s, 0)}), Q(t, root_scl=(1, 1, 1), body=(20, 30 * s, 0), **{a: (-60, 40 * s, 0)})]
    r.add('rift_step', 1.5, fr)
    r.add('fold_crush', 1.5, [S(0.6, ra=(-84, 86, 0), la=(-84, -86, 0), body=(-10, 0, 0), head=(6, 0, 0)), Q(0.9, ra=(-88, -26, 0), la=(-88, 26, 0), body=(26, 0, 0), head=(-10, 0, 20)), S(1.15, ra=(-90, -34, 0), la=(-90, 34, 0), rf=(-24, 0, 0), lf=(-24, 0, 0), body=(28, 0, 0))])
    fr = [S(0.3, ra=(10, 0, 0), rf=(-90, 0, 0), la=(10, 0, 0), lf=(-90, 0, 0), body=(10, 0, 0))]
    for i, t in enumerate((0.4, 0.55, 0.7, 0.85)): a, f, y = (('ra', 'rf', -24), ('la', 'lf', 24))[i % 2]; b, g = (('la', 'lf'), ('ra', 'rf'))[i % 2]; fr.append(Q(t, **{a: (-92, 0, 0), f: (0, 0, 0), b: (10, 0, 0), g: (-90, 0, 0), 'body': (16, y, 0), 'root_pos': (1.5 if i % 2 else -1.5, 0, -2)}))
    r.add('afterimage', 1.3, fr); r.save()

def kuchi():
    r = Rig('kuchisake', STD); r.common(34); r.walk(1.1, 20, 6, 0, bob=.2); r.walk(0.42, 52, 0, 22, 'run', 60, 1, extra=lambda i, q, u: dict(ra=(-40, 0, 24), la=(30 + 10 * q, 0, -20), skirt=(8, 0, 0)))
    for n, L in (('walk', 1.1), ('run', .42)): r.an[n]['bones']['skirt'] = {'rotation': {'0.0': [6, 0, 0], str(L / 2): [2, 0, 0], str(L): [6, 0, 0]}}
    r.add('appear', 1.0, [S(0, root=(0, 180, 0), head=(20, 0, 0)), S(0.4, root=(0, 180, 0), head=(20, 0, 0)), Q(0.6, root=(0, 0, 0), head=(0, 0, 24)), S(0.8, head=(4, 0, 26))])
    snip = lambda t, w=.12: [S(t - w, blade_a=(0, 26, 0), blade_b=(0, -26, 0)), Q(t, blade_a=(0, 0, 0), blade_b=(0, 0, 0))]
    r.add('snip', 1.0, [S(0.25, ra=(-70, 14, 0), rf=(-10, 0, 0), body=(6, 20, 0)), Q(0.45, ra=(-86, -4, 0), rf=(0, 0, 0), body=(22, -18, 0), head=(-10, 10, 0))] + snip(0.45, .2) + snip(0.7, .12))
    fr = []
    for i, t in enumerate((0.4, 0.8, 1.2)): q = 1 if i % 2 else -1; fr += [S(t - .15, ra=(-30, 60 * q, 10), body=(34, 30 * q, 0), rl=(-56 * q, 0, 0), ll=(56 * q, 0, 0), rs=(40, 0, 0), ls=(40, 0, 0), la=(40, 0, -30)), Q(t, ra=(-84, -50 * q, 0), body=(38, -34 * q, 0), rl=(56 * q, 0, 0), ll=(-56 * q, 0, 0), rs=(30, 0, 0), ls=(30, 0, 0), head=(-26, 0, 0))]
    r.add('hundred_dash', 1.7, fr)
    r.add('am_i_pretty', 2.5, [S(0.4, head=(6, 0, 18), la=(-20, 20, 0), body=(8, 0, 0)), S(1.2, head=(8, 0, 22), la=(-116, 30, 0), lf=(-60, 0, 0)), S(1.55, la=(-120, 34, 0), lf=(-64, 0, 0), mask_pos=(0, 0, 0)), Q(1.68, la=(-60, -40, 0), lf=(-10, 0, 0), mask_pos=(10, -4, -6), mask=(0, 0, 60), body=(34, 0, 0), head=(-26, 0, -12)), S(2.2, mask_pos=(12, -10, -6), mask=(40, 0, 90), mask_scl=(.6, .6, .6), la=(-30, -40, 0), body=(36, 0, 0), head=(-28, 0, 14)), S(2.4, mask_pos=(0, 0, 0), mask=(0, 0, 0))])
    r.add('scissor_throw', 1.6, [S(0.3, ra=(-170, 0, 20), rf=(-40, 0, 0), body=(-14, 26, 0)), Q(0.45, ra=(-80, -10, 0), rf=(0, 0, 0), body=(24, -20, 0), sciss_pos=(0, 0, 0), blade_a=(0, 30, 0), blade_b=(0, -30, 0)), S(0.8, sciss=(1080, 0, 0)), S(1.15, sciss=(2160, 0, 0), blade_a=(0, 30, 0), blade_b=(0, -30, 0), ra=(-84, 0, 0)), S(1.16, sciss=(0, 0, 0)), Q(1.25, ra=(-60, 10, 0), blade_a=(0, 0, 0), blade_b=(0, 0, 0), body=(0, 10, 0))])
    # 腕を前に上げた状態では手先のローカル -Y が前方。ハサミを前へ飛ばして戻す
    r.an['scissor_throw']['bones']['sciss']['position'] = {'0.0': [0, 0, 0], '0.45': [0, 0, 0], '0.8': {'vector': [0, -96, 0], 'easing': 'easeOutQuad'}, '1.15': {'vector': [0, 0, 0], 'easing': 'easeInQuad'}, '1.6': [0, 0, 0]}
    r.add('slit_combo', 1.3, [S(0.22, ra=(-160, 40, 0), body=(-4, 26, 0)), Q(0.36, ra=(-40, -46, 0), body=(20, -30, 0)), S(0.46, ra=(-150, -50, 0), body=(-4, -30, 0)), Q(0.6, ra=(-40, 46, 0), body=(20, 30, 0)), S(0.78, ra=(-60, 20, 0), rf=(-40, 0, 0), body=(-10, 10, 0)), Q(0.95, ra=(-90, 0, 0), rf=(0, 0, 0), body=(40, -6, 0), head=(-26, 0, 0))] + snip(0.95, .15))
    for n, L in (('snip', 1.0), ('hundred_dash', 1.7), ('slit_combo', 1.3)):  # 突き・斬りの間は刃を腕の延長線上へ向ける
        r.an[n]['bones']['sciss'] = {'rotation': {'0.0': [0, 0, 0], '0.2': [78, 0, 0], str(L - .25): [78, 0, 0], str(L): [0, 0, 0]}}
    r.save()

def teke():
    r = Rig('teketeke', STD)
    r.add('idle', 2.0, [S(0, body=(0, 0, 0), head=(0, 0, 8)), S(1.0, body=(-5, 0, 0), head=(6, 10, -10))], loop=True)
    gait = lambda n, L, a: r.add(n, L, [S(0, ra=(-a, 0, 0), la=(a, 0, 0), rf=(-10, 0, 0), lf=(20, 0, 0), body=(0, 8, 4), head=(0, -8, 6), root_pos=(0, 0, 0)), S(L / 4, root_pos=(0, 1.2, 0)), S(L / 2, ra=(a, 0, 0), la=(-a, 0, 0), rf=(20, 0, 0), lf=(-10, 0, 0), body=(0, -8, -4), head=(0, 8, -6), root_pos=(0, 0, 0)), S(L * 3 / 4, root_pos=(0, 1.2, 0))], loop=True)
    gait('walk', 0.8, 24); gait('run', 0.32, 46)
    r.add('appear', 1.0, [S(0, root_pos=(0, -18, 6), ra=(-80, 0, 0), la=(-80, 0, 0)), S(0.35, root_pos=(0, -10, 4), ra=(-90, 0, 0), la=(-40, 0, 0)), Q(0.5, root_pos=(0, -4, 0), la=(-90, 0, 0), ra=(-20, 0, 0)), S(0.8, root_pos=(0, 0, 0), head=(-30, 0, 30), body=(-14, 0, 0))])
    r.add('vanish', 1.0, [S(0.3, body=(10, 0, 0)), Q(1.0, root_pos=(0, -20, 8), ra=(-80, 0, 0), la=(-80, 0, 0))], hold=True)
    r.add('omen', 1.5, [S(0.3, body=(-24, 0, 0), head=(20, 0, 34)), S(0.8, head=(20, 0, 36)), Q(0.86, head=(16, 0, -34)), S(1.3, body=(-20, 0, 0), head=(16, 0, -36))])
    r.add('sickle_reap', 1.0, [S(0.25, root=(0, 60, 0), body=(-20, 0, 0), ra=(-60, 60, 0), sickle=(0, 0, 0)), Q(0.45, root=(0, -90, 0), ra=(-70, -30, 40), body=(-6, 0, 0)), S(0.65, root=(0, -110, 0), ra=(-50, -40, 40))])
    r.add('elbow_dash', 1.3, [S(0.2, body=(10, 0, 0), head=(-10, 0, 0))] + [Q(0.3 + i * .1, ra=(-60 if i % 2 else 50, 0, 0), la=(50 if i % 2 else -60, 0, 0), root_pos=(0, 1.5 if i % 2 else 0, -2), body=(12, 10 if i % 2 else -10, 0), head=(-16, 0, 14 if i % 2 else -14)) for i in range(8)])
    r.add('latch_stab', 2.2, [S(0.25, root_pos=(0, -1, 4), body=(16, 0, 0)), Q(0.4, root_pos=(0, 4, 0), body=(-46, 0, 0), la=(-40, 30, 0), ra=(-60, 0, 20), head=(10, 0, 0))] + [x for i in range(5) for x in (S(0.55 + i * .3, ra=(-130, 0, 10), rf=(-30, 0, 0), body=(-52, 6, 0)), Q(0.7 + i * .3, ra=(-20, -10, 0), rf=(0, 0, 0), body=(-36, -6, 0)))] + [S(1.95, root_pos=(0, 4, 0), la=(-40, 30, 0), head=(14, 0, 24))])
    r.add('spin_saw', 1.5, [S(0.3, root=(0, 60, 0), ra=(-10, 0, 76), la=(-10, 0, -76), body=(-20, 0, 0), root_pos=(0, 3, 0)), (1.3, {'root': (0, -1440, 0), 'ra': (-10, 0, 84), 'la': (-10, 0, -84), 'body': (-20, 0, 0), 'root.position': (0, 4, 0)}, 'linear'), S(1.5, root=(0, -1440, 0))])
    r.add('knock', 1.5, [x for i, t in enumerate((0.3, 0.6, 0.9)) for x in (S(t - .14, **{('ra', 'la')[i % 2]: (-80, 0, 0), ('rf', 'lf')[i % 2]: (-60, 0, 0), 'body': (-16, 0, 0), 'head': (6, 0, 20 if i % 2 else -20)}), Q(t, **{('ra', 'la')[i % 2]: (0, 0, 0), ('rf', 'lf')[i % 2]: (0, 0, 0), 'body': (6, 0, 0)}))]); r.save()

def hachi():
    r = Rig('hachishaku', STD); r.common(48); sk = lambda i, q, u: dict(skirt=(3 * u, 0, 2 * q)); r.walk(1.5, 18, 6, 0, bob=.3, extra=sk); r.walk(0.8, 34, 16, 10, 'run', 34, .8, extra=sk); r.crawl(-17)
    r.an['crawl']['bones']['skirt'] = {'rotation': {'0.0': [70, 0, 0]}}
    r.add('appear', 1.2, [S(0, root_pos=(0, -16, 0), head=(30, 0, 0)), S(0.7, root_pos=(0, 0, 0), head=(20, 0, 20)), S(0.95, head=(8, 0, -16), body=(8, 0, 0))])
    r.add('popopo', 2.0, [S(0.3, body=(24, 0, 0), head=(-4, 0, 14), ra=(-80, 0, 0))] + [x for i in range(3) for x in (Q(0.5 + i * .5, head=(-14, 0, 18), ra=(-84, 0, 0), rf=(-10, 0, 0), body=(28, 0, 0)), S(0.75 + i * .5, head=(4, 0, -14), rf=(-70, 0, 0), body=(22, 0, 0)))])
    r.add('cold_embrace', 2.2, [S(0.35, ra=(-80, 60, 0), la=(-80, -60, 0), body=(20, 0, 0)), Q(0.6, ra=(-74, -34, 0), la=(-74, 34, 0), rf=(-50, 0, 0), lf=(-50, 0, 0), body=(30, 0, 0), head=(16, 0, 12))] + [Q(0.9 + i * .3, ra=(-74, -44 if i % 2 == 0 else -34, 0), la=(-74, 44 if i % 2 == 0 else 34, 0), body=(34 if i % 2 == 0 else 28, 0, 0)) for i in range(4)] + [S(1.95, ra=(-80, 50, 0), la=(-80, -50, 0), rf=(-10, 0, 0), lf=(-10, 0, 0), body=(8, 0, 0))])
    r.add('hat_boomerang', 1.7, [S(0.3, ra=(-160, -20, 0), rf=(-50, 0, 0), head=(8, 0, 0), hat_pos=(0, 0, 0)), Q(0.45, ra=(-70, 30, 0), rf=(0, 0, 0), body=(16, -24, 0), hat_pos=(0, -4, -14), hat=(0, 180, 0)), (0.9, {'hat.position': (0, -10, -100), 'hat': (0, 1080, 0)}, 'easeOutQuad'), S(1.35, hat_pos=(0, 0, 0), hat=(0, 2160, 0), ra=(-150, -20, 0), rf=(-50, 0, 0)), S(1.36, hat=(0, 0, 0))])
    r.add('long_slap', 1.1, [S(0.32, ra=(-88, 80, 0), body=(4, 44, 0), head=(0, -36, 0)), Q(0.5, ra=(-88, -70, 0), body=(12, -50, 0), head=(0, 40, 0)), S(0.72, ra=(-70, -76, 0), body=(10, -52, 0))])
    r.add('looming_stomp', 1.5, [S(0.55, rl=(-86, 0, 0), rs=(60, 0, 0), body=(-10, 0, 0), head=(26, 0, 0), skirt=(-18, 0, 0), root_pos=(0, 1, 0)), Q(0.9, rl=(-24, 0, 0), rs=(4, 0, 0), ll=(16, 0, 0), body=(24, 0, 0), head=(16, 0, 0), skirt=(0, 0, 0), root_pos=(0, -1.5, 0)), S(1.15, body=(22, 0, 0), head=(20, 0, 24))]); r.save()

def kune():
    import math
    r = Rig('kunekune', STD); seg = ['t1', 't2', 'b1', 'body', 'head']
    def wave(name, L, amp, arm, lean=0, n=8, loop=True):
        fr = []
        for i in range(n + 1):
            a = 2 * math.pi * i / n; P = {s: (lean + amp * .4 * math.cos(a - k * 1.1), 0, amp * math.sin(a - k * 1.2)) for k, s in enumerate(seg)}
            for s, sg in (('r', 1), ('l', -1)):
                for k, b in enumerate('afh'): P[s + b] = (arm * .4 * math.cos(a - k * .9), 0, sg * 16 * (k == 0) + arm * math.sin(a - k * 1.1 + (sg > 0) * 2))
            fr.append((L * i / n, P))
        r.add(name, L, fr, loop=loop)
    wave('idle', 1.6, 9, 24); wave('walk', 1.0, 13, 30, 2); wave('run', 0.5, 17, 40, 7)
    fr = []
    for i in range(1, 44):
        a = i * 1.15; g = min(1, i / 10, (44 - i) / 6); P = {s: (0, 0, g * 24 * math.sin(a - k * 1.2)) for k, s in enumerate(seg)}
        for s, sg in (('r', 1), ('l', -1)):
            for k, b in enumerate('afh'): P[s + b] = (0, 0, g * (sg * 60 * (k == 0) + 50 * math.sin(a * 1.1 - k + (sg > 0) * 2)))
        fr.append((i * .05, P))
    r.add('madness', 2.2, fr)
    r.add('appear', 1.2, [S(0, root_scl=(1.2, .05, 1.2)), (0.7, {'root.scale': (.8, 1.25, .8), 'body': (0, 0, 24), 't2': (0, 0, -24), 'head': (0, 0, -20)}, 'easeOutBack'), S(0.95, root_scl=(1.05, .95, 1.05), body=(0, 0, -16), t2=(0, 0, 16))])
    r.add('vanish', 1.0, [S(0.3, body=(0, 0, 24), t2=(0, 0, -24)), Q(1.0, root_scl=(.05, 1.6, .05), body=(0, 0, -30), t2=(0, 0, 30))], hold=True)
    r.add('omen', 1.5, [S(0.4, head=(0, 0, 70), body=(0, 0, 20), b1=(0, 0, -20)), S(0.8, head=(0, 0, 74)), Q(0.9, head=(0, 0, -70), body=(0, 0, -20), b1=(0, 0, 20)), S(1.3, head=(0, 0, -74))])
    r.add('whip', 1.0, [S(0.22, ra=(-60, 90, 30), rf=(40, 0, 0), rh=(50, 0, 0), body=(0, 34, 0)), Q(0.4, ra=(-88, -40, 0), rf=(0, 0, 0), rh=(-10, 0, 0), ra_scl=(1, 1.5, 1), rf_scl=(1, 1.5, 1), body=(10, -34, 0)), S(0.5, la=(-60, -90, -30), lf=(40, 0, 0), lh=(50, 0, 0), ra=(-40, -50, 0), ra_scl=(1, 1, 1), rf_scl=(1, 1, 1)), Q(0.65, la=(-88, 40, 0), lf=(0, 0, 0), lh=(-10, 0, 0), la_scl=(1, 1.5, 1), lf_scl=(1, 1.5, 1), body=(10, 34, 0))])
    r.add('coil_bind', 2.0, [S(0.25, ra=(-80, 60, 0), la=(-80, -60, 0)), Q(0.5, ra=(-80, -30, 0), rf=(0, -70, 0), rh=(0, -80, 0), la=(-80, 30, 0), lf=(0, 70, 0), lh=(0, 80, 0), body=(16, 0, 0), b1=(8, 0, 0))] + [Q(0.7 + i * .2, body=(16, 14 if i % 2 else -14, 12 if i % 2 else -12), head=(10, 0, 40 if i % 2 else -40), t2=(6, 0, -10 if i % 2 else 10)) for i in range(6)] + [S(1.75, ra=(-80, -30, 0), rf=(0, -70, 0), rh=(0, -80, 0), la=(-80, 30, 0), lf=(0, 70, 0), lh=(0, 80, 0))])
    r.add('ripple', 1.3, [S(0.4, root_scl=(1.35, .55, 1.35), ra=(-20, 0, 40), la=(-20, 0, -40)), (0.7, {'root.scale': (.75, 1.35, .75), 'ra': (0, 0, 150), 'la': (0, 0, -150), 'rf': (0, 0, 20), 'lf': (0, 0, -20)}, 'easeInQuad'), S(0.95, root_scl=(1.1, .9, 1.1), ra=(0, 0, 80), la=(0, 0, -80))])
    r.add('backbend', 1.3, [S(0.5, t2=(-24, 0, 0), b1=(-34, 0, 0), body=(-40, 0, 0), head=(-40, 0, 0), ra=(-150, 0, 20), la=(-150, 0, -20)), Q(0.75, t2=(20, 0, 0), b1=(26, 0, 0), body=(34, 0, 0), head=(20, 0, 0), ra=(-120, 0, 0), la=(-120, 0, 0)), S(0.95, t2=(16, 0, 0), b1=(22, 0, 0), body=(30, 0, 0))]); r.save()

def e303():
    r = Rig('entity_303', STD); r.common(32); r.walk(0.9, 30, 14, 4); r.walk(0.45, 50, 44, 18, 'run', 50, 1)
    r.add('appear', 1.0, [Q(t, root_scl=v, root_pos=(x, 0, 0)) for t, v, x in ((0, (.02, 1, .02), 0), (.15, (1.4, .1, 1), 5), (.25, (.1, 1.5, 1), -5), (.4, (1.2, .5, 1), 3), (.5, (.3, 1.2, 1), -2), (.62, (1, 1, 1), 0))] + [S(0.8, head=(20, 0, 0)), Q(0.9, head=(-6, 0, 14))])
    fr = []
    for i, t in enumerate((.35, .7)): a, b = (('ra', 'la'), ('la', 'ra'))[i]; q = 1 - 2 * i; fr += [S(t - .13, root_pos=(6 * q, 0, 2), body=(0, 30 * q, 0), **{a: (30, 0, 0), a[0] + 'f': (-100, 0, 0)}), Q(t, root_pos=(-3 * q, 0, -3), body=(16, -30 * q, 0), **{a: (-90, 0, 0), a[0] + 'f': (0, 0, 0)})]
    r.add('glitch_combo', 1.3, fr + [S(0.76, root_pos=(-7, 0, 2), rl=(30, 0, 0)), Q(0.9, root_pos=(0, 0, -4), rl=(-96, 0, 0), rs=(4, 0, 0), body=(-20, 0, 0), ra=(20, 0, 30), la=(20, 0, -30))])
    r.add('lag_freeze', 2.0, [Q(0.45, ra=(-90, 0, 0), body=(0, -16, 0), head=(0, 16, 0), la=(14, 0, -10)), S(1.55, ra=(-90, 0, 0), body=(0, -16, 0), head=(0, 16, 12)), Q(1.7, ra=(-60, -30, 0), rf=(-90, 0, 0), body=(10, -24, 0), head=(0, 20, -12))])
    r.add('corrupt_ground', 1.5, [S(0.35, ra=(-170, 0, 10), la=(-170, 0, -10), body=(-14, 0, 0)), Q(0.58, ra=(-60, 0, 10), la=(-60, 0, -10), body=(60, 0, 0), head=(-50, 0, 0), root_pos=(0, -5, 0), rl=(-70, 0, 6), rs=(96, 0, 0), ll=(-70, 0, -6), ls=(96, 0, 0)), S(1.15, ra=(-58, 0, 14), la=(-58, 0, -14), body=(58, 0, 0), head=(-48, 0, 0), root_pos=(0, -5, 0), rl=(-70, 0, 6), rs=(96, 0, 0), ll=(-70, 0, -6), ls=(96, 0, 0))])
    r.add('noclip_uppercut', 1.6, [Q(0.35, root_pos=(0, -34, 0), ra=(-20, 0, 4), la=(-20, 0, -4)), S(0.7, root_pos=(0, -34, 0), ra=(30, 0, 10), rf=(-110, 0, 0), body=(20, -30, 0)), Q(0.9, root_pos=(0, 6, 0), ra=(-172, 0, 0), rf=(-10, 0, 0), body=(-10, 30, 0), head=(-30, 0, 0), rl=(-40, 0, 0), rs=(60, 0, 0)), S(1.2, root_pos=(0, 0, 0), ra=(-150, 0, 10))])
    r.add('delete_key', 1.7, [S(0.2, ra=(-50, -16, 0), la=(-50, 16, 0), rf=(-36, 0, 0), lf=(-36, 0, 0), head=(20, 0, 0))] + [Q(0.28 + i * .08, ra=(-50 - 9 * (i % 2), -16 + 5 * (i % 3), 0), la=(-59 + 9 * (i % 2), 16 - 5 * (i % 3), 0), rf=(-36, 0, 0), lf=(-36, 0, 0)) for i in range(7)] + [S(0.88, ra=(-150, 0, 10), rf=(-20, 0, 0), body=(-10, 14, 0), head=(-6, 0, 0)), Q(1.0, ra=(-62, 0, 0), rf=(0, 0, 0), body=(26, -14, 0), head=(-20, 0, 0)), S(1.3, ra=(-60, 0, 0), body=(24, -14, 0), head=(-20, 0, 20))]); r.save()

def sdw():
    r = Rig('steve_dweller', STD); r.common(32); r.walk(0.8, 34, 8, 14, armbase=-24)
    r.walk(0.36, 62, 20, 34, 'run', 56, 1.2, -96, lambda i, q, up: dict(jaw=(16 * up, 0, 0), head=(-34, 0, 8 * q)))
    r.add('appear', 1.1, [S(0, root_pos=(0, -30, 0)), Q(0.3, root_pos=(0, -14, 0), ra=(-160, 0, 10), la=(-160, 0, -10), jaw=(18, 0, 0)), S(0.6, root_pos=(0, -10, 0), body=(50, 0, 0), ra=(-70, 0, 14), la=(-70, 0, -14), head=(-50, 0, 20)), Q(0.85, root_pos=(0, 2, 0), body=(10, 0, 0), jaw=(26, 0, 0))])
    r.add('jaw_bite', 1.1, [S(0.3, body=(-16, 0, 0), head=(-26, 0, 0), jaw=(33, 0, 0), ra=(-60, 30, 0), la=(-60, -30, 0)), Q(0.45, body=(38, 0, 0), head=(8, 0, 0), jaw=(-24, 0, 0), root_pos=(0, 0, -5), ra=(-100, -10, 0), la=(-100, 10, 0)), S(0.55, body=(30, 0, 0), head=(-20, 0, 14), jaw=(24, 0, 0)), Q(0.65, body=(42, 0, 0), head=(10, 0, -14), jaw=(-24, 0, 0), root_pos=(0, 0, -6))])
    z = []
    for i in range(6): q = 1 - 2 * (i % 2); z += [Q(0.2 + i * .16, body=(48, 0, 16 * q), head=(-44, 0, -10 * q), jaw=(24, 0, 0), ra=(-110 - 30 * q, 0, 10), la=(-110 + 30 * q, 0, -10), rl=(-56 * q, 0, 0), ll=(56 * q, 0, 0), rs=(30, 0, 0), ls=(30, 0, 0))]
    r.add('rabbit_chase', 1.4, z)
    r.add('hole_ambush', 1.7, [Q(0.4, root_pos=(0, -36, 0), ra=(-170, 0, 6), la=(-170, 0, -6)), S(0.75, root_pos=(0, -36, 0), ra=(-170, 0, 6), la=(-170, 0, -6), jaw=(33, 0, 0), head=(-60, 0, 0)), Q(0.95, root_pos=(0, 6, 0), ra=(-150, 0, 26), la=(-150, 0, -26), jaw=(33, 0, 0), head=(-40, 0, 0)), Q(1.1, root_pos=(0, 0, 0), jaw=(-20, 0, 0), body=(30, 0, 0), ra=(-60, 0, 0), la=(-60, 0, 0))])
    r.add('distorted_scream', 1.7, [S(0.4, body=(24, 0, 0), head=(20, 0, 0), jaw=(-20, 0, 0)), Q(0.55, body=(-16, 0, 0), head=(-14, 0, 0), jaw=(34, 0, 0), ra=(26, 0, 30), la=(26, 0, -30))] + [S(0.65 + i * .09, body=(-14, 0, 0), head=(-14, 12 * (-1) ** i, 16 * (-1) ** i), jaw=(34 - 8 * (i % 2), 0, 0), ra=(26, 0, 30), la=(26, 0, -30)) for i in range(8)])
    r.add('soul_feast', 2.1, [Q(0.5, ra=(-94, -16, 0), la=(-94, 16, 0), body=(14, 0, 0), jaw=(33, 0, 0))] + [x for i in range(3) for x in (Q(0.9 + i * .4, ra=(-80, -26, 0), la=(-80, 26, 0), rf=(-40, 0, 0), lf=(-40, 0, 0), body=(34, 0, 0), head=(0, 0, 18 * (-1) ** i), jaw=(-22, 0, 0)), S(1.08 + i * .4, ra=(-90, -20, 0), la=(-90, 20, 0), rf=(-20, 0, 0), lf=(-20, 0, 0), body=(10, 0, 0), head=(-20, 0, 0), jaw=(31, 0, 0)))]); r.save()

def nul():
    r = Rig('null_entity', STD); r.add('idle', 4.0, [S(0, head=(0, 0, 0)), S(2.0, head=(3, 0, 0))], loop=True); r.common(32, False); r.walk(1.4, 14, 2, 0, bend=8, bob=0); r.walk(0.7, 26, 4, 16, 'run', 20, .2)
    r.add('appear', 1.0, [S(0, root_scl=(1.6, .03, 1.6)), S(0.3, root_scl=(1.6, .03, 1.6)), (0.8, {'root.scale': (1, 1, 1), 'head': (30, 0, 0)}, 'easeInOutCubic')])
    r.add('void_touch', 1.2, [S(0.45, ra=(-60, 0, 0), head=(10, 0, 0)), Q(0.56, ra=(-90, 0, 0), ra_scl=(1, 1.35, 1), rf_scl=(1, 1.35, 1), body=(14, -20, 0)), S(0.85, ra=(-90, 0, 0), body=(14, -20, 0), head=(0, 10, 24))])
    r.add('shadow_hands', 1.8, [S(0.4, ra=(20, 0, 30), la=(20, 0, -30), body=(20, 0, 0), head=(24, 0, 0)), Q(0.6, ra=(-40, 0, 70), la=(-40, 0, -70), rf=(-60, 0, 0), lf=(-60, 0, 0), body=(-6, 0, 0)), S(1.4, ra=(-60, 0, 100), la=(-60, 0, -100), rf=(-70, 0, 0), lf=(-70, 0, 0), body=(-10, 0, 0), head=(-10, 0, 0))])
    r.add('blackout', 1.7, [S(0.4, ra=(-120, -30, 0), la=(-120, 30, 0), rf=(-60, 0, 0), lf=(-60, 0, 0), head=(20, 0, 0)), Q(0.7, ra=(0, 0, 92), la=(0, 0, -92), rf=(0, 0, 0), lf=(0, 0, 0), head=(-20, 0, 0), body_scl=(1.1, 1.1, 1.1)), S(1.3, ra=(0, 0, 80), la=(0, 0, -80), head=(-14, 0, 0))])
    r.add('null_slip', 1.4, [Q(0.25, root_scl=(1.7, .03, 1.7)), S(0.5, root_scl=(1.7, .03, 1.7), ra=(-150, 40, 0), la=(-150, -40, 0)), S(0.68, root_scl=(1, 1.15, 1), ra=(-160, 40, 0), la=(-160, -40, 0)), Q(0.8, root_scl=(1, 1, 1), ra=(-50, -40, 0), la=(-50, 40, 0), body=(28, 0, 0))])
    r.add('erase', 2.0, [Q(0.5, ra=(-100, -14, 0), la=(-100, 14, 0), body=(10, 0, 0)), S(1.0, ra=(-120, -18, 0), la=(-120, 18, 0), head=(0, 0, 20)), S(1.4, ra=(-128, -26, 0), la=(-128, 26, 0), head=(10, 0, -20)), Q(1.5, ra=(-100, 50, 0), la=(-100, -50, 0), body=(-10, 0, 0), head=(-10, 0, 0))]); r.save()

def green():
    r = Rig('green_steve', STD); r.common(32); r.walk(0.9, 32, 26, 4); r.walk(0.5, 46, 50, 16, 'run', 44, 1)
    r.add('appear', 1.0, [S(0, root_pos=(0, 26, 0), ra=(-160, 0, 20), la=(-160, 0, -20)), Q(0.45, root_pos=(0, -4, 0), rl=(-50, 0, 0), rs=(80, 0, 0), ll=(-50, 0, 0), ls=(80, 0, 0), body=(30, 0, 0), ra=(-40, 0, 20), la=(-40, 0, -20)), S(0.75, root_pos=(0, 0, 0), ra=(-150, 0, 20))])
    r.add('heavy_punch', 1.0, [S(0.3, ra=(50, 0, 14), rf=(-100, 0, 0), body=(-6, 40, 0), head=(0, -36, 0)), Q(0.45, ra=(-92, 0, 0), rf=(0, 0, 0), body=(20, -40, 0), head=(-10, 36, 0), rl=(20, 0, 0), ll=(-30, 0, 0)), S(0.65, ra=(-90, 0, 0), body=(20, -42, 0), head=(-10, 38, 0))])
    r.add('swell_blast', 1.7, [S(0.4, root_pos=(0, -4, 0), rl=(-50, 0, 0), rs=(80, 0, 0), ll=(-50, 0, 0), ls=(80, 0, 0), ra=(-60, -40, 0), la=(-60, 40, 0), rf=(-80, 0, 0), lf=(-80, 0, 0), body=(34, 0, 0), head=(20, 0, 0))] + [S(0.5 + i * .1, root_scl=(1 + .05 * i + .06 * (i % 2),) * 3) for i in range(7)] + [Q(1.2, root_scl=(1.5, 1.4, 1.5), root_pos=(0, 0, 0), ra=(-40, 0, 110), la=(-40, 0, -110), rf=(0, 0, 0), lf=(0, 0, 0), body=(-20, 0, 0), head=(-30, 0, 0), rl=(0, 0, 20), ll=(0, 0, -20), rs=(0, 0, 0), ls=(0, 0, 0)), S(1.35, root_scl=(.92, .92, .92))])
    r.add('tnt_toss', 1.4, [S(0.4, ra=(30, 0, 6), la=(-50, 0, 0), body=(-6, 34, 0), rf=(-20, 0, 0)), Q(0.6, ra=(-140, 0, 0), la=(20, 0, -10), body=(16, -26, 0), rf=(0, 0, 0)), S(0.85, ra=(-60, 0, 0), body=(20, -30, 0)), Q(1.2, ra=(-120, -20, 0), la=(-120, 20, 0), rf=(-90, 0, 0), lf=(-90, 0, 0), head=(24, 0, 0), body=(10, 0, 0))])
    r.add('shoulder_rush', 1.4, [S(0.35, body=(20, -50, 0), head=(-10, 50, 0), ra=(-30, 30, 0), rf=(-90, 0, 0), rl=(30, 0, 0), ll=(-20, 0, 0))] + [Q(0.45 + i * .14, body=(36, -60, 0), head=(-20, 56, 0), ra=(-40, 34, 0), rf=(-100, 0, 0), rl=(46 * (-1) ** i, 0, 0), ll=(-46 * (-1) ** i, 0, 0), rs=(20, 0, 0), ls=(20, 0, 0)) for i in range(5)])
    r.add('hello_brother', 1.8, [S(0.3, ra=(-170, 0, 14))] + [S(0.42 + i * .13, ra=(-170, 0, 30 if i % 2 else 0), head=(0, 0, 12 if i % 2 else -12)) for i in range(5)] + [Q(1.12, ra=(-20, 0, 0), head=(0, 0, 0)), Q(1.2, head=(16, 0, 40), body=(30, 0, 0), ra=(-60, 0, 40), la=(-60, 0, -40)), S(1.5, head=(16, 0, 44), body=(32, 0, 0), ra=(-60, 0, 40), la=(-60, 0, -40))]); r.save()

def alex():
    r = Rig('giant_alex', STD); r.common(34); r.walk(2.0, 26, 14, 5, bend=36, bob=.3); r.walk(1.2, 36, 24, 12, 'run', 44, .6); r.crawl(-15.5, 1.6, 80, -74)   # 頭だけで3ブロックある。狭い所では頭と手だけを床から出して進む
    r.add('appear', 1.5, [S(0, root_pos=(0, -34, 0), head=(40, 0, 0)), S(0.8, root_pos=(0, -6, 0), head=(40, 0, 0), body=(16, 0, 0)), S(1.15, root_pos=(0, 0, 0), head=(34, 0, 0), body=(0, 0, 0))])
    r.add('footfall', 1.5, [S(0.5, rl=(-80, 0, 0), rs=(70, 0, 0), body=(-8, 0, 0), head=(34, 0, 0), la=(-30, 0, -20), ra=(20, 0, 20)), Q(0.85, rl=(-26, 0, 0), rs=(8, 0, 0), ll=(16, 0, 0), body=(20, 0, 0), head=(26, 0, 0), root_pos=(0, -1.2, 0)), S(1.15, rl=(-26, 0, 0), rs=(8, 0, 0), ll=(16, 0, 0), body=(20, 0, 0), head=(26, 0, 0), root_pos=(0, -1.2, 0))])
    low = dict(root_pos=(0, -4.5, 0), rl=(-66, 0, 6), rs=(92, 0, 0), ll=(-30, 0, -6), ls=(86, 0, 0))
    r.add('palm_sweep', 1.6, [S(0.55, body=(56, 40, 0), head=(-30, -30, 0), ra=(-70, 60, 0), **low), Q(0.8, body=(60, -34, 0), head=(-34, 30, 0), ra=(-70, -50, 0), **low), S(1.1, body=(56, -40, 0), head=(-30, 30, 0), ra=(-60, -60, 0), **low)])
    r.add('pluck_drop', 2.8, [Q(0.8, body=(64, -10, 0), head=(-30, 0, 0), ra=(-60, -24, 0), **low), S(1.3, body=(0, 0, 0), head=(4, 0, 14), ra=(-120, -26, 0), rf=(-24, 0, 0), root_pos=(0, 0, 0), rl=(0, 0, 0), rs=(0, 0, 0), ll=(0, 0, 0), ls=(0, 0, 0)), S(1.75, ra=(-124, -26, 0), rf=(-30, 0, 0), head=(-4, 0, -20)), S(1.95, ra=(-136, -26, 0), rf=(-10, 0, 0)), Q(2.05, ra=(-100, -24, 0), rf=(0, 0, 0), head=(30, 0, 0)), S(2.4, ra=(-60, 0, 0), head=(38, 0, 10))])
    r.add('fog_gaze', 2.0, [S(0.7, body=(48, 0, 0), head=(-10, 0, 0), ra=(-30, 0, 14), la=(-30, 0, -14)), Q(0.8, body=(52, 0, 0), head=(-10, 0, 36)), S(1.5, body=(54, 0, 0), head=(-10, 0, 40), ra=(-34, 0, 14), la=(-34, 0, -14))])
    r.add('double_slam', 1.8, [S(0.6, ra=(-175, 0, 10), la=(-175, 0, -10), body=(-14, 0, 0), head=(-10, 0, 0)), Q(1.0, ra=(-64, 0, 6), la=(-64, 0, -6), body=(66, 0, 0), head=(-40, 0, 0), **low), S(1.35, ra=(-62, 0, 6), la=(-62, 0, -6), body=(64, 0, 0), head=(-38, 0, 0), **low)]); r.save()

def ender():
    r = Rig('white_enderman', STD); r.common(50); r.walk(1.2, 24, 10, 0, bend=16); r.walk(0.6, 40, 30, 10, 'run', 34, .8); r.crawl(-24)
    for n, a in r.an.items(): a['bones']['block'] = {'scale': {'0.0': [0, 0, 0]}}   # ブロックは投げる時だけ見せる
    hide = lambda n: r.an[n]['bones'].__setitem__('block', {'scale': {'0.0': [0, 0, 0]}})
    r.add('appear', 0.9, [S(0, root_scl=(.02, 1.3, .02)), Q(0.2, root_scl=(1.4, .8, 1.4)), S(0.4, root_scl=(1, 1, 1), head_pos=(0, 5, 0)), S(0.7, head_pos=(0, 0, 0))])
    r.add('reach_slam', 1.1, [S(0.3, ra=(-170, 0, 10), la=(-170, 0, -10), body=(-12, 0, 0)), Q(0.5, ra=(-50, -8, 0), la=(-50, 8, 0), body=(34, 0, 0), head=(-20, 0, 0)), S(0.7, ra=(-48, -8, 0), la=(-48, 8, 0), body=(32, 0, 0))])
    fr = []
    for i, t in enumerate((.4, .8, 1.2)): q = 1 - 2 * (i % 2); a = 'ra' if q > 0 else 'la'; fr += [S(t - .15, root_scl=(.1, 1.3, .1), **{a: (-130, 50 * q, 0)}), S(t - .1, root_scl=(1, 1, 1)), Q(t, body=(20, -30 * q, 0), **{a: (-60, -40 * q, 0)})]
    r.add('blink_barrage', 1.7, fr)
    r.add('jaw_scream', 1.7, [S(0.4, body=(20, 0, 0), head=(20, 0, 0)), Q(0.6, body=(-14, 0, 0), head_pos=(0, 5, 0), head=(-16, 0, 0), ra=(-20, 0, 40), la=(-20, 0, -40))] + [S(0.7 + i * .1, head_pos=(1.2 * (-1) ** i, 5, 0), head=(-16, 0, 5 * (-1) ** i)) for i in range(6)])
    r.add('block_hurl', 1.5, [Q(0.3, body=(50, 0, 0), ra=(-40, -10, 0), la=(-40, 10, 0), head=(-30, 0, 0)), S(0.6, body=(-16, 0, 0), ra=(-160, -8, 0), la=(-160, 8, 0), head=(0, 0, 0)), Q(0.75, body=(26, 0, 0), ra=(-60, -8, 0), la=(-60, 8, 0))])
    r.an['block_hurl']['bones']['block'] = {'scale': {'0.0': [0, 0, 0], '0.29': [0, 0, 0], '0.3': [1, 1, 1], '0.95': [1, 1, 1], '0.96': [0, 0, 0]}, 'position': {'0.0': [0, -8, 0], '0.3': [0, -8, 0], '0.6': [0, 30, 4], '0.72': [0, 12, -8], '0.95': [0, -10, -110]}}
    r.add('warp_drop', 1.5, [Q(0.38, ra=(-150, 0, 0), body=(-6, 14, 0), head=(-20, 0, 0)), S(0.6, ra=(-172, 0, 0), la=(-172, 0, 0), head=(-40, 0, 0), body=(-10, 0, 0)), Q(0.9, ra=(-40, 0, 0), la=(-40, 0, 0), body=(36, 0, 0), head=(0, 0, 0))])
    for n in ('appear', 'reach_slam', 'blink_barrage', 'jaw_scream', 'warp_drop'): hide(n)
    r.save()

def scares():
    """ジャンプスケア攻撃。前半は「現れて止まる」間、後半の1発目で顔を突き付ける。時刻は Kind.java の hits/20。"""
    sh = lambda t0, n, dt=.06, **k: [S(t0 + i * dt, **{**k, 'head': (k['head'][0], k['head'][1], k['head'][2] + (9 if i % 2 else -9))}) for i in range(n)]
    up = lambda q, z=0: {'ra': (-100, 0, q), 'la': (-100, 0, -q)}
    J = {
     'herobrine': ('white_out', 1.6, [Q(.3, head=(26, 0, 0), body=(8, 0, 0)), S(.75, head=(26, 0, 0), body=(8, 0, 0)), Q(.9, head=(-6, 0, 0), head_scl=(1.9, 1.9, 1.9), body=(20, 0, 0), root_pos=(0, 0, -7), ra=(-30, 0, 62), la=(-30, 0, -62))] + sh(.96, 6, head=(-6, 0, 0), head_scl=(1.9, 1.9, 1.9), body=(20, 0, 0), root_pos=(0, 0, -7), ra=(-30, 0, 62), la=(-30, 0, -62))),
     'entity_303': ('crash_screen', 1.9, [x for i, t in enumerate((.2, .5, .8)) for x in (S(t - .08, root_scl=(.06, 1.25, 1)), S(t, root_scl=(1.35, .8, 1), head=(0, 40 * (-1) ** i, 20)), S(t + .12, root_scl=(1, 1, 1), head=(0, 0, 0)))] + [Q(1.3, head=(-4, 0, 0), head_scl=(2.1, 1.5, 2.1), body=(24, 0, 0), root_pos=(0, 0, -7), **up(24))] + [S(1.36 + i * .06, head_scl=(2.1, 1.5, 2.1) if i % 2 else (1.4, 2.2, 1.4), head=(-4, 0, 14 * (-1) ** i), body=(24, 0, 0), root_pos=(1.5 * (-1) ** i, 0, -7), **up(24)) for i in range(5)]),
     'null_entity': ('you_are_next', 2.1, [Q(.4, root_pos=(0, -30, 0)), S(.6, root_pos=(0, -30, 0)), S(1.25, root_pos=(0, -6, 0), head=(0, 0, 0)), Q(1.4, root_pos=(0, 0, -6), root_scl=(1.35, 1.35, 1.35), head=(0, 0, 90), head_scl=(1.5, 1.5, 1.5)), S(1.8, root_pos=(0, 0, -6), root_scl=(1.35, 1.35, 1.35), head=(0, 0, 90), head_scl=(1.5, 1.5, 1.5))]),
     'steve_dweller': ('hungry_maw', 1.7, [S(.35, root_pos=(0, -9, 3), body=(40, 0, 0), head=(-34, 0, 24), rl=(-60, 0, 0), ll=(-60, 0, 0), rs=(88, 0, 0), ls=(88, 0, 0), ra=(20, 0, 14), la=(20, 0, -14)), S(.85, root_pos=(0, -9, 3), body=(40, 0, 0), head=(-34, 0, 28), rl=(-60, 0, 0), ll=(-60, 0, 0), rs=(88, 0, 0), ls=(88, 0, 0)), Q(1.0, root_pos=(0, 2, -9), body=(30, 0, 0), head=(-24, 0, 0), jaw=(70, 0, 0), jaw_scl=(1.2, 1.8, 1.2), head_scl=(1.7, 1.7, 1.7), ra=(-150, 0, 34), la=(-150, 0, -34))] + sh(1.06, 6, root_pos=(0, 2, -9), body=(30, 0, 0), head=(-24, 0, 0), jaw=(70, 0, 0), head_scl=(1.7, 1.7, 1.7), ra=(-150, 0, 34), la=(-150, 0, -34))),
     'green_steve': ('peekaboo', 1.9, [S(.3, root=(0, 180, 0), head=(0, 0, 0)), S(.9, root=(0, 180, 0), head=(0, 60, 20)), S(1.15, root=(0, 180, 0), head=(0, 150, 20)), Q(1.3, root=(0, 360, 0), head=(-8, 0, 0), head_scl=(1.8, 1.8, 1.8), body_scl=(1.3, 1.1, 1.3), root_pos=(0, 0, -6), ra=(-90, 0, 50), la=(-90, 0, -50)), S(1.65, root=(0, 360, 0), head=(-8, 0, 0), head_scl=(1.8, 1.8, 1.8), body_scl=(1.3, 1.1, 1.3), root_pos=(0, 0, -6), ra=(-90, 0, 50), la=(-90, 0, -50)), S(1.89, root=(0, 360, 0)), S(1.9, root=(0, 0, 0))]),
     'giant_alex': ('sky_face', 2.2, [S(.4, head=(40, 0, 0), body=(10, 0, 0)), S(1.05, body=(62, 0, 0), head=(-30, 0, 0), rl=(-34, 0, 0), ll=(-34, 0, 0), rs=(40, 0, 0), ls=(40, 0, 0), root_pos=(0, -4, 4), ra=(-60, 0, 20), la=(-60, 0, -20)), Q(1.3, body=(84, 0, 0), head=(-66, 0, 0), head_scl=(1.5, 1.5, 1.5), rl=(-30, 0, 0), ll=(-30, 0, 0), rs=(50, 0, 0), ls=(50, 0, 0), root_pos=(0, -6, -3), ra=(-84, 0, 40), la=(-84, 0, -40))] + sh(1.36, 7, body=(84, 0, 0), head=(-66, 0, 0), head_scl=(1.5, 1.5, 1.5), rl=(-30, 0, 0), ll=(-30, 0, 0), rs=(50, 0, 0), ls=(50, 0, 0), root_pos=(0, -6, -3), ra=(-84, 0, 40), la=(-84, 0, -40))),
     'white_enderman': ('unhinged_face', 1.8, [Q(.3, root_scl=(.1, 1.3, .1)), S(.4, root_scl=(1, 1, 1), body=(26, 0, 0), head=(20, 0, 0)), S(.85, body=(28, 0, 0), head=(24, 0, 40)), Q(1.0, body=(30, 0, 0), head=(-20, 0, 0), head_pos=(0, 5, 0), head_scl=(1.5, 1.7, 1.5), ra=(-86, 0, 46), la=(-86, 0, -46))] + sh(1.06, 8, body=(30, 0, 0), head=(-20, 0, 0), head_pos=(0, 5, 0), head_scl=(1.5, 1.7, 1.5), ra=(-86, 0, 46), la=(-86, 0, -46))),
     'cave_dweller': ('lights_out', 2.1, [Q(.3, root_pos=(0, -22, 4), body=(76, 0, 0), head=(-60, 0, 0), ra=(-70, 0, 20), la=(-70, 0, -20)), S(1.1, root_pos=(0, -20, 0), body=(70, 0, 0), head=(-58, 0, 36), ra=(-70, 0, 24), la=(-70, 0, -24)), Q(1.3, root_pos=(0, 2, -8), body=(18, 0, 0), head=(-16, 0, 0), jaw=(62, 0, 0), head_scl=(1.6, 1.6, 1.6), ra=(-120, 0, 40), la=(-120, 0, -40))] + sh(1.36, 8, root_pos=(0, 2, -8), body=(18, 0, 0), head=(-16, 0, 0), jaw=(62, 0, 0), head_scl=(1.6, 1.6, 1.6), ra=(-120, 0, 40), la=(-120, 0, -40))),
     'goatman': ('turn_around', 2.1, [Q(.3, root=(0, 180, 0), body=(16, 0, 0), head=(20, 0, 0)), S(.7, root=(0, 180, 0), body=(16, 0, 0), head=(20, 0, 14)), S(1.15, root=(0, 180, 0), body=(4, 0, 0), head=(0, 150, 0)), Q(1.3, root=(0, 0, 0), body=(24, 0, 0), head=(-20, 0, 0), jaw=(46, 0, 0), head_scl=(1.6, 1.6, 1.6), root_pos=(0, 0, -6), ra=(-110, 0, 40), la=(-110, 0, -40))] + sh(1.36, 8, body=(24, 0, 0), head=(-20, 0, 0), jaw=(46, 0, 0), head_scl=(1.6, 1.6, 1.6), root_pos=(0, 0, -6), ra=(-110, 0, 40), la=(-110, 0, -40))),
     'fog_man': ('out_of_the_fog', 2.1, [Q(.3, root_scl=(.3, 1, .3), body=(0, 0, 0)), S(1.05, root_scl=(1, 1, 1), body=(46, 0, 0), head=(-20, 0, 30), ra=(-10, 0, 6), la=(-10, 0, -6)), Q(1.3, body=(58, 0, 0), head=(-40, 0, 0), jaw=(56, 0, 0), head_scl=(1.7, 1.8, 1.7), ra=(-96, 0, 50), la=(-96, 0, -50))] + sh(1.36, 8, body=(58, 0, 0), head=(-40, 0, 0), jaw=(56, 0, 0), head_scl=(1.7, 1.8, 1.7), ra=(-96, 0, 50), la=(-96, 0, -50))),
     'verity': ('wrong_smile', 1.9, [S(.4, body=(0, 0, 0), body_pos=(0, 3, 0)), S(.8, body=(0, 0, 14), body_pos=(0, 4, 0)), S(1.0, body=(0, 0, 14), body_pos=(0, 4, 0), body_scl=(.85, .85, .85)), Q(1.2, body=(0, 0, 0), body_pos=(0, 5, -8), body_scl=(2.6, 2.6, 2.6), jaw=(40, 0, 0))] + [S(1.26 + i * .06, body=(0, 0, 8 * (-1) ** i), body_pos=(0, 5, -8), body_scl=(2.6, 2.4 + .4 * (i % 2), 2.6), jaw=(40, 0, 0)) for i in range(7)]),
     'verity_demon': ('face_to_face', 1.8, [Q(.3, root_pos=(0, -34, 0), body=(20, 0, 0)), S(.7, root_pos=(0, -8, 0), body=(50, 0, 0), head=(-30, 0, 60)), S(.85, root_pos=(0, -6, 0), body=(50, 0, 0), head=(-30, 0, 64)), Q(1.0, root_pos=(0, 0, -6), body=(34, 0, 0), head=(-20, 0, 0), head_scl=(1.7, 1.7, 1.7), ra=(-120, 0, 50), la=(-120, 0, -50))] + sh(1.06, 8, root_pos=(0, 0, -6), body=(34, 0, 0), head=(-20, 0, 0), head_scl=(1.7, 1.7, 1.7), ra=(-120, 0, 50), la=(-120, 0, -50))),
     'parallel_stalker': ('overlap', 1.8, [Q(.3, root_scl=(.02, 1.3, 1)), S(.7, root_scl=(.02, 1.3, 1)), S(.85, root_scl=(.25, 1.1, 1), head=(0, 0, 40)), Q(1.0, root_scl=(1.7, 1.7, 1.7), root_pos=(0, -30, 0), head=(0, 0, 0), head_scl=(1.6, 1.6, 1.6), ra=(0, 0, 60), la=(0, 0, -60))] + sh(1.06, 8, root_scl=(1.7, 1.7, 1.7), root_pos=(0, -30, 0), head=(0, 0, 0), head_scl=(1.6, 1.6, 1.6), ra=(0, 0, 60), la=(0, 0, -60))),
     'kuchisake': ('even_like_this', 2.0, [S(.4, head=(14, 0, 0), ra=(-20, 0, 6), la=(-20, 0, -6)), S(.9, head=(10, 0, 24), la=(-140, 30, 0), lf=(-60, 0, 0)), S(1.1, head=(4, 0, 24), la=(-140, 30, 0), lf=(-60, 0, 0), mask=(0, 0, 0), mask_pos=(0, 0, 0)), Q(1.3, head=(-10, 0, 0), jaw=(48, 0, 0), head_scl=(1.7, 1.7, 1.7), body=(26, 0, 0), root_pos=(0, 0, -7), mask_pos=(4, -14, 0), la=(-60, 0, -50), ra=(-150, 0, 30), blade_a=(0, 0, 30), blade_b=(0, 0, -30))] + sh(1.36, 7, head=(-10, 0, 0), jaw=(48, 0, 0), head_scl=(1.7, 1.7, 1.7), body=(26, 0, 0), root_pos=(0, 0, -7), mask_pos=(4, -14, 0), la=(-60, 0, -50), ra=(-150, 0, 30), blade_a=(0, 0, 30), blade_b=(0, 0, -30))),
     'teketeke': ('floor_grab', 1.6, [Q(.3, root_pos=(0, -14, 0), body=(20, 0, 0)), S(.7, root_pos=(0, -10, 0), body=(10, 0, 0), head=(-40, 0, 30)), Q(.9, root_pos=(0, 9, -5), body=(-30, 0, 0), head=(10, 0, 0), head_scl=(1.8, 1.8, 1.8), ra=(-150, 0, 30), la=(-150, 0, -30))] + sh(.96, 7, root_pos=(0, 9, -5), body=(-30, 0, 0), head=(10, 0, 0), head_scl=(1.8, 1.8, 1.8), ra=(-150, 0, 30), la=(-150, 0, -30))),
     'hachishaku': ('window_visit', 2.1, [S(.4, body=(4, 0, 0), head=(10, 0, 0)), S(1.1, body=(58, 0, 0), head=(-20, 0, 50), ra=(-30, 0, 10), la=(-30, 0, -10)), Q(1.3, body=(72, 0, 0), head=(-58, 0, 0), head_scl=(1.6, 1.6, 1.6), ra=(-90, 30, 0), la=(-90, -30, 0), root_pos=(0, 0, 2))] + sh(1.36, 8, body=(72, 0, 0), head=(-58, 0, 0), head_scl=(1.6, 1.6, 1.6), ra=(-90, 30, 0), la=(-90, -30, 0), root_pos=(0, 0, 2))),
     'kunekune': ('you_understood', 2.2, [S(.5, t1=(0, 0, 0), b1=(0, 0, 0), body=(0, 0, 0), head=(0, 0, 0)), S(1.3, t1=(0, 0, 4), b1=(0, 0, -4), head=(0, 0, 30)), Q(1.5, t1=(16, 90, 0), t2=(16, 90, 0), b1=(16, 90, 0), body=(0, 90, 0), head=(0, 0, 180), head_scl=(2, 2, 2), root_pos=(0, 0, -5), ra=(-60, 0, 90), la=(-60, 0, -90)), S(1.75, t1=(16, 90, 0), t2=(16, 90, 0), b1=(16, 90, 0), body=(0, 90, 0), head=(0, 0, 205), head_scl=(2, 2.3, 2), root_pos=(0, 0, -5), ra=(-60, 0, 110), la=(-60, 0, -110)), S(1.95, t1=(16, 90, 0), t2=(16, 90, 0), b1=(16, 90, 0), body=(0, 90, 0), head=(0, 0, 160), head_scl=(2, 1.8, 2), root_pos=(0, 0, -5), ra=(-60, 0, 70), la=(-60, 0, -70))]),
    }
    return J

# --- The Parallel Stalker から借りる怪物 -------------------------------------------------------------
# 体が1枚の板で、常に見る人の方を向く。奥行きの動きは見えないので、面内の回転(roll)と拡大で動かす。
FLAT = dict(root='root', body='body', neck='neck', head='head', jaw='jaw', ra='arm_r', rf='forearm_r', rh='hand_r', la='arm_l', lf='forearm_l', lh='hand_l', rl='leg_r', rs='shin_r', ll='leg_l', ls='shin_l')
TORSO = {**FLAT, 'body': 'torso'}
BONES = {  # 骨の名前が違うものだけ
 'stalker_goat': {**FLAT, 'rf': 'arm_r_low', 'lf': 'arm_l_low'}, 'stalker_quad': dict(root='bb_main'), 'stalker_spotted': TORSO, 'stalker_unknown': TORSO, 'stalker_ansiedad': TORSO,
 'stalker_smiler': dict(root='root', body='body', head='body', rl='leg1', ll='leg2', ra='leg3', la='leg4'),
 'stalker_diversion': {**FLAT, 'ra': 'ua_r', 'rf': 'fa_r', 'la': 'ua_l', 'lf': 'fa_l', 'rl': 'th_r', 'rs': 'sh_r', 'll': 'th_l', 'ls': 'sh_l'},
 'stalker_tortura': dict(root='twx_raiz', body='cuerpo', head='cabeza', ra='brazo_der', la='brazo_izq', rl='pierna_der', ll='pierna_izq'),
 'stalker_watcher': dict(root='root', body='cuerpo', neck='cuello', head='cabeza', ra='brazo_d', la='brazo_i', rl='pierna_d', ll='pierna_i'),
 'stalker_trepador': {**TORSO, 'rl': 'thigh_r', 'll': 'thigh_l'}, 'stalker_goat_real2': {**TORSO, 'head': 'cabeza', 'rf': 'ante_r', 'lf': 'ante_l'},
 'stalker_observer': dict(root='raiz', body='cuerpo', head='cabeza', ra='brazo'), 'boiled': dict(root='root', body='body', head='head', ra='arm', rf='hand'),
 'the_locust': dict(root='root', body='upperpart', neck='neck', head='face', jaw='mouth', ra='right_arm', la='left_arm', rl='right_leg', ll='left_leg'),
 'estrella_ojo': dict(root='root', body='cuerpo', head='cuerpo'), 'stalker_envuelto': dict(root='root', body='cuerpo', head='cabeza'), 'stalker_peeker': dict(root='raiz', body='cuerpo', neck='cuello', head='cabeza'),
 'stalker_crack1': dict(root='root', body='cara', head='cara'), 'stalker_crack2': dict(root='root', body='cara', head='cara'),
 'twixxel.vendado': dict(root='root', body='body', head='head', ra='right_arm', rf='right_forearm', rh='right_hand', la='left_arm', lf='left_forearm', lh='left_hand', rl='right_leg', rs='right_shin', ll='left_leg', ls='left_shin'),
 'stalker_boybath2': dict(root='root', body='upperbody', neck='neck', head='head', ra='rightupperarm', rf='rightlowerarm', rh='righthand', la='leftupperarm', lf='leftlowerarm', lh='lefthand', rl='upperrightleg', rs='lowerrightleg', ll='upperleftleg', ls='lowerleftleg'),
}
def flat(r, H, n, tall):
    """r の id で必要な技だけ作る。H は板の高さ(px)。角度は面内 (外へ開く方向が正)。"""
    A = lambda q, f=0: dict(ra=(0, 0, q), la=(0, 0, -q), rf=(0, 0, f), lf=(0, 0, -f))
    Z = lambda k, y=None: dict(root_scl=(k, y or k, k)); T = lambda q: dict(root=(0, 0, q)); H_ = lambda q, k=1, y=None: dict(head=(0, 0, q), head_scl=(k, y or k, k)); P = lambda x, y: dict(root_pos=(x, y, 0))
    leg = lambda q: dict(rl=(0, 0, q), ll=(0, 0, q)); u = lambda *d: {k: v for x in d for k, v in x.items()}; F = lambda t, *d: S(t, **u(*d)); G = lambda t, *d: Q(t, **u(*d))
    alt = lambda t0, m, dt, *f: [F(t0 + i * dt, *[g(1 if i % 2 else -1) for g in f]) for i in range(m)]
    # 移動と共通の仕草
    r.add('idle', 4.0, [F(0, A(2), Z(1), H_(-4)), F(1.4, A(5, 4), Z(1, 1.015), H_(5)), F(1.5, A(5, 4), H_(-9)), F(2.6, A(3), H_(-8))], loop=True)
    r.add('walk', 1.2, [F(0, T(-3), A(8), leg(-9), P(0, 0), H_(4)), F(.3, P(0, H * .012)), F(.6, T(3), A(3), leg(9), P(0, 0), H_(-6)), F(.9, P(0, H * .012))], loop=True)
    r.add('run', .5, [F(0, T(-7), A(48, 24), leg(-16), P(0, 0), H_(10), Z(1.03)), F(.125, P(0, H * .03)), F(.25, T(7), A(26, 40), leg(16), P(0, 0), H_(-12), Z(1.06)), F(.375, P(0, H * .03))], loop=True)
    low = P(0, -max(0, .55 * H - 2 * H / tall))   # 元MODの這い方と同じく床へ沈み、頭と腕だけを2ブロックの高さに出す
    r.add('crawl', .8, [F(0, Z(1, .55), T(-8), A(74, -30), H_(14), low), F(.4, Z(1.05, .52), T(8), A(52, -10), H_(-14), low)], loop=True)
    r.add('appear', 1.2, {0: [F(0, Z(.02, 1.3)), F(.55, Z(.25, 1.15), H_(30)), G(.8, Z(1.12, 1), H_(-14), A(24))], 1: [F(0, P(0, -H * 1.05), A(150)), F(.6, P(0, -H * .5), A(140, 20), H_(20)), G(.9, P(0, 0), A(30), H_(-10))], 2: [F(0, P(0, H * .9), T(180)), F(.5, P(0, H * .7), T(180), A(60)), G(.8, P(0, 0), T(0), Z(1.2, .75))]}[n % 3])
    r.add('omen', 1.5, [G(.3, H_(28), A(6)), F(.8, H_(30, 1.08)), G(.86, H_(-28, 1.08)), F(1.3, H_(-30, 1.15), Z(1.05))])
    r.add('vanish', 1.0, [F(.3, H_(16), Z(1)), G(.9, Z(.02, 1.25), H_(16)), F(1.0, Z(0, 0))], hold=True)
    r.add('startled', 1.5, [G(.08, A(120, 30), T(-10), Z(.92, 1.06), H_(16))] + alt(.16, 8, .1, lambda q: A(112 + 6 * q, 30), lambda q: T(-9 + 2 * q), lambda q: H_(12 * q), lambda q: Z(.93, 1.05)) + [F(1.2, A(4), T(0), Z(1), H_(34)), F(1.42, H_(36, 1.1))])
    r.add('annihilate', 2.2, [G(.25, A(80, -30), Z(1.08)), F(.7, A(100, -60), Z(1.12, 1.16), H_(20))] + alt(.8, 8, .1, lambda q: A(98 + 5 * q, -60), lambda q: Z(1.12, 1.16), lambda q: H_(24 * q, 1.1)) + [G(1.6, A(12, -70), Z(1.35, 1.1), H_(0, 1.4)), F(1.85, A(8, -50), Z(1.2), H_(0, 1.2))])
    for nm, d in (('peek_l', 1), ('peek_r', -1)): r.add(nm, 3.2, [F(0, T(14 * d), P(-H * .08 * d, 0), H_(-24 * d)), F(1.1, T(18 * d), P(-H * .11 * d, 0), H_(-32 * d)), F(2.7, T(18 * d), P(-H * .11 * d, 0), H_(-16 * d))], loop=True)
    pop = [Z(1), P(0, 0)]   # 敵の目の前まで運ぶのは Client の Reach
    ATT = {
     'rend': (1.1, [F(.25, dict(ra=(0, 0, 150), rf=(0, 0, 30)), T(-8)), G(.4, dict(ra=(0, 0, -30), rf=(0, 0, -20)), T(10), Z(1.2), H_(-10)), F(.55, dict(la=(0, 0, -150), lf=(0, 0, -30)), T(6), Z(1.1)), G(.7, dict(la=(0, 0, 30), lf=(0, 0, 20)), T(-10), Z(1.25), H_(10))]),
     'lunge': (1.3, [F(.18, Z(1.15, .72), A(30)), G(.4, Z(.85, 1.25), A(150, 20), P(0, H * .12)), G(.6, Z(1.45), A(70, -40), P(0, -H * .1), H_(0, 1.25)), F(.85, Z(1.4), A(40, -50), P(0, -H * .1), H_(12, 1.2))]),
     'howl': (1.7, [F(.4, Z(.94, .9), A(14), H_(20)), G(.6, Z(1.12, 1.08), A(70, -50), H_(0, 1.25, 1.45))] + alt(.68, 10, .08, lambda q: H_(12 * q, 1.25, 1.45), lambda q: A(70 + 4 * q, -50), lambda q: Z(1.12, 1.08))),
     'jumpscare': (2.0, [G(.35, Z(.02, 1.3)), F(.6, Z(.02, 1.3)), F(.95, Z(.3, 1.1), H_(38)), G(1.1, *pop, H_(0, 1.5), A(76, -30))] + alt(1.16, 9, .06, lambda q: H_(11 * q, 1.5), lambda q: Z(1 + .06 * q, 1 - .04 * q), lambda q: P(H * .02 * q, 0), lambda q: A(76, -30))),
     'drag': (2.0, [F(.3, A(100, -40), Z(1.08)), G(.5, T(-62), A(130, 20), P(0, -H * .04)), F(1.0, T(-70), A(96, 40), P(H * .1, -H * .05), H_(30)), F(1.5, T(-62), A(140, 0), P(-H * .1, -H * .05), H_(-20)), F(1.75, T(-40))]),
     'behind': (1.5, [G(.4, Z(.02, 1.2)), F(.65, Z(.6, 1.05), T(24), H_(-40)), F(.85, Z(1), T(16), A(140, 20), H_(-30)), G(1.0, Z(1.3), T(0), A(10, -40), H_(0, 1.2)), F(1.2, Z(1.25), A(4, -40))]),
     'drop': (1.6, [G(.4, P(0, H * .8), T(0)), F(.55, P(0, H * .8), T(180), A(50), H_(20)), F(.8, P(0, H * .75), T(180), A(80), H_(-20)), G(1.0, P(0, 0), T(360), Z(1.35, .6), A(100)), F(1.2, P(0, 0), T(360), Z(1.1, .95), A(40)), F(1.59, T(360)), F(1.6, T(0))]),
     'red_light': (2.2, [G(t, H_(26 * q, 1.12), A(88 if q > 0 else 12), Z(1.05)) for t, q in ((.5, 1), (1.0, -1), (1.5, 1), (2.0, -1))] + [F(t, H_(26 * q, 1.12), A(88 if q > 0 else 12), Z(1.05)) for t, q in ((.9, 1), (1.4, -1), (1.9, 1))]),
     'ram': (1.5, [F(.3, H_(42, 1.1), T(-14), Z(1.05, .9), P(-H * .08, 0))] + alt(.4, 5, .14, lambda q: H_(30, 1.25), lambda q: T(16), lambda q: Z(1.25, 1.1), lambda q: leg(20 * q), lambda q: P(H * .03 * q, 0)) + [G(1.15, H_(-30, 1.3), T(-12), Z(1.3)), F(1.3, H_(-20))]),
     'bone_break': (1.8, [F(.35, A(96, -40), Z(1.06))] + [x for i, t in enumerate((.6, 1.0, 1.4)) for x in (G(t, dict(ra=(0, 0, 20), la=(0, 0, -110)) if i % 2 else dict(ra=(0, 0, 110), la=(0, 0, -20)), T(-14 if i % 2 else 14), H_(30 if i % 2 else -30, 1.1), Z(1.18)), F(t + .2, A(70, -50), T(0), Z(1.1)))]),
     'blood': (1.6, [F(.3, A(40), Z(.9, .95), H_(16))] + [x for t in (.5, .8, 1.1) for x in (G(t, A(156, 14), Z(1.25), H_(0, 1.2)), F(t + .15, A(120, 20), Z(1.02), H_(12, 1.05)))]),
     'swarm': (2.0, [F(.3, A(90, 10), Z(1.05), H_(0, 1.1, 1.3))] + alt(.4, 15, .1, lambda q: A(90 + 14 * q, 20 * q), lambda q: H_(8 * q, 1.1, 1.3), lambda q: T(2 * q), lambda q: Z(1.05))),
     'gaze': (2.2, [F(.6, H_(0, 1.0), A(8)), F(.7, H_(24, 1.1)), F(1.5, H_(24, 1.45), Z(1.04)), G(1.7, H_(0, 1.9), Z(1.1), A(40)), F(1.95, H_(0, 1.8), Z(1.1), A(40))]),
     'boil': (1.7, alt(.1, 6, .08, lambda q: Z(1 + .04 * q, 1 - .03 * q), lambda q: H_(5 * q)) + [G(.6, Z(1.4, 1.1), H_(-10, 1.2), A(50))] + alt(.7, 5, .08, lambda q: Z(1.1 + .06 * q, 1), lambda q: H_(6 * q)) + [G(1.1, Z(1.5, 1.15), H_(10, 1.25), A(70)), F(1.3, Z(1.3, 1.05))]),
     'surgery': (1.7, [F(.25, dict(ra=(0, 0, 120), rf=(0, 0, -40)), H_(20), Z(1.05))] + [x for t in (.5, .8, 1.1, 1.4) for x in (G(t, dict(ra=(0, 0, 66), rf=(0, 0, 0), ra_scl=(1, 1.35, 1)), Z(1.15), H_(26, 1.1)), F(t + .13, dict(ra=(0, 0, 110), rf=(0, 0, -30), ra_scl=(1, 1, 1)), Z(1.08), H_(18)))]),
     'rewrite': (1.5, [F(.4, dict(ra=(0, 0, 150)), H_(0, 1.08), Z(1.03)), F(.6, dict(ra=(0, 0, 160)), Z(1.05)), G(.7, dict(ra=(0, 0, 40)), Z(1.2, .8), H_(0, 1.2)), F(.78, Z(.8, 1.25), dict(ra=(0, 0, 40))), F(.86, Z(1.15, .9)), F(1.1, Z(1), dict(ra=(0, 0, 20)))]),
     'greet': (1.7, [F(.2, dict(ra=(0, 0, 150)), H_(20))] + [F(.3 + i * .12, dict(ra=(0, 0, 150), rf=(0, 0, 26 * (-1) ** i)), H_(20, 1.05)) for i in range(5)] + [F(1.05, A(160, 10), H_(0, 1.1), Z(1.1, 1.15)), G(1.3, A(14, -30), Z(1.4, 1.1), H_(0, 1.3), P(0, -H * .05)), F(1.45, A(10, -30), Z(1.3, 1.05))]),
     'dance': (2.2, [x for i in range(5) for x in (F(.2 + i * .2, Z(-1 if i % 2 else 1, 1), T(14 * (-1) ** i), P(H * .1 * (-1) ** i, 0), A(90 - 50 * (i % 2)), H_(-24 * (-1) ** i)), F(.3 + i * .2, P(0, H * .07)))] + [G(1.3, Z(1.3), T(0), A(120, -30), H_(180, 1.2)), F(1.6, Z(1.25), A(120, -30), H_(150, 1.2)), F(1.9, Z(1.1), A(60), H_(200, 1.1))]),
     'flash': (1.5, [F(.4, A(30, -120), Z(.92), H_(20, .95)), F(.6, A(24, -120), Z(.9), H_(22, .95)), G(.7, A(110, 10), Z(1.25), H_(0, 1.35)), F(1.0, A(104, 10), Z(1.2), H_(0, 1.3))]),
     'frenzy': (1.8, [x for i, t in enumerate((.4, .7, 1.0, 1.3, 1.6)) for q in [1 - 2 * (i % 2)] for x in (F(t - .13, {'ra' if q > 0 else 'la': (0, 0, 150 * q)}, T(-10 * q), Z(1.1)), G(t, {'ra' if q > 0 else 'la': (0, 0, -30 * q)}, T(12 * q), Z(1.3), H_(-14 * q, 1.2)))]),
     'blink': (1.7, [x for i, t in enumerate((.4, .8, 1.2)) for q in [1 - 2 * (i % 2)] for x in (F(t - .12, Z(.02, 1.2)), G(t, Z(1.2), T(12 * q), {'ra' if q > 0 else 'la': (0, 0, 110 * q)}, H_(-16 * q)), F(t + .12, Z(1.1), {'ra' if q > 0 else 'la': (0, 0, -20 * q)}))]),
     'shroud': (1.8, [F(.35, Z(1.7, 1.12), A(100), H_(0, 1.1)), G(.5, Z(.8, 1.08), A(6, -60), H_(12)), F(.75, Z(1.35, 1.05), A(60, -20)), G(.9, Z(.78, 1.06), A(4, -60), H_(-12)), F(1.15, Z(1.35, 1.05), A(60, -20)), G(1.3, Z(.7, 1.05), A(0, -60), H_(12, 1.15)), F(1.5, Z(1.1))]),
     'question': (2.0, [F(.4, H_(34, 1.1), T(8)), F(.7, H_(36, 1.18), T(10), dict(ra=(0, 0, 60), rf=(0, 0, 50))), F(1.3, H_(38, 1.22), T(10), dict(ra=(0, 0, 60), rf=(0, 0, 50))), G(1.38, H_(-38, 1.25), T(-10)), G(1.5, H_(0, 1.4), T(0), Z(1.35), A(20, -50)), F(1.75, Z(1.3), A(14, -50), H_(0, 1.3))]),
     'long_arm': (1.3, [F(.3, dict(ra=(0, 0, 30), ra_scl=(1, .7, 1)), T(-10)), G(.6, dict(ra=(0, 0, 84), ra_scl=(1.1, 2.0, 1), rf=(0, 0, 0)), T(8), Z(1.1), H_(-10)), F(.75, dict(ra=(0, 0, 70), ra_scl=(1, 1, 1)), T(-6)), G(.9, dict(ra=(0, 0, -20), ra_scl=(1, 1, 1)), Z(1.25), T(6))]),
     'giant_bite': (1.8, [F(.5, Z(1.1, .8), H_(18, 1.2)), F(.75, Z(1.7, 2.0), P(0, -H * .3), H_(0, 1.3, 1.5)), G(.9, Z(2.0, 1.2), P(0, -H * .25), H_(0, 1.4, .9)), F(1.0, Z(1.9, 1.6), P(0, -H * .3), H_(0, 1.4, 1.3)), G(1.1, Z(2.0, 1.2), P(0, -H * .25), H_(0, 1.4, .9)), F(1.4, Z(1.3), P(0, 0))]),
    }
    return {**ATT, **extra.flat_more(H, A, Z, T, H_, P, leg, F, G, alt, pop), **life.flat(r, H, n, A, Z, T, H_, P, F, G, alt), **prey.flat(A, Z, T, H_, P, F, G), **sign.flat(H, A, Z, T, H_, P, leg, F, G)}
def rifts():
    """追加種の一覧は Kind.java が正。そこに書かれた技だけを作る。"""
    src = open(f'{HERE}/../src/main/java/com/friendlyhorror/Kind.java', encoding='utf-8').read()
    for n, m in enumerate(re.finditer(r'R_\w+\("(\w+)", new Rift\("([\w.]+)", "[\w/]+", (true|false), (\d+),.*?\), \d+, \d+, [\d.]+, ([\d.]+)f,.*List\.of\(([A-Z_, ]+)\)', src)):
        kid, geo, side, h, ids = m[1], m[2], m[3] == 'true', int(m[4]), [x.strip().lower() for x in m[6].split(',')]; tall = float(m[5]); px = h / tall
        r = Rig(kid, BONES.get(geo, FLAT), side); att = flat(r, h, n, tall)
        for i in ids + extra.MORE[kid]: r.add(i, att[i][0], att[i][1]); r.bend(i, sink=max(0, tall - 3.6) * .7 * px)   # 元の大きさでは敵の頭上を手が素通りするので、腰まで沈めて迫る
        r.save()
        up = {'stalker_goat_real2': 62.65, 'stalker_crack1': 19, 'stalker_crack2': 19}.get(geo)   # 腰が原点の骨格と、宙に浮く顔。元MODと同じ高さまで持ち上げる
        if up:
            for a in r.an.values(): p = a['bones'].setdefault('root', {}); p['position'] = {t: {**k, 'vector': [k['vector'][0], k['vector'][1] + up, k['vector'][2]]} for t, k in p.get('position', {'0.0': {'vector': [0, 0, 0]}}).items()}
            r.dump()

if __name__ == '__main__':
    for f in (e303, sdw, nul, green, alex, ender, herobrine, cave, goat, fog, verity, demon, stalker, kuchi, teke, hachi, kune, rifts): f()
    for f in extra.NEW + known.ALL + dread.NEW + deep.NEW: f(Rig)
    known.pale_hound(Rig, CAVE)
    import nopah; nopah.make(Rig)
