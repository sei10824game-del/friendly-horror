"""鏡: 怪物ごとの材料(=贈り物)、作り方、贈り物の表、見た目、連携技・なじみ度・設定画面の言葉。"""
import json, os
from PIL import Image, ImageDraw
HERE = os.path.dirname(os.path.abspath(__file__)); RES = HERE + '/../src/main/resources'; A = RES + '/assets/friendlyhorror'; D = RES + '/data/friendlyhorror'
def J(p, o): os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'w', encoding='utf-8').write(json.dumps(o, ensure_ascii=False, indent=1) + '\n')

# その怪物にちなんだ品。鏡の材料になり、なじみになると、同じ物を贈り物に置いていく
STUFF = {
 'herobrine': 'golden_apple soul_torch', 'entity_303': 'tnt redstone_block', 'null_entity': 'barrel ender_eye', 'steve_dweller': 'leather_helmet spider_eye', 'green_steve': 'gunpowder lime_dye',
 'giant_alex': 'carved_pumpkin leather_boots', 'white_enderman': 'ender_pearl white_dye', 'cave_dweller': 'bone deepslate', 'goatman': 'goat_horn rotten_flesh', 'fog_man': 'ghast_tear gray_wool',
 'verity': 'lantern honey_bottle', 'verity_demon': 'soul_lantern fermented_spider_eye', 'parallel_stalker': 'painting clock', 'kuchisake': 'shears red_dye', 'teketeke': 'iron_hoe rail', 'hachishaku': 'hay_block white_wool',
 'kunekune': 'wheat string', 'knell': 'bell leather', 'showman': 'firework_rocket red_wool', 'borrowed_voice': 'note_block bone', 'abaddon': 'chain netherite_scrap', 'doorwalker': 'oak_door tripwire_hook',
 'pale_hound': 'snowball arrow', 'smiler': 'glow_ink_sac black_dye', 'hound': 'leather bone_block', 'skin_stealer': 'iron_sword leather', 'partygoer': 'cake yellow_dye', 'faceling': 'paper clay_ball',
 'clump': 'slime_ball rotten_flesh', 'confusing_dweller': 'pointed_dripstone compass', 'howler': 'goat_horn bone', 'banshee': 'soul_sand white_wool', 'peeker': 'glass_pane ladder',
 'scp_096': 'paper ghast_tear', 'scp_049': 'poisonous_potato book', 'scp_106': 'coal slime_ball', 'scp_939': 'note_block beef', 'hauler': 'hopper blackstone', 'pickett': 'oak_sign porkchop',
 'tangle': 'lightning_rod string', 'true_form': 'iron_block anvil', 'midnight_lurker': 'clock black_dye', 'omineye': 'spider_eye ender_eye', 'obfuscated': 'echo_shard black_wool', 'void_stalker': 'echo_shard crying_obsidian',
 'soul_weaver': 'string soul_lantern', 'masked_hunter': 'bow bone_block', 'false_hydra': 'jukebox bone_block', 'maniac': 'crossbow gunpowder', 'death_maw': 'sand dried_kelp', 'hollowed': 'dead_bush mud', 'forsaken': 'mud prismarine_shard', 'wood_shade': 'dark_oak_sapling stick',
 'rift_evil': 'painting wither_rose', 'rift_goat': 'painting goat_horn', 'rift_goat_evil': 'goat_horn wither_rose', 'rift_maebi': 'painting pink_dye', 'rift_goat_jester': 'goat_horn firework_star', 'rift_jester': 'painting firework_star',
 'rift_quad': 'painting saddle', 'rift_quad_red': 'saddle red_dye', 'rift_red_light': 'redstone_lamp red_dye', 'rift_spotted': 'painting bone_meal', 'rift_just_run': 'painting sugar', 'rift_screamer': 'painting goat_horn note_block', 'rift_hello': 'painting oak_sign',
 'rift_shy_guy': 'painting paper', 'rift_unknown': 'painting name_tag', 'rift_anxiety': 'painting fermented_spider_eye', 'rift_our_fun': 'painting cake', 'rift_tortura': 'painting chain', 'rift_like_life': 'painting poppy', 'rift_light': 'painting glowstone',
 'rift_watcher': 'painting spyglass', 'rift_luster': 'painting quartz', 'rift_horns': 'goat_horn pointed_dripstone', 'rift_climber': 'painting ladder', 'rift_goat_bad': 'goat_horn poisonous_potato', 'rift_real_2': 'painting item_frame', 'rift_boiled_case': 'painting water_bucket book',
 'rift_boiled': 'painting water_bucket', 'rift_creator': 'painting writable_book', 'rift_doctor': 'painting glass_bottle', 'rift_blood': 'painting redstone', 'rift_yellow': 'painting yellow_dye', 'rift_locust': 'painting wheat_seeds', 'rift_star_eye': 'painting ender_eye',
 'rift_blindfolded': 'painting black_wool', 'rift_wrapped': 'painting white_wool', 'rift_boy_bath': 'painting sponge', 'rift_peeker': 'painting glass_pane', 'rift_observed': 'painting observer', 'rift_crack': 'painting flint', 'rift_grin': 'painting bone',
 'virus_narrator': 'map clock', 'virus_chaser': 'map sugar', 'virus_door': 'map oak_door', 'virus_corner': 'map polished_blackstone', 'virus_window': 'map glass_pane', 'virus_behind': 'map compass', 'virus_nopah': 'map nether_wart', 'virus_horned': 'map goat_horn', 'virus_white': 'map bone_block', 'virus_tormentor': 'map feather',
 'virus_darkness': 'map black_dye', 'virus_headless': 'map skeleton_skull', 'virus_skull': 'map bone', 'virus_runner': 'map leather_boots', 'virus_red_mask': 'map red_dye', 'virus_protest_gray': 'map oak_sign', 'virus_protest_skull': 'map spruce_sign', 'virus_protest_horn': 'map birch_sign', 'virus_devourer': 'map beef',
 'virus_yelling': 'map note_block', 'virus_great_horned': 'map goat_horn blackstone', 'virus_poor': 'map spyglass', 'virus_original': 'map glass_bottle', 'virus_luster': 'map glowstone_dust', 'virus_combined': 'map slime_ball', 'virus_cave': 'map pointed_dripstone', 'virus_wounded': 'map string', 'virus_final': 'map lightning_rod', 'virus_tall_one': 'map stick', 'virus_bird': 'map egg',
}
DUO = {
 'two_strangers': ('ふたりの他人', 'Two Strangers'), 'chain_reaction': ('連鎖爆破', 'Chain Reaction'), 'fastball': ('剛速球', 'Fastball'), 'dropped_in_the_dark': ('暗闇への落とし物', 'Dropped in the Dark'), 'antler_vice': ('角の万力', 'Antler Vice'),
 'howl_in_the_fog': ('霧の遠吠え', 'Howl in the Fog'), 'say_cheese': ('はい、チーズ', 'Say Cheese'), 'two_grins': ('ふたつの笑顔', 'Two Grins'), 'which_way': ('どっちがどっち', 'Which Way'), 'am_i_pretty': ('わたし、きれい?', 'Am I Pretty?'),
 'above_and_below': ('上と下', 'Above and Below'), 'field_and_forest': ('田と森', 'Field and Forest'), 'funeral': ('葬列', 'Funeral'), 'pass_the_meat': ('肉のキャッチボール', 'Pass the Meat'), 'held_for_the_foot': ('足が降りるまで', 'Held for the Foot'),
 'disappearing_act': ('消失マジック', 'Disappearing Act'), 'call_and_answer': ('呼び声と返事', 'Call and Answer'), 'harvest': ('魂の刈り入れ', 'Harvest'), 'two_hounds': ('二頭の猟犬', 'Two Hounds'), 'operation': ('皮膚の執刀', 'Operation'), 'many_hands': ('たくさんの手', 'Many Hands'),
 'containment_breach': ('収容違反', 'Containment Breach'), 'eyes_and_teeth': ('目と牙', 'Eyes and Teeth'), 'crossed_claws': ('交わる爪', 'Crossed Claws'), 'seven_mouths': ('七つの口', 'Seven Mouths'), 'feeding_time': ('餌の時間', 'Feeding Time'), 'dead_forest': ('枯れ森', 'Dead Forest'),
 'hide_and_seek': ('かくれんぼ', 'Hide and Seek'), 'no_way_out': ('出口なし', 'No Way Out'), 'never_both': ('両方は見られない', 'Never Both at Once'), 'torn_apart': ('引き裂き合い', 'Torn Apart'), 'dinner_time': ('晩ごはんの時間', 'Dinner Time'), 'monster_fight': ('モンスター・ファイト', 'Monster Fight'),
 'who_took_my_head': ('わたしの首はどこ', 'Who Took My Head'), 'brought_to_the_mask': ('面の前へ', 'Brought to the Mask'), 'protest_march': ('抗議の行進', 'Protest March'), 'on_the_shoulders': ('頭とすね', 'Head and Shins'), 'loudest_of_all': ('一番大きな声', 'Loudest of All'), 'those_who_survived': ('生き残った者たち', 'Those Who Survived'),
 'forgive_me': ('ゆるして', 'Forgive Me'), 'five_heads': ('どこを向いても顔', 'Faces Everywhere'), 'two_nopahs': ('ふたりのノパ', 'Two Nopahs'),
}
WORDS = {
 'duo.friendlyhorror': ('%s と %s ――「%s」', '%s & %s: "%s"'),
 'bond.friendlyhorror.0': ('見知らぬ怪物', 'Stranger'), 'bond.friendlyhorror.1': ('顔見知り', 'Acquaintance'), 'bond.friendlyhorror.2': ('なじみ', 'Familiar'), 'bond.friendlyhorror.3': ('相棒', 'Partner'), 'bond.friendlyhorror.4': ('とりつかれた仲', 'Haunted'),
 'bond.friendlyhorror.show': ('%s ― %s (%s)', '%s - %s (%s)'), 'bond.friendlyhorror.up': ('%sとの仲が深まった……「%s」', 'Your bond with %s has deepened... "%s"'), 'bond.friendlyhorror.gift': ('背後に、何かが置いてある。', 'Something has been left behind you.'), 'bond.friendlyhorror.watch': ('……どこかから、見守られている。', '...Something is watching over you.'),
 'item.friendlyhorror.cracked_mirror': ('割れた鏡', 'Cracked Mirror'), 'item.friendlyhorror.mirror': ('%sの鏡', 'Mirror of %s'), 'item.friendlyhorror.mirror.0': ('使う: 呼び出す(倒れるまで付いて来る)', 'Use: summon (stays with you until it falls)'), 'item.friendlyhorror.mirror.1': ('もう一度使う: そばへ呼び寄せる', 'Use again: call it to your side'), 'item.friendlyhorror.mirror.2': ('しゃがんで使う: 鏡の中へ戻す', 'Sneak + use: send it back into the mirror'),
 'summon.friendlyhorror.come': ('鏡の中から、%sが出て来た。', '%s has stepped out of the mirror.'), 'summon.friendlyhorror.here': ('%sが、そばに居る。', '%s is beside you.'), 'summon.friendlyhorror.away': ('%sは鏡の中へ戻った。', '%s went back into the mirror.'), 'summon.friendlyhorror.dead': ('%sが倒れた。鏡に映らなくなった。', '%s has fallen. The mirror no longer shows it.'),
 'summon.friendlyhorror.wait': ('%sは、まだ鏡に映らない。(あと%s秒)', '%s is not in the mirror yet. (%s s left)'), 'summon.friendlyhorror.full': ('これ以上は連れて歩けない。', 'You cannot keep any more of them.'), 'summon.friendlyhorror.sky': ('%sは大きすぎる。空の開けた場所でなければ呼べない。', '%s is too large. Call it under the open sky.'), 'summon.friendlyhorror.room': ('ここには立てる場所が無い。', 'There is no room to stand here.'),
}
OPTIONS = {  # 名前, 説明
 'title': ('味方ホラーの設定', 'Friendly Horror Settings'), 'kinds': ('種類ごとの出現', 'Which Ones Come'), 'remote': ('灰色の項目は、このサーバーの設定が使われます', 'Greyed-out options are decided by this server'), 'all': ('全員オン', 'All On'), 'none': ('全員オフ', 'All Off'),
 'percent': ('%s%%', '%s%%'), 'seconds': ('%s秒', '%s s'), 'count': ('%s体', '%s'),
 'gore': ('残酷表現', 'Gore'), 'gore.full': ('すべて', 'Full'), 'gore.mild': ('控えめ', 'Mild'), 'gore.off': ('なし', 'Off'), 'gore.tip': ('控えめ: 傷と血は出るが、体はちぎれない。なし: 傷も血も描かない。攻撃の強さは変わらない。', 'Mild: wounds and blood, but no severed limbs. Off: no wounds or blood. Damage is unchanged.'),
 'shake': ('画面の揺れ', 'Screen Shake'), 'shake.tip': ('近くのジャンプスケアや、巨体の一撃で揺れる強さ', 'How hard nearby jumpscares and giant blows shake the view'), 'volume': ('音量', 'Volume'), 'volume.tip': ('味方ホラーが立てる音の大きさ', 'How loud friendly horrors are'),
 'max': ('自然に来る数', 'Visitors at Once'), 'max.tip': ('同時に助けに来る上限。0で来なくなる', 'How many may come on their own at once. 0 = none'), 'summoned': ('呼べる数', 'Summoned at Once'), 'summoned.tip': ('鏡や祭壇で、同時に連れて歩ける数', 'How many you may keep from mirrors and the shrine'),
 'kind': ('同じ者の再来', 'Return Time'), 'kind.tip': ('同じ種類がまた来るまでの時間。なじむほど短くなる', 'Time before the same kind returns. Shorter as your bond grows'), 'summon': ('再召喚の待ち', 'Resummon Time'), 'summon.tip': ('呼んだ者が倒れてから、また呼べるまでの時間。なじむほど短くなる', 'Time before a fallen summon can be called again. Shorter as your bond grows'),
 'stalk': ('付け回しの間隔', 'Stalking Interval'), 'stalk.tip': ('離れた敵を付け回しに来る間隔。-1で来なくなる', 'How often one comes to stalk a distant enemy. -1 = never'), 'leave': ('居残る時間', 'Stay Time'), 'leave.tip': ('敵がいなくなってから立ち去るまでの時間', 'How long they linger after the last enemy'),
 'damage': ('攻撃力', 'Damage'), 'damage.tip': ('味方ホラーの攻撃力', 'Damage dealt by friendly horrors'), 'scares': ('身代わり', 'Take Jumpscares'), 'scares.tip': ('他MODの画面を奪うジャンプスケアを、味方ホラーが代わりに受ける', "Allies take other mods' screen jumpscares for you"),
}
def words(i): return {**{k: v[i] for k, v in WORDS.items()}, **{f'duo.friendlyhorror.{k}': v[i] for k, v in DUO.items()}, **{f'options.friendlyhorror.{k}': v[i] for k, v in OPTIONS.items()}}

