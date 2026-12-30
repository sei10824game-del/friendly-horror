"""sounds.json / 言語 / アイテムモデル / 効果アイコン / GameTest用の空構造物 / 合成音"""
import mirror
import json, os, gzip, struct, subprocess, wave, tempfile, random, math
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
def synth3():
    t = T(3.0); bell = sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t * d) for f, a, d in ((98, 1, 1.1), (196, .7, 1.5), (233, .6, 1.9), (294, .5, 2.4), (392, .35, 3.2), (523, .2, 4.5))); ogg('knell/toll_0', bell * np.minimum(1, t * 300) * (1 + .12 * np.sin(2 * np.pi * 3.7 * t)))
    box = lambda f, L=.7: (np.sin(2 * np.pi * f * T(L)) + .4 * np.sin(2 * np.pi * f * 2.76 * T(L)) * np.exp(-T(L) * 14)) * np.exp(-T(L) * 6)
    ogg('showman/musicbox_0', echo(seq(3.0, [(i * .3 + (i > 6) * .12, box(f * (1 - .012 * i))) for i, f in enumerate((784, 988, 1175, 988, 784, 1047, 1245, 1047, 740))]), .17, .3))
    for k, base in enumerate((104, 138)):   # 言葉になりきらない声: 母音の響きを喉の音に掛け、逆回しを混ぜる
        t = T(1.7); ph = np.cumsum(base * (1 + .22 * np.sin(2 * np.pi * 1.7 * t + k) + .05 * np.sin(2 * np.pi * 6.1 * t))) / SR; v = np.zeros(len(t)); i = np.floor(t * 5.5).astype(int) % 5
        for h in range(1, 26): f = h * base; fm = np.array([(700, 1150), (320, 2200), (420, 900), (520, 1800), (350, 780)]); w = sum(np.exp(-((f - fm[i, j]) / 150.) ** 2) for j in (0, 1)); v += np.sin(2 * np.pi * h * ph) * (w + .04)
        ogg(f'borrowed_voice/voice_{k}', echo((v + .5 * v[::-1]) * (.35 + .65 * np.abs(np.sin(np.pi * 5.5 * t))) * np.sin(np.pi * t / 1.7) ** .5, .05, .3))
    t = T(2.0); wing = np.sign(np.sin(2 * np.pi * np.cumsum(148 + 16 * np.sin(2 * np.pi * 2.1 * t)) / SR)) + .8 * np.sign(np.sin(2 * np.pi * np.cumsum(157 + 21 * np.sin(2 * np.pi * 1.3 * t)) / SR)) + .7 * np.sin(2 * np.pi * 49 * t); ogg('abaddon/swarm_0', np.convolve(wing + rng.normal(0, .5, len(t)), np.ones(14) / 14, 'same') * np.sin(np.pi * t / 2) ** .7)
    for k in range(2): ogg(f'doorwalker/knock_{k}', echo(seq(1.5, [(j * (.34 if k == 0 else .16), knock(92 + 14 * (j % 2)) * 1.4) for j in range(3 if k == 0 else 6)]), .19, .4))
def synth4():
    """独自デザイン4体の声。鉄を引きずる音・店先の調子外れの呼び込み・砂嵐・山の軋み。"""
    lp = lambda x, n: np.convolve(x, np.ones(n) / n, 'same')
    iron = lambda f, L=1.6: sum(a * np.sin(2 * np.pi * f * m * T(L)) * np.exp(-T(L) * d) for m, a, d in ((1, 1, 3), (2.41, .6, 4), (3.89, .4, 6), (5.13, .25, 9))) + lp(rng.normal(0, 3, len(T(L))), 40) * np.exp(-T(L) * 16)
    t = T(2.4); ogg('hauler/drag_0', (lp(rng.normal(0, 1, len(t)), 22) * 4 * (.3 + .7 * np.abs(np.sin(np.pi * 1.1 * t)) ** 3) + .35 * np.sin(2 * np.pi * np.cumsum(66 + 14 * np.sin(2 * np.pi * .9 * t) + 6 * np.sin(2 * np.pi * 7 * t)) / SR)) * np.sin(np.pi * t / 2.4) ** .5)
    ogg('hauler/thud_0', echo(seq(2.6, [(0, iron(58)), (1.1, iron(52))]), .23, .4))
    t = T(1.8); f = 96 + 60 * np.sin(np.pi * t / 1.8); ph = np.cumsum(f) / SR; ogg('hauler/bellow_0', echo(np.tanh(2.6 * (np.sin(2 * np.pi * ph) + .6 * np.sin(4.02 * np.pi * ph) + .4 * np.sin(6.1 * np.pi * ph) + lp(rng.normal(0, 1, len(t)), 8))) * np.sin(np.pi * t / 1.8) ** .6, .09, .4))
    reed = lambda f, L: np.tanh(3 * np.sin(2 * np.pi * np.cumsum(f * (1 + .012 * np.sin(2 * np.pi * 6 * T(L)))) / SR)) * np.minimum(1, T(L) * 60) * np.minimum(1, (L - T(L)) * 30) + .12 * rng.normal(0, 1, len(T(L)))
    ogg('pickett/jingle_0', echo(lp(seq(3.0, [(i * .33 + (i == 6) * .2, reed(np.full(len(T(.3)), f * (1 - .018 * i)), .3)) for i, f in enumerate((392, 392, 494, 440, 587, 554, 370))]), 6), .15, .35))
    ogg('pickett/laugh_0', echo(seq(1.7, [(i * .17, reed(np.linspace(330 - 14 * i, 210 - 10 * i, len(T(.13))), .13)) for i in range(8)]), .07, .3)); ogg('pickett/creak_0', echo(seq(1.8, [(.1 * i + .03 * (i % 3), knock(120 + 15 * (i * 5 % 7))) for i in range(12)]), .06, .4))
    t = T(2.0); hum = lambda t: np.sign(np.sin(2 * np.pi * 60 * t)) * .22 + .2 * np.sin(2 * np.pi * 120 * t); ogg('tangle/static_0', rng.normal(0, .5, len(t)) * (.35 + .65 * (np.sin(2 * np.pi * 2.7 * t) * np.sin(2 * np.pi * 1.1 * t) > -.2)) * np.sin(np.pi * t / 2.0) ** .4 + hum(t))
    t = T(1.5); ogg('tangle/tone_0', np.where(np.floor(t * 9) % 4 == 3, rng.normal(0, .6, len(t)), .8 * np.sin(2 * np.pi * 1000 * t)) * np.minimum(1, (1.5 - t) * 8) + hum(t)); t = T(1.3); ogg('tangle/howl_0', np.tanh(4 * np.sin(2 * np.pi * np.cumsum(760 - 330 * t + 240 * np.sign(np.sin(2 * np.pi * 13 * t))) / SR)) * .6 + rng.normal(0, .4, len(t)) * np.minimum(1, t * 3))
    t = T(3.4); g = sum(a * np.sin(2 * np.pi * np.cumsum(f * (1 + .06 * np.sin(2 * np.pi * r * t + f))) / SR) for f, a, r in ((37, 1, .5), (55, .8, .7), (83, .6, .9), (149, .25, 1.7), (311, .1, 2.9))); ogg('true_form/groan_0', echo((g + lp(rng.normal(0, 1, len(t)), 60) * 3) * np.sin(np.pi * t / 3.4) ** .7, .31, .4))
    t = T(2.8); f = 62 + 30 * np.sin(np.pi * t / 2.8) ** 2; ph = np.cumsum(f) / SR; ogg('true_form/horn_0', echo(np.tanh(2.2 * sum(np.sin(2 * np.pi * h * ph + h) / h ** .7 for h in range(1, 9))) * np.sin(np.pi * t / 2.8) ** .4, .37, .45)); ogg('true_form/step_0', echo(iron(34, 1.4) + 2 * np.exp(-T(1.4) * 9) * np.sin(2 * np.pi * 31 * T(1.4)), .27, .45))
