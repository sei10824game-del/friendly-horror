package com.friendlyhorror;

import static com.friendlyhorror.ExtraMoves.WALK;
import static com.friendlyhorror.ExtraMoves.at;
import static com.friendlyhorror.Gore.*;
import static com.friendlyhorror.Moves.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/** キャラごとの残酷な攻撃。つかんで逃がさず、1打ごとに体を壊す。即死はせず、失った部位と出血が敵に残る。 */
final class CruelMoves {
    private CruelMoves() {}
    static final Set<String> IDS = new HashSet<>();
    /** 打撃ごとの傷。最初の1打はつかむだけなので含めない。null=切り傷だけ。 */
    private static Gore[] g(Gore... g) { return g; }

    private static Attack cruel(String id, int len, int[] hits, int from, double fwd, double up, boolean floor, double dmg, double last, Gore[] cut, ParticleOptions p, SoundEvent snd, float pitch, Attack.Act more) {
        if (cut.length != hits.length - 1) throw new IllegalArgumentException(id + ": 傷の数が打撃と合わない");
        IDS.add(id); ExtraMoves.BINDS.add(id);
        return ExtraMoves.a(id, len, hits, 0, from == WALK ? 3.2 : 13, 210, 4, (s, t, i) -> {
            boolean end = i == hits.length - 1; sfx(s, snd, pitch + i * .06f);
            if (i == 0) {
                if (from != WALK) teleport(s, around(t, 1, from), t);
                seize(s, t, hits[hits.length - 1] - hits[0] + 6, fwd, up, floor); hit(s, t, 1, 0);
            } else {
                Gore c = cut[i - 1] == null ? CUT : cut[i - 1]; if (s.held() == t || !light(t)) wound(s, t, c);
                hit(s, t, end ? last : dmg, 0); if (p != null) fx(s, p, t.position().add(0, t.getBbHeight() * .5, 0), 6, .35);
                if (t.isDeadOrDying() && c.sharp() && light(t)) { s.gore(t, HEAD); blood(s, t, 40); }
            }
            more.run(s, t, i);
            if (end) { for (LivingEntity e : foes(s, t.position(), 7)) if (e != t) terror(s, e, 60); s.later(5, () -> { if (s.held() == t) s.release(); }); } // 見ていた敵は青ざめる
        });
    }
    private static final Attack.Act NONE = (s, t, i) -> {};
    private static Attack.Act feed(double n) { return (s, t, i) -> { if (i > 0) s.heal((float) n); }; }

    // --- The Parallel Stalker から借りる怪物が、性質に合わせて2つずつ持つ ---
    private static final Attack
        LIMB_TEAR = cruel("limb_tear", 52, at(8, 18, 28, 40), WALK, .9, .3, false, 3, 7, g(ARM_R, null, ARM_L), null, SoundEvents.CROP_BREAK, .5f, NONE),
        SKINNING = cruel("skinning", 54, at(8, 18, 28, 40), WALK, .6, 0, true, 3, 7, g(FLAY, FLAY, FLAY), null, SoundEvents.SHEEP_SHEAR, .4f, NONE),
        GOUGE = cruel("gouge", 46, at(8, 20, 34), 0, .8, .2, false, 4, 8, g(null, EYES), null, SoundEvents.SLIME_SQUISH, .6f, NONE),
        DISEMBOWEL = cruel("disembowel", 50, at(8, 18, 28, 38), WALK, .6, 0, true, 3, 7, g(null, GUT, GUT), null, SoundEvents.SLIME_ATTACK, .4f, NONE),
        FOLD_UP = cruel("fold_up", 50, at(8, 18, 28, 38), 0, .9, .3, false, 3, 8, g(BEND, FOLD, CRUSH), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .5f, NONE),
        WRING_OUT = cruel("wring_out", 50, at(8, 20, 30, 38), WALK, .9, .4, false, 3, 7, g(WRING, null, WRING), null, SoundEvents.HONEY_BLOCK_SLIDE, .5f, (s, t, i) -> { if (i > 0) blood(s, t, 30); }),
        JAW_RIP = cruel("jaw_rip", 46, at(8, 20, 34), WALK, .8, .2, false, 4, 8, g(null, JAW), null, SoundEvents.CROP_BREAK, .4f, NONE),
        NECK_TURN = cruel("neck_turn", 44, at(8, 20, 32), 180, .5, .1, false, 4, 8, g(null, NECK), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .4f, NONE),
        EAT_ALIVE = cruel("eat_alive", 54, at(8, 16, 24, 32, 42), WALK, .6, 0, true, 3, 6, g(null, LEG_L, null, ARM_L), null, SoundEvents.GENERIC_EAT, .5f, feed(1.5)),
        PULL_APART = cruel("pull_apart", 52, at(8, 20, 30, 40), WALK, 1, .6, false, 3, 8, g(STRETCH, null, LEGS), null, SoundEvents.SLIME_BLOCK_PLACE, .4f, NONE),
        BURST_OPEN = cruel("burst_open", 52, at(8, 18, 28, 40), 0, 1, .4, false, 3, 8, g(SWELL, null, BURST), ParticleTypes.POOF, SoundEvents.SLIME_BLOCK_PLACE, .4f, (s, t, i) -> { if (i == 3) sfx(s, SoundEvents.GENERIC_EXPLODE, 1.4f); }),
        DRAIN_DRY = cruel("drain_dry", 50, at(8, 20, 30, 40), WALK, .6, .2, false, 3, 7, g(THIN, null, THIN), ParticleTypes.SOUL, SoundEvents.HONEY_DRINK, .5f, feed(2));

