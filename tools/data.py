"""sounds.json / 言語 / アイテムモデル / 効果アイコン / GameTest用の空構造物 / 合成音"""
import json, os, gzip, struct, subprocess, wave, tempfile
import numpy as np
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__)); RES = os.path.join(HERE, '../src/main/resources'); A = RES + '/assets/friendlyhorror'
def J(p, o): os.makedirs(os.path.dirname(p), exist_ok=True); json.dump(o, open(p, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
# --- 合成音 (自作) ---
SR = 32000; rng = np.random.default_rng(8)
def ogg(name, x):
    x = np.clip(x / max(1e-6, np.abs(x).max()) * .85, -1, 1); p = f'{A}/sounds/{name}.ogg'; os.makedirs(os.path.dirname(p), exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav') as f:
        w = wave.open(f.name, 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x * 32767).astype('<i2').tobytes()); w.close()
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', f.name, '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '4', p], check=True)
T = lambda s: np.arange(int(SR * s)) / SR
def seq(L, hits):
    o = np.zeros(int(SR * L))
    for t, x in hits: i = int(t * SR); n = min(len(x), len(o) - i); o[i:i + n] += x[:n]
    return o
def echo(x, d=.11, k=.35):
    o = np.concatenate([x, np.zeros(int(SR * d * 5))]); n = int(SR * d)
    for i in range(n, len(o)): o[i] += o[i - n] * k
    return o
def po(f=150): t = T(.17); return np.sin(2 * np.pi * (f * t + 26 * (1 - np.exp(-t * 26)) / 6)) * np.exp(-t * 20) * np.minimum(1, t * 400) + .3 * np.sin(2 * np.pi * f * 3.1 * t) * np.exp(-t * 46)
def knock(f=210): t = T(.12); return np.sin(2 * np.pi * f * t) * np.exp(-t * 60) + rng.normal(0, .5, len(t)) * np.exp(-t * 130)
def synth():
    for i, f in enumerate((140, 155)): ogg(f'hachishaku/popopo_{i}', echo(seq(1.6, [(k * .17 + (k % 3) * .02, po(f - k * 2)) for k in range(7)]), .13, .3))
    for i in range(2): ogg(f'teketeke/knock_{i}', echo(seq(1.1, [(k * .125, knock(200 + (k % 2) * 60 + i * 20)) for k in range(8)]), .07, .25))
    t = T(2.2); ogg('kunekune/whine_0', (np.sin(2 * np.pi * np.cumsum(420 + 130 * np.sin(2 * np.pi * 3.1 * t) + 60 * np.sin(2 * np.pi * 7.3 * t)) / SR) + .4 * np.sin(2 * np.pi * np.cumsum(633 + 170 * np.sin(2 * np.pi * 2.3 * t)) / SR)) * np.sin(np.pi * t / 2.2) ** 1.3)
    ogg('verity/hum_0', seq(1.8, [(i * .2, np.sin(2 * np.pi * f * T(.26)) * np.sin(np.pi * T(.26) / .26)) for i, f in enumerate((523, 659, 784, 659, 880, 784, 1047))]))
    t = T(1.5); g = (np.floor(t * 24) * 7919 % 13) / 13; ogg('parallel_stalker/rift_0', (np.sign(np.sin(2 * np.pi * (70 + 260 * g) * t)) * .4 + rng.normal(0, .5, len(t)) * (g > .55)) * np.sin(np.pi * t / 1.5))
def synth2():
    t = T(1.1); st = np.floor(t * 18); ogg('entity_303/glitch_0', np.sign(np.sin(2 * np.pi * (90 + 70 * ((st * 5) % 7)) * t)) * .5 * ((st % 3) > 0) + rng.normal(0, .35, len(t)) * ((st % 5) == 0))
    t = T(1.6); f = 620 + 240 * np.sin(2 * np.pi * 5.3 * t) - 160 * t; ogg('steve_dweller/scream_0', np.tanh(3 * (np.sin(2 * np.pi * np.cumsum(f) / SR) + .7 * np.sin(2 * np.pi * np.cumsum(f * 1.49) / SR) + rng.normal(0, .5, len(t)))) * np.minimum(1, t * 14) * np.minimum(1, (1.6 - t) * 4))
