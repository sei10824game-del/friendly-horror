package com.friendlyhorror;

import static com.friendlyhorror.ExtraMoves.at;
import static com.friendlyhorror.ExtraMoves.from;
import static com.friendlyhorror.ExtraMoves.quake;
import static com.friendlyhorror.Moves.*;
import static com.friendlyhorror.Props.prop;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 連携技。決まった2体が揃うと、同じ時刻表で同時に動く。片方が倒れても、残りは自分の分をやり切る。
 * 専用の相棒が居ない組み合わせでも、片方が敵を捕まえれば、もう片方が反対側から打つ ({@link #assist})。
 */
final class DuoMoves {
    private DuoMoves() {}
    /** da/ga = a の立つ距離と角度(敵の正面が0)。b も同じ。x と y は、それぞれの分の動き。 */
    record Duo(String id, int len, int[] hits, String a, String b, double da, double ga, double db, double gb, Attack.Act x, Attack.Act y) {}
    private static Duo duo(String id, int len, int[] hits, String a, String b, double da, double ga, double db, double gb, Attack.Act x, Attack.Act y) { return new Duo(id, len, hits, a, b, da, ga, db, gb, x, y); }

    /** アドオンに入っている声や音。 */
    private static void say(HorrorAlly s, String id) { s.playSound(Addon.sound(id), 1.2f, 1); }
    private static Vec3 V(double x, double y, double z) { return new Vec3(x, y, z); }
    private static Vec3 mid(LivingEntity e) { return e.position().add(0, e.getBbHeight() * .55, 0); }
    /** 手の届く所まで詰めて打つ。 */
    private static void claw(HorrorAlly s, LivingEntity t, double dmg, double kb) { near(s, t, 1.2); hit(s, t, dmg, kb); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); }
    private static void near(HorrorAlly s, LivingEntity t, double d) { double r = off(s, d); if (s.distanceTo(t) > r + 1.6) teleport(s, t.position().subtract(dir(s, t).scale(r + t.getBbWidth() / 2)), t); }
    /** 相手の体をすり抜けて、反対側へ出る。 */
    private static void across(HorrorAlly s, LivingEntity t, double d) { teleport(s, t.position().add(dir(s, t).scale(d)), t); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 2, .4); }
    private static void trail(HorrorAlly s, Vec3 a, Vec3 b, ParticleOptions p) { for (int k = 0; k <= 14; k++) fx(s, p, a.lerp(b, k / 14.0), 1, .03); }
    private static ParticleOptions bits(Block b) { return new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState()); }
    private static void forget(LivingEntity e) { if (e instanceof Mob m && light(m)) m.setTarget(null); }
    private static void drop(LivingEntity e, double y) { if (light(e)) { e.setDeltaMovement(0, y, 0); e.hurtMarked = true; } }
    /** 真上へ運ぶ。天井があれば、その下まで。 */
    private static void above(LivingEntity t, double y) {
        if (!light(t)) return; double h = y; while (h > 0 && !t.level().noCollision(t, t.getBoundingBox().move(0, h, 0))) h -= .5;
        t.teleportTo(t.getX(), t.getY() + Math.max(0, h), t.getZ()); t.setDeltaMovement(Vec3.ZERO); t.fallDistance = 0;
    }

    static final List<Duo> ALL = List.of(
        duo("duo_two_strangers", 62, at(10, 22, 34, 48), "herobrine", "null_entity", 1.6, 0, 1.6, 180,
            (s, t, i) -> { if (i == 0) { lookAt(t, s); terror(s, t, 50); hit(s, t, 2, 0); } else if (i == 2) { lookAt(t, s); claw(s, t, 4, 0); slow(t, 20, 6); } else if (i == 3) { bolt(t); hit(s, t, 8, 0); t.setSecondsOnFire(3); } },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); sfx(s, SoundEvents.SOUL_ESCAPE, .5f); } else if (i == 1) { lookAt(t, s); blind(t, 40); claw(s, t, 4, 0); } else if (i == 2) strip(t); else { claw(s, t, 7, 0); forget(t); fx(s, ParticleTypes.SQUID_INK, mid(t), 40, .5); } }), // 前にヘロブライン、後ろにNull。振り向くたびに別の白い目があり、最後は雷と無が同時に落ちる
        duo("duo_chain_reaction", 64, at(12, 22, 32, 48), "entity_303", "green_steve", 4, 0, .9, 180,
            (s, t, i) -> { Vec3 p = t.position().add(V(1.5, 0, 0).yRot(i * 2.1f)); if (i < 3) { prop(s, Blocks.TNT, p, V(.9, .9, .9), V(0, 9, 0), 5, 30 - i * 10); slow(t, 14, 5); hit(s, t, 1, 0); sfx(s, SoundEvents.TNT_PRIMED, .8f + i * .2f); } else { fx(s, ParticleTypes.EXPLOSION, t.position().add(0, .8, 0), 5, 1.2); ring(s, t.position(), 3.2, 7, .3); sfx(s, SoundEvents.GENERIC_EXPLODE, .9f); } },
            (s, t, i) -> { if (i == 0) { seize(s, t, 40, .5, 0, false); hit(s, t, 1, 0); sfx(s, SoundEvents.CREEPER_PRIMED, .7f); } else if (i < 3) { hit(s, t, 2, 0); fx(s, ParticleTypes.FLASH, mid(s), 1, 0); } else { s.release(); fx(s, ParticleTypes.EXPLOSION_EMITTER, s.position().add(0, .5, 0), 1, 0); ring(s, s.position(), 3, 7, .7); push(s, dir(t, s).scale(.6)); } }), // 303がTNTを三つ落とし、逃げないようにグリーン・スティーブが後ろから抱き止めて、まとめて爆発する(地形は壊れない)
        duo("duo_fastball", 66, at(14, 26, 36, 52), "giant_alex", "steve_dweller", 7, 0, 5, 20,
            (s, t, i) -> { if (i == 0) { slow(t, 30, 4); hit(s, t, 1, 0); terror(s, t, 40); } else if (i == 1) sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .4f); else if (i == 3) quake(s, t.position(), 3.2, 8, .4); },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); if (s.mate != null) teleport(s, ahead(s.mate, 2.4), t); for (int k = 1; k < 12; k++) { double y = k * .6; s.later(k, () -> { if (s.mate != null) { Vec3 o = ahead(s.mate, 2.5).add(0, y, 0); s.teleportTo(o.x, o.y, o.z); s.setDeltaMovement(Vec3.ZERO); s.fallDistance = 0; } }); } } else if (i == 1) { Vec3 o = s.mate == null ? s.position().add(0, 3, 0) : ahead(s.mate, 2.5).add(0, 7, 0), d = t.position().subtract(o).scale(.1); s.teleportTo(o.x, o.y, o.z); s.setDeltaMovement(d.x * 1.15, d.y + .38, d.z * 1.15); s.hasImpulse = true; voice(s); } else if (i == 2) { near(s, t, .8); hit(s, t, 8, 0); bleed(t, false); terror(s, t, 60); dust(s, 40); } else { hit(s, t, 4, 0); bleed(t, true); push(s, dir(t, s).scale(.7)); } }), // ジャイアント・アレックスがスティーブ・ドゥエラーを拾い上げ、敵へ投げつける。噛みついた所を、上から踏む
        duo("duo_dropped_in_the_dark", 60, at(10, 22, 34, 46), "cave_dweller", "white_enderman", 1.3, 0, .9, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); slow(t, 20, 5); } else if (i == 1) { terror(s, t, 50); sfx(s, SoundEvents.WARDEN_ROAR, 1.6f); } else claw(s, t, i == 2 ? 10 : 5, 0); if (i > 1) bleed(t, i == 2); },
            (s, t, i) -> { if (i == 0) { seize(s, t, 14, .8, 1.6, false); hit(s, t, 2, 0); } else if (i == 1) { s.release(); fx(s, ParticleTypes.PORTAL, mid(t), 50, .6); above(t, 4); drop(t, -.35); hit(s, t, 2, 0); sfx(s, SoundEvents.ENDERMAN_TELEPORT, .6f); } else { t.fallDistance = 0; if (i == 3) claw(s, t, 5, .5); } }), // エンダーマンが敵を抱えて空へ移り、手を放す。落ちてくる真下で、ケイブ・ドゥエラーが爪を上に向けて待つ
        duo("duo_antler_vice", 60, at(10, 22, 34, 46), "goatman", "masked_hunter", 4.5, 0, 4.5, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); terror(s, t, 50); pinned(t, 40); dust(s, 20); s.later(7, () -> push(s, dir(s, t).scale(1))); } else if (i == 3) { claw(s, t, 5, 0); toss(t, .7); } else { claw(s, t, i == 1 ? 6 : 3, 0); bleed(t, i == 2); } },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); dust(s, 20); s.later(7, () -> push(s, dir(s, t).scale(1))); } else { claw(s, t, i == 1 ? 6 : 4, 0); sfx(s, SoundEvents.BONE_BLOCK_BREAK, .5f); } }), // 両側から同時に突進し、角と角の間に敵を挟んで締め上げる
        duo("duo_howl_in_the_fog", 64, at(12, 24, 36, 50), "fog_man", "howler", 1.6, 180, 4, 0,
            (s, t, i) -> { for (int k = 0; k < 3; k++) fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, t.position().add(0, .5, 0), 8, 1.8); if (i == 3) { claw(s, t, 8, 0); blind(t, 60); } else { for (LivingEntity e : foes(s, t.position(), 4)) { slow(e, 30, 3); forget(e); } if (i > 0) claw(s, t, 3, 0); else hit(s, t, 1, 0); } },
            (s, t, i) -> { voice(s); wave(s, 2 + i * 2, ParticleTypes.SCULK_SOUL); for (LivingEntity e : foes(s, s.position(), 12)) { terror(s, e, 60); hit(s, e, i == 3 ? 5 : 1.5, i == 3 ? .5 : 0); } if (i == 3) sfx(s, SoundEvents.WARDEN_SONIC_BOOM, .8f); }), // ハウラーの遠吠えで足のすくんだ敵を、霧の中の手が後ろから裂く
        duo("duo_say_cheese", 58, at(10, 22, 32, 44), "verity", "partygoer", 1.9, 0, .8, 180,
            (s, t, i) -> { lookAt(t, s); if (i == 0) { hit(s, t, 1, 0); effect(t, MobEffects.GLOWING, 60, 0); sfx(s, SoundEvents.UI_BUTTON_CLICK.value(), 1.4f); } else { fx(s, ParticleTypes.FLASH, mid(s).add(facing(s).scale(.4)), 1, 0); sfx(s, SoundEvents.SPYGLASS_USE, 1.4f); for (LivingEntity e : foes(s, t.position(), 4)) { blind(e, 60); hit(s, e, i == 3 ? 6 : 3, 0); } } },
            (s, t, i) -> { if (i == 0) { seize(s, t, 36, .6, 0, false); hit(s, t, 1, 0); sfx(s, SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f); } else if (i < 3) hit(s, t, 2, 0); else { fling(s, t, .5, .3); hit(s, t, 6, 0); fx(s, ParticleTypes.FIREWORK, mid(t), 30, .4); sfx(s, SoundEvents.FIREWORK_ROCKET_BLAST, 1.4f); } }), // パーティーゴアーが敵の肩を抱いて笑わせ、ベリティがカメラのように三度光る
        duo("duo_two_grins", 62, at(10, 20, 30, 46), "verity_demon", "smiler", 1.5, 0, 1, 180,
            (s, t, i) -> { fx(s, ParticleTypes.SQUID_INK, mid(t), 24, .9); if (i == 0) { blind(t, 80); slow(t, 40, 5); } if (i != 1) { claw(s, t, i == 3 ? 7 : 4, 0); if (i == 3) terror(s, t, 60); } },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); sfx(s, SoundEvents.CANDLE_EXTINGUISH, .6f); } else if (i != 2) { claw(s, t, i == 3 ? 7 : 5, 0); bleed(t, i == 3); sfx(s, SoundEvents.PHANTOM_BITE, .6f); } }), // 灯りを消すと、暗がりの前と後ろに笑顔が一つずつ。交互に噛み、最後は同時に閉じる
        duo("duo_which_way", 62, at(10, 20, 30, 44), "parallel_stalker", "confusing_dweller", 2.2, 0, 1.6, 180,
            (s, t, i) -> { if (i < 3) { teleport(s, around(t, 2.2, 100), t); hit(s, t, 2, 0); fx(s, ParticleTypes.PORTAL, mid(t), 30, .5); } else { claw(s, t, 8, 0); weak(t, 100); } },
            (s, t, i) -> { if (i < 3) { if (light(t)) { t.setYRot(t.getYRot() + 137); t.setYHeadRot(t.getYRot()); } teleport(s, around(t, 1.6, 200), t); hit(s, t, 2, 0); forget(t); slow(t, 14, 5); sfx(s, SoundEvents.ILLUSIONER_MIRROR_MOVE, .6f + i * .2f); } else claw(s, t, 7, .6); }), // 敵の向きと2体の居場所が三度入れ替わり、どちらを向いても正面と背中から同時に打たれる
        duo("duo_am_i_pretty", 66, at(12, 24, 38, 52), "kuchisake", "faceling", 1, 180, .9, 0,
            (s, t, i) -> { if (i < 2) { voice(s); hit(s, t, 1, 0); terror(s, t, 60); } else { near(s, t, 1); hit(s, t, i == 2 ? 7 : 6, 0); if (i == 2) wound(s, t, Gore.JAW); else bleed(t, true); sfx(s, SoundEvents.SHEEP_SHEAR, .5f); } },
            (s, t, i) -> { if (i == 0) { seize(s, t, 42, .8, 0, false); hit(s, t, 1, 0); forget(t); } else if (i < 3) { hit(s, t, 2, 0); blind(t, 50); sfx(s, SoundEvents.SOUL_ESCAPE, .5f + i * .1f); } else { fling(s, t, .4, .2); hit(s, t, 4, 0); } }), // 顔の無いフェイスリングに見つめさせておき、後ろから口裂け女が「わたし、きれい?」と尋ねる。答える口は、もう無い
        duo("duo_above_and_below", 58, at(10, 20, 30, 44), "hachishaku", "teketeke", .9, 180, 1.2, 0,
            (s, t, i) -> { if (i == 0) { seize(s, t, 34, .6, .7, false); hit(s, t, 1, 0); voice(s); } else if (i < 3) hit(s, t, 2, 0); else { fling(s, t, .5, .5); hit(s, t, 5, 0); } },
            (s, t, i) -> { near(s, t, 1.2); hit(s, t, i == 0 ? 2 : 5, 0); if (i > 0) bleed(t, i > 1); sfx(s, i == 0 ? SoundEvents.WOOD_HIT : SoundEvents.TRIDENT_HIT, .6f + i * .1f); }), // 八尺様が肩をつかんで吊り上げ、宙に浮いた足をテケテケが鎌で刈る
        duo("duo_field_and_forest", 60, at(12, 22, 32, 46), "kunekune", "wood_shade", 2.4, 0, 2, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); madness(s, t, 40); } else if (i < 3) { claw(s, t, 4, 0); slow(t, 20, 4); } else for (LivingEntity e : foes(s, s.position(), 3.6)) hit(s, e, 7, .5); },
            (s, t, i) -> { if (i == 0) { pinned(t, 36); for (int k = 0; k < 6; k++) prop(s, Blocks.MANGROVE_ROOTS, t.position().add(V(.9, 0, 0).yRot(k * 1.05f)), V(.6, 1.3, .6), V(0, -1.5, 0), 4, 32); hit(s, t, 2, 0); dust(s, 24); } else { fx(s, bits(Blocks.OAK_LEAVES), mid(t), 24, .7); hit(s, t, i == 3 ? 6 : 2, 0); if (i == 3) claw(s, t, 1, 0); } sfx(s, SoundEvents.ROOTS_BREAK, .5f + i * .1f); }), // シェイドの根が足を縫い止め、動けない敵をくねくねが四方から打つ
        duo("duo_funeral", 70, at(12, 26, 40, 56), "knell", "banshee", 3, 0, 1.5, 180,
            (s, t, i) -> { if (i < 3) { sfx(s, SoundEvents.BELL_BLOCK, .5f - i * .08f); wave(s, 3 + i, ParticleTypes.SOUL); for (LivingEntity e : foes(s, t.position(), 7)) { slow(e, 24, 1 + i * 2); weak(e, 120); hit(s, e, 2, 0); } } else { hit(s, t, 7, 0); sfx(s, SoundEvents.BELL_BLOCK, .3f); dust(s, 40); } },
            (s, t, i) -> { if (i < 3) { hit(s, t, 1, 0); terror(s, t, 50); } else { voice(s); for (LivingEntity e : foes(s, t.position(), 7)) { terror(s, e, 80); hit(s, e, e.getHealth() < e.getMaxHealth() * .5f ? 8 : 5, 0); fx(s, ParticleTypes.SOUL, mid(e), 16, .3); } } }), // 弔いの鐘が三度鳴るごとに敵は弱り、四度目にバンシーがその名を泣き叫ぶ
        duo("duo_pass_the_meat", 64, at(12, 24, 36, 50), "hauler", "pickett", 4.6, 0, 4, 180,
            (s, t, i) -> { if (i == 0) { lookAt(t, s); hit(s, t, 5, 0); fling(s, t, 1, .32); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .5f); } else if (i == 2) { hit(s, t, 4, 0); sfx(s, SoundEvents.ANVIL_LAND, .5f); } else if (i == 3) quake(s, t.position(), 3, 6, .3); },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); voice(s); } else if (i == 1) { near(s, t, 1.4); seize(s, t, 11, 1, .6, false); hit(s, t, 5, 0); sfx(s, SoundEvents.GENERIC_EAT, .5f); } else if (i == 2) { fling(s, t, .9, .3); hit(s, t, 2, 0); } else { claw(s, t, 6, 0); bleed(t, true); } }), // ハウラーが敵をはたき飛ばし、待っていたピケットが口で受け止めて、投げ返す
        duo("duo_held_for_the_foot", 70, at(12, 26, 40, 56), "tangle", "true_form", 1.6, 0, 7, 90,
            (s, t, i) -> { if (i == 0) { seize(s, t, 34, 1, 0, true); hit(s, t, 1, 0); } else hit(s, t, 2, 0); fx(s, ParticleTypes.ELECTRIC_SPARK, mid(t), 20, .5); sfx(s, SoundEvents.CHAIN_PLACE, .5f); if (i == 2) s.later(7, () -> { s.release(); push(s, dir(t, s).scale(.7)); }); },
            (s, t, i) -> { if (i < 3) { hit(s, t, 1, 0); terror(s, t, 60); sfx(s, SoundEvents.PISTON_EXTEND, .4f + i * .08f); fx(s, ParticleTypes.SMOKE, t.position().add(0, .1, 0), 20 + i * 14, .6 + i * .3); } else quake(s, t.position(), 3.4, 11, .5); }), // タングルが電線で敵を床へ縛り、影が濃くなっていく。落ちてくるのは、真の姿の足
        duo("duo_disappearing_act", 72, at(12, 26, 40, 56), "showman", "doorwalker", 2.6, 0, .9, 180,
            (s, t, i) -> { if (i < 2) { hit(s, t, 1, 0); fx(s, ParticleTypes.FIREWORK, mid(s), 12, .4); sfx(s, SoundEvents.NOTE_BLOCK_SNARE.value(), .8f + i * .3f); } else if (i == 2) { fx(s, ParticleTypes.FIREWORK, t.position().add(0, 1, 0), 40, .6); sfx(s, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1); hit(s, t, 2, 0); } else { claw(s, t, 8, .5); for (LivingEntity e : foes(s, t.position(), 8)) if (e != t) terror(s, e, 70); } },
            (s, t, i) -> { if (i == 0) { seize(s, t, 16, .4, 0, false); hit(s, t, 1, 0); sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .5f); } else if (i == 1) { s.release(); pinned(t, 18); blind(t, 40); effect(t, MobEffects.INVISIBILITY, 14, 0); hit(s, t, 3, 0); sfx(s, SoundEvents.WOODEN_DOOR_CLOSE, .4f); } else if (i == 2) { t.removeEffect(MobEffects.INVISIBILITY); above(t, 4); drop(t, -.3); hit(s, t, 2, 0); sfx(s, SoundEvents.WOODEN_TRAPDOOR_OPEN, .6f); } else { t.fallDistance = 0; claw(s, t, 5, 0); } }), // 扉の中へ敵が消え、Hatted Guestが杖を鳴らすと、天井から落ちてくる
        duo("duo_call_and_answer", 64, at(10, 22, 34, 48), "borrowed_voice", "obfuscated", 4.5, 0, 1.4, 180,
            (s, t, i) -> { if (i < 3) { from(s, around(t, 3, 90 + i * 110), i == 0 ? SoundEvents.VILLAGER_AMBIENT : i == 1 ? SoundEvents.ZOMBIE_AMBIENT : SoundEvents.PLAYER_HURT, .8f); for (LivingEntity e : foes(s, t.position(), 6)) { hit(s, e, 1, 0); slow(e, 14, 4); forget(e); } } else { claw(s, t, 7, 0); terror(s, t, 60); } },
            (s, t, i) -> { if (i < 3) { teleport(s, around(t, 1.3, 120 + i * 100), t); hit(s, t, 4, 0); } else { claw(s, t, 7, 0); wound(s, t, Gore.THROAT); } sfx(s, SoundEvents.WARDEN_TENDRIL_CLICKS, .8f); }), // 仲間の声で呼び、返事をした敵をオブフスケイテッドの爪が見つける。四度目は、声の出る所を切る
        duo("duo_harvest", 66, at(12, 26, 40, 54), "abaddon", "soul_weaver", 2, 0, 3, 180,
            (s, t, i) -> { if (i == 0) { for (int k = 0; k < 5; k++) prop(s, Blocks.CHAIN, t.position().add(V(1, 0, 0).yRot(k * 1.26f)), V(1, 2.6, 1), V(0, -3, 0), 4, 38); for (LivingEntity e : foes(s, t.position(), 3.5)) { pinned(e, 40); hit(s, e, 2, 0); } sfx(s, SoundEvents.CHAIN_BREAK, .4f); } else { claw(s, t, i == 3 ? 7 : 2, 0); sfx(s, SoundEvents.NETHERITE_BLOCK_HIT, .5f); } },
            (s, t, i) -> { trail(s, mid(t), mid(s), ParticleTypes.SOUL); hit(s, t, i == 0 ? 1 : i == 3 ? 6 : 3, 0); weak(t, 80); if (i > 0) { s.heal(4); if (s.mate != null) s.mate.heal(4); } sfx(s, SoundEvents.SOUL_ESCAPE, .4f + i * .1f); }), // Apollyonの鎖が体を地面に留め、ウィーバーが魂の方だけを糸で巻き取る。奪った命は2体で分ける
        duo("duo_two_hounds", 60, at(10, 20, 30, 44), "pale_hound", "hound", 1, 90, 1, -90,
            (s, t, i) -> { if (i > 0 && i < 3) { hit(s, t, 2, 0); if (light(t)) t.setDeltaMovement(dir(t, s).scale(i == 1 ? .3 : 0)); } else claw(s, t, i == 0 ? 3 : 7, 0); if (i == 3) wound(s, t, Gore.ARM_R); sfx(s, SoundEvents.WOLF_GROWL, .4f); },
            (s, t, i) -> { if (i > 0 && i < 3) { hit(s, t, 2, 0); if (light(t) && i == 2) t.setDeltaMovement(dir(t, s).scale(.3)); } else claw(s, t, i == 0 ? 3 : 6, 0); bleed(t, i == 3); pinned(t, 16); sfx(s, SoundEvents.WOLF_GROWL, .7f); }), // 左右の腕に一頭ずつ噛みつき、綱引きをして引き裂く
        duo("duo_operation", 70, at(12, 26, 40, 56), "scp_049", "skin_stealer", 1, 0, .9, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); terror(s, t, 60); } else { near(s, t, 1); hit(s, t, i == 3 ? 6 : 4, 0); bleed(t, i > 1); if (i == 3) effect(t, MobEffects.POISON, 80, 1); } sfx(s, i == 0 ? SoundEvents.ARMOR_EQUIP_LEATHER : SoundEvents.SHEEP_SHEAR, .6f + i * .1f); },
            (s, t, i) -> { if (i == 0) { seize(s, t, 46, .9, 0, true); hit(s, t, 1, 0); } else if (i < 3) hit(s, t, 1, 0); else { s.release(); hit(s, t, 5, 0); wound(s, t, Gore.FLAY); s.heal(10); } }), // スキン・スティーラーが患者を押さえ、SCP-049が執刀する。治療費は、皮
        duo("duo_many_hands", 60, at(10, 22, 34, 48), "peeker", "clump", 1.6, 0, 3.2, 180,
            (s, t, i) -> { if (i == 0) { seize(s, t, 40, 1.6, .1, false); hit(s, t, 1, 0); } else if (i < 3) hit(s, t, 2, 0); else { s.release(); hit(s, t, 5, 0); } sfx(s, SoundEvents.LEASH_KNOT_PLACE, .5f); },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); s.later(5, () -> push(s, dir(s, t).scale(.7))); } else if (i < 3) claw(s, t, 3, 0); else { near(s, t, .8); quake(s, t.position(), 2.6, 7, .4); } sfx(s, SoundEvents.SLIME_ATTACK, .4f + i * .08f); }), // 長い両腕で囲った敵を、クランプの残りの手が全部で撫で回し、最後に転がって潰す
        duo("duo_containment_breach", 66, at(10, 22, 36, 52), "scp_096", "scp_106", 9, 0, 1, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); terror(s, t, 60); voice(s); } else if (i == 1) { Vec3 p = t.position().subtract(dir(s, t).scale(5)); if (s.distanceTo(t) > 6) teleport(s, p, t); voice(s); hit(s, t, 1, 0); } else { near(s, t, 1); hit(s, t, i == 2 ? 5 : 10, 0); if (i == 3) wound(s, t, Gore.BEND); bleed(t, true); } },
            (s, t, i) -> { if (i == 0) { prop(s, Blocks.BLACK_CONCRETE, t.position().add(0, .02, 0), V(3, .05, 3), V(0, -.2, 0), 2, 44); pinned(t, 46); effect(t, MobEffects.WITHER, 60, 0); } hit(s, t, i == 3 ? 4 : 2, 0); fx(s, ParticleTypes.SQUID_INK, t.position().add(0, .1, 0), 20, .8); sfx(s, SoundEvents.HONEY_BLOCK_SLIDE, .4f); }), // 腐った床に足を取られた敵へ、遠くから叫び声が近づいてくる
        duo("duo_eyes_and_teeth", 62, at(12, 24, 36, 48), "omineye", "scp_939", 4, 0, 3, 180,
            (s, t, i) -> { trail(s, s.getEyePosition(), mid(t), ParticleTypes.END_ROD); lookAt(t, s); if (i == 0) { pinned(t, 40); effect(t, MobEffects.GLOWING, 80, 0); } hit(s, t, i == 3 ? 5 : 2, 0); sfx(s, SoundEvents.BEACON_AMBIENT, 1.4f + i * .1f); },
            (s, t, i) -> { if (i == 0) { from(s, around(t, 3, 120), SoundEvents.VILLAGER_AMBIENT, .7f); hit(s, t, 1, 0); s.later(6, () -> leap(s, t, .4)); } else { claw(s, t, i == 3 ? 7 : 5, 0); bleed(t, i == 3); sfx(s, SoundEvents.PHANTOM_BITE, .5f); } }), // 大きな目が敵を見つめて動けなくし、目の無い獣がそこへ飛びかかる
        duo("duo_crossed_claws", 56, at(9, 19, 29, 42), "midnight_lurker", "void_stalker", 3, 50, 3, -50,
            (s, t, i) -> { if (i < 3) { slow(t, 14, 6); across(s, t, 2.8); hit(s, t, 4, 0); } else { claw(s, t, 7, 0); blind(t, 60); fx(s, ParticleTypes.SWEEP_ATTACK, mid(t), 6, .5); } },
            (s, t, i) -> { if (i < 3) { across(s, t, 2.8); hit(s, t, 4, 0); bleed(t, i > 0); } else claw(s, t, 7, .4); sfx(s, SoundEvents.TRIDENT_RIPTIDE_1, .8f + i * .1f); }), // 爪と鎌が敵の体の上で三度すれ違い、四度目に重なる
        duo("duo_seven_mouths", 68, at(12, 24, 36, 50), "false_hydra", "forsaken", 3, 0, 1.4, 180,
            (s, t, i) -> { hit(s, t, i == 3 ? 7 : 3, 0); if (i == 0) terror(s, t, 60); fx(s, ParticleTypes.NOTE, t.getEyePosition(), 4, .5); sfx(s, i == 3 ? SoundEvents.GENERIC_EAT : SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, .5f); },
            (s, t, i) -> { if (i == 0) { seize(s, t, 38, 1, .3, false); hit(s, t, 1, 0); dust(s, 40); } else if (i < 3) { hit(s, t, 3, 0); bleed(t, i == 2); } else { fling(s, t, .4, .4); hit(s, t, 6, 0); } sfx(s, SoundEvents.PHANTOM_BITE, .4f + i * .1f); }), // 五つの頭と二つの頭。フォーセイクンが巻きつき、フォールス・ハイドラが上から順に味見する
        duo("duo_feeding_time", 66, at(12, 24, 36, 52), "maniac", "death_maw", 3.6, 0, 2.6, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); effect(t, MobEffects.GLOWING, 60, 0); sfx(s, SoundEvents.CROSSBOW_LOADING_START, .6f); } else if (i == 2) { hit(s, t, 2, 0); sfx(s, SoundEvents.CROSSBOW_LOADING_END, .6f); } else { trail(s, s.getEyePosition(), mid(t), ParticleTypes.CRIT); hit(s, t, i == 1 ? 7 : 5, 0); slow(t, 40, 6); sfx(s, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, .6f); } },
            (s, t, i) -> { if (i < 2) { hit(s, t, 1, 0); fx(s, bits(Blocks.SAND), t.position().add(V(2, .1, 0).yRot(i * 2f)), 40, .6); sfx(s, SoundEvents.SAND_BREAK, .5f); } else if (i == 2) { near(s, t, 1.4); seize(s, t, 20, 1.3, .7, false); hit(s, t, 5, 0); dust(s, 60); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.4f); } else { hit(s, t, 7, 0); fling(s, t, .6, .4); bleed(t, true); sfx(s, SoundEvents.GENERIC_EAT, .4f); } }), // マニアックが敵の膝を撃ち、血の匂いを嗅ぎつけたデスズ・モウが砂の下から食いつく
        duo("duo_dead_forest", 62, at(12, 24, 36, 48), "hollowed", "wood_shade", 1.4, 180, 1.4, 0,
            (s, t, i) -> { if (i == 0) { seize(s, t, 34, .7, .5, false); hit(s, t, 1, 0); } else if (i < 3) { hit(s, t, 3, 0); weak(t, 80); } else { fling(s, t, .5, .35); hit(s, t, 6, 0); } sfx(s, SoundEvents.WOOD_BREAK, .4f + i * .1f); },
            (s, t, i) -> { near(s, t, 1.4); hit(s, t, i == 0 ? 1 : i == 3 ? 6 : 3, 0); fx(s, bits(Blocks.DARK_OAK_LOG), mid(t), 14, .4); fx(s, bits(Blocks.OAK_LEAVES), mid(t).add(0, 1, 0), 14, 1); sfx(s, SoundEvents.AZALEA_LEAVES_BREAK, .6f); }), // ホロウドの空っぽの胸に敵を押し込み、シェイドの枝が外から一本ずつ刺して閉じる
        // --- Stalker Virus Nopah の怪物どうし ---
        duo("duo_hide_and_seek", 70, at(10, 20, 30, 40, 54), "virus_narrator", "virus_chaser", 3, 180, 3, 0,
            (s, t, i) -> { if (i < 4) { say(s, "esc.voz_" + (i + 7)); slow(t, 14, 6); hit(s, t, 1, 0); terror(s, t, 30); } else { claw(s, t, 7, 0); bleed(t, true); } },
            (s, t, i) -> { if (i < 4) { near(s, t, 3.2 - i * .6); lookAt(t, s); hit(s, t, 1, 0); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .6f + i * .15f); } else { near(s, t, 1); hit(s, t, 9, .8); voice(s); } }), // ナレーターが後ろで数え、数が終わるまでチェイサーの顔が正面から近づき続ける
        duo("duo_no_way_out", 62, at(10, 22, 34, 48), "virus_door", "virus_window", 1.6, 0, 3, 180,
            (s, t, i) -> { if (i == 0) { prop(s, Blocks.DARK_OAK_DOOR, ahead(s, .7), V(1, 1, 1), V(0, -2, 0), 3, 34); hit(s, t, 1, 0); } else claw(s, t, i == 3 ? 7 : 3, 0); sfx(s, i < 3 ? SoundEvents.WOODEN_DOOR_CLOSE : SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .5f); if (i == 1) pinned(t, 24); },
            (s, t, i) -> { if (i == 0) { prop(s, Blocks.GLASS, ahead(s, 1.4), V(2.2, 2.4, .12), V(0, 0, 0), 2, 20); hit(s, t, 1, 0); } else { if (i == 1) { fx(s, bits(Blocks.GLASS), mid(t), 50, .8); sfx(s, SoundEvents.GLASS_BREAK, .6f); } near(s, t, 1.2); hit(s, t, i == 3 ? 8 : 3, i == 3 ? .5 : 0); bleed(t, false); } }), // 前の扉と後ろの窓。両方から同時に入って来る
        duo("duo_never_both", 60, at(10, 22, 34, 46), "virus_corner", "virus_behind", 1.8, 0, 1, 180,
            (s, t, i) -> { lookAt(t, s); if (i == 0) { say(s, "esc.voz_hi"); hit(s, t, 1, 0); terror(s, t, 40); } else claw(s, t, i == 3 ? 6 : 3, 0); },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); pinned(t, 30); } else { hit(s, t, i == 3 ? 9 : 4, 0); bleed(t, i == 3); if (i == 1) say(s, "esc.voz_here"); } }), // 角の顔に目を奪われている間に、もう一体が背中へ立つ
        duo("duo_torn_apart", 64, at(10, 22, 34, 48), "virus_horned", "virus_white", 1.4, 180, 1.4, 0,
            (s, t, i) -> { if (i == 0) { seize(s, t, 36, 1, .7, false); hit(s, t, 1, 0); } else if (i < 3) hit(s, t, 3, 0); else { s.release(); fling(s, t, .8, .5); hit(s, t, 7, 0); } sfx(s, SoundEvents.LEASH_KNOT_BREAK, .4f + i * .1f); },
            (s, t, i) -> { near(s, t, 1.3); if (i == 0) hit(s, t, 1, 0); else { wound(s, t, i == 1 ? Gore.ARM_R : i == 2 ? Gore.ARM_L : Gore.STRETCH); hit(s, t, i == 3 ? 8 : 4, 0); blood(s, t, 20); } sfx(s, SoundEvents.BONE_BLOCK_BREAK, .5f); }), // かつて引き裂き合った二体が、今度は敵を両側から引き合う
        duo("duo_dinner_time", 62, at(12, 24, 36, 48), "virus_tormentor", "virus_bird", 1.6, 0, .6, 180,
            (s, t, i) -> { if (i == 0) { grab(s, t, 1.2, .9); hit(s, t, 1, 0); sfx(s, SoundEvents.GENERIC_EAT, .4f); } else if (i < 3) hit(s, t, 4, 0); else { s.release(); fling(s, t, 1, .4); hit(s, t, 7, 0); } if (i > 0) bleed(t, i == 2); },
            (s, t, i) -> { if (i < 3) teleport(s, t.position().add(0, t.getBbHeight() * .7, 0), t); hit(s, t, i == 3 ? 4 : 2.5, 0); fx(s, ParticleTypes.DAMAGE_INDICATOR, t.getEyePosition(), 6, .2); sfx(s, SoundEvents.CHICKEN_HURT, 1.3f); }), // 今日食べられるのは鳥ではない。鳥のほうが先に、敵の頭へかじりつく
        duo("duo_monster_fight", 66, at(12, 24, 36, 50), "virus_darkness", "virus_devourer", 1.5, 180, 1.5, 0,
            (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 4)) blind(e, 30); if (i == 3) { claw(s, t, 8, .4); say(s, "dd.scare"); } else hit(s, t, i == 0 ? 1 : 3, 0); fx(s, ParticleTypes.SQUID_INK, mid(t), 30, 1); },
            (s, t, i) -> { if (i == 0) { seize(s, t, 38, 1, 1.2, false); hit(s, t, 1, 0); } else if (i < 3) { hit(s, t, 4, 0); s.heal(3); bleed(t, true); } else { s.release(); hit(s, t, 7, 0); } sfx(s, SoundEvents.GENERIC_EAT, .4f); }), // 本来は争う二体。明かりを奪い、見えない中で片方が食べ始める
        duo("duo_who_took_my_head", 62, at(12, 24, 36, 48), "virus_headless", "virus_skull", 2, 0, 1.2, 180,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); terror(s, t, 60); pinned(t, 40); } else if (i < 3) { prop(s, Blocks.WHITE_CONCRETE, t.position().add(0, i * .7, 0), V(.6, .6, .6), dir(t, s).scale(2.4).add(0, 2.4, 0), 6, 4); hit(s, t, 4, 0); } else claw(s, t, 7, .5); sfx(s, SoundEvents.PHANTOM_BITE, .5f); },
            (s, t, i) -> { near(s, t, 1.2); hit(s, t, i == 0 ? 1 : i == 3 ? 7 : 3, 0); if (i == 2) { wound(s, t, Gore.NECK); blood(s, t, 30); } sfx(s, SoundEvents.BONE_BLOCK_BREAK, .4f + i * .1f); }), // 首を取られた者と、取った者。今度は敵の首へ、二体で手を伸ばす
        duo("duo_brought_to_the_mask", 64, at(12, 24, 36, 50), "virus_runner", "virus_red_mask", 1.4, 180, 3.4, 0,
            (s, t, i) -> { if (i == 0) { seize(s, t, 28, 1.2, .8, false); hit(s, t, 1, 0); } else if (i < 3) { push(s, facing(s).scale(.7)); hit(s, t, 3, 0); dust(s, 24); if (i == 2) s.release(); } else claw(s, t, 6, 0); },
            (s, t, i) -> { if (i == 0) { say(s, "rm.laugh"); hit(s, t, 1, 0); terror(s, t, 60); } else { near(s, t, 1.1); hit(s, t, i == 3 ? 9 : 3, i == 3 ? .8 : 0); fx(s, ParticleTypes.DAMAGE_INDICATOR, mid(t), 10, .4); if (i == 3) say(s, "rm.scream"); } }), // 走者が敵を抱えて運び、笑いながら待つ赤い面の前で下ろす
        duo("duo_protest_march", 58, at(8, 18, 28, 38, 48), "virus_protest_gray", "virus_protest_skull", 1.6, 30, 1.6, -30,
            (s, t, i) -> { near(s, t, 1.2); hit(s, t, i == 4 ? 5 : 2.5, i == 4 ? .5 : 0); fx(s, ParticleTypes.NOTE, s.getEyePosition().add(0, .6, 0), 3, .4); sfx(s, i % 2 == 0 ? SoundEvents.WOOD_HIT : SoundEvents.CHICKEN_AMBIENT, .5f); },
            (s, t, i) -> { near(s, t, 1.2); hit(s, t, i == 4 ? 5 : 2.5, i == 4 ? .5 : 0); if (i == 4) terror(s, t, 60); sfx(s, i % 2 == 1 ? SoundEvents.WOOD_HIT : SoundEvents.CHICKEN_AMBIENT, .4f); }), // 並んで行進し、右、左、右と看板を交互に振り下ろす
        duo("duo_on_the_shoulders", 58, at(10, 20, 30, 42), "virus_tall_one", "virus_protest_horn", 1, 0, 1, 180,
            (s, t, i) -> { near(s, t, .9); hit(s, t, i == 3 ? 6 : 3, i == 3 ? .4 : 0); slow(t, 20, 4); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .8f); },
            (s, t, i) -> { if (i < 3) teleport(s, t.position().add(0, t.getBbHeight(), 0), t); hit(s, t, i == 3 ? 7 : 3, 0); if (i == 3) toss(t, .6); sfx(s, SoundEvents.GOAT_RAM_IMPACT, .7f + i * .1f); }), // 小さな二体が足と頭に分かれ、同時に蹴って突く
        duo("duo_loudest_of_all", 64, at(12, 24, 36, 50), "virus_yelling", "virus_great_horned", 2, 0, 2.6, 180,
            (s, t, i) -> { if (i % 2 == 0) say(s, i == 0 ? "rm.scream" : "dd.scare"); wave(s, 2 + i, ParticleTypes.SCULK_SOUL); for (LivingEntity e : foes(s, t.position(), 5)) { hit(s, e, i == 3 ? 6 : 2, 0); effect(e, MobEffects.CONFUSION, 100, 0); terror(s, e, 40); } },
            (s, t, i) -> { sfx(s, SoundEvents.RAVAGER_ROAR, .5f + i * .08f); if (i < 3) hit(s, t, 2.5, 0); else { near(s, t, 1.4); hit(s, t, 9, .4); toss(t, .9); dust(s, 50); } }), // 前後から同時に吠え、立っていられなくなった敵を角で打ち上げる
        duo("duo_those_who_survived", 60, at(12, 24, 36, 48), "virus_original", "virus_poor", 1.4, 180, 1.5, 0,
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); strip(t); if (s.ward() != null && s.ward().distanceTo(s) < 20) s.ward().heal(6); fx(s, ParticleTypes.HAPPY_VILLAGER, mid(t), 14, .4); } else claw(s, t, i == 3 ? 7 : 3, 0); weak(t, 60); },
            (s, t, i) -> { if (i == 0) { hit(s, t, 1, 0); effect(t, MobEffects.GLOWING, 80, 0); pinned(t, 36); } else claw(s, t, i == 3 ? 8 : 3, i == 3 ? .5 : 0); }), // 生き残った二体が背中合わせに立ち、片方が癒やす間に片方が見張り、最後は揃って打つ
        duo("duo_forgive_me", 62, at(12, 24, 36, 48), "virus_luster", "virus_wounded", 1.6, 0, 1.2, 180,
            (s, t, i) -> { if (i < 3) { fx(s, ParticleTypes.END_ROD, mid(s), 20 + i * 14, .6); lookAt(t, s); slow(t, 20, 4); hit(s, t, 1.5, 0); } else { near(s, t, 1); fx(s, ParticleTypes.EXPLOSION, mid(s), 4, 1); for (LivingEntity e : foes(s, s.position(), 4)) hit(s, e, 9, .8); sfx(s, SoundEvents.GENERIC_EXPLODE, .8f); } },
            (s, t, i) -> { near(s, t, 1.1); hit(s, t, i == 0 ? 1 : i == 3 ? 6 : 4, 0); if (i == 1) { bleed(t, true); voice(s); } sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); }), // 裏切った者と裏切られた者。今度は同じ相手を挟んで、片方が押さえ、片方が光って弾ける
        duo("duo_five_heads", 64, at(10, 20, 30, 40, 52), "virus_combined", "virus_cave", 1.4, 90, 1.4, -90,
            (s, t, i) -> { near(s, t, 1.2); hit(s, t, i == 4 ? 6 : 2.5, 0); if (i % 2 == 0) bleed(t, i == 4); sfx(s, SoundEvents.PHANTOM_BITE, .4f + i * .1f); if (i == 1) pinned(t, 30); },
            (s, t, i) -> { near(s, t, 1.2); hit(s, t, i == 4 ? 7 : 2.5, i == 4 ? .4 : 0); if (i % 2 == 1) bleed(t, true); sfx(s, SoundEvents.PHANTOM_BITE, .6f + i * .1f); }), // 合わせて六つの頭が左右から順番に噛み、どこを向いても顔がある
        duo("duo_two_nopahs", 68, at(12, 24, 36, 52), "virus_nopah", "virus_final", 1.4, 0, 3, 180,
            (s, t, i) -> { if (i == 0) { grab(s, t, 1.1, .8); hit(s, t, 1, 0); say(s, "esc.voz_nv_stop"); } else if (i < 3) hit(s, t, 4, 0); else { s.release(); hit(s, t, 7, 0); } fx(s, ParticleTypes.DAMAGE_INDICATOR, mid(t), 10, .4); },
            (s, t, i) -> { if (i < 3) { wave(s, 2 + i * 1.5, ParticleTypes.CAMPFIRE_COSY_SMOKE); hit(s, t, 2, 0); dust(s, 40); } else { bolt(t); for (LivingEntity e : foes(s, t.position(), 3.5)) hit(s, e, 9, .3); say(s, "esc.voz_nv_final"); } })); // 若い姿が敵を捕まえ、王の姿がそこへ雷を落とす

    static List<Attack> of(String kind) {
        return ALL.stream().flatMap(d -> Stream.of(d.a.equals(kind) ? d.x : d.b.equals(kind) ? d.y : null).filter(x -> x != null)
                .map(x -> new Attack(d.id, d.len, d.hits, 0, 14, 500, 30, s -> find(s, d) != null, x))).toList();
    }
    static boolean has(String id) { return id.startsWith("duo_"); }
    /** この種類の相棒たち。 */
    static List<String> partners(String kind) { return ALL.stream().filter(d -> d.a.equals(kind) || d.b.equals(kind)).map(d -> d.a.equals(kind) ? d.b : d.a).toList(); }

    private static HorrorAlly find(HorrorAlly s, Duo d) { String k = d.a.equals(s.kind.id) ? d.b : d.a; return helper(s, 16, o -> o.kind.id.equals(k)); }
    /** 同じプレイヤーを守っていて、すぐに加われる仲間。 */
    private static HorrorAlly helper(HorrorAlly s, double r, java.util.function.Predicate<HorrorAlly> f) {
        return s.ownerId() == null ? null : s.level().getEntitiesOfClass(HorrorAlly.class, s.getBoundingBox().inflate(r), o -> o != s && o.isAlive() && s.ownerId().equals(o.ownerId()) && o.joins() && f.test(o))
                .stream().min(Comparator.comparingDouble(s::distanceToSqr)).orElse(null);
    }
    /** 技を始めた時に呼ぶ。連携技なら相棒を位置につかせ、同時に始めさせる。拘束技なら、近くの仲間に打たせる。 */
    static void join(HorrorAlly s, Attack a, LivingEntity t) {
        if (s.mate != null) return;
        if (!has(a.id())) { if (ExtraMoves.BINDS.contains(a.id())) assist(s, a, t); return; }
        Duo d = ALL.stream().filter(x -> x.id.equals(a.id())).findFirst().orElseThrow(); HorrorAlly m = find(s, d); if (m == null) return;
        boolean first = d.a.equals(s.kind.id); HorrorAlly x = first ? s : m, y = first ? m : s; Vec3 px = around(t, off(x, d.da), d.ga), py = around(t, off(y, d.db), d.gb);
        s.mate = m; m.mate = s; m.release(); teleport(x, px, t); teleport(y, py, t); m.setTarget(t); m.begin(m.kind.attacks.stream().filter(q -> q.id().equals(a.id())).findFirst().orElseThrow(), t);
        if (s.ward() != null) s.ward().displayClientMessage(Component.translatable("duo." + FriendlyHorror.ID, x.getDisplayName(), y.getDisplayName(), Component.translatable("duo." + FriendlyHorror.ID + "." + d.id.substring(4))).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
    }
    /** 助太刀に使う技。自分では捕まえず、目の前で出せる物。 */
    static List<Attack> helps(Kind k) { return k.attacks.stream().filter(q -> !has(q.id()) && !ExtraMoves.BINDS.contains(q.id()) && !Face.has(q.id()) && q.min() <= 1.5).toList(); }
    /** 仲間が捕まえている敵を、反対側から打つ。 */
    private static void assist(HorrorAlly s, Attack a, LivingEntity t) {
        if (s.tickCount < s.nextAssist) return;
        for (int k = a.hits()[0] + 3; k < a.hits()[a.hits().length - 1]; k += 4) s.later(k, () -> { // 捕まえている間(つかまずに足を縫い止める技も)、手を貸せる仲間を探し続ける
            HorrorAlly m = s.act() != a || !t.isAlive() || s.tickCount < s.nextAssist ? null : helper(s, 14, o -> true); if (m == null) return;
            List<Attack> l = helps(m.kind).stream().filter(q -> q.when().test(m)).toList(); if (l.isEmpty()) return;
            s.nextAssist = s.tickCount + 200; m.mate = s; m.setTarget(t); teleport(m, t.position().add(dir(s, t).scale(off(m, 1.3) + t.getBbWidth() / 2)), t); m.begin(l.get(s.getRandom().nextInt(l.size())), t);
        });
    }
}