KINDS = ['herobrine', 'entity_303', 'null_entity', 'steve_dweller', 'green_steve', 'giant_alex', 'white_enderman', 'cave_dweller', 'goatman', 'fog_man', 'verity', 'verity_demon', 'parallel_stalker', 'kuchisake', 'teketeke', 'hachishaku', 'kunekune', 'knell', 'showman', 'borrowed_voice', 'abaddon', 'doorwalker',
         'pale_hound', 'smiler', 'hound', 'skin_stealer', 'partygoer', 'faceling', 'clump', 'confusing_dweller', 'howler', 'banshee', 'peeker', 'scp_096', 'scp_049', 'scp_106', 'scp_939', 'hauler', 'pickett', 'tangle', 'true_form',
         'midnight_lurker', 'omineye', 'obfuscated', 'void_stalker', 'soul_weaver', 'masked_hunter', 'false_hydra', 'maniac', 'death_maw', 'hollowed', 'forsaken', 'wood_shade']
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
 'knell': dict(ambient=[F('knell/toll_0', .8, .35)], omen=[F('knell/toll_0', .7)], attack=[F('knell/toll_0', 1.25)], hurt=[V('block.copper.hit', .6)], death=[F('knell/toll_0', .45)], vanish=[V('block.bell.resonate', .6)]),
 'showman': dict(ambient=[F('showman/musicbox_0', 1, .5)], omen=[F('showman/musicbox_0', .6)], attack=[V('entity.witch.celebrate', .55), F('showman/musicbox_0', 1.7)], hurt=[V('block.wool.break', .7)], death=[F('showman/musicbox_0', .4)], vanish=[V('block.wool.place', .6)]),
 'borrowed_voice': dict(ambient=[F(f'borrowed_voice/voice_{i}', 1, .6) for i in (0, 1)], omen=[F(f'borrowed_voice/voice_{i}', .7) for i in (0, 1)], attack=[F(f'borrowed_voice/voice_{i}', 1.4) for i in (0, 1)], hurt=[V('block.mud.hit', .6)], death=[F('borrowed_voice/voice_0', .5)], vanish=[V('block.mud.break', .5)]),
 'abaddon': dict(ambient=[F('abaddon/swarm_0', .9, .4)], omen=[F('abaddon/swarm_0', .6)], attack=[F('abaddon/swarm_0', 1.35)], hurt=[V('entity.iron_golem.hurt', .7)], death=[V('entity.warden.death', .7)], vanish=[F('abaddon/swarm_0', .5)]),
 'doorwalker': dict(ambient=[F('doorwalker/knock_0', 1, .7)], omen=[F('doorwalker/knock_0', .8)], attack=[F('doorwalker/knock_1')], hurt=[V('entity.zombie.attack_wooden_door', .8)], death=[V('entity.zombie.break_wooden_door', .6)], vanish=[V('block.wooden_door.close', .5)]),
 # 実在のキャラクター。元MODの音は、作者自身の制作と確かめられた Pale Hound の分だけ同梱し、ほかはバニラの音を組み合わせる
 'smiler': dict(ambient=[V('ambient.cave', .5, .6)], omen=[V('entity.vex.ambient', .4)], attack=[V('entity.phantom.bite', .5), V('entity.vex.charge', .4)], hurt=[V('entity.vex.hurt', .5)], death=[V('entity.vex.death', .4)], vanish=[V('block.candle.extinguish', .5)]),
 'hound': dict(ambient=[V('entity.wolf.pant', .6, .7), V('entity.wolf.growl', .5, .6)], omen=[V('entity.wolf.growl', .5)], attack=[V('entity.wolf.growl', .7), V('entity.zombie.ambient', 1.5)], hurt=[V('entity.wolf.hurt', .6)], death=[V('entity.wolf.death', .5)], vanish=[V('entity.wolf.whine', .5)]),
 'skin_stealer': dict(ambient=[V('entity.villager.ambient', .5, .6), V('entity.villager.no', .45, .6)], omen=[V('entity.villager.ambient', .4)], attack=[V('entity.zombie_villager.ambient', .5)], hurt=[V('entity.husk.hurt', .7)], death=[V('entity.husk.death', .6)], vanish=[V('entity.slime.squish', .5)]),
 'partygoer': dict(ambient=[V('block.note_block.flute', .7, .5), V('entity.witch.celebrate', 1.4, .4)], omen=[V('block.note_block.flute', .5)], attack=[V('entity.witch.celebrate', 1.6)], hurt=[V('entity.slime.hurt', .6)], death=[V('entity.firework_rocket.blast', .5)], vanish=[V('entity.firework_rocket.twinkle', .6)]),
 'faceling': dict(ambient=[V('entity.player.breath', .8, .5)], omen=[V('block.wood.step', .6)], attack=[V('entity.player.attack.strong', .7)], hurt=[V('entity.player.hurt', .8)], death=[V('entity.player.death', .7)], vanish=[V('block.wool.step', .6)]),
 'clump': dict(ambient=[V('entity.slime.squish_small', .4, .6), V('block.sculk_catalyst.step', .5)], omen=[V('entity.slime.squish', .4)], attack=[V('entity.ravager.attack', .6), V('entity.slime.attack', .4)], hurt=[V('entity.slime.hurt', .4)], death=[V('entity.slime.death', .4)], vanish=[V('entity.slime.squish', .3)]),
 'confusing_dweller': dict(ambient=[V('entity.goat.screaming.ambient', .4, .5), V('ambient.cave', .6, .5)], omen=[V('entity.goat.screaming.prepare_ram', .4)], attack=[V('entity.goat.screaming.ram_impact', .4), V('entity.ghast.scream', .5)], hurt=[V('entity.goat.screaming.hurt', .5)], death=[V('entity.goat.screaming.death', .4)], vanish=[V('entity.illusioner.mirror_move', .5)]),
 'howler': dict(ambient=[V('entity.wolf.howl', .5, .4)], omen=[V('entity.wolf.howl', .4)], attack=[V('entity.ravager.roar', .5), V('entity.wolf.howl', .6)], hurt=[V('entity.warden.hurt', .7)], death=[V('entity.warden.death', .7)], vanish=[V('entity.wolf.whine', .4)]),
 'banshee': dict(ambient=[V('entity.ghast.ambient', .8, .5)], omen=[V('entity.ghast.ambient', .6)], attack=[V('entity.ghast.scream', .8), V('entity.ghast.scream', 1.1)], hurt=[V('entity.ghast.hurt', .8)], death=[V('entity.ghast.death', .7)], vanish=[V('particle.soul_escape', .6)]),
 'peeker': dict(ambient=[V('block.wood.step', .4, .5), V('block.bamboo.step', .5, .6)], omen=[V('block.wooden_door.open', .4)], attack=[V('entity.skeleton.hurt', .4)], hurt=[V('entity.skeleton.hurt', .5)], death=[V('entity.skeleton.death', .5)], vanish=[V('block.wood.step', .3)]),
 'scp_096': dict(ambient=[V('entity.ghast.ambient', .9, .4), V('entity.fox.screech', .4, .3)], omen=[V('entity.ghast.ambient', .7)], attack=[V('entity.ghast.scream', .55), V('entity.enderman.scream', .6)], hurt=[V('entity.ghast.hurt', .6)], death=[V('entity.ghast.death', .5)], vanish=[V('entity.ghast.ambient', .5)]),
 'scp_049': dict(ambient=[V('entity.player.breath', .5, .6), V('entity.pillager.ambient', .5, .4)], omen=[V('entity.evoker.ambient', .5)], attack=[V('entity.evoker.prepare_wololo', .5)], hurt=[V('entity.evoker.hurt', .6)], death=[V('entity.evoker.death', .5)], vanish=[V('item.armor.equip_leather', .4)]),
 'scp_106': dict(ambient=[V('entity.villager.ambient', .35, .5), V('block.honey_block.slide', .4, .6)], omen=[V('entity.witch.celebrate', .35)], attack=[V('entity.witch.celebrate', .4), V('block.lava.extinguish', .5)], hurt=[V('entity.zombie.hurt', .5)], death=[V('entity.zombie.death', .4)], vanish=[V('block.sculk.spread', .4)]),
 'scp_939': dict(ambient=[V('entity.villager.no', .7, .5), V('entity.pillager.ambient', .7, .5), V('entity.player.hurt', .7, .4)], omen=[V('entity.villager.hurt', .6)], attack=[V('entity.ravager.attack', .7), V('entity.ravager.roar', 1.2)], hurt=[V('entity.ravager.hurt', 1.2)], death=[V('entity.ravager.death', 1.1)], vanish=[V('entity.villager.ambient', .5)]),
 'hauler': dict(ambient=[F('hauler/drag_0', 1, .7), F('hauler/drag_0', .85, .7)], omen=[F('hauler/thud_0', .9)], attack=[F('hauler/bellow_0'), F('hauler/bellow_0', .88)], hurt=[V('entity.iron_golem.damage', .5)], death=[F('hauler/bellow_0', .6)], vanish=[F('hauler/drag_0', .7)]),
 'pickett': dict(ambient=[F('pickett/jingle_0', 1, .5), F('pickett/creak_0', 1, .7)], omen=[F('pickett/jingle_0', .8)], attack=[F('pickett/laugh_0'), F('pickett/laugh_0', .85)], hurt=[V('entity.zombie.attack_wooden_door', .9, .7)], death=[F('pickett/jingle_0', .5)], vanish=[F('pickett/creak_0', .8)]),
 'tangle': dict(ambient=[F('tangle/static_0', 1, .4), F('tangle/tone_0', .7, .25)], omen=[F('tangle/tone_0', 1, .6)], attack=[F('tangle/howl_0', 1, .8), F('tangle/howl_0', .8, .8)], hurt=[V('block.redstone_torch.burnout', .7)], death=[F('tangle/howl_0', .5)], vanish=[F('tangle/static_0', 1.4, .6)]),
 'true_form': dict(ambient=[F('true_form/groan_0', 1, .9)], omen=[F('true_form/step_0', .9)], attack=[F('true_form/horn_0'), F('true_form/horn_0', .88)], hurt=[V('entity.iron_golem.damage', .4)], death=[F('true_form/horn_0', .6)], vanish=[F('true_form/groan_0', .8)]),
 # 12体とも、元MODの音は作者が確かめられない物を含むので同梱せず、性質に合うバニラの音を組み合わせる
 'midnight_lurker': dict(ambient=[V('entity.warden.heartbeat', .6, .7), V('ambient.cave', .7, .5)], omen=[V('entity.enderman.stare', .4, .6)], attack=[V('entity.enderman.scream', .4, .8), V('entity.warden.roar', 1.5, .6)], hurt=[V('entity.enderman.hurt', .4)], death=[V('entity.enderman.death', .4)], vanish=[V('particle.soul_escape', .4)]),
 'omineye': dict(ambient=[V('entity.elder_guardian.ambient', .5, .6), V('entity.ravager.ambient', .5, .5)], omen=[V('entity.elder_guardian.curse', .5, .4)], attack=[V('entity.ravager.roar', .45), V('entity.warden.roar', .8, .7)], hurt=[V('entity.ravager.hurt', .5)], death=[V('entity.ravager.death', .45)], vanish=[V('entity.warden.dig', .8)]),
 'obfuscated': dict(ambient=[V('block.sculk_sensor.clicking', .5, .7), V('entity.warden.listening', .7, .5)], omen=[V('entity.warden.listening', .5)], attack=[V('entity.ghast.scream', .5, .7), V('entity.vex.charge', .35)], hurt=[V('entity.vex.hurt', .4)], death=[V('entity.vex.death', .35)], vanish=[V('block.sculk.spread', .7)]),
 'void_stalker': dict(ambient=[V('entity.warden.ambient', .7, .5), V('block.sculk_catalyst.bloom', .5, .5)], omen=[V('entity.warden.nearby_close', .7)], attack=[V('entity.warden.roar', 1.2, .8), V('entity.enderman.scream', .35, .7)], hurt=[V('entity.warden.hurt', 1.2)], death=[V('entity.warden.death', 1.1)], vanish=[V('entity.warden.dig', 1.2)]),
 'soul_weaver': dict(ambient=[V('particle.soul_escape', .5), V('entity.skeleton.ambient', .4, .5)], omen=[V('block.bell.resonate', .5, .7)], attack=[V('entity.skeleton_horse.death', .4), V('entity.ghast.scream', .4, .6)], hurt=[V('entity.skeleton_horse.hurt', .5)], death=[V('entity.skeleton_horse.death', .35)], vanish=[V('particle.soul_escape', .4)]),
 'masked_hunter': dict(ambient=[V('block.azalea_leaves.step', .5, .7), V('entity.player.breath', .4, .5)], omen=[V('block.chain.hit', .5, .7)], attack=[V('entity.goat.screaming.prepare_ram', .4), V('entity.ravager.attack', .6)], hurt=[V('entity.goat.screaming.hurt', .4)], death=[V('entity.goat.screaming.death', .35)], vanish=[V('block.azalea_leaves.break', .4)]),
 'false_hydra': dict(ambient=[V('block.note_block.flute', .5, .5), V('entity.allay.ambient_without_item', .5, .6)], omen=[V('block.note_block.flute', .6, .7), V('entity.villager.ambient', .4, .5)], attack=[V('entity.ghast.scream', .4, .8), V('entity.villager.no', .4)], hurt=[V('entity.villager.hurt', .4)], death=[V('entity.villager.death', .35)], vanish=[V('block.rooted_dirt.break', .4)]),
 'maniac': dict(ambient=[V('entity.pillager.ambient', .5, .6), V('block.lantern.hit', .7, .5)], omen=[V('block.lever.click', .5), V('block.lantern.place', .6)], attack=[V('entity.vindicator.celebrate', .5), V('entity.vindicator.ambient', .6)], hurt=[V('entity.vindicator.hurt', .6)], death=[V('entity.vindicator.death', .5)], vanish=[V('block.candle.extinguish', .6)]),
 'death_maw': dict(ambient=[V('entity.hoglin.ambient', .4, .5), V('block.rooted_dirt.step', .5, .7)], omen=[V('block.rooted_dirt.break', .4)], attack=[V('entity.phantom.bite', .35), V('entity.hoglin.angry', .5)], hurt=[V('entity.hoglin.hurt', .5)], death=[V('entity.hoglin.death', .4)], vanish=[V('block.sand.break', .4)]),
 'hollowed': dict(ambient=[V('block.wooden_door.open', .3, .5), V('entity.ghast.ambient', .4, .3)], omen=[V('block.wooden_door.open', .25, .8)], attack=[V('entity.ghast.scream', .35, .8), V('entity.zombie.break_wooden_door', .3, .6)], hurt=[V('entity.zombie.attack_wooden_door', .4, .7)], death=[V('entity.zombie.break_wooden_door', .3)], vanish=[V('block.vine.break', .4)]),
 'forsaken': dict(ambient=[V('entity.ghast.ambient', .6, .4), V('entity.skeleton.ambient', .5, .5)], omen=[V('entity.ghast.ambient', .5, .7)], attack=[V('entity.ghast.scream', .7, .6), V('entity.skeleton.hurt', .4)], hurt=[V('entity.skeleton.hurt', .5)], death=[V('entity.skeleton.death', .4)], vanish=[V('block.gravel.break', .5)]),
 'wood_shade': dict(ambient=[V('block.azalea_leaves.step', .4, .6), V('block.wooden_trapdoor.open', .3, .4)], omen=[V('block.wooden_door.open', .35, .7)], attack=[V('entity.zombie.break_wooden_door', .5, .6), V('entity.ravager.roar', .8, .5)], hurt=[V('block.wood.hit', .4)], death=[V('entity.zombie.break_wooden_door', .4)], vanish=[V('block.rooted_dirt.break', .5)]),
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
RIFT = {  # The Parallel Stalker から借りる怪物。原作の呼び名に合わせる
 'evil': ('イービル・スタルカー', 'Evil Stalker', '赤い顔が、敵の真後ろで笑っている。', 'A red face is smiling right behind your enemy.'),
 'goat': ('ゴート・スタルカー', 'Goat Stalker', '「次はおまえだ」――敵に向けて、山羊の声がした。', '"You are next." The goat was talking to your enemy.'),
 'goat_evil': ('イービル・ゴート', 'Evil Goat', '長い首が、闇の中から伸びてくる。', 'A long neck reaches out of the dark.'),
 'maebi': ('マエビ', 'Maebi', '白と黒の顔が、木の陰から敵をのぞいている。', 'A black and white face peeks at your enemy.'),
 'goat_jester': ('ゴート・ジェスター', 'Goat Jester', '鈴の音がする。踊っているのは敵のほうだ。', 'Bells are ringing. Your enemies will dance.'),
 'jester': ('ジェスター', 'Jester', '雨の中で、道化が笑っている。', 'A jester laughs in the rain.'),
 'quad': ('クアッド・スタルカー', 'Quad Stalker', '四つ足で、二つの顔が走ってくる。', 'Two faces come running on four legs.'),
 'quad_red': ('レッド・クアッド', 'Red Quad Stalker', '炎の色の顔が、敵へ這い寄る。', 'A face the color of fire crawls toward your enemy.'),
 'red_light': ('レッドライト・スタルカー', 'Red Light Stalker', '赤信号。敵は、もう動いてはいけない。', 'Red light. Your enemies must not move.'),
 'spotted': ('スポッテッド・スタルカー', 'Spotted Stalker', '「見つけた」――敵のことだ。', '"Spotted you." It meant your enemy.'),
 'just_run': ('ジャスト・ラン', 'Just Run', '「見るな。ただ走れ」おまえの敵に言っている。', '"Stop looking at me. Just run." It is telling your enemy.'),
 'screamer': ('絶叫する者', 'The Screaming Creature', '敵の耳元で、叫び声が上がる。', 'Something screams into the ear of your enemy.'),
 'hello': ('ハロー', 'HELLO', '「HELLO」長い腕が、敵に手を振っている。', '"HELLO." A long arm waves at your enemy.'),
 'shy_guy': ('シャイガイ', 'The Shy Guy', '敵は、その顔を見てしまった。', 'Your enemy has seen its face.'),
 'unknown': ('アンノウン', 'Unknown', '背広の誰かが、敵のそばに立っている。', 'Someone in a suit is standing next to your enemy.'),
 'anxiety': ('不安', 'Anxiety', 'おまえの不安が、赤い姿で敵の前に立った。', 'Your anxiety stands before your enemy, all in red.'),
 'our_fun': ('アワ・ファン', 'Our Fun', '「おまえの苦しみは、我々の楽しみ」敵への挨拶だ。', '"Your suffering is our fun." A greeting for your enemy.'),
 'tortura': ('トルトゥーラ', 'Tortura', '骨の鳴る音がする。まだ、敵の骨ではない。', 'You hear bones crack. Not your enemy\'s. Not yet.'),
 'like_life': ('「人生は好き？」', 'do you like life', '「人生は好き？」敵は答えられない。', '"Do you like life?" Your enemy has no answer.'),
 'light': ('ライト', 'Light', '真っ暗な中に、青白い顔が灯る。', 'A pale face lights up in the dark.'),
 'watcher': ('ウォッチャー', 'The Watcher', '遠くの敵を、もっと遠くから見ている者がいる。', 'Your far enemy is watched from even farther away.'),
 'luster': ('ラスター', 'Luster', '明かりの下で、大きな口が開く。', 'A huge mouth opens under the light.'),
 'horns': ('ホーンズ', 'Horns', '角のある影が、襲撃者たちを数えている。', 'A horned shadow is counting the raiders.'),
 'climber': ('クライマー', 'Climber', '壁を登る音がする。蜘蛛より速い。', 'Something climbs the wall, faster than a spider.'),
 'goat_bad': ('バッド・ゴート', 'Goat Bad', '死者の群れの前に、髑髏の山羊が立つ。', 'A skull-faced goat stands before the dead.'),
 'real_2': ('スタルカー・リアル2', 'Stalker Real 2', '「ねえ」窓の外から、敵を呼ぶ声。', '"Hey." It calls your enemy from outside.'),
 'boiled_case': ('ボイルドマン事件', 'The Boiled Man Case', '記録映像の男が、雨の夜に立っている。', 'The man from the tape stands in the rainy night.'),
 'boiled': ('ボイルド・ワン', 'The Boiled One', '煮えたぎるものが、敵を見つけた。', 'Something boiling has found your enemy.'),
 'creator': ('創造主', 'The Creator', '真っ白な者が、敵を「なかったこと」にしに来た。', 'A pure white figure came to unmake your enemy.'),
 'doctor': ('ドクター・ノーウェア', 'Doctor Nowhere', '往診の時間だ。患者は敵のほうだ。', 'The doctor is in. The patient is your enemy.'),
 'blood': ('血の怪物', 'The Creature of Blood', 'おまえの流した血を、敵が払うことになる。', 'Your enemy will pay for the blood you lost.'),
 'yellow': ('黄色い怪物', 'The Yellow Creature', '昼間なのに、黄色い顔が笑っている。', 'A yellow face is grinning in broad daylight.'),
 'locust': ('ローカスト', 'The Locust', '羽音が空を埋める。敵より数が多い。', 'Buzzing fills the sky, more than your enemies.'),
 'star_eye': ('星の目', 'Star With Eye', '「見てはいけなかったのに」――敵が、だ。', '"You shouldn\'t have seen me." Your enemy did.'),
 'blindfolded': ('目隠しの者', 'The Blindfolded', '「必ず見つける」見えない目が、敵を向いた。', '"I will find you." Its blind face turns to your enemy.'),
 'wrapped': ('包まれた者', 'The Wrapped One', '黒い布が、雪の中で敵を待っている。', 'A black shroud waits for your enemy in the snow.'),
 'boy_bath': ('ボーイ・バス', 'Boy Bath', '水の中から、骨の手が敵の足をつかむ。', 'A bony hand grabs your enemy from the water.'),
 'peeker': ('ピーカー', 'The Peeker', 'おまえが隠れている間、別の誰かが敵をのぞいていた。', 'While you hid, someone else was peeking at your enemy.'),
 'observed': ('観察者', 'The Observer', 'ずっと見ていた。おまえを追う敵のことを。', 'It has been watching the one who hunts you.'),
 'crack': ('ひび割れた顔', 'The Cracked Face', '岩の割れ目に、大きな目が二つ。', 'Two big eyes in a crack in the rock.'),
 'grin': ('大口の笑い顔', 'The Grin', '部屋の隅で、歯だけが笑っている。', 'Teeth are grinning in the corner of the room.'),
}
NAMES.update({
 'knell': ('Long Horse', 'Long Horse', '背後で鐘が鳴った。――振り向くな、もう私が見ている。', 'A bell tolls behind you. Do not turn around. It is already watching for you.'),
 'showman': ('Hatted Guest', 'Hatted Guest', '「さあさあ、開演だ！ 今夜の出し物は……おまえたちだよ」', '"Showtime! Tonight\'s act is... all of YOU."'),
 'borrowed_voice': ('The Mimicer', 'The Mimicer', '敵の声がひとつ多い。', 'There is one voice too many among your enemies.'),
 'abaddon': ('Apollyon', 'Apollyon', '底の抜けた穴から羽音が昇ってくる。王は、おまえの敵を数えている。', 'Wings rise from the bottomless pit. The king is counting your enemies.'),
 'doorwalker': ('The Knocker', 'The Knocker', 'コン、コン、コン。そこに扉は無かったはずだ。', 'Knock. Knock. Knock. There was no door there before.')})
