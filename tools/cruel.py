"""残酷な攻撃のモーション。1打ごとに「どこを、どう壊すか」が手つきで分かるようにする。CruelMoves.java の hits と1対1。"""
import re
from known import *

def maul(nm, reach, hold, *acts):
    """reach=つかみに行く, hold=捕まえた姿勢, acts=2打目からの (構え, 壊す動き)。書いた関節だけ hold から変わる。最後の形は少し止めて見せる。"""
    L, h = HITS[nm]; assert len(acts) == len(h) - 1, nm
    fr = [(h[0] - 4, reach), (h[0], hold, 1)]
    for t, p, (a, b) in zip(h[1:], h, acts): fr += [(max(t - 4, (t + p) / 2), {**hold, **a}), (t, {**hold, **b}, 1)]
    return seq(nm, *fr, (min(h[-1] + 5, L - 3), {**hold, **acts[-1][1]}))
up = lambda q=0: dict(ra=(-176, 0, 10 + q), la=(-176, 0, -10 - q))
SEIZE = B(A(-98, -10), body=(8, 0, 0), head=(4, 0, 0))          # 両手で頭をはさむ
KN = kneel(-74)
def pull(s, r=60):                                               # s=1 なら右手で引きちぎり、-1 なら左手
    return ((dict(ra=(-100, -24, 0), body=(16, -20, 0)), dict(ra=(-30, r, 50), rf=(-30, 0, 0), body=(-6, 44, 0), head=(-10, 0, 20))) if s > 0 else
            (dict(la=(-100, 24, 0), body=(16, 20, 0)), dict(la=(-30, -r, -50), lf=(-30, 0, 0), body=(-6, -44, 0), head=(-10, 0, -20))))

