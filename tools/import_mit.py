"""再配布できる素材(MIT / CC BY)を元MODのjarから取り込む。 usage: import_mit.py <refdir>  (<refdir>/<modrinth slug>/mod.jar)"""
import sys, os, zipfile, io, json
import javamodel
from PIL import Image
REF = sys.argv[1]; HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../src/main/resources/assets/friendlyhorror')
def put(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True); open(path, 'wb').write(data)
SRC = {
 'cave_dweller': ('cave-dweller-evolved', 'cave_dweller', 'geo/cave_dweller', 'textures/entity/cave_dweller_texture', 'textures/entity/cave_dweller_eyes_texture', ['animations/cave_dweller']),
 'goatman': ('the-final-goatman', 'goatman', 'geo/goatman', 'textures/entity/goatman_texture', 'textures/entity/goatman_eyes_texture', ['animations/goatman']),
 'fog_man': ('the-man-from-the-fog-fabric', 'man', 'geo/the_stalker_from_the_fog', 'textures/entities/stalker', 'textures/entities/stalker_glow', ['animations/man', 'animations/the_stalker_from_the_fog']),
}
SND = {
 'cave_dweller': dict(ambient=['cavenoise_1','cavenoise_2','cavenoise_3','cavenoise_4'], attack=['chase_1','chase_2','chase_3','chase_4'], hurt=['dweller_hurt_1','dweller_hurt_2','dweller_hurt_3','dweller_hurt_4'], death=['dweller_death'], omen=['spotted'], step=['chase_step_1','chase_step_2','chase_step_3','chase_step_4'], vanish=['disappear']),
 'goatman': dict(ambient=['distant_voice_1','distant_voice_2','distant_voice_3','distant_voice_4'], attack=['scream_1','scream_2','scream_3','scream_4'], hurt=['goatman_hurt_1','goatman_hurt_2','goatman_hurt_3','goatman_hurt_4'], death=['goatman_death'], omen=['spotted'], step=['trot_1','trot_2','trot_3','trot_4'], vanish=['vanish']),
 'fog_man': dict(ambient=['spawn-version-1','spawn-version-2','spawn-version-3'], omen=['look-version-1'], attack=['jumpscare'], vanish=['reversed-version-2']),
}
B = 'monsters-from-the-backrooms', 'monsters_from_the_backrooms'; G = 'grim-and-bleak', 'grim_and_bleak'
SRC.update({
 'pale_hound': ('pale-hound', 'pale_hound', 'geo/pale_hound', 'textures/entity/pale_hound_texture', 'textures/entity/pale_hound_eyes_texture', ['animations/pale_hound']),
 'smiler': (*B, 'geo/smiler', 'textures/entities/texture_smiler', None, ['animations/smiler']),
 'hound': (*B, 'geo/hounds', 'textures/entities/texture', None, ['animations/hounds']),
 'skin_stealer': (*B, 'geo/skinstealer_-_converted', 'textures/entities/skinstealer_-_converted', None, ['animations/skinstealer_-_converted']),
 'clump': (*B, 'geo/clump_2.0', 'textures/entities/clump_2.0_texture', None, ['animations/clump_2.0']),
 'confusing_dweller': ('the-confusing-dweller', 'the_confusing_dweller', 'geo/the_confusing_dweller', 'textures/entity/the_confusing_dweller', None, ['animations/the_confusing_dweller']),
 'howler': (*G, 'geo/howler', 'textures/entities/hoodmantexture', 'textures/entities/hoodmanglowtexture', ['animations/howler']),
 'banshee': (*G, 'geo/banshee', 'textures/entities/newbansheetexture', 'textures/entities/newbansheeglowtexture', ['animations/banshee']),
 'peeker': ('the-peeker-horror', 'peeker', 'geo/peekermodel', 'textures/entities/peekertexture', 'textures/entities/peekereyestexture', ['animations/peekermodel']),
})
V = 'sombrius-the-deep-void', 'the_deep_void'; L = 'the-midnight-lurker', 'midnightlurker'; JM = 'net/mcreator/midnightlurker/client/model/'
SRC.update({
 'midnight_lurker': (*L, JM + 'Modelmidnight_lurker.class', 'textures/entities/midnightlurker_angry', 'textures/entities/midnightlurker_angry_glow', [JM + 'animations/midnight_lurkerAnimation.class']),
 'omineye': (*L, JM + 'Modelomineye.class', 'textures/entities/omineye', 'textures/entities/omineye_eyes', [JM + 'animations/omineyeAnimation.class']),
 'obfuscated': (*L, JM + 'Modelobfuscated.class', 'textures/entities/obfuscated', None, [JM + 'animations/obfuscatedAnimation.class']),
 'void_stalker': (*V, 'geo/stalkernew', 'textures/entities/stalkernew', 'textures/entities/stalkernew_eyesnsouls', ['animations/stalkernew']),
 'soul_weaver': (*V, 'geo/fallenweaver', 'textures/entities/fallenweaver', 'textures/entities/fallen_weaver_glow', ['animations/fallenweaver']),
 'masked_hunter': (*V, 'geo/huntertrue', 'textures/entities/huntertrue', None, ['animations/huntertrue']),
 'false_hydra': (*V, 'geo/falsehydra', 'textures/entities/falsehydra', None, ['animations/falsehydra']),
 'maniac': (*V, 'geo/maniac', 'textures/entities/maniac', 'textures/entities/maniac_glow', ['animations/maniac']),
 'death_maw': (*V, 'geo/deathmaw', 'textures/entities/death_maw', 'textures/entities/death_maw_glow', ['animations/deathmaw']),
 'hollowed': (*V, 'geo/hollowed', 'textures/entities/hollowed', None, ['animations/hollowed']),
 'forsaken': (*V, 'geo/forsaken', 'textures/entities/forsaken', 'textures/entities/forsaken_glow', ['animations/forsaken']),
 'wood_shade': ('creatures-of-petrichor', 'creatures_of_petrichor', 'geo/shade', 'textures/entity/shade', 'textures/entity/shade_glowmask', ['animations/shade']),
})
# 音は、作者自身の制作と確かめられたものだけ使う。Backrooms系は YouTube の録音、Grim&Bleak は素材サイトの番号が残っていたので入れない。Midnight Lurker は他作品の音源が混ざると作者が書いており、The Deep Void は音の作者が書かれていないので入れない
SND['pale_hound'] = dict(ambient=['flee_1'], omen=['chase_2'], attack=['chase_1', 'chase_3'], hurt=['hound_hurt_1', 'hound_hurt_2', 'hound_hurt_3', 'hound_hurt_4'], death=['hound_death'], vanish=['disappear'])
# 技の姿勢を共通で当てるための関節。 関節: (元の骨, 親の関節[, 回転軸])。軸を省くと元の骨の軸
JOINTS = {
 'smiler': dict(root=(None, None), body=('torso', 'root', (0, 16, 2)), head=('head', 'body', (0, 36, -2)), ra=('hand_left', 'body'), rf=('hand4', 'ra'), la=('hand_right', 'body'), lf=('hand3', 'la'), rl=('leg_left', 'root'), ll=('leg_right', 'root')),
 'hound': dict(root=(None, None), body=('torso', 'root', (0, 10, 7)), head=('head', 'body'), ra=('leg_right', 'body'), la=('leg_left', 'body'), rl=('leg_back_right', 'root'), ll=('leg_back_left', 'root')),
 'skin_stealer': dict(root=(None, None), body=('torso', 'root', (0, 13, 1)), head=('head', 'body'), ra=('hand_left', 'body'), la=('hand_right', 'body'), rl=('leg_left', 'root'), ll=('leg_right', 'root')),
 'clump': dict(root=(None, None), body=('head', 'root', (0, 12, 2)), jaw=('tooths1', 'body', (0, 11, -1)), jaw2=('tooths2', 'body', (0, 21, -1)), tail=('tail', 'body'), hands=('hands', 'body', (0, 18, 0)), ra=('left_hand(small)', 'body'), la=('right_hand(big)', 'body'), rl=('left_leg(1)', 'body'), ll=('right_leg(1)', 'body'), r2=('left_leg_small', 'body'), l2=('right_leg_small', 'body')),
 'confusing_dweller': dict(root=(None, None), body=('koerper', 'root', (0, 19, 0)), head=('kopf', 'body'), horns=('hoerner', 'head'), spark=('lightning', 'head'), ra=('linkerarm', 'body'), la=('rechterarm', 'body'), rl=('linkesbein', 'root'), ll=('rechtesbein', 'root')),
 'howler': dict(root=(None, None), body=('torso', 'root', (0, 28, 0)), head=('head', 'body'), rib_r=('right_ribcage', 'body', (-7, 36, 2)), rib_l=('left_ribcage', 'body', (7, 36, 2)), ra=('right_arm', 'body'), la=('left_arm', 'body'), rl=('right_leg', 'root'), rs=('right_leg_low', 'rl'), ll=('left_leg', 'root'), ls=('left_leg_low', 'll')),
 'banshee': dict(root=(None, None), body=('body', 'root', (0, 12, 0)), head=('head', 'body'), hair=('hair', 'head', (0, 30, 3)), ra=('right_arm', 'body'), la=('left_arm', 'body'), rl=('right_leg', 'root'), ll=('left_leg', 'root')),
 'peeker': dict(root=(None, None), body=('full body', 'root'), head=('head', 'body', (0, 34, 0)), ra=('right arm', 'body'), rf=('rightelbow', 'ra'), rh=('right hand', 'rf'), la=('left arm', 'body'), lf=('leftelbow', 'la'), lh=('left hand', 'lf')),
}
arm = lambda up, low, par: {'ra': (up.format('right', 'Right'), par), 'rf': (low.format('right', 'Right'), 'ra'), 'la': (up.format('left', 'Left'), par), 'lf': (low.format('left', 'Left'), 'la')}
legs = lambda up, low, par='root': {'rl': (up.format('right', 'Right'), par), 'rs': (low.format('right', 'Right'), 'rl'), 'll': (up.format('left', 'Left'), par), 'ls': (low.format('left', 'Left'), 'll')}
R0 = dict(root=(None, None))
JOINTS.update({
 'midnight_lurker': dict(R0, body=('body', 'root'), head=('headctrl', 'body'), jaw=('jaw', 'head'), **arm('{}_arm', '{}_elbow', 'body'), rh=('right_fingers', 'rf'), lh=('left_fingers', 'lf'), rl=('right_leg', 'root'), ll=('left_leg', 'root')),
 'omineye': dict(R0, body=('body', 'root'), head=('headctrl', 'body'), jaw=('teeth2', 'body'), jaw2=('teeth1', 'body'), ra=('right_arm', 'body'), la=('left_arm', 'body'), rl=('right_leg', 'root'), ll=('left_leg', 'root')),
 'obfuscated': dict(R0, body=('body', 'root'), head=('headctrl', 'body'), ra=('right_arm', 'body'), la=('left_arm', 'body'), rl=('right_leg', 'root'), ll=('left_leg', 'root')),
 'void_stalker': dict(R0, hip=('lower_body', 'root'), body=('upper_body', 'hip'), neck=('lower_neck', 'body'), head=('head', 'neck'), rib_r=('right_ribs', 'body'), rib_l=('left_ribs', 'body'), **arm('{}_arm', 'lower_{}_arm', 'body'), **legs('{}_leg', 'lower_{}_leg')),
 'soul_weaver': dict(R0, body=('body', 'root'), neck=('neck0', 'body'), neck1=('neck1', 'neck'), neck2=('neck2', 'neck1'), head=('head', 'neck2'), ext_r=('right_extension', 'head'), ext_l=('left_extension', 'head'), mask=('mask', 'head'), s0=('skeletonBody', 'body'), s1=('skeletonBody2', 'body'), s2=('skeletonHead3', 'body'), s3=('skeletonHead4', 'body'), a0=('skeletonLeftArm', 's0'), a1=('skeletonRightArm', 's0'), a2=('skeletonLeftArm2', 's1'), a3=('skeletonRightArm2', 's1'), **arm('{}_arm', '{}_lower_arm', 'body'), **legs('{}_leg', '{}_lower_arm2')),
 'masked_hunter': dict(R0, body=('body', 'root'), chest=('segment1', 'body'), neck=('neck0', 'chest'), head=('head', 'neck'), **arm('upper{1}Arm', 'middle{1}Arm', 'chest'), rh=('rightArmClaws', 'rf'), lh=('leftArmClaws', 'lf'), **legs('upper{1}Leg', 'middle{1}Leg', 'body')),
 'false_hydra': dict(R0, body=('lowerBody', 'root'), chest=('upperBody', 'body'), **{f'n{i}': (f'neck{i * 3}', 'chest') for i in range(1, 5)}, neck=('neck0', 'chest'), neck2=('neck2', 'neck'), head=('head0', 'neck2'), **{f'h{i}': (f'head{i}', f'n{i}') for i in range(1, 5)}, jaw=('lowerJaw0', 'head'), up=('upperJaw0', 'head'), **{f'j{i}': (f'lowerJaw{i}', f'h{i}') for i in range(1, 5)}, **{f'u{i}': (f'upperJaw{i}', f'h{i}') for i in range(1, 5)}, tongue=('tongue0', 'jaw'), **arm('{}Arm', 'lower{1}Arm', 'chest'), rx=('Arm1', 'chest'), rxf=('lowerArm1', 'rx'), lx=('Arm0', 'chest'), lxf=('lowerArm0', 'lx')),
 'maniac': dict(R0, body=('lowerBody', 'root'), chest=('upperBody', 'body'), head=('head', 'chest'), gun=('gun', 'rf'), barrel=('barrel', 'gun'), lantern=('lantern', 'lf'), **arm('{}Arm', 'lower{1}Arm', 'chest'), **legs('{}Leg', 'lower{1}Leg')),
 'death_maw': dict(R0, body=('body', 'root'), neck=('head', 'body'), head=('leftHead', 'neck'), jaw=('jaw', 'head'), head2=('rightHead', 'neck'), jaw2=('jaw2', 'head2'), **arm('{}_arm', 'lower{1}Arm', 'body'), **legs('{}_leg2', 'lower{1}2'), rx=('right_leg1', 'root'), rxf=('lowerRight1', 'rx'), lx=('left_leg1', 'root'), lxf=('lowerLeft1', 'lx')),
 'hollowed': dict(R0, body=('body', 'root'), chest=('upperBody', 'body'), neck=('neck0', 'chest'), neck1=('neck1', 'neck'), neck2=('neck2', 'neck1'), head=('head', 'neck2'), **arm('{}Arm', 'middle{1}Arm', 'chest'), rh=('lowerRightArm', 'rf'), lh=('lowerLeftArm', 'lf'), **legs('{}Leg', 'lower{1}Leg')),
 'forsaken': dict(R0, body=('Body0', 'root'), neck=('neck', 'body'), head=('head0', 'neck'), jaw=('lowerJaw0', 'head'), head2=('head1', 'neck'), jaw2=('lowerJaw1', 'head2'), tail=('Body1', 'root'), tail1=('tail0', 'tail'), tail2=('tail1', 'tail1'), tail3=('tail2', 'tail2'), **arm('{}_arm', 'lower{1}Arm', 'body')),
 'wood_shade': dict(R0, body=('Body', 'root'), head=('BodyUpper', 'body'), horn_r=('RightAntler', 'head'), horn_l=('LeftAntler', 'head'), **arm('{1}Arm', '{1}ArmLower', 'body'), rh=('RightHand', 'rf'), lh=('LeftHand', 'lf'), rl=('RightLeg', 'root'), ll=('LeftLeg', 'root')),
})
def lurker(g):
    """足元の闇(別の場面の小道具)と冬の帽子を外し、腕を肘で曲げられるようにする。"""
    m = g['minecraft:geometry'][0]; out = {'void_gateway', 'bone2', 'winter_hat', 'head_r2', 'head_r3', 'head_r4', 'bone', 'bone3'}; b = m['bones'] = [x for x in m['bones'] if x['name'] not in out]
    for s, x, low in (('left', 7.4, ('left_arm_r1', 'left_arm_r2')), ('right', -7.4, ('right_arm_r1', 'right_arm_r2'))):
        i = next(i for i, y in enumerate(b) if y['name'] == s + '_arm'); b.insert(i + 1, dict(name=s + '_elbow', parent=s + '_arm', pivot=[x, 21.5, -1], cubes=[]))
        for y in b:
            if y['name'] in (*low, s + '_thumb', s + '_fingers'): y['parent'] = s + '_elbow'
    return g