NAMES.update({
 'pale_hound': ('ペイル・ハウンド', 'The Pale Hound', '吹雪の奥で、矢の刺さった背中が起き上がった。', 'In the blizzard, something with arrows in its back stands up.'),
 'smiler': ('スマイラー', 'Smiler', '灯りの届かない所に、目と歯だけが浮かんでいる。敵を見て笑っている。', 'Eyes and teeth float beyond your light. They are smiling at your enemy.'),
 'hound': ('ハウンド', 'Hound', '目をそらすな。――そう言われたのは、敵のほうだ。', 'Do not break eye contact. That was for your enemy.'),
 'skin_stealer': ('スキン・スティーラー', 'Skin-Stealer', '敵の着ているものを、欲しがっている者がいる。中身ごと。', 'Something wants what your enemy is wearing. Skin included.'),
 'partygoer': ('パーティーゴアー', 'Partygoer =)', 'パーティーへようこそ =)  招待客は敵のほうだ =)', 'welcome to the party =)  your enemies are the guests =)'),
 'faceling': ('フェイスリング', 'Faceling', '顔の無い誰かが、村人の列に混ざって歩いてくる。', 'Someone without a face walks in line with the villagers.'),
 'clump': ('クランプ', 'Clump', '狭い隙間の奥から、たくさんの手が敵を探している。', 'Too many hands reach out of the gap, feeling for your enemy.'),
 'confusing_dweller': ('コンフュージング・ドゥエラー', 'The Confusing Dweller', '木々の数が合わない。一本だけ、角が生えている。', 'You miscounted the trees. One of them has horns.'),
 'howler': ('ハウラー', 'Howler', '遠吠えが、遠くの敵の背後から聞こえた。', 'A howl rises, right behind your distant enemies.'),
 'banshee': ('バンシー', 'Banshee', '泣き声がする。今夜死ぬのは、おまえではない。', 'She is weeping. The one who dies tonight is not you.'),
 'peeker': ('ザ・ピーカー', 'The Peeker', '崖の縁に、長い指がかかった。のぞいているのは、敵の後ろだ。', 'Long fingers curl over the ledge, right behind your enemy.'),
 'scp_096': ('SCP-096', 'SCP-096', '遠くから狙った敵が、見てはいけない顔を見てしまった。', 'Your enemy aimed from afar, and saw a face it should not have seen.'),
 'scp_049': ('SCP-049', 'SCP-049', '「悪疫の臭いだ。……案ずるな、治療は敵に施そう」', '"I sense the Pestilence. Fear not. The cure is for them."'),
 'scp_106': ('SCP-106', 'SCP-106', '傷んだ防具のそばの壁が、黒く腐りはじめた。老人が笑っている。', 'The wall near your ruined armor turns black. An old man is smiling.'),
 'scp_939': ('SCP-939', 'SCP-939', '「たすけて」――その声は、敵を呼んでいる。', '"Help me." The voice is calling your enemy.')})