CR = {
 'herobrine': lambda: [maul('heart_offering', dict(ra=(-20, 0, 30), la=(-80, 20, 0)), dict(la=(-92, 14, 0), ra=(-20, 10, 14), body=(4, 20, 0), head=(4, -14, 0)),
    (dict(ra=(24, 20, 20), rf=(-70, 0, 0), body=(-4, 40, 0)), dict(ra=(-92, -6, 0), body=(16, -22, 0), root_pos=(0, 0, -2))),              # 胸へ手を突き入れる
    (dict(ra=(-92, -6, -20), body=(16, -22, 0)), dict(ra=(-94, -6, 34), body=(20, -26, 8), head=(14, 10, 18), root_pos=(0, 0, -2))),       # 探る
    (dict(ra=(-90, -6, 0), body=(24, -22, 0)), dict(ra=(-178, 0, 10), la=(-30, 0, -34), body=(-14, 10, 0), head=(-34, 0, 0))))],            # 抜き取り、天へ掲げる
 'entity_303': lambda: [maul('delete_limbs', dict(ra=(-60, 0, 0), rf=(-60, 0, 0)), dict(ra=(-94, 0, 0), la=(-10, 0, -8), head=(4, 0, 0)),
    (dict(ra=(-94, 20, 0), rf=(-50, 0, 0)), dict(ra=(-98, 24, 0), head=(4, 14, 14))), (dict(ra=(-94, -20, 0), rf=(-50, 0, 0)), dict(ra=(-98, -26, 0), head=(4, -14, -14))),
    (dict(ra=(-110, 60, 0), body=(0, 30, 0)), dict(ra=(-60, -50, 0), body=(10, -36, 0), head=(16, 20, 0))))],
 'null_entity': lambda: [maul('hollow_shell', dict(A(-60, 40), head=(10, 0, 0)), B(A(-84, -26), body=(8, 0, 0)),
    (B(A(-40, -10), FA(-70), body=(-6, 0, 0)), B(A(-94, -16), body=(18, 0, 0), root_pos=(0, 0, -3))), (B(A(-130, 10)), B(A(-126, -34), FA(-24), head=(-6, 0, 90))),
    (B(A(-94, -16), body=(22, 0, 0), root_pos=(0, 0, -3)), B(A(-20, 0, 60), FA(-50), body=(-26, 0, 0), head=(-30, 0, 0), root_pos=(0, 0, 3))))],
 'steve_dweller': lambda: [maul('gnaw_to_the_bone', P(CROUCH, ra=(-140, 0, 30), la=(-140, 0, -30), jaw=(50, 0, 0)), P(PIN, jaw=(20, 0, 0)),
    (dict(jaw=(64, 0, 0), head=(-40, -20, 0)), dict(jaw=(2, 0, 0), head=(6, -30, 14), body=(66, 0, 0))), (dict(jaw=(2, 0, 0), head=(6, -30, 0), body=(66, 0, 0)), dict(jaw=(8, 0, 0), head=(-56, 30, 40), body=(38, 14, 0))),
    (dict(jaw=(64, 0, 0), head=(-20, 24, 0)), dict(jaw=(2, 0, 0), head=(20, 30, -14), body=(72, 0, 0))), (dict(jaw=(2, 0, 0), head=(20, 30, 0), body=(72, 0, 0)), dict(jaw=(10, 0, 0), head=(-60, -30, -40), body=(34, -16, 0))))],
 'green_steve': lambda: [maul('fuse_feeding', dict(la=(-80, 20, 0), ra=(-60, 0, 30)), dict(la=(-102, 14, 0), ra=(-60, 0, 20), rf=(-60, 0, 0), body=(6, 0, 0)),
    (B(A(-102, -14)), B(A(-104, 24), body=(12, 0, 0), head=(0, 0, 14))), (dict(ra=(-20, 30, 10), rf=(-90, 0, 0), body=(-4, 30, 0)), dict(ra=(-104, -8, 0), rf=(0, 0, 0), body=(20, -20, 0), root_pos=(0, 0, -2))),
    (dict(ra=(-104, -8, 0), rf=(0, 0, 0), body=(20, -20, 0)), B(A(-150, -14), FA(-110), body=(26, 40, 0), head=(26, 0, 0), root_pos=(0, 0, 6))))],                  # 耳をふさいで背を向ける
 'giant_alex': lambda: [maul('pluck_the_limbs', dict(ra=(-40, 0, 30), la=(-70, 20, 0), body=(24, 0, 0)), dict(la=(-104, 6, 0), lf=(-20, 0, 0), ra=(-70, 10, 0), rf=(-40, 0, 0), head=(6, 0, 0)),
    (dict(ra=(-106, -26, 0), rf=(-16, 0, 0)), dict(ra=(-90, 50, 20), rf=(-20, 0, 0), head=(4, 14, 18))), (dict(ra=(-110, -10, 0), rf=(-16, 0, 0)), dict(ra=(-120, 50, 30), rf=(-20, 0, 0), head=(0, 14, -18))),
    (dict(ra=(-84, -26, 0), rf=(-16, 0, 0)), dict(ra=(-30, 30, 30), rf=(-20, 0, 0), head=(14, 14, 18))), (dict(ra=(-84, -10, 0), rf=(-16, 0, 0)), dict(ra=(-10, 40, 40), rf=(-10, 0, 0), la=(-120, 6, 0), head=(-14, 0, -24))))],
 'white_enderman': lambda: [maul('half_of_you', B(A(-60, 30)), P(HANDS, head=(8, 0, 0)),
    (dict(ra=(-60, 60, 0), body=(6, 30, 0)), dict(ra=(-66, -50, 0), body=(10, -26, 0), head=(14, 0, 24), jaw_pos=(0, -3, 0))), (B(A(-70, -26), body=(16, 0, 0)), dict(ra=(-150, 0, 34), la=(-14, 0, -40), body=(-8, 0, 16), head=(-10, 0, 20), jaw_pos=(0, -7, 0))))],
 'cave_dweller': lambda: [maul('dig_in_the_belly', P(CROUCH, ra=(-140, 0, 40), la=(-140, 0, -40)), P(PIN, body=(62, 0, 0), jaw=(16, 0, 0)),
    (dict(ra=(-140, 0, 14), body=(50, 16, 0)), dict(ra=(-50, -14, 0), rf=(-30, 0, 0), body=(66, -14, 0), jaw=(30, 0, 0))), (dict(la=(-140, 0, -14), body=(50, -16, 0)), dict(la=(-50, 14, 0), lf=(-30, 0, 0), body=(66, 14, 0), jaw=(30, 0, 0))),
    (dict(ra=(-140, 0, 14), body=(48, 16, 0)), dict(ra=(-40, 20, 20), body=(60, 26, 0), head=(-40, 0, 20))), (dict(jaw=(60, 0, 0), head=(-40, 0, 0), body=(54, 0, 0)), dict(jaw=(0, 0, 0), head=(-6, 0, 40), body=(76, 0, 0))))],
 'goatman': lambda: [maul('horns_through', dict(body=(56, 0, 0), head=(44, 0, 0), ra=(30, 0, 24), la=(30, 0, -24)), dict(body=(34, 0, 0), head=(20, 0, 0), ra=(20, 0, 30), la=(20, 0, -30)),
    (B(STEP(1), body=(48, 0, 0), head=(36, 0, 0)), B(STEP(-1), body=(30, 0, 0), head=(6, 0, 14))), (B(STEP(-1), body=(48, 0, 0), head=(36, 0, 0)), B(STEP(1), body=(30, 0, 0), head=(6, 0, -14))),
    (dict(body=(60, 0, 0), head=(40, 0, 0)), dict(body=(-22, 0, 0), head=(-46, 0, 20), jaw=(40, 0, 0), ra=(-50, 0, 60), la=(-50, 0, -60))))],
 'fog_man': lambda: [maul('lungful_of_fog', dict(ra=(-90, 0, 40), la=(-90, 0, -40), jaw=(20, 0, 0)), dict(ra=(-110, -14, 0), la=(-104, 14, 0), body=(16, 0, 0), jaw=(30, 0, 0)),
    (dict(jaw=(14, 0, 0), body=(-6, 0, 0), head=(-14, 0, 0)), dict(jaw=(64, 0, 0), body=(34, 0, 0), head=(0, 0, 0))), (dict(jaw=(56, 0, 0), body=(30, 0, 0)), dict(jaw=(72, 0, 0), body=(38, 0, 0), head=(4, 0, 24))),
    (dict(ra=(-112, -20, 0), body=(20, -14, 0)), dict(ra=(-36, 50, 44), body=(-14, 34, 0), head=(-10, 0, -20), jaw=(10, 0, 0))))],
 'verity': lambda: [maul('fix_your_head', dict(body=(-14, 0, 0), body_pos=(0, 3, 3)), dict(body=(20, 0, 0), body_pos=(0, 3, -4)),
    *[(dict(body=(20, 0, -40), body_pos=(0, 3, -4), jaw=(4, 0, 0)), dict(body=(20, 0, 60 + 20 * i), body_pos=(0, 4, -5), jaw=(24, 0, 0), tongue=(-14, 0, 0))) for i in range(2)], (dict(body=(20, 0, -50), body_pos=(0, 3, -4)), dict(body=(-4, 0, 14), body_pos=(0, 4, 2), jaw=(36, 0, 0))))],
 'verity_demon': lambda: [maul('wider_smile', B(A(-90, 30), head=(0, 0, 24)), P(HANDS, head=(0, 0, 14), body=(16, 0, 0)),
    (B(A(-100, -22), body=(24, 0, 0)), B(A(-98, 40), body=(14, 0, 0), head=(0, 0, 44))), (B(A(-98, 16), body=(24, 0, 0)), B(A(-100, 20), body=(30, 0, 0), head=(6, 0, -50))),
    (B(A(-100, -26), body=(26, 0, 0)), B(A(-116, 66), FA(-20), body=(-10, 0, 0), head=(-14, 0, 60))))],
 'parallel_stalker': lambda: [maul('fold_you_flat', B(A(-90, 70)), B(A(-92, 0), body=(8, 0, 0)),
    (B(A(-90, 74), body=(-4, 0, 0)), B(A(-90, -40), body=(14, 0, 0), head=(4, 0, 30))), (dict(ra=(-110, -10, 0), la=(-70, 10, 0)), dict(ra=(-150, -30, 0), la=(-40, 30, 0), body=(22, 24, 14), head=(10, 0, -34))),
    (B(A(-172, 0, 8), body=(-14, 0, 0)), B(A(-46, -22), LEG(-40, 70), body=(48, 0, 0), head=(-20, 0, 0), root_pos=(0, -5, 0))))],
 'kuchisake': lambda: [maul('cut_to_match', dict(la=(-90, 0, -20), ra=(-20, 0, 30), blade_a=(0, 24, 0), blade_b=(0, -24, 0)), dict(la=(-98, 14, 0), ra=(-80, 10, 0), sciss=(78, 0, 0), blade_a=(0, 20, 0), blade_b=(0, -20, 0), body=(10, 0, 0), head=(4, 0, 10)),
    (dict(ra=(-104, -20, 0), blade_a=(0, 30, 0), blade_b=(0, -30, 0)), dict(ra=(-104, 14, 0), blade_a=(0, 0, 0), blade_b=(0, 0, 0), head=(4, 0, 26), body=(16, 14, 0))),
    (dict(ra=(-140, 30, 10), body=(-4, 30, 0), blade_a=(0, 34, 0), blade_b=(0, -34, 0)), dict(ra=(-78, -30, 0), body=(22, -34, 0), blade_a=(0, 0, 0), blade_b=(0, 0, 0), head=(-4, 20, -14))),
    (dict(ra=(-104, 20, 0), blade_a=(0, 30, 0), blade_b=(0, -30, 0)), dict(ra=(-108, -20, 0), blade_a=(0, 0, 0), blade_b=(0, 0, 0), head=(0, 0, 40), body=(24, -10, 0), mask_pos=(0, -4, 0))))],
 'teketeke': lambda: [maul('same_as_me', dict(root_pos=(0, 0, 4), body=(20, 0, 0), la=(-70, 0, -20)), dict(la=(-84, 14, 0), ra=(-60, 0, 0), body=(28, 0, 0), head=(-20, 0, 0)),
    *[(dict(ra=(-30, 10, 0), body=(16, 24, 0)), dict(ra=(-100, -20, 0), body=(34, -20, 0), head=(-16, 0, 16 * s))) for s in (1, -1)], (dict(ra=(-176, 0, 10), body=(-24, 0, 0), head=(-10, 0, 0)), dict(ra=(-34, -24, 0), body=(50, -10, 0), head=(-34, 0, 0), root_pos=(0, 1, -3))))],
 'hachishaku': lambda: [maul('eight_feet_tall', P(REACH, body=(20, 0, 0)), dict(ra=(-120, -10, 0), la=(-50, 10, 0), body=(12, 0, 0), head=(10, 0, 0)),
    (dict(ra=(-100, -10, 0), la=(-66, 10, 0)), dict(ra=(-160, 0, 0), la=(-24, 0, 0), body=(-4, 0, 0), head=(-10, 0, 16), hat=(0, 10, 0))), (dict(ra=(-150, 0, 0), la=(-34, 0, 0)), dict(ra=(-178, 0, 0), la=(-6, 0, 0), body=(-10, 0, 6), head=(-20, 0, -16), root_pos=(0, 2, 0), hat=(0, -10, 0))),
    (dict(ra=(-150, 0, 0), la=(-40, 0, 0), rl=(-50, 0, 0), rs=(60, 0, 0)), dict(ra=(-70, -10, 0), la=(-60, 10, 0), body=(36, 0, 0), head=(6, 0, 0), rl=(-74, 0, 0), rs=(80, 0, 0))))],
 'kunekune': lambda: [maul('wring_you_out', dict(ra=(-80, 70, 0), la=(-80, -70, 0)), dict(ra=(-96, -10, 0), la=(-76, 10, 0), body=(10, 0, 0)),
    (dict(ra=(-96, 30, 0), la=(-76, 30, 0), t2=(0, 0, 14)), dict(ra=(-96, -50, 0), rf=(0, 0, -50), la=(-76, -50, 0), lf=(0, 0, -50), t2=(0, 0, -30), b1=(0, 0, 40), body=(10, 60, 0), head=(0, 0, 60))),
    (dict(ra=(-96, -50, 0), la=(-76, -50, 0), body=(10, 60, 0)), dict(ra=(-96, 50, 0), rf=(0, 0, 50), la=(-76, 50, 0), lf=(0, 0, 50), t2=(0, 0, 30), b1=(0, 0, -40), body=(10, -60, 0), head=(0, 0, -60))),
    (dict(ra=(-96, 50, 0), la=(-76, 50, 0), body=(10, -80, 0)), dict(ra=(-120, -60, 0), rf=(0, 0, -80), la=(-50, -60, 0), lf=(0, 0, -80), t2=(0, 0, -44), b1=(0, 0, 60), body=(10, 170, 0), head=(0, 0, 180))))],
 'knell': lambda: [maul('every_bone', dict(neck=(-20, 0, 0), head=(-20, 0, 0)), dict(neck=(44, 0, 0), head=(-20, 0, 0), body=(4, 0, 0), jaw=(10, 0, 0)),
    *[(dict(neck=(30, 0, 0), head=(-26, 0, 0), ra=(-50 * (s > 0), 0, 0), la=(-50 * (s < 0), 0, 0), rf=(60 * (s > 0), 0, 0), lf=(60 * (s < 0), 0, 0)), dict(neck=(54, 14 * s, 14 * s), head=(-14, 20 * s, 34 * s), ra=(-20 * (s > 0), 0, 0), la=(-20 * (s < 0), 0, 0), tongue=(0, 0, -40 * s))) for s in alt(4)],
    (dict(ra=(-70, 0, 0), la=(-70, 0, 0), rf=(60, 0, 0), lf=(60, 0, 0), body=(-22, 0, 0), neck=(0, 0, 0), root_pos=(0, 4, 0)), dict(ra=(-30, 0, 0), la=(-30, 0, 0), body=(14, 0, 0), neck=(60, 0, 0), head=(-40, 0, 0), jaw=(24, 0, 0))))],
 'showman': lambda: [maul('sawing_in_half', dict(ra=(-150, 0, 40), la=(-30, 0, -40), body=(-8, 0, 0)), dict(la=(-84, 24, 0), ra=(-70, -10, 0), rf=(-40, 0, 0), body=(20, 0, 0), head=(6, 0, 0)),
    *[(dict(ra=(-40, -6, 0), rf=(-84, 0, 0), body=(14, 18, 0)), dict(ra=(-92, -14, 0), rf=(-4, 0, 0), body=(28, -14, 0), head=(6, 0, 14 * s))) for s in alt(3)], (dict(ra=(-92, -14, 0), rf=(0, 0, 0), body=(34, 0, 0)), dict(ra=(-150, 0, 50), la=(-150, 0, -50), rf=(0, 0, 0), body=(-14, 0, 0), head=(-14, 0, 20), cur_r_scl=(.2, 1, 1), cur_l_scl=(.2, 1, 1))))],
 'borrowed_voice': lambda: [maul('take_your_voice', dict(A(-70, 50), head=(-10, 0, 0)), dict(ra=(-96, -40, 0), la=(-90, 30, 0), body=(10, 0, 0), head=(6, 0, 20)),
    (dict(ra=(-110, -20, 0)), dict(ra=(-104, -50, 0), rf=(-20, 0, 0), body=(18, -10, 0), head=(10, 0, 40), tongue=(-20, 0, 0))), (dict(ra=(-104, -50, 0), body=(24, -14, 0)), dict(ra=(-30, 50, 60), rf=(-60, 0, 0), body=(-14, 40, 0), head=(-34, 0, -20), tongue=(-50, 0, 0))))],
 'abaddon': lambda: [maul('locusts_within', dict(ra=(-120, 0, 30), la=(-120, 0, -30), body=(-8, 0, 0)), dict(ra=(-104, -14, 0), la=(-104, 14, 0), body=(16, 0, 0), wr=(0, 30, -40), wl=(0, -30, 40)),
    (dict(body=(-4, 0, 0), head=(-20, 0, 0), jaw=(6, 0, 0)), dict(body=(34, 0, 0), head=(-10, 0, 0), jaw=(56, 0, 0), mr=(0, 0, 40), ml=(0, 0, -40), wr=(0, 10, -80), wl=(0, -10, 80))), (dict(jaw=(40, 0, 0), body=(30, 0, 0)), dict(jaw=(60, 0, 0), body=(38, 0, 0), head=(-6, 0, 20), mr=(0, 0, 20), ml=(0, 0, -20), wr=(0, 40, -30), wl=(0, -40, 30))),
    (dict(ra=(-100, -30, 0), la=(-100, 30, 0), body=(20, 0, 0)), dict(ra=(-90, 66, 0), la=(-90, -66, 0), body=(-12, 0, 0), head=(-20, 0, 0), jaw=(50, 0, 0), wr=(0, 20, -96), wl=(0, -20, 96))))],
 'doorwalker': lambda: [maul('door_on_the_arm', dict(door=(0, 110, 0), ra=(-100, 0, 20), la=(-100, 0, -20), head_pos=(0, 0, -4)), dict(door=(0, 60, 0), ra=(-86, -24, 0), la=(-86, 24, 0), body=(6, 0, 0)),
    *[(dict(door=(0, 116, 0), body=(-6, 10 * s, 0)), dict(door=(0, 16, 0), body=(18, -8 * s, 0), root=(0, 0, 6 * s))) for s in (1, -1)], (dict(door=(0, 124, 0), body=(-12, 0, 0), head_pos=(0, 0, -5), jaw=(20, 0, 0)), dict(door=(0, 0, 0), body=(26, 0, 0), ra=(-50, -30, 0), la=(-50, 30, 0))))],
 'pale_hound': lambda: [maul('tug_of_war', B(LOW, jaw=(56, 0, 0)), B(LOW, A(-60, 0, 14), jaw=(6, 0, 0), head=(-16, 0, 0)),
    (dict(head=(-16, -30, 0)), dict(head=(-20, 50, 30), body=(36, 24, 0))), (dict(head=(-16, 30, 0), body=(36, 20, 0)), dict(head=(-20, -50, -30), body=(36, -28, 0))),
    (dict(head=(4, -20, 0), body=(48, 0, 0)), B(LEG(0), A(20, 0, 40), root_pos=(0, 0, 4), head=(-44, 40, 34), body=(-14, 20, 0), jaw=(12, 0, 0))))],
 'smiler': lambda: [maul('light_for_light', B(A(-90, 20)), SEIZE,
    (B(A(-100, 14), body=(2, 0, 0)), B(A(-104, -26), body=(16, 0, 0), head=(8, 0, 24))), (B(A(-104, -20)), dict(ra=(-104, -30, 20), la=(-104, 30, 20), body=(20, 0, 0), head=(8, 0, -30))),
    (B(A(-94, -24), body=(16, 0, 0)), B(A(-106, 44), body=(4, 0, 0), head=(-6, 0, 40))))],
 'hound': lambda: [maul('hamstring', dict(head=(-10, 0, 0), body=(-10, 0, 0)), dict(head=(44, 0, 0), body=(4, 0, 0), root_pos=(0, -1, 0)),
    (dict(head=(44, -30, 0)), dict(head=(40, 40, 24), body=(4, 14, 0), ra=(20, 0, 0), la=(-20, 0, 0))), (dict(head=(44, 30, 0)), dict(head=(40, -40, -24), body=(4, -14, 0), ra=(-20, 0, 0), la=(20, 0, 0))), (dict(head=(54, 0, 0), body=(10, 0, 0)), B(A(-20), head=(-30, 30, 30), body=(-20, 0, 0), root_pos=(0, 1, 4))))],
 'skin_stealer': lambda: [maul('tailoring', B(A(-100, 30)), B(A(-94, -14), body=(12, 0, 0), head=(14, 0, 0)), pull(1), pull(-1), (B(A(-80, -20), body=(26, 0, 0)), B(up(10), body=(-10, 0, 0), head=(26, 0, 0))))],      # 最後は頭からかぶる
 'partygoer': lambda: [maul('pinata', B(A(-110, 20)), SEIZE,
    (B(A(-104, 14)), B(A(-106, -22), body=(16, 0, 0), head=(6, 0, 20))), (B(A(-70, -30), body=(10, 0, 0)), B(A(-84, 30), body=(-4, 0, 0), head=(-6, 0, -20))),
    (dict(ra=(-160, 40, 20), body=(-6, 36, 0)), dict(ra=(-70, -50, 0), body=(24, -36, 0), head=(-6, 20, 0))), (B(up(6), body=(-16, 0, 0), head=(-20, 0, 0)), B(A(-50, -14), body=(42, 0, 0), head=(-26, 0, 0), root_pos=(0, 0, -3))))],
 'faceling': lambda: [maul('wipe_the_face', dict(ra=(-90, 30, 0), la=(-90, -20, 0)), dict(la=(-100, 24, 0), ra=(-100, 0, 0), body=(6, 0, 0)),
    *[(dict(ra=(-122, -14, 0)), dict(ra=(-78, -8, 14 * s), body=(12, 0, 0), head=(6, 0, 16 * s))) for s in (1, -1)], (B(A(-124, -16)), B(A(-60, -10), body=(20, 0, 0), head=(12, 0, 0))))],
 'clump': lambda: [maul('add_to_the_pile', dict(ra=(-88, -20, 0), la=(-88, 20, 0), body=(-14, 0, 0)), dict(ra=(-70, -20, 0), la=(-70, 20, 0), body=(6, 0, 0)),
    (dict(ra=(-96, -10, 0)), dict(ra=(-20, 50, 60), r2=(-60, 0, 40), body=(-10, 34, 0), hands_scl=(1.1, 1.1, 1.1))), (dict(la=(-96, 10, 0)), dict(la=(-20, -50, -60), l2=(-60, 0, -40), body=(-10, -34, 0), hands_scl=(1.2, 1.2, 1.2))),
    (dict(ra=(-96, -10, 0), la=(-96, 10, 0), body=(12, 0, 0)), dict(ra=(-10, 60, 80), la=(-10, -60, -80), r2=(-80, 0, 50), l2=(-80, 0, -50), body=(-22, 0, 0), hands_scl=(1.4, 1.4, 1.4), jaw=(16, 0, 0), jaw_pos=(0, -3, 0), jaw2=(-14, 0, 0), jaw2_pos=(0, 3, 0))))],
 'confusing_dweller': lambda: [maul('hung_on_the_horns', B(A(-20, 0, 30), LEG(-10), body=(50, 0, 0), head=(50, 0, 0)), B(A(10, 0, 30), body=(12, 0, 0), head=(40, 0, 0)),          # 角は頭の上にあるので、前へ倒して突き刺す
    (dict(body=(-10, 0, 0), head=(10, 0, 0)), dict(body=(24, 0, 0), head=(46, 0, 0))), (dict(body=(12, 20, 0), head=(38, 0, 16)), dict(body=(8, -24, 0), head=(34, 0, -22))), (dict(body=(-16, 0, 0), head=(14, 0, 0)), B(LEG(-20, 30), body=(56, 0, 0), head=(40, 0, 0), ra=(30, 0, 50), la=(30, 0, -50))))],
 'howler': lambda: [maul('open_the_ribs', B(A(-80, 40), body=(-6, 0, 0)), B(A(-92, -8), body=(10, 0, 0)),
    (B(A(-90, 16)), B(A(-94, -30), body=(20, 0, 0), head=(10, 0, 14))), (B(A(-94, -30), body=(24, 0, 0)), B(A(-90, 56), body=(-6, 0, 0), head=(-14, 0, 0), rib_r=(0, 80, 0), rib_l=(0, -80, 0))),
    (B(A(-90, 56), body=(-14, 0, 0), head=(-40, 0, 0), rib_r=(0, 80, 0), rib_l=(0, -80, 0)), B(A(-90, 60), body=(48, 0, 0), head=(-14, 0, 0), rib_r=(0, 100, 0), rib_l=(0, -100, 0))))],
 'banshee': lambda: [maul('drink_the_years', B(A(-90, 40), root_pos=(0, 4, 0)), B(A(-104, -12), root_pos=(0, 4, 0), head=(8, 0, 0)),
    (B(body=(16, 0, 0), head=(14, 0, 0)), B(A(-104, -20), body=(-6, 0, 0), head=(-18, 0, 16), hair=(30, 0, 0))), (B(body=(20, 0, 0), head=(14, 0, 0)), B(A(-120, -26), body=(-22, 0, 0), head=(-34, 0, -10), hair=(60, 0, 0), root_pos=(0, 8, 2))))],
 'peeker': lambda: [maul('through_the_crack', dict(ra=(0, -20, -30), la=(0, 20, 30)), dict(ra=(0, -80, -10), la=(0, 80, 10), body=(10, 0, 0)),
    *[(dict(ra=(0, -86, -10), la=(0, 86, 10), body=(20, 0, 0), root_pos=(0, 0, -3)), dict(ra=(0, -30, -16), la=(0, 30, 16), rf=(0, 0, 40), lf=(0, 0, -40), body=(-14, 0, 8 * s), head=(0, 0, 24 * s), root_pos=(0, 0, 4))) for s in (1, -1)], (dict(ra=(0, -60, -60), la=(0, 60, 60), body=(-10, 0, 0), root_pos=(0, 6, 2)), dict(ra=(0, -80, 10), la=(0, 80, -10), body=(30, 0, 0), root_pos=(0, -2, -3))))],
 'scp_096': lambda: [maul('until_nothing_is_left', B(A(-110, 20), jaw=(60, 0, 0), jaw_scl=(1.1, 1.7, 1.1)), B(A(-94, -12), body=(14, 0, 0), jaw=(40, 0, 0), jaw_scl=(1.1, 1.5, 1.1)), pull(1, 70), pull(1, 50), pull(-1, 70), pull(-1, 50),
    (B(A(-94, -30), body=(30, 0, 0), jaw=(20, 0, 0)), B(A(-80, 76), body=(-18, 0, 0), head=(-34, 0, 0), jaw=(70, 0, 0), jaw_scl=(1.1, 2, 1.1))))],
 'scp_049': lambda: [maul('amputation', B(LOW, A(-130, 0, 10)), KN,
    *[(dict(ra=(-50, 20, 0), body=(50, 16, 0)), dict(ra=(-90, -14, 0), body=(60, -12, 0), head=(-20, 0, 12 * s))) for s in alt(3)], (B(KN, ra=(-90, -14, 0)), B(LEG(0), root_pos=(0, 0, 0), ra=(-124, 0, 10), rf=(-30, 0, 0), la=(-30, 0, -14), body=(4, 0, 0), head=(-6, 0, 24))))],   # 立ち上がり、切った腕をながめる
 'scp_106': lambda: [maul('rot_from_inside', B(LOW, A(-120, 0, 10)), B(KN, jaw=(14, 0, 0)),
    (dict(ra=(-130, 0, 10)), dict(ra=(-60, -6, 0), body=(66, -10, 0), jaw=(24, 0, 0))), (B(A(-120, 20), body=(44, 0, 0)), dict(ra=(-50, -30, 0), la=(-50, 30, 0), body=(70, 0, 0), head=(-20, 0, 24))), (B(A(-100, 0), body=(50, 0, 0)), B(A(-66, 24), body=(76, 0, 0), head=(-50, 0, 0), jaw=(44, 0, 0), root_pos=(0, -9, 0))))],
 'scp_939': lambda: [maul('shake_by_the_neck', dict(neck=(-20, 0, 0), jaw=(66, 0, 0), root_pos=(0, 0, -3)), dict(neck=(0, 0, 0), jaw=(6, 0, 0), body=(-6, 0, 0)),
    *[(dict(neck=(0, -20 * s, 0)), dict(neck=(-6, 50 * s, 0), head=(0, 10 * s, 34 * s), body=(-6, 16 * s, 0), root_pos=(0, 0, 1))) for s in alt(3)], (dict(neck=(20, 40, 0), body=(6, 0, 0)), B(A(-20), neck=(-50, -30, 0), head=(-20, 0, -60), body=(-22, 0, 0), jaw=(14, 0, 0))))],
}