def joints(geo, spec, nest):
    """元の骨の一つ外側に、曲げやすい関節 j_* を差し込む。元の骨と元のモーションはそのまま生きる。"""
    g = geo['minecraft:geometry'][0]; live = {b['name']: b for b in g['bones']}; old = json.loads(json.dumps(live)); new = []
    for j, (src, par, *piv) in spec.items():
        o = old[src] if src else {}; p = o.get('parent'); turned = []; q = p
        while q: turned = ([old[q]] if [abs(v) for v in old[q].get('rotation', ())] == [0, 180, 0] else []) + turned; q = old[q].get('parent')
        at = list(piv[0]) if piv else list(o.get('pivot', (0, 0, 0)))
        for t in ([] if piv else turned):
            assert t['rotation'] == [0, 180, 0], (src, t['name'], t['rotation']); at = [2 * t['pivot'][0] - at[0], at[1], 2 * t['pivot'][2] - at[2]]
        b = {'name': 'j_' + j, 'pivot': at}; last = b['name']
        up = set(); q = p
        while q: up.add(q); q = old[q].get('parent')
        if par: b['parent'] = p if p and not turned and (p in [s[0] for s in spec.values()] or nest and (spec[par][0] in up or par == 'root')) else 'j_' + par   # nest=間に別の骨を挟む時も、元のつながりを飛ばさない
        new.append(b)
        for t in turned: new.append({'name': f"{t['name']}~{j}", 'parent': last, 'pivot': t['pivot'], 'rotation': t['rotation']}); last = new[-1]['name']   # 向きを変えている親は、関節の内側へ写す
        if src: live[src]['parent'] = last
    rooted = [b for b in g['bones'] if not b.get('parent')]
    for b in rooted: b['parent'] = 'j_root'
    g['bones'] = sorted(new + g['bones'], key=lambda b: depth(b, {x['name']: x for x in new + g['bones']})); return geo