def items(kinds):
    assert set(STUFF) == set(kinds), set(STUFF) ^ set(kinds)
    sets = [frozenset(v.split()) for v in STUFF.values()]; assert len(set(sets)) == len(sets), [s for s in sets if sets.count(s) > 1]
    os.makedirs(A + '/textures/item', exist_ok=True)
    im = Image.new('RGBA', (32, 32)); d = ImageDraw.Draw(im); gold = [(92, 62, 22, 255), (176, 132, 52, 255), (232, 196, 104, 255)]
    d.ellipse([3, 0, 28, 31], fill=gold[0]); d.ellipse([4, 1, 27, 30], fill=gold[1]); d.arc([4, 1, 27, 30], 190, 300, fill=gold[2]); d.ellipse([6, 3, 25, 28], fill=gold[0]); d.ellipse([7, 4, 24, 27], fill=(22, 26, 36, 255))
    for y in range(5, 27): # 鏡の面。上ほど青白い
        for x in range(32):
            if im.getpixel((x, y)) == (22, 26, 36, 255): k = (27 - y) / 22; im.putpixel((x, y), (int(70 + 78 * k), int(86 + 88 * k), int(108 + 94 * k), 255))
    [d.point(p, fill=gold[2]) for p in ((15, 0), (16, 0), (3, 15), (3, 16), (28, 15), (28, 16), (15, 31), (16, 31))]
    cr = Image.new('RGBA', (32, 32)); c = ImageDraw.Draw(cr) # 中心から外れた一点から走る、ひび
    for path in (((19, 11), (15, 8), (13, 4)), ((19, 11), (22, 7), (21, 5)), ((19, 11), (23, 14), (24, 17)), ((19, 11), (17, 16), (18, 21), (15, 26)), ((17, 16), (11, 18), (8, 21)), ((15, 8), (10, 11), (7, 12))): c.line(path, fill=(236, 244, 255, 120))
    c.point((19, 11), fill=(255, 255, 255, 230)); cr.save(A + '/textures/item/mirror_crack.png')
    im.save(A + '/textures/item/cracked_mirror.png')
    J(A + '/models/item/cracked_mirror.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'friendlyhorror:item/cracked_mirror', 'layer1': 'friendlyhorror:item/mirror_crack'}})
    t = lambda r, p, s: dict(rotation=r, translation=p, scale=[s] * 3)
    J(A + '/models/item/mirror.json', {'parent': 'minecraft:builtin/entity', 'gui_light': 'front', 'display': {'gui': t([0, 0, 0], [0, 0, 0], 1), 'ground': t([0, 0, 0], [0, 2, 0], .5), 'fixed': t([0, 180, 0], [0, 0, 0], 1), 'thirdperson_righthand': t([0, 0, 0], [0, 3, 1], .55), 'firstperson_righthand': t([0, -8, 4], [-1.5, 3, -1], .42)}})
    J(D + '/recipes/cracked_mirror.json', {'type': 'minecraft:crafting_shaped', 'pattern': ['non', 'ogo', 'non'], 'key': {'n': {'item': 'minecraft:gold_nugget'}, 'o': {'item': 'minecraft:obsidian'}, 'g': {'tag': 'forge:glass/colorless'}}, 'result': {'item': 'friendlyhorror:cracked_mirror'}})
    for k, v in STUFF.items():
        J(A + f'/models/item/{k}_mirror.json', {'parent': 'friendlyhorror:item/mirror'})
        r = {'type': 'minecraft:crafting_shapeless', 'group': 'friendlyhorror_mirror', 'ingredients': [{'item': 'friendlyhorror:cracked_mirror'}] + [{'item': f'minecraft:{x}'} for x in v.split()], 'result': {'item': f'friendlyhorror:{k}_mirror'}}
        J(D + f'/recipes/{k}_mirror.json', {**({'conditions': [{'type': 'forge:mod_loaded', 'modid': 'twixxel'}]} if k.startswith('rift_') else {'conditions': [{'type': 'forge:item_exists', 'item': f'friendlyhorror:{k}_mirror'}]} if k.startswith('virus_') else {}), **r})
        J(D + f'/loot_tables/gifts/{k}.json', {'type': 'minecraft:gift', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'minecraft:{x}'} for x in v.split()]}]})