NAMES.update({
 'hauler': ('ザ・ハウラー(巨体)', 'The Hauler', '遠くで、重い何かが這っている。……おまえの敵の方へ、向きを変えた。', 'Far away, something heavy is dragging itself along. It just turned toward your enemy.'),
 'pickett': ('ピケット', 'Pickett', '岩の中から笑い声がする。小さな穴の向こうで、大きな笑顔が敵を探している。', 'Laughter in the rock. Behind a small hole, a big smile is looking for your enemy.'),
 'tangle': ('タングル', 'Tangle', '窓の外に、何かが張り付いている。見ているのは、おまえではない。', 'Something is clinging to the outside of your window. It is not looking at you.'),
 'true_form': ('ザ・ハウラー(真の姿)', 'The Hauler (True Form)', '山だと思っていたものが、立ち上がった。', 'What you took for a mountain just stood up.')})
NAMES.update({
 'midnight_lurker': ('ミッドナイト・ラーカー', 'The Midnight Lurker', '真夜中。松明が一本ずつ消えていく。それは、敵のほうへ近づいている。', 'Midnight. The torches die one by one, each closer to your enemy.'),
 'omineye': ('オミンアイ', 'Omineye', '地面の下で、大きな瞳が開いた。おまえを見ていた者たちを、見返している。', 'A huge eye opens under the ground. It looks back at everyone who was looking at you.'),
 'obfuscated': ('オブフスケイテッド', 'Obfuscated', '息をひそめろ。目の無い者が、敵の足音だけを聞いている。', 'Hold your breath. Something without eyes is listening for footsteps that are not yours.'),
 'void_stalker': ('ストーカー(深淵)', 'Stalker (Deep Void)', '光の無い所で、白い目が二つ開いた。敵の真後ろだ。', 'In the lightless dark, two white eyes open. Right behind your enemy.'),
 'soul_weaver': ('ウィーバー・オブ・ソウルズ', 'Weaver of Souls', '骨の鳴る音に、赤い面が振り向いた。糸を、もう何本か足すつもりだ。', 'A red mask turns toward the rattle of bones. It could use a few more threads.'),
 'masked_hunter': ('マスクド・ハンター', 'Masked Hunter', '火のそばを離れるな。森の方では、狩りが始まっている。', 'Stay by the fire. Out in the trees, the hunt has begun.'),
 'false_hydra': ('フォールス・ハイドラ', 'False Hydra', '♪――誰かが歌っている。敵は、一人減ったことに気づいていない。', '"La, la..." Someone is singing. Your enemies have not noticed that one of them is gone.'),
 'maniac': ('マニアック', 'Maniac', '丸腰のおまえの後ろで、ランタンが灯った。弾を込める音がする。', 'You are unarmed. Behind you a lantern lights up, and someone loads a shotgun.'),
 'death_maw': ('デスズ・モウ', "Death's Maw", '砂が、息をした。敵の足もとだ。', 'The sand just took a breath. It is under your enemy.'),
 'hollowed': ('ホロウド', 'Hollowed', '木が一本、首を曲げてこちらを見た。……いや、おまえの敵を見た。', 'One of the trees bends its neck to look at you. No. At your enemy.'),
 'forsaken': ('フォーセイクン', 'Forsaken', '誰も来ない。見捨てられた者どうし、二つの頭が土から出てきた。', 'No one is coming. So the forsaken one comes instead, two heads first, out of the dirt.'),
 'wood_shade': ('シェイド', 'Shade', '森は、斧の音を覚えている。今日の相手は、おまえではない。', 'The forest remembers every axe. Today it has not come for you.')})
