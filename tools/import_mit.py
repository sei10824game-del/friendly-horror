"""MITライセンスの素材を元MODのjarから取り込む。 usage: import_mit.py <refdir>  (<refdir>/<modrinth slug>/mod.jar)"""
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
for k, (slug, ns, geo, tex, glow, anims) in SRC.items():
    z = zipfile.ZipFile(f'{REF}/{slug}/mod.jar'); rd = lambda p: z.read(f'assets/{ns}/{p}')
    put(f'{OUT}/geo/{k}.geo.json', rd(geo + '.geo.json'))
    put(f'{OUT}/textures/entity/{k}.png', rd(tex + '.png'))
    put(f'{OUT}/textures/entity/{k}_glow.png', rd(glow + '.png'))
    merged = {}
    for a in anims: merged.update(json.loads(rd(a + '.animation.json'))['animations'])
    put(f'{HERE}/mit/{k}.animation.json', json.dumps(merged).encode())
    for ev, names in SND[k].items():
        for i, n in enumerate(names): put(f'{OUT}/sounds/{k}/{ev}_{i}.ogg', rd(f'sounds/{n}.ogg'))
    if k == 'fog_man': put(f'{HERE}/../licenses/LICENSE_TheManFromTheFog', z.read('LICENSE_TheManFromTheFog'))