def depth(b, m): return 0 if not b.get('parent') else 1 + depth(m[b['parent']], m)
for k, (slug, ns, geo, tex, glow, anims) in SRC.items():
    if not os.path.exists(f'{REF}/{slug}/mod.jar'): print('jarが無いので飛ばす', k); continue
    z = zipfile.ZipFile(f'{REF}/{slug}/mod.jar'); rd = lambda p: z.read(f'assets/{ns}/{p}')
    java = geo.endswith('.class'); jar = f'{REF}/{slug}/mod.jar'
    g = json.dumps((lurker if k == 'midnight_lurker' else lambda x: x)(javamodel.model(jar, geo))).encode() if java else rd(geo + '.geo.json'); put(f'{OUT}/geo/{k}.geo.json', json.dumps(joints(json.loads(g), JOINTS[k], slug in (V[0], L[0], 'creatures-of-petrichor')), separators=(',', ':')).encode() if k in JOINTS else g)
    put(f'{OUT}/textures/entity/{k}.png', rd(tex + '.png'))
    if glow: put(f'{OUT}/textures/entity/{k}_glow.png', rd(glow + '.png'))
    elif k in ('smiler', 'confusing_dweller'):   # 暗がりに目と歯(角のドゥエラーは赤い光も)だけが浮かぶ
        im = Image.open(io.BytesIO(rd(tex + '.png'))).convert('RGBA'); im.putdata([q if q[3] and (min(q[:3]) > 150 or k != 'smiler' and q[0] > 110 and q[0] > 2 * q[1]) else (0, 0, 0, 0) for q in im.get_flattened_data()]); im.save(f'{OUT}/textures/entity/{k}_glow.png')
    merged = {}
    for a in anims: merged.update(javamodel.anims(jar, a) if java else json.loads(rd(a + '.animation.json'))['animations'])
    put(f'{HERE}/mit/{k}.animation.json', json.dumps(merged).encode())
    for ev, names in SND.get(k, {}).items():
        for i, n in enumerate(names): put(f'{OUT}/sounds/{k}/{ev}_{i}.ogg', rd(f'sounds/{n}.ogg'))
    for n in ('LICENSE.txt', 'META-INF/LICENSE.txt'):
        if k in JOINTS and n in z.namelist(): put(f'{HERE}/../licenses/LICENSE_{slug}', z.read(n))
    if k == 'fog_man': put(f'{HERE}/../licenses/LICENSE_TheManFromTheFog', z.read('LICENSE_TheManFromTheFog'))