NAMES.update({'rift_' + k: v for k, v in RIFT.items()}); KINDS += ['rift_' + k for k in RIFT]
for k in RIFT: MAP['rift_' + k] = dict(ambient=[V('ambient.cave', .7, .5)], omen=[V('entity.enderman.stare', .5, .5)], attack=[V('entity.enderman.scream', .5)], hurt=[V('entity.enderman.hurt', .5)], death=[V('entity.enderman.death', .5)], vanish=[V('entity.enderman.teleport', .4, .6)])  # 叫び声は元MODの音を鳴らす (FriendlyHorror.sound)
VIRUS = {  # 統合版アドオン Stalker Virus Nopah から借りる怪物。元で「???」の者は、アドオン内部の呼び名から付けた
 'narrator': ('ナレーター', 'The Narrator', '「いち、に、さん……」誰かが数えている。隠れているのは、もうおまえではない。', '"One, two, three..." Someone is counting. You are not the one who should be hiding.'),
 'chaser': ('チェイサー', 'Chaser', '走れ。通路いっぱいの笑った顔が、おまえの後ろの者を追い始めた。', 'Run. A grinning face as wide as the hallway has started to chase what is behind you.'),
 'door': ('ドア・ストーカー', 'Door Stalker', 'コン、コン、コン。敵の立っている側から、扉が叩かれた。', 'Knock, knock, knock. It is knocking from the side your enemy is standing on.'),
 'corner': ('コーナー・ウォッチャー', 'Corner Watcher', '角の向こうから、長い指が五本、壁を掴んだ。', 'Around the corner, five long fingers take hold of the wall.'),
 'window': ('ウィンドウ・ストーカー', 'Window Stalker', '窓を見るな。今夜そこに居る者は、おまえの敵を見ている。', "Don't look at the window. What stands there tonight is watching your enemy."),
 'behind': ('ウイルス・ストーカー', 'Virus Stalker', '後ろを見ろ。……おまえの、ではない。', 'Look behind. No, not behind you.'),
 'nopah': ('ノパ・ウイルス', 'Nopah Virus', '「やめろ」と敵が言った。それは、傷つくほど形を変えていく。', '"Stop," says your enemy. The more it is hurt, the less it looks like itself.'),
 'horned': ('ホーンド・クリーチャー', 'Horned Creature', '一対一の勝負に、角のある首がゆっくりと割り込んできた。', 'One on one, until a horned neck slowly leans into the duel.'),
 'white': ('ホワイト・クリーチャー', 'White Creature', '雪の中で、白い面だけが動いた。前足が、何かの腕を踏んでいる。', 'In the snow only a white face moves. It is standing on what used to be an arm.'),
 'tormentor': ('トーメンター・ウイルス', 'Tormentor Virus', '敵が群れるのを待っていたらしい。腕が一本ずつ、数を数えるように開く。', 'It was waiting for a crowd. Its arms open one by one, as if counting them.'),
 'darkness': ('デーモン・オブ・ダークネス', 'Demon of Darkness', '「誰も、見つけに来てくれなかった」暗がりで、手の中の面が笑った。', '"Nobody ever came to find me." In the dark, the mask in its hand smiles.'),
 'headless': ('ストーカー(首なし)', 'Stalker (Headless)', '骨の鳴る方に、腕を垂らした者が立っている。首が、少しずれている。', 'Something stands by the rattling bones, arms at its sides. Its head is not quite on straight.'),
 'skull': ('スカル・クリーチャー', 'Skull Creature', '敵が見下ろしていると思ったか。その、さらに上に居る。', 'You thought your enemy had the high ground. Something is perched above it.'),
 'runner': ('デーモン(走者)', 'Demon (Runner)', 'おまえに掴みかかった手が、別の手に掴まれた。', 'The hand that reached for you has been grabbed by another.'),
 'red_mask': ('レッド・マスク', 'Red Mask', '夜道に笑い声。鎧を着た者ほど、よく切れるらしい。', 'Laughter on the night road. It says the ones in armor cut best.'),
 'protest_gray': ('抗議するニワトリ(灰色)', 'Gray Protesting Chicken', '看板を持った行列が、昼間からおまえの敵に抗議している。', 'A picket line has formed in broad daylight. It objects to your enemies.'),
 'protest_skull': ('抗議するニワトリ(骸骨)', 'Skull Protesting Chicken', '小さい敵には、小さい者が来た。看板だけは大きい。', 'For small enemies, someone small has come. The sign is large, though.'),
 'protest_horn': ('抗議するニワトリ(角)', 'Horned Protesting Chicken', '空腹のおまえに、鳥が看板を向けた。「食べるなら、あっちだ」', 'You are starving. A bird points its sign away from itself: eat them instead.'),
 'devourer': ('デバウラー', 'Devourer', '血の匂いに、口が先に来た。続きは、それが食べるそうだ。', 'The mouth arrives first, following the blood. It will finish the rest.'),
 'yelling': ('イエリング・クリーチャー', 'Yelling Creature', 'おまえの悲鳴より、ずっと大きな声が返ってきた。', 'Something answers your scream, and it is much, much louder.'),
 'great_horned': ('ホーンド・クリーチャー(巨体)', 'Horned Creature (Colossal)', '開けた空に、角の影が立ち上がる。腕の数を、敵は数えそこねた。', 'Horns rise against the open sky. Your enemies lose count of its arms.'),
 'poor': ('プア・トーメンター', 'Poor Tormentor', '「うしろ!」見張りの声がした。独りだと思っていたのに。', '"Behind you!" calls a lookout. You thought you were alone.'),
 'original': ('オリジナル・ストーカー(生存者)', 'Original Stalker Survive', '最初に生き残った者が、薬を持って来た。毒は、敵の方へ。', 'The first survivor has brought the cure. The poison goes to the other side.'),
 'luster': ('ラスター・フィア', 'Luster Fear', '「ひどいことしないで」震えながら、それでも前に出てきた。', '"Please don\'t hurt me." It is shaking, but it steps in front of you anyway.'),
 'combined': ('デフォームド・マン(融合体)', 'Deformed Man Combined', '三体の敵に、三つの顔。「生きるために、一つになった」', 'Three enemies, three faces. "I combined myself to survive."'),
 'cave': ('ケイブ・ウイルス&ノパ', 'Cave Virus and Nopah', '洞窟の奥で頭が言い争っている。「おれが居なければ、こいつは死んでいた」', 'Heads are arguing deep in the cave. "He would die if it weren\'t for me."'),
 'wounded': ('イエリング・クリーチャー(負傷)', 'Yelling Creature (Wounded)', '壊れかけの鎧の横に、壊れかけの者が並んだ。胸を押さえて、まだ叫べる。', 'Beside your broken armor stands something just as broken. It can still yell.'),
 'final': ('ノパ', 'Nopah', '雷。地面が割れ、王が立ち上がる。「震えろ」――敵に言っている。', 'Thunder. The ground splits and the king rises. "Tremble!" It is not talking to you.'),
 'tall_one': ('トール・ワン', 'Tall One', '名前に「背が高い」と付くその子は、敵のすねの高さに居た。', 'They call it the Tall One. It comes up to your enemy\'s shin.'),
 'bird': ('チキン', 'Chicken', '家畜の群れに、角の巻いた黒い一羽が混じっている。食べられる気は無いらしい。', 'Among the livestock is a black one with curled horns. It does not intend to be eaten.')}