KINDS = ['herobrine', 'entity_303', 'null_entity', 'steve_dweller', 'green_steve', 'giant_alex', 'white_enderman', 'cave_dweller', 'goatman', 'fog_man', 'verity', 'verity_demon', 'parallel_stalker', 'kuchisake', 'teketeke', 'hachishaku', 'kunekune']
V = lambda n, p=1.0, v=1.0: {'name': 'minecraft:' + n, 'type': 'event', 'pitch': p, 'volume': v}
F = lambda n, p=1.0, v=1.0: {'name': 'friendlyhorror:' + n, 'pitch': p, 'volume': v}
def files(k, e): d = f'{A}/sounds/{k}'; return [F(f'{k}/{f[:-4]}') for f in sorted(os.listdir(d)) if f.startswith(e + '_')] if os.path.isdir(d) else []
MAP = {
 'herobrine': dict(ambient=[V('ambient.cave')], omen=[V('entity.elder_guardian.curse', .6, .5)], attack=[V('entity.evoker.prepare_attack', .6)], hurt=[V('entity.player.hurt', .7)], death=[V('entity.player.death', .5)], vanish=[V('entity.enderman.teleport', .5)]),
 'entity_303': dict(ambient=[F('entity_303/glitch_0', .7, .4)], omen=[F('entity_303/glitch_0', .5)], attack=[F('entity_303/glitch_0', 1.3)], hurt=[V('entity.player.hurt', .55)], death=[F('entity_303/glitch_0', .4)], vanish=[F('entity_303/glitch_0', 1.8)]),
 'null_entity': dict(ambient=[V('ambient.cave', .5)], omen=[V('entity.warden.heartbeat', .7)], attack=[V('entity.warden.sonic_charge', .6, .7)], hurt=[V('entity.enderman.hurt', .3, .6)], death=[V('entity.warden.heartbeat', .5)], vanish=[V('block.sculk.spread', .5)]),
 'steve_dweller': dict(ambient=[V('entity.player.breath', .5, .7)], omen=[V('entity.player.breath', .4)], attack=[F('steve_dweller/scream_0')], hurt=[V('entity.player.hurt', .5)], death=[V('entity.player.death', .4)], vanish=[V('block.gravel.break', .5)]),
 'green_steve': dict(ambient=[V('entity.player.breath', .8, .5)], omen=[V('entity.creeper.primed', .5)], attack=[V('entity.creeper.primed', .8)], hurt=[V('entity.player.hurt', .85)], death=[V('entity.creeper.death', .6)], vanish=[V('entity.creeper.primed', 1.5, .5)]),
 'giant_alex': dict(ambient=[V('entity.player.breath', .5, 1)], omen=[V('entity.ravager.step', .5)], attack=[V('entity.ravager.roar', .5)], hurt=[V('entity.player.hurt', .5)], death=[V('entity.ravager.death', .5)], vanish=[V('entity.ravager.step', .5)]),
 'white_enderman': dict(ambient=[V('entity.enderman.ambient', .6, .6)], omen=[V('entity.enderman.stare', .7, .5)], attack=[V('entity.enderman.scream', .7, .8)], hurt=[V('entity.enderman.hurt', 1.3)], death=[V('entity.enderman.death', 1.3)], vanish=[V('entity.enderman.teleport', 1.4)]),
 'verity': dict(ambient=[F('verity/hum_0', 1, .5)], omen=[F('verity/hum_0', .6)], attack=[F('verity/hum_0', 1.3)], hurt=[V('entity.allay.hurt', .8)], death=[V('entity.allay.death', .5)], vanish=[V('entity.allay.item_given', .6)]),
 'verity_demon': dict(ambient=[F('verity/hum_0', .4, .6)], omen=[F('verity/hum_0', .35)], attack=[V('entity.ravager.roar', .6)], hurt=[V('entity.warden.hurt', 1.3)], death=[V('entity.warden.death', 1.3)], vanish=[F('verity/hum_0', .5)]),
 'parallel_stalker': dict(ambient=[F('parallel_stalker/rift_0', .6, .5)], omen=[F('parallel_stalker/rift_0', .5)], attack=[F('parallel_stalker/rift_0', 1.2)], hurt=[V('entity.enderman.hurt', .5)], death=[V('entity.enderman.death', .5)], vanish=[F('parallel_stalker/rift_0', 1.6)]),
 'kuchisake': dict(ambient=[V('entity.witch.ambient', .8, .6)], omen=[V('entity.witch.celebrate', .6)], attack=[V('entity.sheep.shear', .7)], hurt=[V('entity.witch.hurt', 1.1)], death=[V('entity.witch.death', .9)], vanish=[V('entity.witch.celebrate', .8)]),
 'teketeke': dict(ambient=[F(f'teketeke/knock_{i}', 1, .7) for i in (0, 1)], omen=[F(f'teketeke/knock_{i}', .7) for i in (0, 1)], attack=[F(f'teketeke/knock_{i}', 1.3) for i in (0, 1)], hurt=[V('entity.vex.hurt', .6)], death=[V('entity.vex.death', .5)], vanish=[F('teketeke/knock_0', .5)]),
 'hachishaku': dict(ambient=[F(f'hachishaku/popopo_{i}', 1, .8) for i in (0, 1)], omen=[F(f'hachishaku/popopo_{i}', .8) for i in (0, 1)], attack=[F(f'hachishaku/popopo_{i}', 1.15) for i in (0, 1)], hurt=[V('entity.ghast.hurt', .6, .5)], death=[V('entity.ghast.death', .5, .6)], vanish=[F('hachishaku/popopo_0', .6)]),
 'kunekune': dict(ambient=[F('kunekune/whine_0', .8, .5)], omen=[F('kunekune/whine_0', .5)], attack=[F('kunekune/whine_0', 1.3)], hurt=[V('entity.phantom.hurt', 1.4)], death=[V('entity.phantom.death', 1.2)], vanish=[F('kunekune/whine_0', 1.6)]),
}
def sounds():
    out = {}
    for k in KINDS:
        for e in ('ambient', 'omen', 'attack', 'hurt', 'death', 'vanish'):
            s = files(k, e) if k not in MAP else MAP[k][e]
            if not s: s = {'hurt': [V('entity.warden.hurt', .8)], 'death': [V('entity.warden.death', .8)]}[e]
            out[f'{k}.{e}'] = {'subtitle': f'subtitles.friendlyhorror.{k}', 'sounds': s}
    J(A + '/sounds.json', out)
