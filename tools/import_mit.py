"""再配布できる素材(MIT / CC BY)を元MODのjarから取り込む。 usage: import_mit.py <refdir>  (<refdir>/<modrinth slug>/mod.jar)"""
import sys, os, zipfile, io, json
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
# 音は、作者自身の制作と確かめられたものだけ使う。Backrooms系は YouTube の録音、Grim&Bleak は素材サイトの番号が残っていたので入れない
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
def joints(geo, spec):
    """元の骨の一つ外側に、曲げやすい関節 j_* を差し込む。元の骨と元のモーションはそのまま生きる。"""
    g = geo['minecraft:geometry'][0]; live = {b['name']: b for b in g['bones']}; old = json.loads(json.dumps(live)); new = []
    for j, (src, par, *piv) in spec.items():
        o = old[src] if src else {}; p = o.get('parent'); turned = []; q = p
        while q: turned = ([old[q]] if any(old[q].get('rotation', ())) else []) + turned; q = old[q].get('parent')
        at = list(piv[0]) if piv else list(o.get('pivot', (0, 0, 0)))
        for t in ([] if piv else turned):
            assert t['rotation'] == [0, 180, 0], (src, t['name'], t['rotation']); at = [2 * t['pivot'][0] - at[0], at[1], 2 * t['pivot'][2] - at[2]]
        b = {'name': 'j_' + j, 'pivot': at}; last = b['name']
        if par: b['parent'] = p if p and not turned and p in [s[0] for s in spec.values()] else 'j_' + par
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
    g = rd(geo + '.geo.json'); put(f'{OUT}/geo/{k}.geo.json', json.dumps(joints(json.loads(g), JOINTS[k]), separators=(',', ':')).encode() if k in JOINTS else g)
    put(f'{OUT}/textures/entity/{k}.png', rd(tex + '.png'))
    if glow: put(f'{OUT}/textures/entity/{k}_glow.png', rd(glow + '.png'))
    elif k in ('smiler', 'confusing_dweller'):   # 暗がりに目と歯(角のドゥエラーは赤い光も)だけが浮かぶ
        im = Image.open(io.BytesIO(rd(tex + '.png'))).convert('RGBA'); im.putdata([q if q[3] and (min(q[:3]) > 150 or k != 'smiler' and q[0] > 110 and q[0] > 2 * q[1]) else (0, 0, 0, 0) for q in im.get_flattened_data()]); im.save(f'{OUT}/textures/entity/{k}_glow.png')
    merged = {}
    for a in anims: merged.update(json.loads(rd(a + '.animation.json'))['animations'])
    put(f'{HERE}/mit/{k}.animation.json', json.dumps(merged).encode())
    for ev, names in SND.get(k, {}).items():
        for i, n in enumerate(names): put(f'{OUT}/sounds/{k}/{ev}_{i}.ogg', rd(f'sounds/{n}.ogg'))
    for n in ('LICENSE.txt', 'META-INF/LICENSE.txt'):
        if k in JOINTS and n in z.namelist(): put(f'{HERE}/../licenses/LICENSE_{slug}', z.read(n))
    if k == 'fog_man': put(f'{HERE}/../licenses/LICENSE_TheManFromTheFog', z.read('LICENSE_TheManFromTheFog'))