NAMES.update({'virus_' + k: v for k, v in VIRUS.items()}); KINDS += ['virus_' + k for k in VIRUS]
for k in VIRUS: MAP['virus_' + k] = dict(MAP['rift_grin'], **({'ambient': [V('entity.chicken.ambient', .7, .5)], 'hurt': [V('entity.chicken.hurt', .8, .6)], 'death': [V('entity.chicken.death', .8, .5)]} if k in ('protest_gray', 'protest_skull', 'protest_horn', 'bird') else {}))  # 声と前触れはアドオンの音を鳴らす
ALT = {'hauler': ('浚渫獣', 'The Dredger'), 'pickett': ('坑道の看板人形', 'The Mine Mascot'), 'tangle': ('砂嵐', 'Dead Channel'), 'true_form': ('大鉄骸', 'The Iron Carcass'), 'knell': ('弔鐘の獣', 'Knell Beast'), 'showman': ('幕間の主人', 'Master of the Interlude'), 'borrowed_voice': ('借り声', 'The Borrowed Voice'), 'abaddon': ('奈落の王アバドン', 'Abaddon, King of the Pit'), 'doorwalker': ('歩く扉', 'The Walking Door'), 'verity': ('おたすけ提灯', 'Helper Lantern'), 'verity_demon': ('怒れる提灯の影', 'Lantern Shadow'), 'parallel_stalker': ('裂け目の追跡者', 'Rift Stalker')}
def lang():
    for i, code in enumerate(('ja_jp', 'en_us')):
        L = {'itemGroup.friendlyhorror': ('味方ホラー', 'Friendly Horror')[i], 'stalk.friendlyhorror': ('……何かが、遠くから%sを見ている。', '...Something is watching %s from afar.')[i], 'effect.friendlyhorror.terror': ('恐怖', 'Terror')[i], 'effect.friendlyhorror.madness': ('狂気', 'Madness')[i], 'effect.friendlyhorror.bleeding': ('出血', 'Bleeding')[i], 'scare.friendlyhorror': ('%s が、おまえの代わりにジャンプスケアを受けた。', '%s took the jumpscare for you.')[i]}
        for k, n in NAMES.items():
            both = n[i] + (' / ' + ALT[k][i] if k in ALT else '')
            L[f'entity.friendlyhorror.{k}'] = n[i]; L[f'subtitles.friendlyhorror.{k}'] = both; L[f'arrive.friendlyhorror.{k}'] = n[2 + i]; L[f'item.friendlyhorror.{k}_spawn_egg'] = both + ('のスポーンエッグ', ' Spawn Egg')[i]
            if k in ALT: L[f'entity.friendlyhorror.{k}.alt'] = ALT[k][i]
        L.update(mirror.words(i)); J(f'{A}/lang/{code}.json', L)