def flat(mk, A, Z, T, H_, P, H):
    """The Parallel Stalker から借りる板状の怪物が共有する12技。面内の回転だけで見せる。"""
    L = lambda p, q, f=0, g=0: dict(ra=(0, 0, p), la=(0, 0, q), rf=(0, 0, f), lf=(0, 0, g)); O = [T(0), P(0, 0), H_(0), Z(1)]; D = P(0, -H * .06)
    return {
     'limb_tear': mk('limb_tear', [A(120, 20), *O], [A(94, -20), T(0), H_(10), P(0, 0)], lambda q: [L(94 + 46 * q, -94 + 46 * q), T(12 * q), H_(-16 * q)], [L(40, -150, 30, -20), T(-18), H_(28)]),
     'skinning': mk('skinning', [A(150, 10), *O], [A(100, 30), T(-52), D, H_(24)], lambda q: [L(130 + 30 * q, -130 + 30 * q, 20, -20), T(-52 + 9 * q)], [A(164, 6), T(-14), P(0, 0), H_(-24)]),
     'gouge': mk('gouge', [A(120, -40), *O], [A(90, -92), H_(0), T(0), P(0, 0)], lambda q: [A(78, -108), H_(18 * q), T(6 * q)], [A(40, 30), H_(-32), T(-12)]),
     'disembowel': mk('disembowel', [A(150, 0), *O], [A(96, 20), T(-56), D, H_(20)], lambda q: [L(100 + 50 * q, -100 + 50 * q, 30, -30), T(-56 + 9 * q), H_(20 - 10 * q)], [A(24, 60), T(-12), P(0, 0), H_(20)]),
     'fold_up': mk('fold_up', [A(110, 0), *O], [A(92, -60), T(0), H_(0), Z(1), P(0, 0)], lambda q: [A(74 + 20 * q, -84), Z(1, .9 + .08 * q), T(7 * q), H_(14 * q)], [A(18, -70), Z(1, .78), T(0), H_(0)]),
     'wring_out': mk('wring_out', [A(120, -10), *O], [A(92, -30), T(0), H_(0), P(0, 0)], lambda q: [L(92 + 34 * q, -92 + 34 * q, -60 * q, -60 * q), H_(22 * q)], [L(50, -134, 74, 74), T(14), H_(-28)]),
     'jaw_rip': mk('jaw_rip', [A(130, -30), *O], [A(106, -72), H_(0), T(0), P(0, 0)], lambda q: [A(106, -92), H_(11 * q), T(4 * q)], [L(156, -36, 0, 20), H_(36), T(-9)]),
     'neck_turn': mk('neck_turn', [A(140, -20), *O], [A(82, -102), H_(20), T(4), P(0, 0)], lambda q: [A(74, -112), H_(-24 * q), T(-6 * q)], [L(124, -40, -60, 60), H_(84), T(11)]),
     'eat_alive': mk('eat_alive', [A(150, 0), *O], [A(100, 30), T(-64), D, H_(40)], lambda q: [H_(40 + 28 * q), T(-64 + 9 * q), A(100 + 14 * q, 30)], [T(-18), P(0, 0), H_(-34), A(50, -70)]),
     'pull_apart': mk('pull_apart', [A(90, 0), *O], [A(102, 0), T(0), H_(0), Z(1), P(0, 0)], lambda q: [A(124 + 14 * q, 10), Z(.95, 1.05), H_(10 * q)], [L(172, -8), T(16), H_(-20), Z(1)]),
     'burst_open': mk('burst_open', [A(120, -30), *O], [A(86, -84), T(0), H_(0), Z(1), P(0, 0)], lambda q: [A(66, -60), Z(1, .95 + .05 * q), H_(10 * q)], [A(120, 30), T(0), H_(0), P(0, H * .05)]),
     'drain_dry': mk('drain_dry', [A(110, -40), *O], [A(60, -114), H_(30), T(6), Z(1), P(0, 0)], lambda q: [H_(34 + 12 * q), T(6 + 5 * q), A(56, -118)], [A(30, -34), H_(-30), T(-9), Z(1, 1.06)]),
    }