NAMES = {  # key: (ja, en, 登場セリフja, en)
 'herobrine': ('ヘロブライン', 'Herobrine', '……白い目が、おまえの敵を見ている。', '...White eyes are watching your enemy.'),
 'entity_303': ('Entity 303', 'Entity 303', 'entity_303 がゲームに参加しました……敵を消すために。', 'entity_303 joined the game... to delete your enemies.'),
 'null_entity': ('Null', 'Null', '<null> 眠っていい。見張っている。', '<null> sleep. i am watching them.'),
 'steve_dweller': ('スティーブ・ドゥエラー', 'Steve Dweller', '「ウサギのように走れても、巣穴には隠れられない」――敵への言葉だ。', '"You can run like a rabbit, but you can\'t hide." It is talking to your enemy.'),
 'green_steve': ('グリーン・スティーブ', 'Green Steve', '<Green Steve> やあ、兄弟。', '<Green Steve> Hello, brother.'),
 'giant_alex': ('ジャイアント・アレックス', 'Giant Alex', '地面が揺れる。霧の上から、巨大な顔が敵を見下ろしている。', 'The ground shakes. A huge face looks down on your enemies.'),
 'white_enderman': ('ホワイト・エンダーマン', 'White Enderman', '色の反転したエンダーマンが、敵のほうを見つめている。', 'An inverted enderman is staring at your enemy.'),
 'cave_dweller': ('ケイブ・ドゥエラー', 'Cave Dweller', '洞窟の奥から、敵を狙う足音がする。', 'Footsteps from deep in the cave. Not hunting you.'),
 'goatman': ('ゴートマン', 'Goatman', '「タスケテ…」誰かの声真似が森から近づく。', '"Help... me..." A borrowed voice comes closer.'),
 'fog_man': ('霧の男', 'The Man From The Fog', '霧の中に、背の高い影が立っている。', 'A tall shape is standing in the fog.'),
 'verity': ('ベリティ', 'Verity', '「背中ががら空きだよ！ ぼくが手伝ってあげる！」', '"Your back is wide open! Let me help!"'),
 'verity_demon': ('怒ったベリティ', 'Enraged Verity', '「……ぼくの友だちに、なにをしたの？」', '"...What did you do to my friend?"'),
 'parallel_stalker': ('パラレルスタルカー', 'Parallel Stalker', 'おまえを追う者を、さらに追う者がいる。', 'Something is stalking your stalker.'),
 'kuchisake': ('口裂け女', 'Kuchisake-onna', '「ねえ……わたし、きれい？」', '"Tell me... am I pretty?"'),
 'teketeke': ('テケテケ', 'Teke Teke', 'テケテケテケテケ……', 'Teke-teke-teke-teke...'),
 'hachishaku': ('八尺様', 'Hachishaku-sama', '「ぽ、ぽぽ、ぽぽぽ……」', '"Po... popo... popopo..."'),
 'kunekune': ('くねくね', 'Kunekune', '遠くで白いものがくねっている。敵はそれを見てしまった。', 'Something white is writhing. Your enemy looked at it.'),
}
ALT = {'verity': ('おたすけ提灯', 'Helper Lantern'), 'verity_demon': ('怒れる提灯の影', 'Lantern Shadow'), 'parallel_stalker': ('裂け目の追跡者', 'Rift Stalker')}
def lang():
    for i, code in enumerate(('ja_jp', 'en_us')):
        L = {'itemGroup.friendlyhorror': ('味方ホラー', 'Friendly Horror')[i], 'effect.friendlyhorror.terror': ('恐怖', 'Terror')[i], 'effect.friendlyhorror.madness': ('狂気', 'Madness')[i]}
        for k, n in NAMES.items():
            both = n[i] + (' / ' + ALT[k][i] if k in ALT else '')
            L[f'entity.friendlyhorror.{k}'] = n[i]; L[f'subtitles.friendlyhorror.{k}'] = both; L[f'arrive.friendlyhorror.{k}'] = n[2 + i]; L[f'item.friendlyhorror.{k}_spawn_egg'] = both + ('のスポーンエッグ', ' Spawn Egg')[i]
            if k in ALT: L[f'entity.friendlyhorror.{k}.alt'] = ALT[k][i]
        J(f'{A}/lang/{code}.json', L)