    static List<Attack> of(String id) {
        return switch (id) {
            case "herobrine" -> List.of( // 祭壇に心臓をささげる
                cruel("heart_offering", 56, at(10, 20, 30, 42), 0, 1, .5, false, 3, 8, g(IMPALE, null, GUT), ParticleTypes.SOUL_FIRE_FLAME, SoundEvents.WARDEN_HEARTBEAT, .8f, (s, t, i) -> { if (i == 3) { fx(s, ParticleTypes.SOUL_FIRE_FLAME, ahead(s, .4).add(0, 2.1, 0), 24, .15); sfx(s, SoundEvents.SOUL_ESCAPE, .5f); strip(t); s.heal(4); } }));
            case "entity_303" -> List.of( // 手足を1つずつ「削除」する
                cruel("delete_limbs", 52, at(8, 17, 26, 36), 0, 1.6, .5, false, 3, 7, g(ARM_R, ARM_L, LEG_R), ParticleTypes.ELECTRIC_SPARK, SoundEvents.UI_BUTTON_CLICK.value(), .6f, (s, t, i) -> { if (i > 0) sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f); }));
            case "null_entity" -> List.of( // 中身を抜き、抜け殻にする
                cruel("hollow_shell", 54, at(10, 22, 34, 44), 180, .4, .1, false, 3, 7, g(THIN, EYES, THIN), null, SoundEvents.WARDEN_HEARTBEAT, .5f, (s, t, i) -> { if (i == 3) { strip(t); sfx(s, SoundEvents.SOUL_ESCAPE, .3f); } }));
            case "steve_dweller" -> List.of( // 骨になるまでかじる
                cruel("gnaw_to_the_bone", 50, at(8, 14, 20, 26, 38), WALK, .6, 0, true, 3, 7, g(null, ARM_L, null, LEG_L), null, SoundEvents.GENERIC_EAT, .5f, feed(1.5)));
            case "green_steve" -> List.of( // 口へ火薬を詰め、内側から破裂させる
                cruel("fuse_feeding", 56, at(10, 20, 30, 44), WALK, 1, .3, false, 3, 8, g(JAW, SWELL, BURST), ParticleTypes.SMOKE, SoundEvents.TNT_PRIMED, 1.2f, (s, t, i) -> { if (i == 3) { fx(s, ParticleTypes.EXPLOSION, t.position().add(0, 1, 0), 3, .5); sfx(s, SoundEvents.GENERIC_EXPLODE, 1); for (LivingEntity e : foes(s, t.position(), 3.5)) if (e != t) hit(s, e, 5, .6); } }));
            case "giant_alex" -> List.of( // 虫の足をむしるように、つまんで4本とも抜く
                cruel("pluck_the_limbs", 62, at(10, 20, 30, 40, 50), WALK, 1.45, 3.3, false, 2, 6, g(ARM_L, ARM_R, LEG_L, LEG_R), null, SoundEvents.TURTLE_EGG_CRACK, .6f, NONE));
            case "white_enderman" -> List.of( // 腰から下だけを、よそへ飛ばす
                cruel("half_of_you", 48, at(10, 24, 36), 0, 1, .8, false, 4, 8, g(null, LEGS), ParticleTypes.PORTAL, SoundEvents.ENDERMAN_TELEPORT, .6f, (s, t, i) -> { if (i == 2) fx(s, ParticleTypes.REVERSE_PORTAL, t.position().add(0, .4, 0), 60, .3); }));
            case "cave_dweller" -> List.of( // 腹を掘り進む
                cruel("dig_in_the_belly", 52, at(8, 15, 22, 29, 40), WALK, .5, 0, true, 3, 7, g(null, GUT, null, THROAT), null, SoundEvents.GENERIC_EAT, .4f, feed(1.5)));
            case "goatman" -> List.of( // 角で貫いたまま走り、振り落とす
                cruel("horns_through", 54, at(8, 20, 30, 42), WALK, .9, .9, false, 3, 7, g(IMPALE, null, BEND), null, SoundEvents.GOAT_RAM_IMPACT, .5f, (s, t, i) -> { if (i == 1 || i == 2) { push(s, facing(s).scale(.6)); dust(s, 14); } if (i == 3) fling(s, t, 1, .3); }));
            case "fog_man" -> List.of( // 肺を霧で満たし、溺れさせる
                cruel("lungful_of_fog", 54, at(10, 20, 30, 42), 0, 1, .3, false, 3, 7, g(SWELL, null, THROAT), null, SoundEvents.PLAYER_BREATH, .5f, (s, t, i) -> { blind(t, 40); fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, t.getEyePosition(), 3, .1); }));
            case "verity" -> List.of( // 「直してあげる」と言って、首を回し続ける
                cruel("fix_your_head", 52, at(10, 20, 29, 40), WALK, .9, .1, false, 3, 7, g(NECK, NECK, NECK), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .7f, (s, t, i) -> { if (i == 3) sfx(s, SoundEvents.AMETHYST_BLOCK_CHIME, .5f); }));
            case "verity_demon" -> List.of( // 口の端を引き裂いて、笑わせる
                cruel("wider_smile", 52, at(10, 21, 32, 42), WALK, .9, .4, false, 3, 7, g(JAW, null, JAW), null, SoundEvents.CROP_BREAK, .4f, (s, t, i) -> terror(s, t, 40)));
            case "parallel_stalker" -> List.of( // 紙のように折りたたむ
                cruel("fold_you_flat", 54, at(8, 18, 28, 40), 180, .7, .3, false, 3, 8, g(FOLD, BEND, CRUSH), null, SoundEvents.BONE_BLOCK_BREAK, .5f, (s, t, i) -> sfx(s, SoundEvents.BOOK_PAGE_TURN, .4f)));
            case "kuchisake" -> List.of( // 自分と同じ口にしてから、ハサミで腕を落とす
                cruel("cut_to_match", 54, at(8, 18, 28, 40), WALK, .9, .1, false, 3, 8, g(JAW, ARM_R, JAW), ParticleTypes.CRIT, SoundEvents.SHEEP_SHEAR, .8f, NONE));
            case "teketeke" -> List.of( // 腰から断ち、自分と同じ姿にする
                cruel("same_as_me", 52, at(8, 16, 24, 38), WALK, .6, 0, true, 3, 8, g(null, null, LEGS), ParticleTypes.CRIT, SoundEvents.AXE_STRIP, .5f, (s, t, i) -> { if (i == 3) sfx(s, SoundEvents.ANVIL_LAND, .6f); }));
            case "hachishaku" -> List.of( // 八尺になるまで引き伸ばす
                cruel("eight_feet_tall", 58, at(10, 22, 34, 46), WALK, .9, .3, false, 3, 7, g(STRETCH, STRETCH, BEND), null, SoundEvents.SLIME_BLOCK_PLACE, .4f, (s, t, i) -> { if (i > 0) voice(s); }));
            case "kunekune" -> List.of( // ぞうきんのように絞る
                cruel("wring_you_out", 56, at(10, 22, 34, 46), WALK, .8, .4, false, 3, 7, g(WRING, null, WRING), null, SoundEvents.HONEY_BLOCK_SLIDE, .5f, (s, t, i) -> { if (i > 0) blood(s, t, 34); }));
            case "knell" -> List.of( // 全身の骨を、順に鳴らしながら折る
                cruel("every_bone", 58, at(8, 15, 22, 29, 36, 48), WALK, 1.3, .6, false, 2, 7, g(BEND, null, WRING, null, CRUSH), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .6f, NONE));
            case "hauler" -> List.of( // 木の枝を払うように、手足をもいでいく
                cruel("limbs_like_branches", 66, at(10, 21, 32, 43, 54), WALK, 2, 1, false, 2.5, 7, g(ARM_R, ARM_L, null, LEGS), null, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .6f, NONE));
            case "pickett" -> List.of( // 自分と同じ所から、二つに千切る
                cruel("half_like_me", 60, at(10, 21, 32, 45), WALK, 1.4, .3, false, 3, 8, g(STRETCH, null, LEGS), null, SoundEvents.SLIME_BLOCK_PLACE, .4f, NONE));
            case "tangle" -> List.of( // 四本の線を手足と首に結び、順に引く
                cruel("pulled_tight", 64, at(10, 20, 30, 40, 52), WALK, 1.3, .5, false, 2.5, 7, g(ARM_R, ARM_L, STRETCH, NECK), ParticleTypes.CRIT, SoundEvents.LEASH_KNOT_BREAK, .5f, NONE));
            case "true_form" -> List.of( // 口の上に吊るし、足の方から少しずつ
                cruel("eaten_feet_first", 78, at(16, 29, 41, 53, 65), WALK, 3, 6, false, 2.5, 8, g(LEG_R, LEG_L, null, GUT), null, SoundEvents.GENERIC_EAT, .4f, feed(1.5)));
            case "midnight_lurker" -> List.of( // 自分のように垂れ下がるまで、顎を引き下ろす
                cruel("jaw_like_mine", 60, at(10, 21, 32, 45), WALK, 1.3, .4, false, 3, 8, g(null, JAW, THROAT), null, SoundEvents.CROP_BREAK, .4f, NONE));
            case "omineye" -> List.of( // 腹の口へ押し込み、腰から噛み切る
                cruel("bitten_at_the_waist", 64, at(10, 21, 31, 41, 53), WALK, .9, .4, false, 2.5, 8, g(GUT, null, BEND, LEGS), ParticleTypes.CRIT, SoundEvents.PHANTOM_BITE, .3f, feed(1.5)));
            case "obfuscated" -> List.of( // 声を出したので、声の出る所を引き抜く
                cruel("where_the_sound_comes_from", 58, at(9, 20, 31, 43), 0, 1.3, .6, false, 3, 8, g(null, null, THROAT), ParticleTypes.SQUID_INK, SoundEvents.SCULK_CLICKING, .5f, NONE));
            case "void_stalker" -> List.of( // 鎌の爪で吊るし、魂を収穫する
                cruel("harvest_of_souls", 64, at(10, 21, 32, 43, 54), WALK, 1.8, 1.2, false, 2.5, 7, g(IMPALE, THIN, ARM_L, THIN), ParticleTypes.SCULK_SOUL, SoundEvents.SOUL_ESCAPE, .4f, feed(2)));
            case "soul_weaver" -> List.of( // 体から糸を引き出し、ほどいていく
                cruel("unravelled", 66, at(10, 21, 32, 43, 55), 0, 2.2, .3, false, 2.5, 8, g(null, FLAY, THIN, WRING), ParticleTypes.SOUL, SoundEvents.LEASH_KNOT_BREAK, .4f, NONE));
            case "masked_hunter" -> List.of( // 狩った獲物を、その場でさばく
                cruel("field_dressing", 66, at(10, 21, 32, 43, 55), WALK, 1.6, 0, true, 2.5, 7, g(null, GUT, FLAY, LEG_R), null, SoundEvents.SHEEP_SHEAR, .4f, NONE));
            case "false_hydra" -> List.of( // 五つの頭で、一人を分け合う
                cruel("shared_meal", 68, at(10, 20, 30, 40, 50, 60), WALK, 2.1, .5, false, 2.2, 6, g(ARM_R, ARM_L, LEG_R, LEG_L, GUT), null, SoundEvents.GENERIC_EAT, .3f, feed(1.5)));
            case "maniac" -> List.of( // 膝を撃ち、もう片方も撃ち、弾を込め、顔の前に立つ
                cruel("one_knee_at_a_time", 70, at(10, 22, 36, 58), WALK, 1.3, 0, true, 3.5, 9, g(LEG_R, LEG_L, FACE), ParticleTypes.SMOKE, SoundEvents.FIREWORK_ROCKET_BLAST, .4f, NONE));
            case "death_maw" -> List.of( // 二つの口が、両側から引っ張り合う
                cruel("a_mouth_for_each_half", 60, at(9, 20, 31, 42, 51), WALK, 2, 0, false, 2.5, 7, g(STRETCH, null, GUT, LEGS), null, SoundEvents.PHANTOM_BITE, .3f, feed(1.5)));
            case "hollowed" -> List.of( // 自分と同じように、中を空にする
                cruel("hollow_like_me", 64, at(10, 22, 34, 46, 55), WALK, 1.6, 1.1, false, 2.5, 7, g(EYES, GUT, THIN, THIN), ParticleTypes.SOUL, SoundEvents.SOUL_ESCAPE, .3f, feed(1.5)));
            case "forsaken" -> List.of( // 片方の頭が押さえ、もう片方が首をねじ切る
                cruel("two_heads_are_better", 60, at(9, 20, 31, 44), WALK, 1.5, .3, false, 3, 8, g(null, ARM_L, NECK), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .4f, NONE));
            case "wood_shade" -> List.of( // 枝で貫き、四方へ伸ばして、木にする
                cruel("grown_through", 64, at(10, 21, 32, 43, 54), 0, 1.3, .5, false, 2.5, 7, g(IMPALE, null, STRETCH, ARM_R), ParticleTypes.SPORE_BLOSSOM_AIR, SoundEvents.ROOTED_DIRT_BREAK, .4f, NONE));
            case "showman" -> List.of( // 人体切断の出し物。種も仕掛けも無い
                cruel("sawing_in_half", 62, at(10, 18, 26, 34, 48), 0, 1, .2, false, 2, 8, g(null, null, null, LEGS), ParticleTypes.NOTE, SoundEvents.UI_STONECUTTER_TAKE_RESULT, .6f, (s, t, i) -> { if (i == 4) sfx(s, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1); }));
            case "borrowed_voice" -> List.of( // のどごと声を持ち去る
                cruel("take_your_voice", 48, at(10, 22, 36), 180, .5, .1, false, 4, 8, g(JAW, THROAT), ParticleTypes.SCULK_SOUL, SoundEvents.SLIME_SQUISH, .5f, (s, t, i) -> { if (i == 2) { s.heal(4); s.later(8, () -> voice(s)); } }));
            case "abaddon" -> List.of( // 体内でイナゴをかえし、破って出た群れが周りの敵も食う
                cruel("locusts_within", 60, at(10, 22, 34, 48), WALK, 1.1, .6, false, 3, 7, g(SWELL, null, BURST), ParticleTypes.SMOKE, SoundEvents.SILVERFISH_AMBIENT, .5f, (s, t, i) -> { if (i == 3) { fx(s, ParticleTypes.SMOKE, t.position().add(0, 1, 0), 80, 1.6); for (LivingEntity e : foes(s, t.position(), 5)) if (e != t) { wound(s, e, FLAY); hit(s, e, 4, 0); } } }));
            case "doorwalker" -> List.of( // 扉に手足を挟み、閉める
                cruel("door_on_the_arm", 54, at(10, 20, 30, 42), WALK, .8, .1, false, 3, 8, g(null, ARM_R, LEG_R), ParticleTypes.CRIT, SoundEvents.WOODEN_DOOR_CLOSE, .5f, (s, t, i) -> { if (i > 1) sfx(s, SoundEvents.ANVIL_LAND, .5f); }));
            case "pale_hound" -> List.of( // くわえて振り回し、腕を引きちぎる
                cruel("tug_of_war", 46, at(8, 15, 22, 32), WALK, .9, 0, false, 3, 7, g(null, null, ARM_L), null, SoundEvents.WOLF_GROWL, .6f, (s, t, i) -> { if (i > 0 && i < 3) s.setYRot(s.getYRot() + (i == 1 ? 40 : -80)); if (i == 3) fling(s, t, 1, .25); }));
            case "smiler" -> List.of( // 光る目をもらい、代わりに笑顔を残す
                cruel("light_for_light", 54, at(8, 19, 30, 42), 0, .8, .1, false, 3, 7, g(EYES, null, JAW), null, SoundEvents.SLIME_SQUISH, .5f, (s, t, i) -> { if (i == 1) s.heal(4); }));
            case "hound" -> List.of( // 逃げる脚を食いちぎる
                cruel("hamstring", 44, at(6, 13, 20, 30), WALK, .8, 0, true, 3, 7, g(null, null, LEG_R), null, SoundEvents.WOLF_GROWL, .5f, feed(1.5)));
            case "skin_stealer" -> List.of( // 生きたまま皮をはぎ、着る
                cruel("tailoring", 58, at(10, 20, 30, 44), WALK, .6, .1, false, 3, 7, g(FLAY, FLAY, FLAY), null, SoundEvents.SHEEP_SHEAR, .4f, (s, t, i) -> { if (i == 3) { strip(t); s.heal(6); effect(s, MobEffects.DAMAGE_RESISTANCE, 100, 0); sfx(s, SoundEvents.ARMOR_EQUIP_LEATHER, .6f); } }));
            case "partygoer" -> List.of( // 目隠しの代わりに目を取り、くす玉のように割る
                cruel("pinata", 60, at(8, 16, 24, 32, 46), WALK, 1.1, .5, false, 3, 7, g(EYES, SWELL, null, BURST), ParticleTypes.NOTE, SoundEvents.SLIME_SQUISH, .7f, (s, t, i) -> { if (i == 4) { fx(s, ParticleTypes.FIREWORK, t.position().add(0, 1, 0), 60, .6); sfx(s, SoundEvents.FIREWORK_ROCKET_BLAST, .8f); } }));
            case "faceling" -> List.of( // 顔をぬぐい取り、のっぺらぼうにする
                cruel("wipe_the_face", 54, at(10, 20, 30, 42), 0, .8, .1, false, 2, 7, g(FACE, FACE, FACE), null, SoundEvents.HONEY_BLOCK_SLIDE, .7f, (s, t, i) -> { if (i > 0) slow(t, 40, 4); }));
            case "clump" -> List.of( // もいだ手足を、自分の体に足す
                cruel("add_to_the_pile", 56, at(8, 18, 28, 40), WALK, .6, .4, false, 3, 7, g(ARM_R, LEG_L, ARM_L), null, SoundEvents.SLIME_SQUISH, .4f, feed(3)));
            case "confusing_dweller" -> List.of( // 角に突き刺し、さらしておく
                cruel("hung_on_the_horns", 56, at(8, 20, 32, 44), WALK, .6, 2, false, 3, 7, g(IMPALE, null, GUT), null, SoundEvents.GOAT_HORN_BREAK, .5f, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 8)) if (e != t) terror(s, e, 40); }));
            case "howler" -> List.of( // あばらを開き、中へ吠える
                cruel("open_the_ribs", 58, at(10, 22, 34, 46), WALK, .9, .7, false, 3, 7, g(null, GUT, GUT), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .4f, (s, t, i) -> { if (i == 3) { voice(s); fx(s, ParticleTypes.SONIC_BOOM, t.position().add(0, 1.1, 0), 1, 0); sfx(s, SoundEvents.WOLF_HOWL, .4f); } }));
            case "banshee" -> List.of( // 残りの寿命を飲み干す
                cruel("drink_the_years", 52, at(10, 22, 36), 0, .7, .4, false, 4, 8, g(THIN, THIN), ParticleTypes.SCULK_SOUL, SoundEvents.GHAST_SCREAM, .5f, (s, t, i) -> { if (i > 0) { effect(t, MobEffects.WITHER, 80, 0); s.heal(4); } }));
            case "peeker" -> List.of( // 通れない隙間へ、力ずくで引き込む
                cruel("through_the_crack", 54, at(10, 20, 30, 42), 180, .8, .3, false, 3, 7, g(STRETCH, STRETCH, CRUSH), ParticleTypes.CRIT, SoundEvents.BONE_BLOCK_BREAK, .5f, NONE));
            case "scp_096" -> List.of( // 何も残らなくなるまで、ちぎる
                cruel("until_nothing_is_left", 60, at(6, 14, 22, 30, 38, 50), WALK, .8, .2, false, 2, 6, g(ARM_R, LEG_R, ARM_L, LEG_L, GUT), null, SoundEvents.CROP_BREAK, .5f, (s, t, i) -> { if (i == 0 || i == 5) voice(s); }));
            case "scp_049" -> List.of( // 腕を切り落とす「治療」。患者は、治ったと信じて仲間を襲う
                cruel("amputation", 62, at(10, 18, 26, 34, 50), WALK, .7, 0, true, 2, 6, g(null, null, ARM_L, null), ParticleTypes.CRIT, SoundEvents.AXE_STRIP, .6f, (s, t, i) -> { if (i == 4) { madness(s, t, 200); sfx(s, SoundEvents.ZOMBIE_VILLAGER_CURE, .6f); } }));
            case "scp_106" -> List.of( // 大腿骨を折り、内側から腐らせる
                cruel("rot_from_inside", 56, at(10, 20, 30, 42), WALK, .6, 0, true, 3, 7, g(ROT, LEG_R, ROT), ParticleTypes.SQUID_INK, SoundEvents.BONE_BLOCK_BREAK, .4f, (s, t, i) -> { if (i > 0) effect(t, MobEffects.WITHER, 80, 0); }));
            case "scp_939" -> List.of( // のどに食いつき、首が折れるまで振る
                cruel("shake_by_the_neck", 48, at(6, 13, 20, 27, 36), WALK, .7, .2, false, 3, 7, g(THROAT, null, null, NECK), null, SoundEvents.WOLF_GROWL, .4f, NONE));

            case "rift_evil" -> List.of(NECK_TURN, DISEMBOWEL);
            case "rift_goat" -> List.of(DISEMBOWEL, LIMB_TEAR);
            case "rift_goat_evil" -> List.of(SKINNING, EAT_ALIVE);
            case "rift_maebi" -> List.of(GOUGE, DRAIN_DRY);
            case "rift_goat_jester" -> List.of(BURST_OPEN, PULL_APART);
            case "rift_jester" -> List.of(JAW_RIP, BURST_OPEN);
            case "rift_quad" -> List.of(EAT_ALIVE, LIMB_TEAR);
            case "rift_quad_red" -> List.of(DISEMBOWEL, SKINNING);
            case "rift_red_light" -> List.of(NECK_TURN, GOUGE);
            case "rift_spotted" -> List.of(SKINNING, NECK_TURN);
            case "rift_just_run" -> List.of(LIMB_TEAR, FOLD_UP);
            case "rift_screamer" -> List.of(JAW_RIP, EAT_ALIVE);
            case "rift_hello" -> List.of(JAW_RIP, NECK_TURN);
            case "rift_shy_guy" -> List.of(LIMB_TEAR, GOUGE);
            case "rift_unknown" -> List.of(FOLD_UP, DRAIN_DRY);
            case "rift_anxiety" -> List.of(WRING_OUT, GOUGE);
            case "rift_our_fun" -> List.of(BURST_OPEN, JAW_RIP);
            case "rift_tortura" -> List.of(SKINNING, PULL_APART);
            case "rift_like_life" -> List.of(DRAIN_DRY, SKINNING);
            case "rift_light" -> List.of(GOUGE, DRAIN_DRY);
            case "rift_watcher" -> List.of(GOUGE, NECK_TURN);
            case "rift_luster" -> List.of(EAT_ALIVE, PULL_APART);
            case "rift_horns" -> List.of(DISEMBOWEL, PULL_APART);
            case "rift_climber" -> List.of(LIMB_TEAR, WRING_OUT);
            case "rift_goat_bad" -> List.of(EAT_ALIVE, NECK_TURN);
            case "rift_real_2" -> List.of(FOLD_UP, WRING_OUT);
            case "rift_boiled_case" -> List.of(SKINNING, BURST_OPEN);
            case "rift_boiled" -> List.of(SKINNING, WRING_OUT);
            case "rift_creator" -> List.of(FOLD_UP, PULL_APART);
            case "rift_doctor" -> List.of(DISEMBOWEL, LIMB_TEAR);
            case "rift_blood" -> List.of(DRAIN_DRY, DISEMBOWEL);
            case "rift_yellow" -> List.of(WRING_OUT, JAW_RIP);
            case "rift_locust" -> List.of(BURST_OPEN, EAT_ALIVE);
            case "rift_star_eye" -> List.of(GOUGE, BURST_OPEN);
            case "rift_blindfolded" -> List.of(GOUGE, NECK_TURN);
            case "rift_wrapped" -> List.of(WRING_OUT, FOLD_UP);
            case "rift_boy_bath" -> List.of(DRAIN_DRY, PULL_APART);
            case "rift_peeker" -> List.of(PULL_APART, GOUGE);
            case "rift_observed" -> List.of(FOLD_UP, GOUGE);
            case "rift_crack" -> List.of(FOLD_UP, DISEMBOWEL);
            case "rift_grin" -> List.of(JAW_RIP, EAT_ALIVE);
            default -> List.of();
        };
    }
}