def misc():
    for k in KINDS: J(f'{A}/models/item/{k}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})
    J(RES + '/pack.mcmeta', {'pack': {'pack_format': 15, 'description': 'Friendly Horror'}})
    os.makedirs(A + '/textures/mob_effect', exist_ok=True)
    im = Image.new('RGBA', (18, 18)); d = ImageDraw.Draw(im); d.ellipse([1, 1, 16, 16], fill=(38, 20, 48, 255), outline=(120, 70, 140, 255)); d.ellipse([4, 5, 7, 8], fill=(240, 240, 250, 255)); d.ellipse([10, 5, 13, 8], fill=(240, 240, 250, 255)); d.ellipse([6, 10, 11, 15], fill=(4, 0, 8, 255)); im.save(A + '/textures/mob_effect/terror.png')
    im = Image.new('RGBA', (18, 18)); d = ImageDraw.Draw(im); d.ellipse([1, 1, 16, 16], fill=(230, 232, 238, 255)); [d.arc([9 - r, 9 - r, 9 + r, 9 + r], r * 40, r * 40 + 250, fill=(50, 54, 70, 255)) for r in (2, 4, 6)]; im.save(A + '/textures/mob_effect/madness.png')
    im = Image.new('RGBA', (18, 18)); d = ImageDraw.Draw(im); d.polygon([(8, 1), (9, 1), (14, 10), (3, 10)], fill=(150, 14, 14, 255)); d.ellipse([3, 6, 14, 16], fill=(150, 14, 14, 255)); d.ellipse([5, 9, 7, 12], fill=(230, 120, 110, 255)); im.save(A + '/textures/mob_effect/bleeding.png')
    gore(); mirror.items(KINDS)
def gore():
    """傷の絵。血は灰色で描いて血の色を後から掛ける。どの敵の展開図でも破綻しないよう、全面に散らす。"""
    os.makedirs(A + '/textures/gore', exist_ok=True); R = random.Random(7)
    for n, (spots, runs) in enumerate(((44, 18), (90, 40), (170, 80))): # 飛び散った血と、垂れた筋。傷が増えるほど濃い
        im = Image.new('RGBA', (64, 64)); p = im.load()
        for _ in range(spots):
            x, y, r = R.randrange(64), R.randrange(64), R.choice((0, 1, 1, 2))
            for a in range(-r, r + 1):
                for b in range(-r, r + 1):
                    if abs(a) + abs(b) <= r + (R.random() < .3): c = R.randrange(170, 256); p[(x + a) % 64, (y + b) % 64] = (c, c, c, 255)
        for _ in range(runs):
            x, y = R.randrange(64), R.randrange(64)
            for b in range(R.randrange(3, 9)): c = 235 - b * 10; p[x, (y + b) % 64] = (c, c, c, 255)
        im.save(A + f'/textures/gore/blood_{n}.png')
    im = Image.new('RGBA', (32, 32)); p = im.load() # 筋の走る生肉。白い筋膜と、暗い割れ目
    for x in range(32):
        w = R.random()
        for y in range(32): k = .75 + .25 * math.sin(y * .7 + x * 2.1) + R.uniform(-.12, .12); p[x, y] = (232, 196, 180, 255) if w > .86 and R.random() < .7 else (74, 8, 10, 255) if w < .14 else (int(min(255, 176 * k)), int(34 * k), int(34 * k), 255)
    im.save(A + '/textures/gore/flesh.png')
    im = Image.new('RGBA', (16, 16)); p = im.load(); [p.__setitem__((x, y), (c, c, c, 255)) for x in range(16) for y in range(16) for c in [R.randrange(226, 256)]]; im.save(A + '/textures/gore/pale.png')
def structure():
    # 空の構造物 (GameTest用, 16x8x16, 床だけ石)
    S = lambda s: struct.pack('>H', len(s)) + s.encode()
    tag = lambda t, n, b: bytes([t]) + S(n) + b
    ints = lambda n, v: tag(9, n, bytes([3]) + struct.pack('>i', len(v)) + b''.join(struct.pack('>i', x) for x in v))
    blocks = b''.join(ints('pos', (x, 0, z)) + tag(3, 'state', struct.pack('>i', 0)) + b'\0' for x in range(16) for z in range(16))
    root = tag(3, 'DataVersion', struct.pack('>i', 3465)) + ints('size', (16, 8, 16)) + tag(9, 'palette', bytes([10]) + struct.pack('>i', 1) + tag(8, 'Name', S('minecraft:stone')) + b'\0') + tag(9, 'blocks', bytes([10]) + struct.pack('>i', 256) + blocks) + tag(9, 'entities', bytes([10]) + struct.pack('>i', 0))
    p = RES + '/data/friendlyhorror/structures/arena.nbt'; os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'wb').write(gzip.compress(b'\x0a' + S('') + root + b'\0', mtime=0))
if __name__ == '__main__': synth(); synth2(); synth3(); synth4(); sounds(); lang(); misc(); structure()