def misc():
    for k in KINDS: J(f'{A}/models/item/{k}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})
    J(RES + '/pack.mcmeta', {'pack': {'pack_format': 15, 'description': 'Friendly Horror'}})
    os.makedirs(A + '/textures/mob_effect', exist_ok=True)
    im = Image.new('RGBA', (18, 18)); d = ImageDraw.Draw(im); d.ellipse([1, 1, 16, 16], fill=(38, 20, 48, 255), outline=(120, 70, 140, 255)); d.ellipse([4, 5, 7, 8], fill=(240, 240, 250, 255)); d.ellipse([10, 5, 13, 8], fill=(240, 240, 250, 255)); d.ellipse([6, 10, 11, 15], fill=(4, 0, 8, 255)); im.save(A + '/textures/mob_effect/terror.png')
    im = Image.new('RGBA', (18, 18)); d = ImageDraw.Draw(im); d.ellipse([1, 1, 16, 16], fill=(230, 232, 238, 255)); [d.arc([9 - r, 9 - r, 9 + r, 9 + r], r * 40, r * 40 + 250, fill=(50, 54, 70, 255)) for r in (2, 4, 6)]; im.save(A + '/textures/mob_effect/madness.png')
    # 空の構造物 (GameTest用, 16x8x16, 床だけ石)
    S = lambda s: struct.pack('>H', len(s)) + s.encode()
    tag = lambda t, n, b: bytes([t]) + S(n) + b
    ints = lambda n, v: tag(9, n, bytes([3]) + struct.pack('>i', len(v)) + b''.join(struct.pack('>i', x) for x in v))
    blocks = b''.join(ints('pos', (x, 0, z)) + tag(3, 'state', struct.pack('>i', 0)) + b'\0' for x in range(16) for z in range(16))
    root = tag(3, 'DataVersion', struct.pack('>i', 3465)) + ints('size', (16, 8, 16)) + tag(9, 'palette', bytes([10]) + struct.pack('>i', 1) + tag(8, 'Name', S('minecraft:stone')) + b'\0') + tag(9, 'blocks', bytes([10]) + struct.pack('>i', 256) + blocks) + tag(9, 'entities', bytes([10]) + struct.pack('>i', 0))
    p = RES + '/data/friendlyhorror/structures/arena.nbt'; os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'wb').write(gzip.compress(b'\x0a' + S('') + root + b'\0', mtime=0))
if __name__ == '__main__': synth(); synth2(); sounds(); lang(); misc()
