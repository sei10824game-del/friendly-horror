package com.friendlyhorror;

import static com.friendlyhorror.Moves.*;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.phys.Vec3;

/** 各種に上乗せする技。中心は「つかんで逃がさず、顔を突き付ける」拘束型のジャンプスケア。どれも即死ではない。 */
final class ExtraMoves {
    private ExtraMoves() {}
    static int[] at(int... t) { return t; }
    static Attack a(String id, int len, int[] hits, double min, double max, int cd, int weight, Attack.Act act) { return new Attack(id, len, hits, min, max, cd, weight, s -> true, act); }
    private static final Attack.Act NONE = (s, t, i) -> {};
    /** 自分の足で近づいてつかむ。それ以外の from は、相手のどの角度に現れるか(0=正面, 180=背後)。 */
    static final int WALK = -1;
    /** 拘束技の名前。「本当に捕まえ、最後に必ず放す」ことを GameTest で全部確かめる。 */
    static final java.util.Set<String> BINDS = new java.util.HashSet<>();

    /**
     * 拘束型ジャンプスケアの型。1打目でつかみ、途中は締め上げ、最後に顔を突き付けて放す。
     * fwd/up=捕まえておく位置, floor=押し倒す, dmg/last=途中と最後の傷, more=技ごとの味付け。
     */
    private static Attack bind(String id, int len, int[] hits, int from, double fwd, double up, boolean floor, double dmg, double last, ParticleOptions p, SoundEvent snd, float pitch, Attack.Act more) {
        BINDS.add(id);
        return a(id, len, hits, 0, from == WALK ? 3.2 : 13, 190, 3, (s, t, i) -> {
            if (i == 0) {
                if (from != WALK) teleport(s, around(t, 1, from), t);
                seize(s, t, hits[hits.length - 1] - hits[0] + 6, fwd, up, floor); sfx(s, snd, pitch); hit(s, t, 1, 0);
            } else if (i < hits.length - 1) { hit(s, t, dmg, 0); fx(s, p, t.position().add(0, t.getBbHeight() * .5, 0), 8, .35); sfx(s, snd, pitch + i * .12f); }
            else { scare(s, t, last, p); s.later(7, () -> { if (s.held() == t) s.release(); more.run(s, t, i); }); return; } // 顔を見せ終えるまでは放さない
            more.run(s, t, i);
        });
    }
    /** 突然目の前に現れて脅かす、拘束しない型。 */
    private static Attack pop(String id, int len, int[] hits, double dmg, ParticleOptions p, SoundEvent snd, float pitch, Attack.Act more) {
        return a(id, len, hits, 0, 15, 230, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, hits[hits.length - 1], 0); sfx(s, snd, pitch); } else if (i == hits.length - 1) scare(s, t, dmg, p); more.run(s, t, i); });
    }

    /** 自分の居ない場所から音を立てる。 */
    private static void from(HorrorAlly s, Vec3 p, SoundEvent e, float pitch) { s.level().playSound(null, p.x, p.y, p.z, e, net.minecraft.sounds.SoundSource.NEUTRAL, 1.2f, pitch); }
    /** 巨大な手足が落ちた場所を揺らす。 */
    private static void quake(HorrorAlly s, Vec3 p, double r, double dmg, double kb) {
        ring(s, p, r, dmg, kb); fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, s.getBlockStateOn()), p, 60, r * .5); fx(s, ParticleTypes.CLOUD, p, 14, r * .4); sfx(s, SoundEvents.GENERIC_EXPLODE, .5f);
    }

    // --- The Parallel Stalker から借りる怪物が共有する技 ---
    private static final Attack
        PIN_DOWN = bind("pin_down", 46, at(8, 16, 22, 28, 38), WALK, .5, 0, true, 3, 7, ParticleTypes.SQUID_INK, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .5f, NONE),
        THROAT = bind("throat", 44, at(8, 18, 26, 36), WALK, 1.1, 1.2, false, 3, 7, ParticleTypes.SMOKE, SoundEvents.LEASH_KNOT_PLACE, .4f, (s, t, i) -> { if (i == 3) toss(t, .4); }),
        HEAD_VICE = bind("head_vice", 42, at(8, 20, 34), 0, .9, .2, false, 4, 9, ParticleTypes.CRIT, SoundEvents.SKELETON_HURT, .4f, (s, t, i) -> { if (i > 0) blind(t, 50); }),
        BACK_HUG = bind("back_hug", 46, at(8, 18, 28, 38), 180, .5, 0, false, 3, 7, ParticleTypes.SOUL, SoundEvents.SOUL_ESCAPE, .4f, (s, t, i) -> { if (i > 0) weak(t, 100); }),
        SWALLOW = bind("swallow", 48, at(10, 18, 26, 40), WALK, .3, .4, false, 4, 6, ParticleTypes.SQUID_INK, SoundEvents.GENERIC_EAT, .4f, (s, t, i) -> { blind(t, 40); if (i > 0) s.heal(2); if (i == 3) fling(s, t, .9, .4); }),
        CEILING = bind("ceiling", 46, at(8, 22, 34), 0, .3, 2.4, false, 3, 6, ParticleTypes.LARGE_SMOKE, SoundEvents.PHANTOM_FLAP, .5f, (s, t, i) -> { if (i == 2) { t.setDeltaMovement(0, -1.2, 0); t.hurtMarked = true; dust(s, 20); } }),
        WALL_SLAM = a("wall_slam", 38, at(8, 14, 20, 28), 0, 3.4, 150, 3, (s, t, i) -> { if (i == 0) seize(s, t, 24, 1, .3, false); if (i < 3) { push(s, facing(s).scale(.8)); hit(s, t, 3, 0); dust(s, 14); } else { hit(s, t, 7, 0); fling(s, t, 1.3, .3); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.5f); } }),
        PUPPET = a("puppet", 48, at(12, 24, 40), 1, 11, 260, 2, (s, t, i) -> { if (i == 0) { lift(s, t, 14); hit(s, t, 2, 0); } else if (i == 1) hit(s, t, 4, 0); else { t.removeEffect(MobEffects.LEVITATION); hit(s, t, 4, 0); madness(s, t, 140); } fx(s, ParticleTypes.CRIT, t.position().add(0, 2.4, 0), 16, .3); sfx(s, SoundEvents.LEASH_KNOT_BREAK, .5f); }),
        TWITCH_STEP = a("twitch_step", 44, at(8, 16, 24, 34), 3, 16, 150, 3, (s, t, i) -> { if (i < 3) { slow(t, 14, 3); teleport(s, around(t, 5.5 - i * 2, 0), t); lookAt(t, s); sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f); } else for (LivingEntity e : foes(s, ahead(s, 1), 2.2)) { hit(s, e, 10, .5); terror(s, e, 40); } }),
        MANY_HANDS = a("many_hands", 44, at(10, 20, 30, 38), 0, 11, 200, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 4)) { slow(e, 16, 7); hit(s, e, i == 3 ? 6 : 2, 0); fx(s, ParticleTypes.SQUID_INK, e.position().add(0, .2, 0), 12, .4); if (i == 3) toss(e, .5); } sfx(s, SoundEvents.SCULK_BLOCK_SPREAD, .5f); }),
        CIRCLING = a("circling", 46, at(6, 12, 18, 24, 34), 2, 14, 170, 3, (s, t, i) -> { if (i < 4) { teleport(s, around(t, 3, 90 + i * 90), t); terror(s, t, 30); sfx(s, SoundEvents.STONE_STEP, .5f); } else { teleport(s, around(t, 1.1, 0), t); hit(s, t, 11, .4); } }),
        COUNTDOWN = a("countdown", 50, at(10, 20, 30, 42), 0, 13, 220, 2, (s, t, i) -> { sfx(s, SoundEvents.NOTE_BLOCK_BASS.value(), 1.2f - i * .25f); if (i < 3) { slow(t, 20, 2 + i); fx(s, ParticleTypes.ENCHANTED_HIT, t.getEyePosition().add(0, .6, 0), 3 - i, .1); } else { teleport(s, around(t, 1, 0), t); scare(s, t, 11, ParticleTypes.SQUID_INK); } });

    static List<Attack> of(String id) {
        return switch (id) {
            case "herobrine" -> List.of(
                bind("shrine_bind", 46, at(10, 18, 26, 38), 0, 1.4, .9, false, 3, 7, ParticleTypes.SOUL_FIRE_FLAME, SoundEvents.SOUL_ESCAPE, .5f, (s, t, i) -> { for (int k = 0; k < 4 && i < 3; k++) fx(s, ParticleTypes.SOUL_FIRE_FLAME, around(t, 1.5, 45 + k * 90).add(0, i * .7, 0), 8, .1); if (i == 3) t.setSecondsOnFire(4); }),
                bind("stone_burial", 44, at(8, 16, 24, 36), 90, .5, 0, true, 3, 8, ParticleTypes.ASH, SoundEvents.STONE_BREAK, .5f, (s, t, i) -> { dust(s, 24); slow(t, 60, 3); }),
                a("false_lights", 42, at(8, 14, 20, 32), 2, 14, 160, 3, (s, t, i) -> { if (i < 3) { Vec3 p = around(t, 1.8, i * 120); fx(s, ParticleTypes.FLAME, p.add(0, .8, 0), 14, .1); sfx(s, SoundEvents.FLINTANDSTEEL_USE, .6f); slow(t, 16, 2); } else for (LivingEntity e : foes(s, t.position(), 2.8)) { hit(s, e, 9, .4); blind(e, 40); fx(s, ParticleTypes.LARGE_SMOKE, e.position().add(0, 1, 0), 24, .5); } }));
            case "entity_303" -> List.of(
                bind("rollback", 44, at(8, 15, 22, 34), 0, 1, .3, false, 3, 7, ParticleTypes.ELECTRIC_SPARK, SoundEvents.NOTE_BLOCK_BIT.value(), .5f, (s, t, i) -> { if (i == 1 || i == 2) s.setYRot(s.getYRot() + 120); strip(t); }),
                bind("wire_choke", 46, at(8, 18, 28, 38), 180, .45, .2, false, 3, 7, ParticleTypes.ELECTRIC_SPARK, SoundEvents.LEASH_KNOT_PLACE, .5f, (s, t, i) -> { if (i > 0) weak(t, 80); }),
                a("permaban", 48, at(10, 20, 30, 40), 2, 16, 230, 2, (s, t, i) -> { sfx(s, SoundEvents.UI_BUTTON_CLICK.value(), .6f + i * .2f); if (i < 3) { slow(t, 14, 2 + i * 2); fx(s, ParticleTypes.ELECTRIC_SPARK, t.position().add(0, .4 + i * .7, 0), 20, .5); } else { strip(t); hit(s, t, 11, 0); toss(t, 1); bolt(t); } }));
            case "null_entity" -> List.of(
                bind("quiet_hands", 46, at(8, 16, 24, 38), 0, .4, 0, true, 3, 8, ParticleTypes.SQUID_INK, SoundEvents.SCULK_BLOCK_SPREAD, .4f, (s, t, i) -> blind(t, 40)),
                bind("eat_the_light", 48, at(10, 20, 30, 40), 180, .3, 0, false, 3, 7, ParticleTypes.SQUID_INK, SoundEvents.WARDEN_HEARTBEAT, .6f, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 6)) blind(e, 50); }),
                a("empty_floor", 38, at(10, 22, 30), 1, 12, 170, 3, (s, t, i) -> { if (i == 0) { blind(t, 40); toss(t, 1.1); fx(s, ParticleTypes.SQUID_INK, t.position(), 40, .8); } else if (i == 1) { t.setDeltaMovement(0, -1.8, 0); t.hurtMarked = true; } else { hit(s, t, 9, 0); ring(s, t.position(), 2.6, 3, .3); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .5f); } }));
            case "steve_dweller" -> List.of(
                bind("dig_under", 46, at(8, 16, 24, 36), 120, .4, 0, true, 3, 7, ParticleTypes.ASH, SoundEvents.GRAVEL_BREAK, .5f, (s, t, i) -> { dust(s, 30); if (i == 3) toss(t, .6); }),
                bind("cheek_to_cheek", 48, at(10, 24, 40), 180, .5, .1, false, 4, 9, ParticleTypes.SOUL, SoundEvents.PLAYER_BREATH, .4f, (s, t, i) -> { if (i == 1) s.heal(3); }),
                a("bone_rattle", 36, at(6, 11, 16, 21, 28), 0, 5, 110, 3, (s, t, i) -> { push(s, dir(s, t).yRot(i % 2 == 0 ? .5f : -.5f).scale(.7)); for (LivingEntity e : foes(s, s.position(), 2.6)) hit(s, e, i == 4 ? 5 : 3, i == 4 ? .7 : 0); sfx(s, SoundEvents.SKELETON_STEP, .5f + i * .1f); }));
            case "green_steve" -> List.of(
                bind("crush_hug", 48, at(8, 18, 28, 40), WALK, .6, .3, false, 3, 6, ParticleTypes.EXPLOSION, SoundEvents.CREEPER_PRIMED, .5f, (s, t, i) -> { if (i == 3) { ring(s, s.position(), 3, 4, .8); sfx(s, SoundEvents.GENERIC_EXPLODE, 1f); } }),
                bind("headlock", 42, at(8, 16, 24, 34), 180, .5, -.1, false, 4, 5, ParticleTypes.CRIT, SoundEvents.PLAYER_ATTACK_CRIT, .6f, (s, t, i) -> { if (i == 3) fling(s, t, 1.1, .4); }),
                a("ground_pound", 34, at(6, 18), 0, 8, 130, 3, (s, t, i) -> { if (i == 0) leap(s, t, .7); else { ring(s, s.position(), 3.6, 9, .7); for (LivingEntity e : foes(s, s.position(), 3.6)) toss(e, .5); dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.2f); } }));
            case "giant_alex" -> List.of(
                bind("fist_prison", 54, at(12, 22, 32, 44), WALK, 1.45, 3.3, false, 3, 7, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.ARMOR_EQUIP_LEATHER, .4f, (s, t, i) -> { if (i == 3) fling(s, t, 1.4, .2); }),
                bind("under_heel", 48, at(14, 22, 30, 40), WALK, 1.2, 0, true, 3, 7, ParticleTypes.CLOUD, SoundEvents.RAVAGER_STEP, .5f, (s, t, i) -> dust(s, 30)),
                a("finger_flick", 34, at(18), 0, 6, 110, 3, (s, t, i) -> { hit(s, t, 9, 0); fling(s, t, 2, .5); fx(s, ParticleTypes.SONIC_BOOM, t.position().add(0, 1, 0), 1, 0); for (LivingEntity e : foes(s, t.position().add(facing(s).scale(3)), 2)) if (e != t) hit(s, e, 5, .6); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .4f); }));
            case "white_enderman" -> List.of(
                bind("stare_lock", 48, at(8, 18, 28, 40), 0, 1.4, .8, false, 3, 8, ParticleTypes.REVERSE_PORTAL, SoundEvents.ENDERMAN_STARE, .6f, NONE),
                bind("limb_fold", 44, at(8, 16, 24, 36), 180, .4, 0, false, 3, 7, ParticleTypes.HAPPY_VILLAGER, SoundEvents.SKELETON_HURT, .5f, (s, t, i) -> slow(t, 40, 4)),
                a("scatter", 38, at(10, 18, 28), 0, 12, 180, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 12)) { if (!light(e)) { hit(s, e, 3, 0); continue; } Vec3 p = stand(s.level(), s.position().add(Math.cos(e.getId() * 2.4 + i * 2) * 5, 0, Math.sin(e.getId() * 2.4 + i * 2) * 5), e.getType()); if (p != null) e.teleportTo(p.x, p.y, p.z); hit(s, e, i == 2 ? 6 : 2, 0); fx(s, ParticleTypes.REVERSE_PORTAL, e.position().add(0, 1, 0), 20, .4); } sfx(s, SoundEvents.ENDERMAN_TELEPORT, 1.5f); }));
            case "cave_dweller" -> List.of(
                bind("ceiling_snatch", 48, at(8, 18, 28, 40), 0, .3, 2.2, false, 3, 6, ParticleTypes.LARGE_SMOKE, SoundEvents.PHANTOM_BITE, .5f, (s, t, i) -> { if (i == 3) { t.setDeltaMovement(0, -1.2, 0); t.hurtMarked = true; } }),
                bind("mud_pin", 44, at(8, 14, 20, 26, 36), WALK, .5, 0, true, 2, 7, ParticleTypes.SCULK_SOUL, SoundEvents.MUD_BREAK, .5f, (s, t, i) -> dust(s, 16)),
                a("click_click", 40, at(8, 14, 20, 32), 2, 14, 170, 3, (s, t, i) -> { if (i < 3) { sfx(s, SoundEvents.DISPENSER_FAIL, .5f + i * .3f); for (LivingEntity e : foes(s, t.position(), 4)) { slow(e, 14, 9); effect(e, MobEffects.GLOWING, 60, 0); } } else { teleport(s, behind(t, 1.2), t); hit(s, t, 10, .3); } }));
            case "goatman" -> List.of(
                bind("horn_lock", 44, at(8, 16, 24, 34), WALK, .9, .1, false, 4, 6, ParticleTypes.CRIT, SoundEvents.GOAT_RAM_IMPACT, .7f, (s, t, i) -> { if (i == 3) fling(s, t, 1, .6); }),
                bind("hoof_pin", 46, at(10, 18, 26, 38), 180, .5, 0, true, 3, 8, ParticleTypes.SOUL, SoundEvents.RAVAGER_STEP, .6f, (s, t, i) -> dust(s, 20)),
                a("circle_bleat", 42, at(6, 12, 18, 24, 32), 1, 11, 160, 3, (s, t, i) -> { if (i < 4) { teleport(s, around(t, 3.2, i * 90), t); sfx(s, SoundEvents.GOAT_SCREAMING_AMBIENT, .5f + i * .1f); terror(s, t, 30); } else for (LivingEntity e : foes(s, t.position(), 2.6)) { hit(s, e, 10, .8); toss(e, .4); } }));
            case "fog_man" -> List.of(
                bind("fog_noose", 50, at(10, 20, 30, 42), 180, .7, 1.5, false, 3, 7, ParticleTypes.CLOUD, SoundEvents.LEASH_KNOT_PLACE, .4f, (s, t, i) -> blind(t, 40)),
                bind("hollow_hug", 46, at(8, 18, 28, 38), 0, .5, .2, false, 3, 7, ParticleTypes.CAMPFIRE_COSY_SMOKE, SoundEvents.WARDEN_HEARTBEAT, .5f, (s, t, i) -> { if (i > 0) s.heal(2); weak(t, 60); }),
                a("mist_steps", 44, at(6, 14, 22, 32), 3, 16, 160, 3, (s, t, i) -> { fx(s, ParticleTypes.CLOUD, s.position().add(0, 1, 0), 40, 1); if (i < 3) { teleport(s, around(t, 6 - i * 2, 150 - i * 60), t); slow(t, 14, 2); } else for (LivingEntity e : cone(s, 4.6, 90)) hit(s, e, 9, .8); }));
            case "verity" -> List.of(
                bind("tight_hug", 42, at(8, 16, 24, 34), 0, .5, 0, false, 2, 6, ParticleTypes.HEART, SoundEvents.SLIME_SQUISH, .6f, (s, t, i) -> weak(t, 80)),
                bind("our_secret", 48, at(10, 24, 40), 180, .5, 0, true, 3, 8, ParticleTypes.NOTE, SoundEvents.NOTE_BLOCK_CHIME.value(), .5f, NONE),
                a("rolling_pin", 32, at(6, 10, 14, 18, 24), 1, 11, 90, 3, (s, t, i) -> { push(s, dir(s, t).scale(1)); for (LivingEntity e : foes(s, s.position(), 1.9)) if (s.firstHit(e)) { hit(s, e, 7, .3); slow(e, 50, 4); } sfx(s, SoundEvents.SLIME_JUMP, .8f + i * .15f); }));
            case "verity_demon" -> List.of(
                bind("smile_hold", 48, at(10, 20, 30, 42), 0, 1, .5, false, 3, 8, ParticleTypes.SQUID_INK, SoundEvents.NOTE_BLOCK_CHIME.value(), .3f, NONE),
                bind("floor_of_glass", 44, at(8, 16, 24, 36), WALK, .6, 0, true, 3, 8, ParticleTypes.CRIT, SoundEvents.GLASS_BREAK, .5f, (s, t, i) -> dust(s, 12)),
                a("long_shadow", 40, at(10, 16, 22, 30), 2, 14, 150, 3, (s, t, i) -> { Vec3 p = s.position().add(dir(s, t).scale(2 + i * 2.6)); fx(s, ParticleTypes.SQUID_INK, p, 40, .9); for (LivingEntity e : foes(s, p, 1.9)) if (s.firstHit(e)) { hit(s, e, 8, .2); slow(e, 50, 5); } sfx(s, SoundEvents.SCULK_BLOCK_SPREAD, .4f); }));
            case "parallel_stalker" -> List.of(
                bind("fold_inside", 48, at(10, 20, 30, 42), 0, .4, .2, false, 3, 7, ParticleTypes.REVERSE_PORTAL, SoundEvents.PORTAL_TRIGGER, 1.6f, (s, t, i) -> { blind(t, 40); if (i == 3) fling(s, t, 1, .3); }),
                bind("spine_bend", 44, at(8, 16, 24, 34), 180, .5, .3, false, 4, 6, ParticleTypes.CRIT, SoundEvents.SKELETON_HURT, .3f, (s, t, i) -> slow(t, 80, 2)),
                a("four_of_me", 42, at(8, 14, 20, 26, 34), 1, 13, 170, 3, (s, t, i) -> { for (int k = 0; k < 4; k++) fx(s, ParticleTypes.REVERSE_PORTAL, around(t, 1.8, k * 90 + i * 20).add(0, 1, 0), 12, .2); teleport(s, around(t, 1.4, i * 90), t); hit(s, t, i == 4 ? 6 : 2, i == 4 ? .6 : 0); }));
            case "kuchisake" -> List.of(
                bind("measure_the_smile", 50, at(10, 20, 30, 42), 0, .8, .2, false, 3, 8, ParticleTypes.CRIT, SoundEvents.SHEEP_SHEAR, .5f, NONE),
                bind("coat_wrap", 46, at(8, 18, 28, 38), 180, .3, 0, false, 3, 7, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.ARMOR_EQUIP_LEATHER, .5f, (s, t, i) -> blind(t, 40)),
                a("crossing_cuts", 40, at(6, 12, 18, 24, 32), 1, 11, 130, 3, (s, t, i) -> { teleport(s, around(t, 1.6, i % 2 == 0 ? 60 + i * 40 : 240 + i * 40), t); hit(s, t, i == 4 ? 6 : 3, 0); fx(s, ParticleTypes.SWEEP_ATTACK, t.position().add(0, 1.2, 0), 2, .3); sfx(s, SoundEvents.SHEEP_SHEAR, .6f + i * .1f); }));
            case "teketeke" -> List.of(
                bind("leg_snatch", 44, at(8, 14, 20, 26, 36), WALK, .7, 0, true, 3, 6, ParticleTypes.CRIT, SoundEvents.WOOD_HIT, .6f, (s, t, i) -> { if (i > 0 && i < 4) push(s, facing(s).scale(-.6)); slow(t, 60, 3); }),
                bind("eye_level", 46, at(10, 24, 38), 0, .6, 0, true, 4, 9, ParticleTypes.SOUL, SoundEvents.WOOD_HIT, .4f, NONE),
                a("rail_screech", 38, at(6, 9, 12, 15, 18, 28), 3, 14, 140, 3, (s, t, i) -> { if (i < 5) { push(s, dir(s, t).scale(1.1)); fx(s, ParticleTypes.CRIT, s.position(), 16, .4); for (LivingEntity e : foes(s, s.position(), 1.9)) if (s.firstHit(e)) hit(s, e, 6, .2); } else { wave(s, 3, ParticleTypes.CRIT); for (LivingEntity e : foes(s, s.position(), 4)) { hit(s, e, 4, .5); terror(s, e, 50); } sfx(s, SoundEvents.ANVIL_LAND, 1.8f); } }));
            case "hachishaku" -> List.of(
                bind("up_to_the_brim", 50, at(10, 20, 30, 42), WALK, 1, 1.7, false, 3, 7, ParticleTypes.SNOWFLAKE, SoundEvents.PLAYER_HURT_FREEZE, .5f, (s, t, i) -> t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 50))),
                bind("hat_cover", 46, at(8, 18, 28, 38), 180, .5, 0, false, 3, 7, ParticleTypes.CLOUD, SoundEvents.ARMOR_EQUIP_LEATHER, .6f, (s, t, i) -> blind(t, 50)),
                a("white_hem", 38, at(10, 18, 26), 0, 7, 140, 3, (s, t, i) -> { wave(s, 2 + i * 2, ParticleTypes.SNOWFLAKE); for (LivingEntity e : foes(s, s.position(), 3 + i * 2)) { hit(s, e, i == 2 ? 6 : 2, i == 2 ? .9 : 0); e.setTicksFrozen(Math.min(300, e.getTicksFrozen() + 60)); slow(e, 40, 2); } sfx(s, SoundEvents.POWDER_SNOW_BREAK, .5f); }));
            case "kunekune" -> List.of(
                bind("knot", 48, at(10, 18, 26, 34, 42), WALK, .7, .6, false, 2, 7, ParticleTypes.WITCH, SoundEvents.LEASH_KNOT_PLACE, .6f, (s, t, i) -> weak(t, 60)),
                bind("same_shape", 46, at(10, 24, 38), 0, .8, 0, true, 4, 8, ParticleTypes.WITCH, SoundEvents.ILLUSIONER_MIRROR_MOVE, .5f, (s, t, i) -> { if (i == 2) madness(s, t, 100); }),
                a("whirl", 38, at(6, 11, 16, 21, 26, 32), 0, 6, 120, 3, (s, t, i) -> { push(s, dir(s, t).scale(.5)); for (LivingEntity e : foes(s, s.position(), 3.2)) hit(s, e, i == 5 ? 5 : 2, i == 5 ? 1.2 : 0); wave(s, 2.4, ParticleTypes.CLOUD); sfx(s, SoundEvents.PHANTOM_FLAP, .6f + i * .1f); }));

            // --- 弔鐘: 青銅の鐘を頭にした竹馬足の獣。危険を告げて回る ---
            case "knell" -> List.of(
                a("stilt_stab", 26, at(6, 10, 14, 19), 0, 3.8, 26, 4, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.4), 1.9)) hit(s, e, 3, i == 3 ? .5 : 0); dust(s, 8); sfx(s, SoundEvents.COPPER_HIT, .6f + i * .1f); }),
                a("toll", 40, at(10, 20, 30), 0, 12, 180, 3, (s, t, i) -> { sfx(s, SoundEvents.BELL_BLOCK, .5f); wave(s, 3 + i * 3.5, ParticleTypes.ENCHANTED_HIT); for (LivingEntity e : foes(s, s.position(), 12)) { hit(s, e, e.getMobType() == MobType.UNDEAD ? 4 : 3, .4); if (i == 0) terror(s, e, 60); } }),
                a("clapper_lash", 32, at(10, 18), 3, 12, 90, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 4, 0); pull(s, t, .24); sfx(s, SoundEvents.CHAIN_PLACE, .5f); } else for (LivingEntity e : foes(s, ahead(s, 1.4), 2.4)) hit(s, e, 6, .5); }),
                a("trample", 34, at(8, 12, 16, 20, 24), 3, 13, 110, 3, (s, t, i) -> { push(s, dir(s, t).scale(.95)); for (LivingEntity e : foes(s, s.position(), 2.2)) if (s.firstHit(e)) { hit(s, e, 9, 1); toss(e, .4); } dust(s, 18); }),
                a("hush", 40, at(12, 28), 0, 10, 230, 2, (s, t, i) -> { sfx(s, SoundEvents.BELL_RESONATE, .5f); for (LivingEntity e : foes(s, s.position(), 10)) { if (i == 0) { strip(e); slow(e, 40, 5); blind(e, 50); } else hit(s, e, 7, .2); } }),
                a("forewarning", 34, at(16), 0, 24, 300, 2, (s, t, i) -> { sfx(s, SoundEvents.BELL_BLOCK, 1.1f); for (LivingEntity e : foes(s, s.position(), 24)) { effect(e, MobEffects.GLOWING, 200, 0); weak(e, 140); } hit(s, t, 4, 0); if (s.ward() != null) effect(s.ward(), MobEffects.DAMAGE_RESISTANCE, 120, 0); }),
                bind("bell_cage", 52, at(10, 20, 30, 44), WALK, .9, 0, false, 3, 8, ParticleTypes.ENCHANTED_HIT, SoundEvents.BELL_BLOCK, .6f, (s, t, i) -> { blind(t, 40); slow(t, 40, 6); }),
                bind("clapper_noose", 48, at(8, 18, 28, 40), 0, 1.4, 1.6, false, 3, 6, ParticleTypes.CRIT, SoundEvents.CHAIN_PLACE, .4f, (s, t, i) -> { if (i == 3) { t.setDeltaMovement(0, -1.2, 0); t.hurtMarked = true; } }),
                pop("under_the_rim", 44, at(8, 28), 10, ParticleTypes.FLAME, SoundEvents.BELL_RESONATE, .4f, NONE));
            // --- The Hauler: 脚の無い巨体が、両腕だけで体を引きずって来る。近づく間は音を立てない ---
            case "hauler" -> List.of(
                a("bucket_swipe", 26, at(8, 16), 0, 4.8, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 5, 60)) hit(s, e, 6, .7); dust(s, 14); sfx(s, SoundEvents.IRON_GOLEM_ATTACK, .5f + i * .1f); }),
                a("dead_weight", 38, at(16, 26), 0, 5.4, 120, 3, (s, t, i) -> { Vec3 p = ahead(s, 2.4); ring(s, p, 3.4, i == 0 ? 8 : 5, i == 0 ? .1 : .8); if (i == 0) for (LivingEntity e : foes(s, p, 3.4)) slow(e, 40, 4); dust(s, 40); sfx(s, SoundEvents.ANVIL_LAND, .4f); }),
                a("haul_in", 34, at(12, 22), 3, 13, 90, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 3, 0); pull(s, t, .24); sfx(s, SoundEvents.CHAIN_PLACE, .4f); } else { for (LivingEntity e : foes(s, ahead(s, 2), 2.8)) hit(s, e, 8, .4); dust(s, 20); sfx(s, SoundEvents.IRON_GOLEM_DAMAGE, .5f); } }),
                a("plow_through", 40, at(8, 13, 18, 23, 28), 4, 15, 130, 3, (s, t, i) -> { push(s, dir(s, t).scale(.95)); for (LivingEntity e : foes(s, s.position(), 2.6)) if (s.firstHit(e)) { hit(s, e, 9, 1.2); toss(e, .45); } dust(s, 22); sfx(s, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, .5f + i * .05f); }),
                a("thud_behind_you", 48, at(8, 17, 26, 38), 4, 16, 200, 2, (s, t, i) -> { if (i < 3) { from(s, around(t, 5 - i, 100 + 130 * i), SoundEvents.ANVIL_LAND, .35f); slow(t, 16, 2 + i); terror(s, t, 30); } else { teleport(s, behind(t, .9), t); ring(s, t.position(), 2.8, 10, .6); dust(s, 40); sfx(s, SoundEvents.ANVIL_LAND, .5f); } }),
                a("steam_vent", 36, at(12, 18, 24), 0, 6, 150, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 6.5, 50)) { hit(s, e, 4, .2); blind(e, 40); } for (int k = 1; k < 6; k++) fx(s, ParticleTypes.CLOUD, ahead(s, k * 1.1).add(0, 1.2, 0), 8, .3 + k * .1); sfx(s, SoundEvents.FIRE_EXTINGUISH, .5f); }),
                bind("slow_crush", 62, at(10, 22, 32, 42, 52), WALK, 2.2, 1.2, false, 2.5, 7, ParticleTypes.CRIT, SoundEvents.IRON_GOLEM_DAMAGE, .4f, (s, t, i) -> { if (i > 0) weak(t, 60); }),
                bind("under_the_bulk", 50, at(8, 18, 28, 40), WALK, 1.8, 0, true, 3, 7, ParticleTypes.LARGE_SMOKE, SoundEvents.ANVIL_STEP, .5f, (s, t, i) -> dust(s, 12)),
                pop("porthole", 44, at(8, 30), 10, ParticleTypes.BUBBLE_POP, SoundEvents.CONDUIT_AMBIENT, .5f, (s, t, i) -> { if (i == 0) fx(s, ParticleTypes.SPLASH, t.getEyePosition(), 30, .5); }));
            // --- Pickett: 腰から千切れた看板のマスコット。洞窟の奥から、穴も岩も抜けて来る ---
            case "pickett" -> List.of(
                a("mallet_hands", 26, at(7, 12, 18), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 55)) hit(s, e, i == 2 ? 6 : 3, i == 2 ? .7 : 0); if (i == 2) dust(s, 20); sfx(s, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .5f + i * .1f); }),
                a("open_cave_charge", 38, at(6, 10, 14, 18, 26), 3, 15, 110, 3, (s, t, i) -> { if (i < 4) { push(s, dir(s, t).scale(.9)); for (LivingEntity e : foes(s, s.position(), 2.1)) if (s.firstHit(e)) hit(s, e, 5, .3); dust(s, 10); } else for (LivingEntity e : foes(s, ahead(s, 1.6), 2.4)) { hit(s, e, 7, .9); toss(e, .4); } sfx(s, SoundEvents.RAVAGER_STEP, 1.2f - i * .1f); }),
                a("out_of_the_rock", 40, at(14, 23), 2, 14, 150, 3, (s, t, i) -> { if (i == 0) { teleport(s, around(t, .9, 160), t); hit(s, t, 6, 0); toss(t, .6); dust(s, 50); sfx(s, SoundEvents.GRAVEL_BREAK, .4f); } else { ring(s, ahead(s, 1.2), 2.8, 6, .6); dust(s, 24); sfx(s, SoundEvents.DEEPSLATE_BREAK, .5f); } }),
                a("sniff_sniff", 44, at(9, 18, 27, 35), 0, 9, 180, 2, (s, t, i) -> { if (i < 3) { slow(t, 14, 3 + i * 2); terror(s, t, 30); hit(s, t, 1, 0); sfx(s, SoundEvents.SNIFFER_SNIFFING, .5f); } else { if (s.distanceTo(t) > 2.8) teleport(s, around(t, 1.2, 0), t); hit(s, t, 9, .3); sfx(s, SoundEvents.RAVAGER_ATTACK, .7f); } }),
                a("trailing_rope", 34, at(10, 21), 0, 4.6, 120, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 4.6)) { hit(s, e, 6, .4); slow(e, 40, 2); } wave(s, 3.4, ParticleTypes.SWEEP_ATTACK); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f + i * .2f); }),
                a("wrong_voice", 46, at(12, 24, 36), 2, 14, 240, 2, (s, t, i) -> { from(s, around(t, 4, 110 * (i + 1)), FriendlyHorror.sound(s.kind, "ambient"), .7f + i * .2f); for (LivingEntity e : foes(s, t.position(), 7)) if (i < 2) { slow(e, 16, 3); hit(s, e, 1, 0); } else { madness(s, e, 140); hit(s, e, 3, 0); fx(s, ParticleTypes.WITCH, e.getEyePosition(), 8, .3); } }),
                bind("hole_too_small", 52, at(8, 18, 28, 40), WALK, 1.5, 0, true, 3, 7, ParticleTypes.SMOKE, SoundEvents.GRAVEL_BREAK, .5f, (s, t, i) -> { blind(t, 40); dust(s, 14); }),
                bind("big_smile", 48, at(8, 20, 34), 0, 1.4, .5, false, 4, 8, ParticleTypes.CRIT, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .4f, (s, t, i) -> { if (i > 0) weak(t, 80); }),
                pop("behind_the_sign", 42, at(8, 28), 10, ParticleTypes.SMOKE, SoundEvents.BARREL_CLOSE, .4f, NONE));
            // --- The Midnight Lurker(MIT): 真夜中に遠くから見つめ、目を離すたびに近い。闇の門を残して消え、追いつけるのに追いつかず、もてあそぶ ---
            case "midnight_lurker" -> List.of(
                a("gaunt_claws", 26, at(7, 13, 20), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 60)) { hit(s, e, i == 2 ? 6 : 4, i == 2 ? .6 : 0); if (i == 2) bleed(e, false); } sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f + i * .1f); }),
                a("void_gateway", 46, at(10, 20, 33), 2, 14, 170, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); slow(t, 26, 9); hit(s, t, 1, 0); } else if (i == 1) { hit(s, t, 4, 0); blind(t, 50); } else { teleport(s, around(t, .8, 0), t); for (LivingEntity e : foes(s, t.position(), 2.4)) { hit(s, e, 8, .3); toss(e, .6); } } fx(s, ParticleTypes.SQUID_INK, s.mark == null ? t.position() : s.mark, 40, .8); sfx(s, SoundEvents.SOUL_ESCAPE, .4f + i * .1f); }),
                a("toying_with_you", 50, at(10, 20, 30, 42), 3, 15, 160, 3, (s, t, i) -> { if (i < 3) { teleport(s, around(t, 3.4 - i * .8, 150 + i * 30), t); terror(s, t, 14); hit(s, t, 1, 0); sfx(s, SoundEvents.STONE_STEP, .5f); } else { teleport(s, around(t, 1, 180), t); hit(s, t, 11, .8); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .4f); } }),
                a("phantom_lurkers", 46, at(8, 17, 26, 36), 0, 14, 220, 2, (s, t, i) -> { for (int k = 0; k < 3; k++) if (k == i || i == 3) fx(s, ParticleTypes.SQUID_INK, around(t, i == 3 ? 1 : 2.4, 120 * k + 60).add(0, 1.2, 0), 20, .25); if (i < 3) { slow(t, 14, 5); lookAt(t, s); hit(s, t, 2, 0); from(s, around(t, 2.4, 120 * i + 60), FriendlyHorror.sound(s.kind, "omen"), .8f + i * .2f); } else for (LivingEntity e : foes(s, t.position(), 2.6)) { hit(s, e, 7, .3); madness(s, e, 80); } }),
                a("torches_die", 44, at(8, 20, 34), 0, 12, 240, 2, (s, t, i) -> { if (i < 2) { for (LivingEntity e : foes(s, s.position(), 11)) { blind(e, 40); slow(e, 20, 2); hit(s, e, 1, 0); } fx(s, ParticleTypes.LARGE_SMOKE, s.position().add(0, 1.6, 0), 40, 2); sfx(s, SoundEvents.FIRE_EXTINGUISH, .5f); } else { teleport(s, around(t, 1, 90), t); for (LivingEntity e : foes(s, t.position(), 2.2)) hit(s, e, 9, .5); sfx(s, SoundEvents.PLAYER_ATTACK_CRIT, .4f); } }),
                a("stun_shockwave", 38, at(12, 24), 0, 5.5, 200, 2, (s, t, i) -> { wave(s, 2.5 + i * 2.5, ParticleTypes.SQUID_INK); for (LivingEntity e : foes(s, s.position(), 5.5)) { if (i == 0) { slow(e, 40, 9); weak(e, 40); } hit(s, e, i == 0 ? 3 : 5, i * .8); } sfx(s, SoundEvents.WARDEN_SONIC_BOOM, .5f + i * .2f); }),
                a("doors_mean_nothing", 40, at(6, 10, 14, 18, 28), 3, 15, 110, 3, (s, t, i) -> { if (i < 4) { push(s, dir(s, t).scale(.95)); for (LivingEntity e : foes(s, s.position(), 1.9)) if (s.firstHit(e)) hit(s, e, 4, .2); dust(s, 8); sfx(s, SoundEvents.STONE_STEP, .4f); } else { for (LivingEntity e : foes(s, ahead(s, 1.4), 2.4)) { hit(s, e, 7, .9); toss(e, .35); } sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .5f); } }),
                bind("pinned_at_midnight", 52, at(8, 18, 28, 40), WALK, .9, 0, true, 3, 8, ParticleTypes.SQUID_INK, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .4f, (s, t, i) -> blind(t, 40)),
                bind("into_the_gateway", 50, at(10, 20, 30, 40), 180, 1.3, .5, false, 3, 7, ParticleTypes.SQUID_INK, SoundEvents.SOUL_ESCAPE, .4f, (s, t, i) -> { fx(s, ParticleTypes.SQUID_INK, t.position(), 26, .5); if (i == 3) weak(t, 100); }),
                pop("snap_stare", 46, at(8, 32), 10, ParticleTypes.SQUID_INK, SoundEvents.WARDEN_HEARTBEAT, .5f, (s, t, i) -> { if (i == 1) blind(t, 50); }));
            // --- Omineye(同MOD): 顔いっぱいの一つ目と、腹いっぱいの口。地中から這い出し、吠える ---
            case "omineye" -> List.of(
                a("wide_swat", 28, at(9, 19), 0, 4, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.2, 80)) hit(s, e, i == 0 ? 5 : 7, .7); dust(s, 12); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .4f); }),
                a("belly_roar", 56, at(22, 28, 34), 0, 11, 230, 3, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 2.5, ParticleTypes.SONIC_BOOM); for (LivingEntity e : foes(s, s.position(), 5.5 + i * 2.5)) { hit(s, e, 4, .5); terror(s, e, 60); slow(e, 40, 1); } }),
                a("up_through_the_floor", 48, at(16, 28), 1, 15, 160, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); slow(t, 20, 5); hit(s, t, 1, 0); fx(s, ParticleTypes.CLOUD, t.position(), 24, .7); sfx(s, SoundEvents.WARDEN_DIG, .5f); } else { teleport(s, s.mark == null ? t.position() : s.mark, t); for (LivingEntity e : foes(s, s.position(), 3)) { hit(s, e, 9, .4); toss(e, .8); } dust(s, 60); sfx(s, SoundEvents.GENERIC_EXPLODE, .7f); } }),
                a("it_sees_you", 46, at(10, 22, 35), 0, 15, 200, 3, (s, t, i) -> { lookAt(t, s); for (LivingEntity e : cone(s, 15, 22)) { effect(e, MobEffects.GLOWING, 80, 0); slow(e, 20, 2 + i * 2); hit(s, e, i == 2 ? 7 : 2, 0); if (i == 2) madness(s, e, 100); } fx(s, ParticleTypes.ENCHANTED_HIT, t.getEyePosition(), 14, .3); sfx(s, SoundEvents.ELDER_GUARDIAN_CURSE, 1.4f - i * .2f); }),
                a("back_pipes", 44, at(12, 19, 26, 34), 0, 6, 180, 2, (s, t, i) -> { for (int k = 0; k < 8; k++) fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.position().add(Math.cos(k * .785) * (1.4 + i), .6, Math.sin(k * .785) * (1.4 + i)), 2, .3); for (LivingEntity e : foes(s, s.position(), 3 + i)) { hit(s, e, 2.5, 0); weak(e, 100); effect(e, MobEffects.POISON, 60, 0); } sfx(s, SoundEvents.LAVA_EXTINGUISH, .4f); }),
                a("two_fists", 42, at(10, 20, 31), 0, 4.4, 90, 3, (s, t, i) -> { if (i < 2) for (LivingEntity e : foes(s, ahead(s, 1.6), 2)) { hit(s, e, 4, 0); slow(e, 16, 4); } else quake(s, ahead(s, 1.8), 3.4, 8, .8); dust(s, 20); sfx(s, SoundEvents.ANVIL_LAND, .5f); }),
                a("shoulder_first", 38, at(6, 10, 14, 19), 4, 15, 120, 3, (s, t, i) -> { push(s, dir(s, t).scale(1)); for (LivingEntity e : foes(s, s.position(), 2.3)) if (s.firstHit(e)) { hit(s, e, 9, 1.5); toss(e, .4); } dust(s, 16); sfx(s, SoundEvents.RAVAGER_STEP, .6f); }),
                bind("belly_teeth", 52, at(9, 18, 27, 40), WALK, .9, .4, false, 3.5, 8, ParticleTypes.CRIT, SoundEvents.PHANTOM_BITE, .4f, (s, t, i) -> { if (i > 0) { bleed(t, false); s.heal(1.5f); } }),
                bind("held_to_the_eye", 54, at(10, 22, 34, 44), WALK, 1.5, 1.5, false, 3, 7, ParticleTypes.ENCHANTED_HIT, SoundEvents.WARDEN_HEARTBEAT, .5f, (s, t, i) -> { if (i > 0) madness(s, t, 60); }),
                pop("one_eye_open", 48, at(8, 33), 10, ParticleTypes.ENCHANTED_HIT, SoundEvents.ELDER_GUARDIAN_AMBIENT, .6f, (s, t, i) -> effect(t, MobEffects.GLOWING, 80, 0)));
            // --- Obfuscated(同MOD): 目が無く、音だけで探す。耳を澄まし、聞きつけると叫ぶ ---
            case "obfuscated" -> List.of(
                a("comb_fingers", 26, at(7, 13, 19), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 50)) { hit(s, e, i == 2 ? 6 : 4, 0); bleed(e, false); } sfx(s, SoundEvents.SHEEP_SHEAR, .5f + i * .1f); }),
                a("blind_screech", 48, at(10, 18, 26, 34), 0, 11, 220, 3, (s, t, i) -> { if (i == 0) voice(s); wave(s, 2 + i * 2.4, ParticleTypes.SONIC_BOOM); for (LivingEntity e : foes(s, s.position(), 4 + i * 2.4)) { hit(s, e, 3, .2); effect(e, MobEffects.CONFUSION, 100, 0); terror(s, e, 50); } }),
                a("whoever_moves", 48, at(10, 21, 34), 1, 14, 170, 3, (s, t, i) -> { if (i < 2) { for (LivingEntity e : foes(s, s.position(), 12)) { slow(e, 16, 3); hit(s, e, 1, 0); } sfx(s, SoundEvents.SCULK_CLICKING, .6f); } else { LivingEntity e = foes(s, s.position(), 14).stream().max(java.util.Comparator.comparingDouble(x -> x.getDeltaMovement().horizontalDistanceSqr())).orElse(t); teleport(s, around(e, 1, 0), e); hit(s, e, 11, .5); sfx(s, SoundEvents.PLAYER_ATTACK_CRIT, .5f); } }),
                a("out_of_focus", 38, at(7, 14, 21, 29), 0, 9, 120, 3, (s, t, i) -> { teleport(s, around(t, 1.3, new int[]{70, -70, 150, 0}[i]), t); hit(s, t, i == 3 ? 6 : 3, i == 3 ? .5 : 0); fx(s, ParticleTypes.SQUID_INK, s.position().add(0, 1.4, 0), 14, .3); sfx(s, SoundEvents.CHORUS_FRUIT_TELEPORT, .4f); }),
                a("your_name_is_gone", 46, at(12, 24, 36), 0, 12, 240, 2, (s, t, i) -> { strip(t); blind(t, 50); weak(t, 140); hit(s, t, i == 2 ? 7 : 2, 0); if (i == 2) madness(s, t, 160); fx(s, ParticleTypes.ENCHANT, t.getEyePosition(), 26, .5); sfx(s, SoundEvents.BOOK_PAGE_TURN, .4f); }),
                a("hollow_chest", 42, at(10, 20, 31), 1, 9, 180, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 9)) { if (i < 2) { pull(s, e, .8); hit(s, e, 2, 0); } else if (s.distanceTo(e) < 3.6) hit(s, e, 8, .9); } fx(s, ParticleTypes.PORTAL, s.position().add(0, 1.8, 0), 40, .8); sfx(s, SoundEvents.PORTAL_TRIGGER, 1.6f); }),
                a("tapping_closer", 44, at(8, 15, 22, 32), 3, 15, 130, 3, (s, t, i) -> { if (i < 3) { push(s, dir(s, t).scale(.85)); slow(t, 14, 1 + i); from(s, around(t, 1.5, 120 * i), SoundEvents.WOODEN_BUTTON_CLICK_ON, .5f); for (LivingEntity e : foes(s, s.position(), 1.8)) if (s.firstHit(e)) hit(s, e, 3, 0); } else for (LivingEntity e : foes(s, ahead(s, 1.4), 2.4)) hit(s, e, 8, .6); }),
                bind("fingers_over_mouth", 50, at(8, 18, 28, 39), 180, .9, .5, false, 3, 7, ParticleTypes.SQUID_INK, SoundEvents.WOOL_PLACE, .4f, (s, t, i) -> { blind(t, 40); weak(t, 60); }),
                bind("ear_to_your_heart", 54, at(9, 20, 31, 43), WALK, 1.3, .6, false, 3, 8, ParticleTypes.CRIT, SoundEvents.WARDEN_HEARTBEAT, 1.2f, (s, t, i) -> { if (i == 3) wound(s, t, Gore.CUT); }),
                pop("no_eyes_needed", 46, at(8, 31), 10, ParticleTypes.SQUID_INK, SoundEvents.SCULK_CLICKING, .4f, NONE));
            // --- The Deep Void(MIT)の Stalker: 光の無い所に居る者を地の底まで追う。地面から掘り出て、「虚無の呼び声」で引き寄せる ---
            case "void_stalker" -> List.of(
                a("scythe_claw", 28, at(8, 15, 22), 0, 4.4, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.6, 65)) { hit(s, e, i == 2 ? 7 : 4, i == 2 ? .5 : 0); if (i == 2) bleed(e, true); } sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .4f + i * .1f); }),
                a("call_of_the_void", 50, at(12, 22, 32, 41), 2, 15, 210, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 15)) { if (i < 3) { pull(s, e, .7); slow(e, 14, 2); hit(s, e, 1, 0); } else if (s.distanceTo(e) < 5) { hit(s, e, 9, .6); blind(e, 60); } } fx(s, ParticleTypes.SCULK_SOUL, s.position().add(0, 2, 0), 20, 1); sfx(s, SoundEvents.WARDEN_AMBIENT, .5f); }),
                a("dig_you_out", 48, at(14, 28), 1, 16, 160, 3, (s, t, i) -> { if (i == 0) { slow(t, 20, 6); hit(s, t, 1, 0); fx(s, ParticleTypes.SCULK_SOUL, t.position(), 16, .6); sfx(s, SoundEvents.WARDEN_DIG, .6f); } else { teleport(s, around(t, .9, 180), t); for (LivingEntity e : foes(s, s.position(), 2.8)) { hit(s, e, 10, .2); toss(e, .75); } dust(s, 50); sfx(s, SoundEvents.WARDEN_EMERGE, 1.2f); } }),
                a("put_out_the_light", 42, at(10, 20, 31), 0, 13, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 12)) { blind(e, 60); if (i == 2) hit(s, e, 6, .2); else hit(s, e, 1, 0); terror(s, e, 40); } fx(s, ParticleTypes.SQUID_INK, s.position().add(0, 1.5, 0), 50, 3); sfx(s, SoundEvents.CANDLE_EXTINGUISH, .5f); }),
                a("faster_than_light", 38, at(5, 9, 13, 17, 26), 4, 17, 110, 3, (s, t, i) -> { if (i < 4) { push(s, dir(s, t).scale(1.15)); for (LivingEntity e : foes(s, s.position(), 2)) if (s.firstHit(e)) hit(s, e, 4, 0); sfx(s, SoundEvents.STONE_STEP, .4f); } else { for (LivingEntity e : foes(s, ahead(s, 1.6), 2.6)) hit(s, e, 8, .7); sfx(s, SoundEvents.PLAYER_ATTACK_CRIT, .4f); } }),
                a("souls_in_my_ribs", 46, at(12, 19, 26, 35), 0, 12, 180, 3, (s, t, i) -> { LivingEntity e = foes(s, s.position(), 12).stream().skip(i % Math.max(1, foes(s, s.position(), 12).size())).findFirst().orElse(t); for (int k = 1; k < 7; k++) fx(s, ParticleTypes.SCULK_SOUL, s.getEyePosition().lerp(e.getEyePosition(), k / 6.), 3, .1); hit(s, e, 4, 0); weak(e, 80); s.heal(1); sfx(s, SoundEvents.SOUL_ESCAPE, .7f + i * .1f); }),
                a("over_the_wall", 44, at(10, 26), 2, 14, 140, 3, (s, t, i) -> { if (i == 0) { leap(s, t, .62); hit(s, t, 1, 0); slow(t, 18, 4); sfx(s, SoundEvents.PHANTOM_FLAP, .4f); } else { if (s.distanceTo(t) > 3) teleport(s, around(t, 1, 0), t); ring(s, s.position(), 3, 9, .5); dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, .9f); } }),
                bind("hung_on_the_claw", 52, at(8, 18, 28, 41), WALK, 1.8, 1.2, false, 3, 8, ParticleTypes.SCULK_SOUL, SoundEvents.TRIDENT_HIT, .4f, (s, t, i) -> { if (i > 0) bleed(t, i == 3); }),
                bind("closing_ribs", 54, at(9, 19, 29, 42), 0, .8, 1, false, 3, 7, ParticleTypes.SCULK_SOUL, SoundEvents.SKELETON_HURT, .4f, (s, t, i) -> { if (i > 0) s.heal(2); weak(t, 60); }),
                pop("two_white_eyes", 46, at(8, 32), 11, ParticleTypes.SCULK_SOUL, SoundEvents.WARDEN_HEARTBEAT, .5f, (s, t, i) -> blind(t, 40)));
            // --- 同MODの Weaver of Souls: 赤い面の下で糸を紡ぐ四つ足。背中には、繋がれた骸骨が乗っている ---
            case "soul_weaver" -> List.of(
                a("bone_fingers", 28, at(9, 18), 0, 4.4, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.8, 60)) hit(s, e, i == 0 ? 5 : 7, i * .5); sfx(s, SoundEvents.SKELETON_HURT, .4f + i * .1f); }),
                a("threads_of_souls", 50, at(10, 19, 28, 39), 0, 13, 190, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 5)) { for (int k = 1; k < 8; k++) fx(s, ParticleTypes.SOUL, s.getEyePosition().lerp(e.position().add(0, 1, 0), k / 7.), 1, .02); if (i < 3) { slow(e, 16, 3 + i * 2); hit(s, e, 1.5, 0); } else { pull(s, e, 1); hit(s, e, 6, 0); } } sfx(s, SoundEvents.LEASH_KNOT_PLACE, .5f + i * .15f); }),
                a("ring_of_flames", 46, at(12, 19, 26, 34), 0, 8, 200, 3, (s, t, i) -> { wave(s, 1.8 + i * 1.6, ParticleTypes.SOUL_FIRE_FLAME); for (LivingEntity e : foes(s, s.position(), 2.6 + i * 1.6)) { hit(s, e, 3.5, .1); e.setSecondsOnFire(3); } sfx(s, SoundEvents.FIRECHARGE_USE, .5f); }),
                a("the_riders_reach", 44, at(8, 15, 22, 31), 0, 5, 110, 3, (s, t, i) -> { hit(s, t, i == 3 ? 6 : 3, 0); for (LivingEntity e : foes(s, t.position(), 2)) if (e != t) hit(s, e, 2.5, 0); fx(s, ParticleTypes.CRIT, t.position().add(0, 1.4, 0), 10, .3); sfx(s, SoundEvents.SKELETON_STEP, .4f + i * .15f); }),
                a("belly_to_the_ground", 40, at(6, 10, 14, 18, 28), 3, 16, 110, 3, (s, t, i) -> { if (i < 4) { push(s, dir(s, t).scale(.95)); for (LivingEntity e : foes(s, s.position(), 2.2)) if (s.firstHit(e)) { hit(s, e, 4, 0); slow(e, 20, 3); } sfx(s, SoundEvents.SPIDER_STEP, .4f); } else { for (LivingEntity e : foes(s, ahead(s, 1.8), 2.6)) { hit(s, e, 7, .8); toss(e, .5); } sfx(s, SoundEvents.RAVAGER_ATTACK, .6f); } }),
                a("sermon_of_the_mask", 52, at(12, 25, 39), 1, 13, 230, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 12)) { lookAt(e, s); slow(e, 26, 2 + i * 2); weak(e, 100); hit(s, e, i == 2 ? 6 : 1, 0); if (i == 2) terror(s, e, 80); } fx(s, ParticleTypes.SOUL_FIRE_FLAME, s.getEyePosition(), 16, .4); sfx(s, SoundEvents.BELL_RESONATE, .5f); }),
                a("soul_volley", 40, at(10, 18, 26), 3, 16, 120, 3, (s, t, i) -> { for (int k = 1; k < 9; k++) fx(s, ParticleTypes.SOUL_FIRE_FLAME, s.getEyePosition().lerp(t.position().add(0, 1, 0), k / 8.), 2, .05); for (LivingEntity e : foes(s, t.position(), 1.8)) { hit(s, e, 5, .2); e.setSecondsOnFire(2); } sfx(s, SoundEvents.BLAZE_SHOOT, .5f + i * .1f); }),
                bind("woven_in", 54, at(10, 20, 30, 42), 0, 2.2, .3, false, 3, 8, ParticleTypes.SOUL, SoundEvents.LEASH_KNOT_PLACE, .4f, (s, t, i) -> slow(t, 40, 7)),
                bind("under_the_mask", 52, at(9, 19, 29, 41), WALK, 2.4, 0, true, 3, 7, ParticleTypes.SOUL_FIRE_FLAME, SoundEvents.SOUL_ESCAPE, .4f, (s, t, i) -> { if (i > 0) { s.heal(1.5f); weak(t, 80); } }),
                pop("red_face_in_the_dark", 48, at(8, 33), 10, ParticleTypes.SOUL_FIRE_FLAME, SoundEvents.BELL_BLOCK, .4f, (s, t, i) -> { if (i == 1) t.setSecondsOnFire(3); }));
            // --- 同MODの Masked Hunter: 罠を張り、短剣を投げ、地面から棘を生やす狩人。獲物の叫びを遠くまで響かせる ---
            case "masked_hunter" -> List.of(
                a("hooked_hands", 28, at(7, 14, 21), 0, 4, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.2, 55)) { hit(s, e, i == 2 ? 6 : 4, 0); bleed(e, i == 2); } sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .6f); }),
                a("step_on_it", 46, at(10, 20, 33), 1, 14, 170, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); fx(s, ParticleTypes.CRIT, s.mark, 12, .4); hit(s, t, 1, 0); sfx(s, SoundEvents.CHAIN_PLACE, .5f); } else if (i == 1) { slow(t, 40, 9); hit(s, t, 5, 0); bleed(t, false); sfx(s, SoundEvents.IRON_TRAPDOOR_CLOSE, .5f); } else { teleport(s, around(t, 1.1, 180), t); hit(s, t, 9, .5); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }),
                a("throwing_knives", 36, at(8, 13, 18, 24), 3, 15, 100, 4, (s, t, i) -> { for (int k = 1; k < 8; k++) fx(s, ParticleTypes.CRIT, s.getEyePosition().lerp(t.position().add(0, 1.1, 0), k / 7.), 1, .02); hit(s, t, i == 3 ? 5 : 3, 0); bleed(t, false); sfx(s, SoundEvents.TRIDENT_THROW, 1.3f + i * .1f); }),
                a("spike_garden", 44, at(12, 17, 22, 27, 34), 0, 10, 150, 3, (s, t, i) -> { Vec3 p = i == 4 ? t.position() : ahead(s, 1.8 + i * 1.8); fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.BONE_BLOCK.defaultBlockState()), p, 30, .5); for (LivingEntity e : foes(s, p, 2)) { hit(s, e, i == 4 ? 5 : 4, 0); toss(e, .4); } sfx(s, SoundEvents.EVOKER_FANGS_ATTACK, .6f); }),
                a("scream_of_the_prey", 44, at(10, 20, 31), 0, 14, 230, 2, (s, t, i) -> { if (i == 0) voice(s); from(s, around(t, 3, 120 * i), FriendlyHorror.sound(s.kind, "hurt"), .7f); for (LivingEntity e : foes(s, s.position(), 13)) { terror(s, e, 60); hit(s, e, i == 2 ? 5 : 2, 0); } wave(s, 3 + i * 3, ParticleTypes.CLOUD); }),
                a("single_antler", 38, at(9, 16, 26), 0, 5, 90, 3, (s, t, i) -> { push(s, dir(s, t).scale(.5)); for (LivingEntity e : foes(s, ahead(s, 1.6), 2)) { hit(s, e, i == 2 ? 8 : 3, i == 2 ? .6 : 0); if (i == 2) toss(e, .85); } sfx(s, SoundEvents.GOAT_RAM_IMPACT, .5f); }),
                a("tree_to_tree", 48, at(9, 18, 27, 37), 2, 15, 140, 3, (s, t, i) -> { teleport(s, around(t, 1.4, new int[]{80, -80, 170, 0}[i]), t); hit(s, t, i == 3 ? 7 : 3, i == 3 ? .6 : 0); fx(s, ParticleTypes.CLOUD, s.position(), 12, .4); sfx(s, SoundEvents.AZALEA_LEAVES_BREAK, .5f); }),
                bind("dragged_to_the_cabin", 54, at(8, 17, 26, 35, 45), WALK, 1.7, 0, true, 2.5, 7, ParticleTypes.CLOUD, SoundEvents.CHAIN_HIT, .5f, (s, t, i) -> { if (i > 0 && i < 4) { push(s, facing(s).scale(-.55)); dust(s, 14); } }),
                bind("worth_mounting", 52, at(9, 20, 31, 42), WALK, 2.2, 1, false, 3, 8, ParticleTypes.CRIT, SoundEvents.CHAIN_FALL, .5f, (s, t, i) -> { if (i == 3) bleed(t, true); }),
                pop("not_a_tree", 48, at(8, 34), 10, ParticleTypes.CLOUD, SoundEvents.AZALEA_LEAVES_BREAK, .4f, NONE));
            // --- 同MODの False Hydra(元は「歌を聞いた者は、その存在を忘れる」という話): 五つの首と六本の腕。居たことを、誰も覚えていない ---
            case "false_hydra" -> List.of(
                a("neck_sweep", 36, at(20, 26), 0, 7, 40, 4, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 7.4)) hit(s, e, i == 0 ? 5 : 6, .9); wave(s, 6.4, ParticleTypes.SWEEP_ATTACK); dust(s, 30); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .3f); }),
                a("arms_from_below", 40, at(18, 24, 31), 0, 14, 130, 4, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3)) { hit(s, e, i == 2 ? 6 : 3, 0); slow(e, 20, 6); if (i == 2) toss(e, .7); } fx(s, ParticleTypes.POOF, t.position(), 26, .8); sfx(s, SoundEvents.ROOTED_DIRT_BREAK, .4f); }),
                a("forgotten_song", 48, at(14, 22, 30, 38), 0, 14, 240, 3, (s, t, i) -> { if (i == 0) voice(s); for (LivingEntity e : foes(s, s.position(), 14)) { if (e instanceof Mob m && light(m)) m.setTarget(null); slow(e, 16, 2); effect(e, MobEffects.CONFUSION, 120, 0); hit(s, e, i == 3 ? 5 : 1.5, 0); fx(s, ParticleTypes.NOTE, e.getEyePosition().add(0, .5, 0), 3, .3); } }),
                a("five_heads_down", 58, at(25, 38, 49), 0, 9, 150, 3, (s, t, i) -> { quake(s, ahead(s, 4.6), 4.8, i == 2 ? 7 : 4.5, .5); for (LivingEntity e : foes(s, ahead(s, 4.6), 4.8)) bleed(e, false); sfx(s, SoundEvents.PHANTOM_BITE, .3f); }),
                a("skewer_arms", 50, at(14, 21, 28, 37), 0, 9, 90, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 9.4, 45)) { hit(s, e, i == 3 ? 5 : 3.5, i == 3 ? .6 : 0); bleed(e, false); } sfx(s, SoundEvents.TRIDENT_HIT, .4f + i * .1f); }),
                a("thrown_boulder", 46, at(12, 31), 4, 18, 130, 3, (s, t, i) -> { if (i == 0) { slow(t, 24, 2); hit(s, t, 1, 0); dust(s, 40); sfx(s, SoundEvents.DEEPSLATE_BREAK, .4f); } else { for (int k = 1; k < 9; k++) fx(s, ParticleTypes.POOF, s.position().add(0, 6, 0).lerp(t.position(), k / 8.), 3, .2); quake(s, t.position(), 3.4, 10, 1); } }),
                a("where_did_it_go", 48, at(18, 32), 1, 16, 170, 3, (s, t, i) -> { if (i == 0) { fx(s, ParticleTypes.CLOUD, t.position(), 30, 1); slow(t, 18, 5); hit(s, t, 1, 0); sfx(s, SoundEvents.WARDEN_DIG, .4f); } else { teleport(s, around(t, 3, 180), t); for (LivingEntity e : foes(s, s.position(), 5)) { hit(s, e, 9, .7); toss(e, .6); } dust(s, 70); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f); } }),
                bind("sing_you_empty", 58, at(10, 21, 32, 45), 0, 2.1, .5, false, 3, 7, ParticleTypes.NOTE, SoundEvents.NOTE_BLOCK_FLUTE.value(), .5f, (s, t, i) -> { effect(t, MobEffects.CONFUSION, 160, 0); if (i > 0) strip(t); }),
                bind("tug_between_heads", 56, at(9, 18, 27, 36, 46), WALK, 2.1, .5, false, 2.5, 7, ParticleTypes.CRIT, SoundEvents.PHANTOM_BITE, .3f, (s, t, i) -> { if (i > 0) bleed(t, false); }),
                pop("who_is_missing", 50, at(8, 35), 11, ParticleTypes.NOTE, SoundEvents.VILLAGER_AMBIENT, .4f, NONE));
            // --- 同MODの Maniac: ランタンと散弾銃を持つ男。撃ち、弾を込め、近づけば銃床で殴る ---
            case "maniac" -> List.of(
                a("gun_butt", 24, at(8, 15), 0, 3.4, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.6, 45)) { hit(s, e, i == 0 ? 4 : 6, i * .8); if (i == 1) slow(e, 30, 2); } sfx(s, SoundEvents.WOOD_HIT, .5f); }),
                a("both_barrels", 36, at(12), 2, 11, 110, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 11, 14)) hit(s, e, s.distanceTo(e) < 5 ? 11 : 7, 1); for (int k = 1; k < 10; k++) fx(s, ParticleTypes.CRIT, ahead(s, k).add(0, 1.4, 0), 3, k * .06); fx(s, ParticleTypes.LARGE_SMOKE, ahead(s, 1.4).add(0, 1.4, 0), 12, .15); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.7f); }),
                a("click_clack", 56, at(9, 19, 29, 43), 1, 13, 200, 3, (s, t, i) -> { if (i < 3) { terror(s, t, 14); slow(t, 14, 3); hit(s, t, 1, 0); sfx(s, i == 1 ? SoundEvents.LEVER_CLICK : SoundEvents.IRON_TRAPDOOR_CLOSE, 1.4f + i * .1f); } else { for (LivingEntity e : foes(s, t.position(), 2)) hit(s, e, 10, 1.2); fx(s, ParticleTypes.LARGE_SMOKE, ahead(s, 1.4).add(0, 1.4, 0), 16, .2); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.5f); } }),
                a("lantern_swing", 36, at(9, 16, 25), 0, 3.8, 100, 3, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.4), 2.4)) { hit(s, e, i == 2 ? 6 : 3, i == 2 ? .5 : 0); e.setSecondsOnFire(i == 2 ? 5 : 2); } fx(s, ParticleTypes.FLAME, ahead(s, 1.6).add(0, 1.2, 0), 16, .3); sfx(s, SoundEvents.LANTERN_HIT, .7f); }),
                a("i_can_see_you", 46, at(10, 20, 33), 2, 15, 210, 2, (s, t, i) -> { for (LivingEntity e : cone(s, 15, 40)) { effect(e, MobEffects.GLOWING, 120, 0); if (i < 2) { slow(e, 20, 1 + i); hit(s, e, 1, 0); } else hit(s, e, 6, .3); } if (i == 2) { fx(s, ParticleTypes.LARGE_SMOKE, ahead(s, 1.4).add(0, 1.4, 0), 12, .2); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.8f); } else sfx(s, SoundEvents.LANTERN_PLACE, .5f); }),
                a("walking_shot", 48, at(9, 18, 27, 37), 3, 12, 150, 3, (s, t, i) -> { push(s, dir(s, t).scale(.5)); hit(s, t, i == 3 ? 6 : 4, .3); fx(s, ParticleTypes.SMOKE, ahead(s, 1.2).add(0, 1.3, 0), 8, .1); sfx(s, SoundEvents.FIREWORK_ROCKET_BLAST, .5f); }),
                a("hat_tip", 40, at(12, 27), 1, 12, 170, 2, (s, t, i) -> { if (i == 0) { lookAt(t, s); slow(t, 20, 7); hit(s, t, 1, 0); sfx(s, SoundEvents.ARMOR_EQUIP_LEATHER, .5f); } else { teleport(s, around(t, 1.2, 0), t); hit(s, t, 10, 1.4); fx(s, ParticleTypes.LARGE_SMOKE, t.position().add(0, 1, 0), 16, .3); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.6f); } }),
                bind("barrel_in_the_mouth", 52, at(8, 18, 28, 41), 0, 1.4, .3, false, 2.5, 10, ParticleTypes.SMOKE, SoundEvents.LEVER_CLICK, .6f, (s, t, i) -> { if (i == 3) { sfx(s, SoundEvents.GENERIC_EXPLODE, 1.6f); fx(s, ParticleTypes.LARGE_SMOKE, t.getEyePosition(), 16, .2); } }),
                bind("boot_on_the_chest", 50, at(8, 18, 28, 39), WALK, 1, 0, true, 3, 8, ParticleTypes.CRIT, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .5f, NONE),
                pop("lantern_goes_out", 46, at(9, 32), 10, ParticleTypes.FLAME, SoundEvents.CANDLE_EXTINGUISH, .5f, (s, t, i) -> { if (i == 0) blind(t, 24); }));
            // --- 同MODの Death's Maw: 地面に埋まって待つ、二つの頭の大口。踏んだ者を食う ---
            case "death_maw" -> List.of(
                a("two_mouths", 28, at(7, 13, 20), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.6), 1.9)) { hit(s, e, i == 2 ? 6 : 4, 0); bleed(e, false); } sfx(s, SoundEvents.PHANTOM_BITE, .4f + i * .1f); }),
                a("ground_opens", 46, at(12, 20, 28), 1, 16, 150, 4, (s, t, i) -> { if (i == 0) { slow(t, 20, 6); hit(s, t, 1, 0); fx(s, ParticleTypes.CLOUD, t.position(), 20, .8); sfx(s, SoundEvents.ROOTED_DIRT_BREAK, .4f); } else { if (i == 1) teleport(s, t.position(), t); for (LivingEntity e : foes(s, s.position(), 2.6)) { hit(s, e, i == 1 ? 5 : 7, 0); if (i == 2) toss(e, .8); } dust(s, 40); sfx(s, SoundEvents.PHANTOM_BITE, .3f); } }),
                a("back_spines", 42, at(12, 19, 28), 0, 6, 140, 3, (s, t, i) -> { wave(s, 2 + i * 1.6, ParticleTypes.CRIT); for (LivingEntity e : foes(s, s.position(), 3 + i * 1.6)) { hit(s, e, 4, .3); bleed(e, false); } sfx(s, SoundEvents.ARROW_SHOOT, .5f); }),
                a("skitter_rush", 38, at(5, 9, 13, 17, 26), 3, 16, 100, 3, (s, t, i) -> { push(s, dir(s, t).scale(i < 4 ? 1 : .4)); for (LivingEntity e : foes(s, s.position(), 2.2)) if (i == 4 || s.firstHit(e)) hit(s, e, i == 4 ? 8 : 4, i == 4 ? .8 : 0); sfx(s, SoundEvents.SPIDER_STEP, .4f + i * .1f); }),
                a("tongue_of_dust", 44, at(10, 20, 31), 2, 12, 160, 3, (s, t, i) -> { if (i < 2) { for (LivingEntity e : foes(s, s.position(), 11)) { pull(s, e, .8); hit(s, e, 1.5, 0); } fx(s, ParticleTypes.CLOUD, ahead(s, 2), 40, 1.6); sfx(s, SoundEvents.PHANTOM_FLAP, .3f); } else { for (LivingEntity e : foes(s, ahead(s, 1.4), 2.6)) hit(s, e, 9, .2); sfx(s, SoundEvents.GENERIC_EAT, .4f); } }),
                a("many_white_eyes", 46, at(10, 21, 33), 0, 13, 220, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 11)) { slow(e, 24, 2 + i * 2); terror(s, e, 40); hit(s, e, i == 2 ? 6 : 1, 0); } sfx(s, SoundEvents.WARDEN_HEARTBEAT, .5f + i * .2f); }),
                a("elbow_drop", 38, at(10, 24), 0, 5, 100, 3, (s, t, i) -> { if (i == 0) { leap(s, t, .5); hit(s, t, 1, 0); } else { ring(s, s.position(), 3, 9, .5); dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, .9f); } }),
                bind("chewed_slowly", 54, at(8, 16, 24, 32, 43), WALK, 2, 0, false, 2.5, 7, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.GENERIC_EAT, .4f, (s, t, i) -> { if (i > 0) { s.heal(1.5f); bleed(t, false); } }),
                bind("dragged_under", 52, at(9, 18, 27, 40), 180, 1.7, 0, true, 3, 8, ParticleTypes.CLOUD, SoundEvents.ROOTED_DIRT_BREAK, .4f, (s, t, i) -> { blind(t, 40); dust(s, 20); }),
                pop("not_solid_ground", 48, at(8, 33), 10, ParticleTypes.CLOUD, SoundEvents.ROOTED_DIRT_BREAK, .3f, NONE));
            // --- 同MODの Hollowed: 幹のように立つ、長い首の抜け殻。叫び、地面から蔓を呼ぶ ---
            case "hollowed" -> List.of(
                a("branch_arms", 28, at(9, 19), 0, 4.4, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.8, 60)) hit(s, e, i == 0 ? 5 : 7, .4 * i); sfx(s, SoundEvents.WOOD_HIT, .4f); }),
                a("vines_out_of_the_ground", 42, at(9, 28, 35), 0, 14, 150, 4, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3.4)) { if (i == 0) { slow(e, 24, 4); hit(s, e, 1, 0); } else { hit(s, e, 5, 0); slow(e, 30, 8); if (i == 2) toss(e, .6); } fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.VINE.defaultBlockState()), e.position(), 20, .4); } sfx(s, SoundEvents.AZALEA_LEAVES_BREAK, .4f + i * .1f); }),
                a("empty_scream", 54, at(12, 21, 30, 39), 0, 13, 220, 3, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 2.4, ParticleTypes.CLOUD); for (LivingEntity e : foes(s, s.position(), 5 + i * 2.4)) { hit(s, e, 3, .3); terror(s, e, 60); weak(e, 80); } }),
                a("neck_whip", 38, at(12, 19, 27), 0, 6.5, 90, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 6.6)) if (s.distanceTo(e) > 1 || i == 2) hit(s, e, i == 2 ? 6 : 3.5, .5); wave(s, 5, ParticleTypes.SWEEP_ATTACK); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .3f + i * .1f); }),
                a("stand_like_a_tree", 48, at(10, 21, 34), 1, 14, 180, 3, (s, t, i) -> { if (i < 2) { if (i == 0) teleport(s, around(t, 3, 0), t); slow(t, 16, 2); hit(s, t, 1, 0); fx(s, ParticleTypes.SPORE_BLOSSOM_AIR, s.position().add(0, 3, 0), 20, 1); sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .3f); } else { for (LivingEntity e : foes(s, ahead(s, 2.2), 2.6)) hit(s, e, 10, .4); sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .4f); } }),
                a("hollow_inside", 44, at(10, 20, 31), 0, 10, 200, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 9)) { hit(s, e, i == 2 ? 6 : 2, 0); weak(e, 120); fx(s, ParticleTypes.SOUL, e.getEyePosition(), 6, .2); } s.heal(2); sfx(s, SoundEvents.SOUL_ESCAPE, .3f + i * .1f); }),
                a("falling_trunk", 42, at(22, 29), 0, 7, 130, 3, (s, t, i) -> { if (i == 0) for (int k = 1; k < 4; k++) quake(s, ahead(s, k * 1.9), 1.8, 7, .4); else for (LivingEntity e : foes(s, ahead(s, 3.4), 3)) { hit(s, e, 4, 0); toss(e, .4); } }),
                bind("lifted_by_the_vines", 54, at(9, 20, 31, 43), 0, 1.8, 2, false, 3, 8, ParticleTypes.SPORE_BLOSSOM_AIR, SoundEvents.VINE_STEP, .4f, (s, t, i) -> slow(t, 40, 6)),
                bind("look_down_the_neck", 54, at(9, 20, 31, 43), WALK, 1.6, 1.1, false, 3, 7, ParticleTypes.SOUL, SoundEvents.SOUL_ESCAPE, .3f, (s, t, i) -> { if (i > 0) madness(s, t, 60); }),
                pop("bends_down_to_you", 50, at(9, 35), 10, ParticleTypes.SOUL, SoundEvents.WOODEN_DOOR_OPEN, .3f, NONE));
            // --- 同MODの Forsaken: 双頭と長い尾で這う、見捨てられた者。光に怯えて隠れ、地面に潜って寄ってくる ---
            case "forsaken" -> List.of(
                a("bone_claws", 26, at(6, 12, 18), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 55)) { hit(s, e, i == 2 ? 6 : 4, 0); if (i == 2) bleed(e, false); } sfx(s, SoundEvents.SKELETON_HURT, .5f + i * .1f); }),
                a("tail_lash", 34, at(12, 21), 0, 4.6, 80, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 4.8)) hit(s, e, i == 0 ? 4 : 6, .9); wave(s, 3.6, ParticleTypes.SWEEP_ATTACK); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); }),
                a("swims_in_dirt", 48, at(12, 21, 31), 2, 16, 140, 4, (s, t, i) -> { if (i < 2) { fx(s, ParticleTypes.CLOUD, around(t, 4 - i * 2, 0), 24, .6); slow(t, 14, 3 + i * 2); hit(s, t, 1, 0); sfx(s, SoundEvents.WARDEN_DIG, .8f); } else { teleport(s, around(t, 1, 0), t); hit(s, t, 11, .3); toss(t, .7); dust(s, 40); sfx(s, SoundEvents.RAVAGER_ATTACK, .7f); } }),
                a("one_bites_one_screams", 42, at(9, 17, 26, 33), 0, 6, 130, 3, (s, t, i) -> { if (i % 2 == 0) { if (s.distanceTo(t) > 2.8) teleport(s, around(t, 1.2, 0), t); hit(s, t, 5, 0); bleed(t, false); sfx(s, SoundEvents.PHANTOM_BITE, .4f); } else { voice(s); for (LivingEntity e : foes(s, s.position(), 6)) { hit(s, e, 2.5, .2); terror(s, e, 50); } } }),
                a("coiled_strike", 36, at(14, 20), 2, 11, 100, 3, (s, t, i) -> { if (i == 0) { leap(s, t, .3); hit(s, t, 2, 0); } else { if (s.distanceTo(t) > 2.8) teleport(s, around(t, 1.1, 0), t); hit(s, t, 9, .5); sfx(s, SoundEvents.PLAYER_ATTACK_CRIT, .5f); } }),
                a("please_do_not_leave", 46, at(10, 21, 33), 0, 13, 210, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 12)) { slow(e, 26, 2 + i); weak(e, 100); hit(s, e, i == 2 ? 6 : 1, 0); } fx(s, ParticleTypes.FALLING_WATER, s.getEyePosition(), 14, .3); sfx(s, SoundEvents.GHAST_AMBIENT, .6f + i * .1f); }),
                a("rib_rattle", 40, at(9, 15, 21, 29), 0, 8, 170, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 7)) { hit(s, e, i == 3 ? 5 : 2, 0); effect(e, MobEffects.CONFUSION, 80, 0); } fx(s, ParticleTypes.CRIT, s.position().add(0, 1.4, 0), 20, .5); sfx(s, SoundEvents.SKELETON_STEP, .3f + i * .2f); }),
                bind("coil_and_two_faces", 54, at(9, 19, 29, 42), WALK, 1.6, .4, false, 3, 7, ParticleTypes.CRIT, SoundEvents.SKELETON_HURT, .4f, (s, t, i) -> slow(t, 30, 7)),
                bind("stay_with_me", 52, at(9, 20, 31, 42), 180, 1.3, .3, false, 3, 7, ParticleTypes.SOUL, SoundEvents.GHAST_AMBIENT, .7f, (s, t, i) -> weak(t, 80)),
                pop("the_other_head", 48, at(8, 34), 10, ParticleTypes.SOUL, SoundEvents.GHAST_AMBIENT, .5f, NONE));
            // --- Creatures of Petrichor(MIT)の Shade: 森を失った怒りで姿を変えた木の精。傷つける者に報いる ---
            case "wood_shade" -> List.of(
                a("bramble_swipe", 26, at(12, 19), 0, 3.6, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.8, 60)) { hit(s, e, i == 0 ? 5 : 6, i * .5); bleed(e, false); } sfx(s, SoundEvents.AZALEA_LEAVES_BREAK, .5f); }),
                a("roots_remember", 46, at(10, 19, 28, 37), 0, 13, 150, 4, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3.2)) { slow(e, 16, 7); hit(s, e, i == 3 ? 6 : 2, 0); fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.MANGROVE_ROOTS.defaultBlockState()), e.position().add(0, .2, 0), 16, .3); if (i == 3) toss(e, .6); } sfx(s, SoundEvents.ROOTED_DIRT_BREAK, .4f + i * .1f); }),
                a("a_tree_falls", 40, at(18, 26), 1, 12, 140, 3, (s, t, i) -> { if (i == 0) { quake(s, t.position(), 2.6, 7, .3); sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .4f); } else for (LivingEntity e : foes(s, t.position(), 3)) { hit(s, e, 3, .5); slow(e, 40, 3); } }),
                a("swarm_from_the_hollow", 48, at(12, 20, 28, 37), 1, 13, 180, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3)) { hit(s, e, 3.5, 0); effect(e, MobEffects.POISON, 60, 0); fx(s, ParticleTypes.FALLING_NECTAR, e.getEyePosition(), 14, .5); } sfx(s, SoundEvents.BEE_LOOP_AGGRESSIVE, .6f + i * .1f); }),
                a("antlers_like_branches", 36, at(8, 13, 18, 26), 2, 12, 100, 3, (s, t, i) -> { push(s, dir(s, t).scale(.8)); for (LivingEntity e : foes(s, ahead(s, 1), 2)) if (i == 3 || s.firstHit(e)) { hit(s, e, i == 3 ? 6 : 4, i == 3 ? .8 : 0); if (i == 3) toss(e, .6); } sfx(s, SoundEvents.GOAT_RAM_IMPACT, .6f); }),
                a("the_forest_leans_in", 50, at(12, 24, 38), 0, 14, 230, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 13)) { terror(s, e, 50); slow(e, 26, 2 + i); hit(s, e, i == 2 ? 6 : 1, 0); fx(s, ParticleTypes.SPORE_BLOSSOM_AIR, e.position().add(0, 2.4, 0), 10, .6); } sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .3f); }),
                a("splinter_burst", 38, at(12, 20, 28), 0, 7, 130, 3, (s, t, i) -> { fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DARK_OAK_LOG.defaultBlockState()), s.position().add(0, 1.6, 0), 50, 1); for (LivingEntity e : foes(s, s.position(), 4 + i * 1.5)) { hit(s, e, 4, .3); bleed(e, false); } sfx(s, SoundEvents.AXE_STRIP, .5f); }),
                bind("made_into_a_tree", 54, at(9, 20, 31, 43), WALK, 1.3, .4, false, 3, 7, ParticleTypes.SPORE_BLOSSOM_AIR, SoundEvents.ROOTED_DIRT_BREAK, .4f, (s, t, i) -> { slow(t, 60, 5); weak(t, 60); }),
                bind("bough_noose", 52, at(9, 19, 29, 41), 0, 1.3, .9, false, 3, 8, ParticleTypes.CRIT, SoundEvents.LEASH_KNOT_PLACE, .3f, NONE),
                pop("eyes_in_the_bark", 48, at(9, 33), 10, ParticleTypes.SPORE_BLOSSOM_AIR, SoundEvents.WOODEN_DOOR_OPEN, .4f, NONE));
            // --- Tangle: 電線の塊。壁や天井に張り付き、窓の外から見つめ、巻き付いて締め上げる ---
            case "tangle" -> List.of(
                a("wire_whip", 28, at(6, 11, 16, 21), 0, 5.4, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 5.6, 40)) hit(s, e, 3, i == 3 ? .6 : 0); sfx(s, SoundEvents.FISHING_BOBBER_THROW, .5f + i * .1f); }),
                a("cymbal_crash", 38, at(14, 22), 0, 6, 140, 3, (s, t, i) -> { wave(s, 2.5 + i * 2.5, ParticleTypes.NOTE); for (LivingEntity e : foes(s, s.position(), 4 + i * 2.5)) { hit(s, e, 5, .5); effect(e, MobEffects.CONFUSION, 100, 0); slow(e, 40, 2); } sfx(s, SoundEvents.BELL_BLOCK, 1.9f - i * .3f); }),
                a("glitch_step", 38, at(6, 12, 18, 27), 2, 15, 120, 3, (s, t, i) -> { fx(s, ParticleTypes.ELECTRIC_SPARK, s.position().add(0, 1.4, 0), 14, .5); if (i < 3) { teleport(s, around(t, 4.5 - i * 1.4, i % 2 == 0 ? 50 : -50), t); slow(t, 12, 2); sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f + i * .4f); } else for (LivingEntity e : foes(s, ahead(s, 1.4), 2.4)) { hit(s, e, 10, .5); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .6f); } }),
                a("ceiling_drop", 40, at(8, 24), 2, 13, 150, 3, (s, t, i) -> { if (i == 0) { s.setDeltaMovement(dir(s, t).scale(Math.min(1.5, s.distanceTo(t) * .125)).add(0, .62, 0)); s.hasImpulse = true; sfx(s, SoundEvents.PHANTOM_FLAP, .5f); } else { ring(s, s.position(), 3.2, 9, .3); for (LivingEntity e : foes(s, s.position(), 3.2)) slow(e, 50, 5); dust(s, 24); sfx(s, SoundEvents.CHAIN_FALL, .4f); } }),
                a("live_wire", 42, at(10, 17, 24, 32), 1, 10, 170, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), i == 3 ? 4 : 1)) { hit(s, e, 3, 0); slow(e, 14, 6); fx(s, ParticleTypes.ELECTRIC_SPARK, e.position().add(0, 1, 0), 16, .4); } sfx(s, SoundEvents.REDSTONE_TORCH_BURNOUT, .6f + i * .2f); }),
                a("no_signal", 42, at(12, 28), 0, 12, 230, 2, (s, t, i) -> { for (LivingEntity e : cone(s, 12, 60)) if (i == 0) { slow(e, 24, 9); weak(e, 60); terror(s, e, 60); } else { hit(s, e, 6, 0); blind(e, 50); fx(s, ParticleTypes.ELECTRIC_SPARK, e.getEyePosition(), 10, .3); } sfx(s, SoundEvents.ELYTRA_FLYING, i == 0 ? 1.6f : 2); }),
                bind("constrict", 64, at(8, 18, 27, 35, 43, 54), WALK, 1.4, .8, false, 2.2, 6, ParticleTypes.CRIT, SoundEvents.LEASH_KNOT_PLACE, .4f, (s, t, i) -> { if (i > 0) weak(t, 80); }),
                bind("hung_by_the_neck", 50, at(8, 20, 30, 41), 0, 1, 1.9, false, 3, 7, ParticleTypes.ELECTRIC_SPARK, SoundEvents.LEASH_KNOT_PLACE, .6f, (s, t, i) -> { if (i == 3) { t.setDeltaMovement(0, -1, 0); t.hurtMarked = true; } }),
                pop("on_every_channel", 44, at(8, 28), 10, ParticleTypes.ELECTRIC_SPARK, SoundEvents.UI_BUTTON_CLICK.value(), .6f, (s, t, i) -> { if (i == 0) blind(t, 16); }));
            // --- The Hauler (True Form): 山のような四つ足。踏み潰し、地面ごと掘り出し、口元へ吊り上げる ---
            case "true_form" -> List.of(
                a("mountain_step", 42, at(14, 29), 0, 7, 50, 4, (s, t, i) -> quake(s, t.position(), 3.2, 7, .5)),
                a("palm_from_the_sky", 46, at(22, 35), 0, 10, 110, 3, (s, t, i) -> { if (i == 0) for (LivingEntity e : foes(s, t.position(), 3.4)) pinned(e, 20); quake(s, t.position(), 3.4, i == 0 ? 8 : 6, i == 0 ? 0 : .8); }),
                a("scoop", 46, at(20, 33), 0, 10, 140, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3)) { hit(s, e, i == 0 ? 5 : 7, i == 0 ? 0 : 1.2); toss(e, i == 0 ? .9 : .5); } dust(s, 40); sfx(s, i == 0 ? SoundEvents.ROOTED_DIRT_BREAK : SoundEvents.PLAYER_ATTACK_SWEEP, .4f); }),
                a("dig_them_out", 56, at(16, 29, 43), 0, 13, 190, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3 + i)) if (i < 2) { slow(e, 18, 5); hit(s, e, 3, 0); terror(s, e, 40); } else { hit(s, e, 7, 0); toss(e, .9); } fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, t.getBlockStateOn()), t.position(), 50, 1.4); sfx(s, SoundEvents.GRAVEL_BREAK, .3f); }),
                a("ground_boom", 46, at(16, 24, 32), 0, 12, 170, 3, (s, t, i) -> { double r = 4 + i * 4; wave(s, r, ParticleTypes.CLOUD); for (LivingEntity e : foes(s, s.position(), r)) if (s.firstHit(e)) { hit(s, e, 8, .4); toss(e, .5); slow(e, 40, 2); } dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, .4f + i * .1f); }),
                a("roar_over_the_hills", 46, at(14, 27), 0, 20, 260, 2, (s, t, i) -> { if (i == 0) voice(s); for (LivingEntity e : foes(s, s.position(), 20)) if (i == 0) { terror(s, e, 100); weak(e, 140); } else if (s.distanceTo(e) < 10) { hit(s, e, 5, 1.4); toss(e, .3); } wave(s, 6 + i * 4, ParticleTypes.POOF); }),
                a("stride_over", 46, at(10, 18, 26, 34), 4, 18, 130, 3, (s, t, i) -> { push(s, dir(s, t).scale(.85)); quake(s, s.position().add(facing(s).yRot(i % 2 == 0 ? .7f : -.7f).scale(1.6)), 3, 4, .5); }),
                bind("lifted_to_the_mouth", 70, at(16, 30, 43, 57), WALK, 3, 6, false, 3, 8, ParticleTypes.CRIT, SoundEvents.RAVAGER_STEP, .4f, (s, t, i) -> { if (i > 0) weak(t, 80); }),
                bind("shoe_sized", 56, at(14, 25, 36, 46), WALK, 2, 0, true, 3, 8, ParticleTypes.POOF, SoundEvents.GENERIC_EXPLODE, .5f, (s, t, i) -> dust(s, 30)),
                pop("sky_goes_dark", 50, at(10, 35), 10, ParticleTypes.LARGE_SMOKE, SoundEvents.AMBIENT_CAVE.value(), .5f, (s, t, i) -> { if (i == 0) for (LivingEntity e : foes(s, t.position(), 6)) blind(e, 50); }));
            // --- 幕間の主人: 頭が人形劇の舞台。敵を無理やり舞台に上げる ---
            case "showman" -> List.of(
                a("cane_flourish", 24, at(7, 12, 18), 0, 3.4, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.6, 60)) hit(s, e, i == 2 ? 5 : 3, i == 2 ? .6 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1 + i * .15f); }),
                a("ring_toss", 34, at(10, 16, 22), 2, 13, 110, 3, (s, t, i) -> { hit(s, t, 3, 0); slow(t, 36, 2 + i * 2); fx(s, ParticleTypes.ENCHANT, t.position().add(0, .5 + i * .5, 0), 24, .4); sfx(s, SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), .8f + i * .3f); }),
                a("knife_act", 44, at(8, 12, 16, 20, 24, 34), 2, 11, 170, 3, (s, t, i) -> { if (i < 5) { slow(t, 14, 9); terror(s, t, 20); fx(s, ParticleTypes.CRIT, around(t, .6, i * 72).add(0, .4 + i * .3, 0), 8, .05); sfx(s, SoundEvents.TRIDENT_HIT_GROUND, 1.4f); } else { hit(s, t, 11, .3); sfx(s, SoundEvents.TRIDENT_HIT, .8f); } }),
                a("spotlight", 42, at(10, 20, 30), 0, 15, 180, 3, (s, t, i) -> { for (int k = 0; k < 6; k++) fx(s, ParticleTypes.END_ROD, t.position().add(0, k * .8, 0), 3, .15); for (LivingEntity e : foes(s, t.position(), 2.4)) { hit(s, e, 4, 0); effect(e, MobEffects.GLOWING, 100, 0); if (e.getMobType() == MobType.UNDEAD) e.setSecondsOnFire(3); } sfx(s, SoundEvents.LEVER_CLICK, .5f); }),
                a("trapdoor", 38, at(10, 24), 1, 11, 150, 3, (s, t, i) -> { if (i == 0) { slow(t, 20, 9); blind(t, 30); sfx(s, SoundEvents.WOODEN_TRAPDOOR_OPEN, .7f); fx(s, ParticleTypes.SQUID_INK, t.position(), 24, .4); } else { hit(s, t, 9, 0); toss(t, 1); sfx(s, SoundEvents.PISTON_EXTEND, .7f); } }),
                a("three_cups", 44, at(6, 14, 22, 32), 2, 13, 170, 3, (s, t, i) -> { if (i < 3) { for (int k = 0; k < 3; k++) fx(s, ParticleTypes.POOF, around(t, 2.2, k * 120 + i * 40).add(0, .5, 0), 8, .2); teleport(s, around(t, 2.2, i * 120), t); sfx(s, SoundEvents.NOTE_BLOCK_SNARE.value(), .8f); } else { teleport(s, around(t, 1.2, 180), t); hit(s, t, 11, .5); } }),
                a("encore", 46, at(22), 1, 12, 290, 2, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 10)) { madness(s, e, 140); fx(s, ParticleTypes.NOTE, e.getEyePosition(), 6, .5); } }),
                bind("forced_waltz", 56, at(8, 16, 24, 32, 46), WALK, .8, .2, false, 2, 7, ParticleTypes.NOTE, SoundEvents.NOTE_BLOCK_HARP.value(), .6f, (s, t, i) -> { if (i > 0 && i < 4) { s.setYRot(s.getYRot() + 90); push(s, facing(s).scale(.3)); } if (i == 4) fling(s, t, 1.4, .4); }),
                bind("inside_the_booth", 50, at(10, 20, 30, 42), 0, .5, .4, false, 3, 8, ParticleTypes.ENCHANT, SoundEvents.WOOL_PLACE, .5f, (s, t, i) -> blind(t, 40)),
                pop("curtain_call", 46, at(8, 30), 10, ParticleTypes.FIREWORK, SoundEvents.NOTE_BLOCK_SNARE.value(), .6f, NONE));
            // --- 借り声: 顔の無い粘土の体に、いくつもの口。聞いた声を返す ---
            case "borrowed_voice" -> List.of(
                a("palm_bites", 26, at(7, 12, 18), 0, 3.4, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.6, 60)) hit(s, e, 4, .1); s.heal(1); sfx(s, SoundEvents.PHANTOM_BITE, .6f + i * .15f); }),
                a("borrowed_cry", 42, at(12, 26), 3, 16, 200, 2, (s, t, i) -> { if (t instanceof Mob m) m.playAmbientSound(); for (LivingEntity e : foes(s, s.position(), 14)) if (e instanceof Mob m) { if (i == 0) m.getNavigation().moveTo(s, .9); else { terror(s, e, 50); hit(s, e, 5, 0); } weak(e, 100); } }),
                a("tongue_snare", 32, at(10, 18), 3, 12, 90, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 4, 0); pull(s, t, .24); slow(t, 40, 3); sfx(s, SoundEvents.FROG_TONGUE, .5f); } else { hit(s, t, 7, .2); sfx(s, SoundEvents.GENERIC_EAT, .5f); } }),
                a("echo_volley", 38, at(10, 17, 24), 0, 11, 160, 3, (s, t, i) -> { voice(s); wave(s, 3 + i * 3, ParticleTypes.SCULK_CHARGE_POP); for (LivingEntity e : foes(s, s.position(), 11)) hit(s, e, 3, .4 + i * .2); }),
                a("wrong_direction", 36, at(8, 14, 24), 2, 16, 130, 3, (s, t, i) -> { if (i == 0) { if (t instanceof Mob m) m.playAmbientSound(); float y = t.getYRot() + 180; t.setYRot(y); t.yHeadRot = y; slow(t, 18, 4); } else if (i == 1) teleport(s, behind(t, 1.2), t); else { hit(s, t, 11, .3); weak(t, 80); } }),
                a("reshape", 36, at(12, 22), 0, 4, 170, 2, (s, t, i) -> { s.heal(6); fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.CLAY.defaultBlockState()), s.position().add(0, 1, 0), 30, .6); if (i == 1) for (LivingEntity e : foes(s, s.position(), 3.4)) { hit(s, e, 9, .6); slow(e, 50, 2); } sfx(s, SoundEvents.MUD_BREAK, .5f); }),
                bind("chorus_hug", 50, at(8, 16, 24, 32, 42), WALK, .4, .1, false, 3, 6, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.GENERIC_EAT, .5f, (s, t, i) -> s.heal(1)),
                bind("smother", 48, at(10, 20, 30, 40), 180, .4, 0, true, 3, 8, ParticleTypes.ASH, SoundEvents.MUD_PLACE, .5f, (s, t, i) -> { blind(t, 50); if (t instanceof Mob m && i < 3) m.playAmbientSound(); }),
                pop("say_it_again", 46, at(8, 18, 32), 10, ParticleTypes.SCULK_SOUL, SoundEvents.MUD_STEP, .4f, (s, t, i) -> { if (i == 1 && t instanceof Mob m) m.playAmbientSound(); }));
            // --- 奈落の王アバドン: 黙示録の蝗の王を独自に造形 ---
            case "abaddon" -> List.of(
                a("tail_sting", 26, at(8, 15), 0, 4.6, 26, 4, (s, t, i) -> { hit(s, t, 6, .2); effect(t, MobEffects.WITHER, 50, 0); slow(t, 40, 1); sfx(s, SoundEvents.BEE_STING, .5f); }),
                a("locust_cloud", 44, at(8, 16, 24, 34), 1, 14, 170, 3, (s, t, i) -> { fx(s, ParticleTypes.SMOKE, t.position().add(0, 1, 0), 70, 1.4); for (LivingEntity e : foes(s, t.position(), 3.6)) { hit(s, e, 3, 0); weak(e, 80); } sfx(s, SoundEvents.BEE_LOOP_AGGRESSIVE, .4f + i * .1f); }),
                a("open_the_pit", 44, at(10, 18, 26, 36), 0, 11, 190, 3, (s, t, i) -> { if (i == 0) s.mark = t.position(); Vec3 c = s.mark; fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, c, 20, 1.2); fx(s, ParticleTypes.SQUID_INK, c, 40, 1.2); for (LivingEntity e : foes(s, c, 5)) { if (i < 3) { if (light(e)) { e.setDeltaMovement(c.subtract(e.position()).multiply(1, 0, 1).scale(.3)); e.hurtMarked = true; } hit(s, e, 2, 0); } else { hit(s, e, 7, 0); toss(e, .8); } } sfx(s, SoundEvents.WARDEN_DIG, .5f); }),
                a("iron_charge", 38, at(8, 12, 16, 20, 24), 3, 14, 130, 3, (s, t, i) -> { push(s, dir(s, t).scale(1)); for (LivingEntity e : foes(s, s.position(), 2.2)) if (s.firstHit(e)) { hit(s, e, 10, 1.2); toss(e, .4); } dust(s, 20); sfx(s, SoundEvents.IRON_GOLEM_STEP, .6f); }),
                a("wing_gust", 34, at(12, 20), 0, 8, 130, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 8)) hit(s, e, 4, 1.6); wave(s, 3 + i * 3, ParticleTypes.CLOUD); sfx(s, SoundEvents.ENDER_DRAGON_FLAP, .7f); }),
                a("golden_decree", 38, at(18), 0, 15, 240, 2, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 14)) { strip(e); weak(e, 140); terror(s, e, 60); hit(s, e, 6, 0); fx(s, ParticleTypes.ENCHANTED_HIT, e.getEyePosition(), 14, .4); } }),
                a("brimstone_rain", 42, at(10, 15, 20, 25, 32), 2, 14, 190, 3, (s, t, i) -> { Vec3 c = i == 4 ? t.position() : around(t, 1.4, i * 90); for (int k = 0; k < 5; k++) fx(s, ParticleTypes.FLAME, c.add(0, k * .8, 0), 6, .2); for (LivingEntity e : foes(s, c, 1.8)) { hit(s, e, i == 4 ? 5 : 3, 0); e.setSecondsOnFire(3); } sfx(s, SoundEvents.BLAZE_SHOOT, .6f); }),
                bind("tail_impale", 52, at(10, 20, 30, 42), WALK, .8, 2, false, 3, 7, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.TRIDENT_HIT, .5f, (s, t, i) -> { if (i == 3) fling(s, t, 1.2, .2); }),
                bind("hands_of_the_pit", 50, at(10, 18, 26, 34, 42), 0, 1, 0, true, 2, 8, ParticleTypes.SQUID_INK, SoundEvents.WARDEN_DIG, .5f, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3)) slow(e, 30, 5); }),
                pop("king_of_the_pit", 48, at(8, 32), 11, ParticleTypes.LAVA, SoundEvents.WARDEN_HEARTBEAT, .5f, (s, t, i) -> { if (i == 1) t.setSecondsOnFire(3); }));
            // --- 歩く扉: 扉そのものが怪物。叩き、開け、引きずり込む ---
            case "doorwalker" -> List.of(
                a("door_slam", 28, at(9, 17), 0, 3.6, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.8, 70)) hit(s, e, 6, .5); sfx(s, SoundEvents.WOODEN_DOOR_CLOSE, .6f); }),
                a("knock_knock", 38, at(8, 14, 20, 30), 2, 15, 120, 3, (s, t, i) -> { sfx(s, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .7f); hit(s, t, i == 3 ? 6 : 2, 0); slow(t, 16, 1 + i); fx(s, ParticleTypes.CRIT, t.position().add(0, 1, 0), 10, .3); }),
                a("step_through", 34, at(8, 20), 2, 16, 130, 3, (s, t, i) -> { if (i == 0) { sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .5f); teleport(s, behind(t, 1.3), t); } else { for (LivingEntity e : foes(s, ahead(s, 1.2), 2.2)) hit(s, e, 10, .4); sfx(s, SoundEvents.WOODEN_DOOR_CLOSE, .5f); } }),
                a("brass_key", 30, at(10, 16, 22), 0, 4, 60, 3, (s, t, i) -> { hit(s, t, 4, 0); slow(t, 50, 2); strip(t); sfx(s, SoundEvents.CHAIN_HIT, .8f + i * .2f); }),
                a("draft", 42, at(8, 16, 24, 34), 0, 10, 170, 3, (s, t, i) -> { if (i == 0) sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .4f); for (LivingEntity e : foes(s, s.position(), 10)) { if (i < 3) { pull(s, e, .14); hit(s, e, 1, 0); } else if (e.distanceTo(s) < 4) hit(s, e, 8, .9); } fx(s, ParticleTypes.POOF, ahead(s, 2).add(0, 1, 0), 24, 1.2); if (i == 3) sfx(s, SoundEvents.IRON_DOOR_CLOSE, .5f); }),
                a("peephole", 44, at(12, 30), 2, 16, 210, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 14)) if (i == 0) { slow(e, 30, 5); terror(s, e, 60); } else { hit(s, e, 7, 0); fx(s, ParticleTypes.END_ROD, e.getEyePosition(), 6, .2); } sfx(s, SoundEvents.SPYGLASS_USE, .5f); }),
                a("splinters", 30, at(12, 18), 0, 7, 100, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 7, 40)) hit(s, e, 5, .3); fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS.defaultBlockState()), ahead(s, 2.5).add(0, 1.2, 0), 50, 1); sfx(s, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .8f); }),
                bind("pulled_inside", 56, at(10, 20, 28, 36, 48), WALK, .2, .3, false, 3, 6, ParticleTypes.SQUID_INK, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .5f, (s, t, i) -> { blind(t, 40); if (i == 4) { fling(s, t, 1.4, .3); sfx(s, SoundEvents.WOODEN_DOOR_OPEN, .5f); } }),
                bind("hinge_crush", 46, at(8, 16, 24, 36), 0, .8, .1, false, 4, 7, ParticleTypes.CRIT, SoundEvents.WOODEN_DOOR_CLOSE, .5f, (s, t, i) -> slow(t, 60, 3)),
                pop("who_is_it", 50, at(6, 14, 22, 34), 10, ParticleTypes.SQUID_INK, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .5f, (s, t, i) -> { if (i > 0 && i < 3) sfx(s, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .5f); }));

            // ==== 実在のホラーキャラクター。能力は元の作品・公式設定に合わせている(即死や無敵は除く) ====
            // --- Pale Hound: 背に矢を残したまま、吹雪の中で飢えて待つ ---
            case "pale_hound" -> List.of(
                a("rake_frenzy", 28, at(6, 10, 14, 19), 0, 3.6, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.8, 60)) hit(s, e, i == 3 ? 5 : 3, i == 3 ? .6 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .6f + i * .1f); }),
                a("arrow_quill", 36, at(12, 18, 24), 3, 14, 120, 3, (s, t, i) -> { Vec3 v = t.getEyePosition().subtract(s.getEyePosition()); for (int k = 1; k < 9; k++) fx(s, ParticleTypes.CRIT, s.getEyePosition().add(v.scale(k / 9.0)), 2, .05); hit(s, t, 5, .3); slow(t, 40, 1); sfx(s, SoundEvents.ARROW_SHOOT, .6f + i * .1f); }),
                a("hunger_howl", 46, at(14, 28), 0, 13, 220, 2, (s, t, i) -> { sfx(s, SoundEvents.WOLF_HOWL, .5f); wave(s, 4 + i * 5, ParticleTypes.SNOWFLAKE); for (LivingEntity e : foes(s, s.position(), 13)) { e.setTicksFrozen(Math.min(300, e.getTicksFrozen() + 120)); slow(e, 80, 1); if (i == 0) terror(s, e, 60); else hit(s, e, 5, 0); } }),
                a("blizzard_dash", 36, at(6, 12, 18, 24), 3, 16, 130, 3, (s, t, i) -> { push(s, dir(s, t).scale(1.2)); fx(s, ParticleTypes.SNOWFLAKE, s.position().add(0, 1, 0), 40, 1.1); for (LivingEntity e : foes(s, s.position(), 2.2)) if (s.firstHit(e)) { hit(s, e, 9, .8); e.setTicksFrozen(Math.min(300, e.getTicksFrozen() + 160)); } sfx(s, SoundEvents.PHANTOM_FLAP, .6f); }),
                bind("cold_den", 52, at(10, 18, 26, 34, 44), WALK, .6, 0, true, 3, 7, ParticleTypes.SNOWFLAKE, SoundEvents.WOLF_GROWL, .5f, (s, t, i) -> { if (i > 0) { s.heal(1); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 50)); } }),
                PIN_DOWN, BACK_HUG, CIRCLING, TWITCH_STEP);
            // --- Smiler (Backrooms Entity 3): 暗がりに浮かぶ目と歯。光に寄ってくる ---
            case "smiler" -> List.of(
                a("hooked_fingers", 26, at(6, 11, 17), 0, 3.6, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.8, 60)) hit(s, e, i == 2 ? 6 : 4, i == 2 ? .5 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f + i * .1f); }),
                a("wide_grin", 38, at(10, 26), 0, 13, 180, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 13, 50)) if (i == 0) { terror(s, e, 70); slow(e, 30, 5); } else { hit(s, e, 7, 0); fx(s, ParticleTypes.END_ROD, e.getEyePosition(), 6, .2); } sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f); }),
                a("lights_off", 42, at(10, 18, 26, 34), 0, 14, 170, 3, (s, t, i) -> { fx(s, ParticleTypes.SQUID_INK, t.position().add(0, 1, 0), 40, 1); if (i == 0) for (LivingEntity e : foes(s, t.position(), 6)) blind(e, 70); else { teleport(s, around(t, 1.2, i * 120), t); hit(s, t, i == 3 ? 6 : 3, 0); sfx(s, SoundEvents.PHANTOM_BITE, .6f); } }),
                a("teeth_rush", 32, at(8, 12, 16, 22), 3, 14, 120, 3, (s, t, i) -> { if (i < 3) push(s, dir(s, t).scale(1.1)); for (LivingEntity e : foes(s, ahead(s, .8), 2)) if (i == 3 || s.firstHit(e)) hit(s, e, i == 3 ? 6 : 5, .4); sfx(s, SoundEvents.EVOKER_FANGS_ATTACK, .6f); }),
                bind("do_not_blink", 54, at(10, 22, 34, 46), 0, 1, .1, false, 2, 10, ParticleTypes.END_ROD, SoundEvents.WARDEN_HEARTBEAT, .6f, (s, t, i) -> slow(t, 20, 9)),
                HEAD_VICE, TWITCH_STEP, SWALLOW, COUNTDOWN);
            // --- Hound (Backrooms Entity 8): 四つ足の人型。目を合わせるとひるむ、を敵に返す ---
            case "hound" -> List.of(
                a("mauling", 28, at(7, 12, 18), 0, 3.4, 24, 4, (s, t, i) -> { hit(s, t, i == 2 ? 6 : 4, .1); push(s, dir(s, t).scale(.3)); sfx(s, SoundEvents.WOLF_GROWL, .6f + i * .1f); }),
                a("stare_down", 42, at(10, 30), 1, 12, 190, 3, (s, t, i) -> { if (i == 0) { lookAt(t, s); slow(t, 40, 9); terror(s, t, 60); sfx(s, SoundEvents.WOLF_GROWL, .4f); } else { teleport(s, around(t, 1, 0), t); hit(s, t, 10, .6); sfx(s, SoundEvents.PHANTOM_BITE, .5f); } }),
                a("scrabble", 34, at(8, 12, 16, 20, 24), 3, 15, 110, 3, (s, t, i) -> { push(s, dir(s, t).scale(1.1)); dust(s, 14); for (LivingEntity e : foes(s, s.position(), 2)) if (s.firstHit(e)) { hit(s, e, 9, .6); toss(e, .35); } }),
                a("hair_whip", 26, at(8, 15), 0, 4, 60, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 4.2, 80)) { hit(s, e, 5, .3); blind(e, 50); } sfx(s, SoundEvents.PHANTOM_FLAP, .8f + i * .2f); }),
                bind("drag_by_ankle", 54, at(8, 16, 24, 32, 44), WALK, .9, 0, true, 3, 7, ParticleTypes.CRIT, SoundEvents.WOLF_GROWL, .5f, (s, t, i) -> { if (i > 0 && i < 4) { push(s, facing(s).scale(-.7)); dust(s, 14); } }),
                PIN_DOWN, CIRCLING, TWITCH_STEP, WALL_SLAM);
            // --- Skin-Stealer (Backrooms Entity 10): 皮をかぶり、声をまね、素手で引き裂く ---
            case "skin_stealer" -> List.of(
                a("tear_apart", 28, at(7, 13, 20), 0, 3.4, 24, 4, (s, t, i) -> { hit(s, t, i == 2 ? 7 : 4, 0); fx(s, ParticleTypes.DAMAGE_INDICATOR, t.position().add(0, 1, 0), 6, .3); sfx(s, SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 1.4f); }),
                a("someone_you_know", 44, at(12, 30), 3, 14, 220, 2, (s, t, i) -> { if (t instanceof Mob m) m.playAmbientSound(); for (LivingEntity e : foes(s, s.position(), 12)) if (i == 0) { madness(s, e, 100); if (e instanceof Mob m) m.getNavigation().moveTo(s, .9); } else { hit(s, e, 6, 0); terror(s, e, 50); } }),
                a("peel", 36, at(10, 18, 27), 0, 3.4, 90, 3, (s, t, i) -> { strip(t); hit(s, t, i == 2 ? 6 : 3, 0); s.heal(2); weak(t, 80); sfx(s, SoundEvents.SLIME_ATTACK, .5f + i * .1f); }),
                a("clear_blood", 34, at(12, 20), 0, 7, 120, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 7, 45)) { hit(s, e, 4, .2); slow(e, 80, 2); } fx(s, ParticleTypes.SPLASH, ahead(s, 2.5).add(0, 1, 0), 70, 1.2); sfx(s, SoundEvents.GENERIC_SPLASH, .6f); }),
                bind("try_it_on", 54, at(10, 20, 32, 46), 180, .3, 0, false, 3, 8, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.SLIME_ATTACK, .4f, (s, t, i) -> { if (i > 0) s.heal(2); if (i == 2 && t instanceof Mob m) m.playAmbientSound(); }),
                THROAT, BACK_HUG, PIN_DOWN, CIRCLING);
            // --- Partygoer (Backrooms Entity 67): 風船で誘い、吸盤の手で捕まえ、胸の中の爪で仕上げる =) ---
            case "partygoer" -> List.of(
                a("sucker_slap", 26, at(7, 12, 18), 0, 4, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.2, 60)) hit(s, e, i == 2 ? 5 : 4, 0); s.heal(1); sfx(s, SoundEvents.SLIME_ATTACK, .8f + i * .2f); }),
                a("balloon_gift", 44, at(10, 22, 34), 2, 14, 180, 3, (s, t, i) -> { if (i == 0) { lift(s, t, 20); sfx(s, SoundEvents.NOTE_BLOCK_FLUTE.value(), .8f); } else if (i == 1) hit(s, t, 3, 0); else { t.removeEffect(MobEffects.LEVITATION); hit(s, t, 9, 0); fx(s, ParticleTypes.FIREWORK, t.getEyePosition(), 30, .3); sfx(s, SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f); } }),
                a("chest_claws", 38, at(12, 17, 22, 28), 0, 3.6, 70, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 3.8, 35)) hit(s, e, i == 3 ? 6 : 4, i == 3 ? .7 : 0); fx(s, ParticleTypes.CRIT, ahead(s, 1.4).add(0, 1.4, 0), 14, .3); sfx(s, SoundEvents.SPIDER_HURT, .6f); }),
                a("join_the_fun", 46, at(14, 30), 0, 11, 280, 2, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 10)) { if (i == 0) madness(s, e, 140); else hit(s, e, 5, 0); fx(s, ParticleTypes.NOTE, e.getEyePosition(), 6, .5); } }),
                bind("party_hug", 54, at(8, 16, 24, 32, 46), WALK, .6, .1, false, 3, 7, ParticleTypes.FIREWORK, SoundEvents.SLIME_ATTACK, .6f, (s, t, i) -> { s.heal(1); if (i == 4) sfx(s, SoundEvents.NOTE_BLOCK_CHIME.value(), .5f); }),
                PUPPET, HEAD_VICE, COUNTDOWN, WALL_SLAM);
            // --- Faceling (Backrooms Entity 9): 人の暮らしをまねる、顔の無い人。仲間を傷つけられると群れで怒る ---
            case "faceling" -> List.of(
                a("clock_out", 26, at(7, 13, 19), 0, 3.3, 24, 4, (s, t, i) -> { hit(s, t, i == 2 ? 6 : 3, i == 2 ? .6 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .8f + i * .1f); }),
                a("whose_face", 44, at(12, 30), 0, 11, 190, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 11, 50)) if (i == 0) { terror(s, e, 70); slow(e, 30, 4); } else { hit(s, e, 6, 0); blind(e, 80); } sfx(s, SoundEvents.ENDERMAN_STARE, .5f); }),
                a("daily_routine", 44, at(8, 16, 24, 34), 2, 14, 140, 3, (s, t, i) -> { teleport(s, i == 3 ? behind(t, .9) : around(t, 1.4, 90 * i), t); hit(s, t, i == 3 ? 7 : 2, 0); lookAt(t, s); sfx(s, SoundEvents.WOODEN_BUTTON_CLICK_ON, .5f + i * .2f); }),
                a("all_of_us", 48, at(10, 18, 26, 36), 0, 9, 220, 3, (s, t, i) -> { for (int k = 0; k < 6; k++) fx(s, ParticleTypes.POOF, around(t, 2, k * 60 + i * 15).add(0, .9, 0), 6, .15); for (LivingEntity e : foes(s, t.position(), 4)) { hit(s, e, i == 3 ? 6 : 2, i == 3 ? .8 : 0); slow(e, 24, 2); } if (i == 0 && s.ward() != null) effect(s.ward(), MobEffects.DAMAGE_RESISTANCE, 100, 0); sfx(s, SoundEvents.STONE_STEP, .5f); }),
                bind("no_face_left", 52, at(10, 20, 30, 44), 0, .8, .1, false, 3, 8, ParticleTypes.POOF, SoundEvents.WOOL_PLACE, .4f, (s, t, i) -> blind(t, 60)),
                BACK_HUG, HEAD_VICE, TWITCH_STEP, CIRCLING);
            // --- Clump (Backrooms Entity 5): 手足の塊。一番長い腕でつかみ、中心の口へ運ぶ ---
            case "clump" -> List.of(
                a("limb_storm", 36, at(6, 10, 14, 18, 22, 28), 0, 3.8, 40, 4, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 4)) hit(s, e, i == 5 ? 5 : 2, i == 5 ? .7 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_WEAK, .5f + i * .08f); }),
                a("longest_limb", 34, at(10, 19), 3, 13, 90, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 4, 0); pull(s, t, .25); sfx(s, SoundEvents.FROG_TONGUE, .4f); } else { for (LivingEntity e : foes(s, ahead(s, 1), 2.4)) hit(s, e, 8, 0); s.heal(2); sfx(s, SoundEvents.PHANTOM_BITE, .5f); } }),
                a("roll_over", 38, at(8, 12, 16, 20, 25), 3, 14, 120, 3, (s, t, i) -> { push(s, dir(s, t).scale(1.05)); dust(s, 20); for (LivingEntity e : foes(s, s.position(), 2.4)) if (s.firstHit(e)) { hit(s, e, 10, 1); toss(e, .45); } sfx(s, SoundEvents.SLIME_SQUISH, .4f); }),
                a("hand_forest", 46, at(12, 20, 28, 36), 1, 12, 170, 3, (s, t, i) -> { if (i == 0) s.mark = t.position(); for (int k = 0; k < 8; k++) fx(s, ParticleTypes.CRIMSON_SPORE, s.mark.add(Math.cos(k * .8) * 2.4, .4 + (k % 3) * .5, Math.sin(k * .8) * 2.4), 6, .15); for (LivingEntity e : foes(s, s.mark, 3.6)) { slow(e, 20, 6); hit(s, e, i == 3 ? 6 : 2, 0); if (i == 3) toss(e, .6); } sfx(s, SoundEvents.ROOTED_DIRT_BREAK, .5f); }),
                bind("teeth_at_center", 54, at(10, 18, 26, 34, 46), WALK, .3, .4, false, 3, 7, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.GENERIC_EAT, .4f, (s, t, i) -> { s.heal(1); if (i == 4) fling(s, t, 1.2, .4); }),
                SWALLOW, MANY_HANDS, PIN_DOWN, WALL_SLAM);
            // --- The Confusing Dweller: 角のある影。暗闇を連れて歩き、亡霊を残す ---
            case "confusing_dweller" -> List.of(
                a("horn_rake", 28, at(8, 14, 20), 0, 4, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.2, 50)) { hit(s, e, i == 2 ? 6 : 4, i == 2 ? .4 : 0); if (i == 2) toss(e, .45); } sfx(s, SoundEvents.GOAT_RAM_IMPACT, .5f + i * .1f); }),
                a("wrong_way", 42, at(8, 16, 24, 34), 1, 13, 160, 3, (s, t, i) -> { effect(t, MobEffects.CONFUSION, 120, 0); float y = t.getYRot() + 130; t.setYRot(y); t.yHeadRot = y; slow(t, 16, 5); if (i == 3) teleport(s, behind(t, 1.1), t); hit(s, t, i == 3 ? 8 : 2, 0); sfx(s, SoundEvents.ILLUSIONER_MIRROR_MOVE, .5f + i * .1f); }),
                a("left_ghosts", 44, at(10, 17, 24, 34), 0, 12, 180, 3, (s, t, i) -> { for (int k = 0; k < 3; k++) fx(s, ParticleTypes.SOUL, around(t, 1.6, k * 120 + i * 40).add(0, 1.2, 0), 10, .25); hit(s, t, i == 3 ? 7 : 3, 0); terror(s, t, 40); sfx(s, SoundEvents.SOUL_ESCAPE, .5f + i * .1f); }),
                a("darkness_near", 40, at(14, 28), 0, 11, 200, 3, (s, t, i) -> { wave(s, 4 + i * 4, ParticleTypes.SQUID_INK); for (LivingEntity e : foes(s, s.position(), 11)) { effect(e, MobEffects.DARKNESS, 120, 0); blind(e, 60); weak(e, 100); hit(s, e, i == 1 ? 6 : 2, 0); } sfx(s, SoundEvents.WARDEN_HEARTBEAT, .5f); }),
                bind("horn_cradle", 52, at(10, 20, 30, 44), WALK, .5, 2.2, false, 3, 7, ParticleTypes.SMOKE, SoundEvents.GOAT_HORN_BREAK, .5f, (s, t, i) -> { effect(t, MobEffects.CONFUSION, 80, 0); if (i == 3) { t.setDeltaMovement(0, -1.2, 0); t.hurtMarked = true; dust(s, 20); } }),
                CEILING, PUPPET, TWITCH_STEP, THROAT);
            // --- Howler (Grim & Bleak): 肋骨の開いた長身。遠吠えで獲物を立ちすくませる ---
            case "howler" -> List.of(
                a("long_arms", 28, at(8, 14, 21), 0, 4.4, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.6, 70)) hit(s, e, i == 2 ? 7 : 4, i == 2 ? .8 : 0); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .4f + i * .1f); }),
                a("howl_through", 48, at(12, 20, 28, 38), 0, 13, 200, 3, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.SCULK_CHARGE_POP); for (LivingEntity e : foes(s, s.position(), 13)) { hit(s, e, i == 3 ? 4 : 2, i == 3 ? 1 : 0); slow(e, 30, 3); if (i == 0) terror(s, e, 50); } sfx(s, SoundEvents.WOLF_HOWL, .4f); }),
                a("long_strides", 36, at(7, 13, 19, 26), 4, 18, 120, 3, (s, t, i) -> { push(s, dir(s, t).scale(1.35)); dust(s, 14); for (LivingEntity e : foes(s, s.position(), 2.4)) if (s.firstHit(e)) { hit(s, e, 10, .9); toss(e, .4); } sfx(s, SoundEvents.RAVAGER_STEP, .6f); }),
                a("three_red_eyes", 42, at(10, 20, 32), 2, 15, 170, 3, (s, t, i) -> { slow(t, 24, 6); effect(t, MobEffects.GLOWING, 80, 0); Vec3 v = t.getEyePosition().subtract(s.getEyePosition()); for (int k = 1; k < 10; k++) fx(s, new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, .05f, .05f), 1.2f), s.getEyePosition().add(v.scale(k / 10.0)), 2, .04); hit(s, t, i == 2 ? 6 : 3, 0); sfx(s, SoundEvents.BEACON_POWER_SELECT, .5f); }),
                bind("rib_cage", 54, at(10, 20, 32, 46), WALK, .4, .7, false, 4, 7, ParticleTypes.CRIT, SoundEvents.SKELETON_HURT, .3f, (s, t, i) -> { blind(t, 30); if (i == 3) fling(s, t, 1.1, .3); }),
                WALL_SLAM, THROAT, SWALLOW, CIRCLING);
            // --- Banshee (Grim & Bleak): 黒い涙の泣き女。死を告げ、触れずに通り抜ける ---
            case "banshee" -> List.of(
                a("shroud_lash", 26, at(7, 12, 18), 0, 3.6, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.8, 70)) hit(s, e, i == 2 ? 5 : 4, .2); sfx(s, SoundEvents.PHANTOM_FLAP, 1 + i * .2f); }),
                a("keening", 46, at(10, 18, 26, 36), 0, 11, 180, 3, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 2.5, ParticleTypes.SCULK_SOUL); for (LivingEntity e : cone(s, 11, 60)) { hit(s, e, i == 3 ? 5 : 2, .2); weak(e, 100); } sfx(s, SoundEvents.GHAST_SCREAM, .6f + i * .15f); }),
                a("black_tears", 42, at(10, 17, 24, 32), 1, 13, 160, 3, (s, t, i) -> { fx(s, ParticleTypes.FALLING_OBSIDIAN_TEAR, t.position().add(0, 2.6, 0), 24, .7); for (LivingEntity e : foes(s, t.position(), 2.6)) { hit(s, e, i == 3 ? 5 : 2, 0); effect(e, MobEffects.WITHER, 50, 0); } sfx(s, SoundEvents.GHAST_AMBIENT, 1.3f); }),
                a("through_you", 36, at(8, 14, 20, 27), 2, 14, 120, 3, (s, t, i) -> { teleport(s, around(t, 1.4, i % 2 == 0 ? 180 : 0), t); fx(s, ParticleTypes.SOUL, t.position().add(0, 1, 0), 18, .4); hit(s, t, i == 3 ? 5 : 3, 0); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 50)); sfx(s, SoundEvents.VEX_CHARGE, .6f + i * .1f); }),
                a("death_notice", 54, at(12, 42), 2, 16, 240, 2, (s, t, i) -> { if (i == 0) { effect(t, MobEffects.GLOWING, 60, 0); terror(s, t, 60); slow(t, 40, 3); sfx(s, SoundEvents.BELL_BLOCK, .4f); } else { teleport(s, around(t, .9, 0), t); lookAt(t, s); hit(s, t, 13, 0); voice(s); fx(s, ParticleTypes.SCULK_SOUL, t.getEyePosition(), 20, .3); } }),
                bind("veil_wrap", 52, at(10, 20, 30, 44), 180, .2, .2, false, 3, 8, ParticleTypes.SCULK_SOUL, SoundEvents.GHAST_AMBIENT, .7f, (s, t, i) -> { blind(t, 40); weak(t, 60); }),
                MANY_HANDS, HEAD_VICE, PUPPET, COUNTDOWN);
            // --- The Peeker: 脚が無く、長い腕だけで壁や崖の縁からのぞく。今はのぞく相手が敵 ---
            case "peeker" -> List.of(
                a("long_reach", 30, at(9, 15, 22), 0, 6, 28, 4, (s, t, i) -> { hit(s, t, i == 2 ? 6 : 4, 0); for (LivingEntity e : foes(s, t.position(), 1.8)) if (e != t) hit(s, e, 3, 0); fx(s, ParticleTypes.CRIT, t.position().add(0, 1, 0), 10, .3); sfx(s, SoundEvents.WOOD_HIT, .5f + i * .1f); }),
                a("from_the_ledge", 42, at(8, 16, 30), 1, 14, 150, 3, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 1.8, 180), t); slow(t, 30, 5); } else { hit(s, t, i == 2 ? 9 : 3, 0); if (i == 2) toss(t, .5); } dust(s, 16); sfx(s, SoundEvents.GRAVEL_STEP, .5f); }),
                a("only_watching", 48, at(12, 24, 38), 2, 18, 200, 3, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 16)) { effect(e, MobEffects.GLOWING, 60, 0); slow(e, 26, 2 + i * 2); if (i == 2) { hit(s, e, 7, 0); terror(s, e, 60); } else hit(s, e, 2, 0); } sfx(s, SoundEvents.ENDERMAN_STARE, .4f); }),
                a("arm_gate", 36, at(12, 24), 0, 5, 90, 3, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.8), 2.8)) { if (i == 0) { slow(e, 24, 7); hit(s, e, 3, 0); } else { hit(s, e, 9, 0); toss(e, .3); } } sfx(s, i == 0 ? SoundEvents.GRAVEL_STEP : SoundEvents.PLAYER_ATTACK_KNOCKBACK, .5f); }),
                pop("behind_the_corner", 48, at(8, 32), 10, ParticleTypes.SMOKE, SoundEvents.WOODEN_DOOR_OPEN, .4f, NONE),
                bind("finger_cage", 52, at(10, 20, 30, 44), 0, 1, .2, false, 3, 8, ParticleTypes.CRIT, SoundEvents.SKELETON_HURT, .4f, (s, t, i) -> slow(t, 30, 7)),
                CEILING, BACK_HUG, TWITCH_STEP);
            // --- SCP-096: 普段は顔を覆って泣いている。顔を見た者を、どこまでも追う ---
            case "scp_096" -> List.of(
                a("shred", 28, at(5, 9, 13, 19), 0, 4, 24, 4, (s, t, i) -> { hit(s, t, i == 3 ? 6 : 3, 0); fx(s, ParticleTypes.DAMAGE_INDICATOR, t.position().add(0, 1, 0), 5, .3); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1 + i * .1f); }),
                a("you_saw_my_face", 60, at(12, 26, 34, 40, 48), 2, 18, 230, 3, (s, t, i) -> { if (i == 0) { slow(t, 30, 5); terror(s, t, 40); sfx(s, SoundEvents.GHAST_AMBIENT, .7f); } else if (i == 1) { voice(s); wave(s, 4, ParticleTypes.CLOUD); } else { teleport(s, around(t, 1.1, i * 120), t); hit(s, t, i == 4 ? 7 : 4, i == 4 ? .7 : 0); } }),
                a("nothing_can_stop_it", 38, at(8, 13, 18, 23, 28), 4, 18, 140, 3, (s, t, i) -> { push(s, dir(s, t).scale(1.4)); dust(s, 16); for (LivingEntity e : foes(s, s.position(), 2.3)) if (s.firstHit(e)) { strip(e); hit(s, e, 10, 1.2); } sfx(s, SoundEvents.RAVAGER_STEP, .7f); }),
                a("crying", 46, at(12, 24, 36), 0, 10, 210, 2, (s, t, i) -> { s.heal(3); for (LivingEntity e : foes(s, s.position(), 10)) { slow(e, 40, 3); weak(e, 100); hit(s, e, i == 2 ? 5 : 1, 0); } fx(s, ParticleTypes.FALLING_WATER, s.getEyePosition(), 12, .2); sfx(s, SoundEvents.GHAST_AMBIENT, .8f + i * .1f); }),
                bind("four_times_wide", 56, at(8, 16, 24, 32, 46), WALK, .9, .5, false, 3, 9, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.GHAST_SCREAM, .5f, NONE),
                THROAT, PIN_DOWN, HEAD_VICE, CIRCLING);
            // --- SCP-049: ペスト医師。「悪疫」を見つけ、治療と称して切り、死者を働かせる ---
            case "scp_049" -> List.of(
                a("cold_touch", 30, at(9, 18), 0, 3.4, 30, 4, (s, t, i) -> { hit(s, t, i == 1 ? 8 : 3, 0); effect(t, MobEffects.WITHER, 60, 0); weak(t, 100); slow(t, 40, 2); sfx(s, SoundEvents.SOUL_ESCAPE, .5f + i * .2f); }),
                a("diagnosis", 44, at(12, 30), 1, 14, 160, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 14, 45)) if (i == 0) { effect(e, MobEffects.GLOWING, 120, 0); slow(e, 30, 3); } else hit(s, e, e.getMobType() == MobType.UNDEAD ? 9 : 6, 0); sfx(s, SoundEvents.SPYGLASS_USE, .5f); }),
                a("instruments", 40, at(8, 13, 18, 23, 30), 0, 3.4, 90, 3, (s, t, i) -> { slow(t, 14, 6); hit(s, t, i == 4 ? 5 : 2, 0); fx(s, ParticleTypes.CRIT, t.position().add(0, 1, 0), 8, .2); sfx(s, SoundEvents.SHEEP_SHEAR, .8f + i * .1f); }),
                a("my_patients", 48, at(14, 32), 0, 12, 280, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 11)) { if (i == 0) madness(s, e, 160); else hit(s, e, 4, 0); fx(s, ParticleTypes.SOUL, e.position().add(0, 1, 0), 8, .3); } sfx(s, SoundEvents.ZOMBIE_VILLAGER_CURE, .6f); }),
                a("miasma", 44, at(10, 18, 26, 35), 1, 12, 170, 3, (s, t, i) -> { if (i == 0) s.mark = t.position(); fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.mark.add(0, .6, 0), 26, 1.4); for (LivingEntity e : foes(s, s.mark, 3.6)) { hit(s, e, i == 3 ? 4 : 2, 0); effect(e, MobEffects.WITHER, 40, 0); weak(e, 80); } sfx(s, SoundEvents.BREWING_STAND_BREW, .5f); }),
                bind("operation", 58, at(10, 20, 30, 40, 50), WALK, .7, 0, true, 3, 6, ParticleTypes.CRIT, SoundEvents.SHEEP_SHEAR, .5f, (s, t, i) -> weak(t, 80)),
                HEAD_VICE, COUNTDOWN, THROAT, MANY_HANDS);
            // --- SCP-106: 腐った老人。壁も床も通り抜け、触れたものを錆びさせ、自分の次元へ引きずり込む ---
            case "scp_106" -> List.of(
                a("corrosion", 30, at(8, 14, 21), 0, 3.4, 26, 4, (s, t, i) -> { strip(t); hit(s, t, i == 2 ? 6 : 3, 0); effect(t, MobEffects.WITHER, 60, 0); fx(s, ParticleTypes.SQUID_INK, t.position().add(0, 1, 0), 14, .3); sfx(s, SoundEvents.LAVA_EXTINGUISH, .5f + i * .1f); }),
                a("black_pool", 46, at(12, 20, 28, 37), 1, 13, 170, 3, (s, t, i) -> { if (i == 0) s.mark = t.position(); fx(s, ParticleTypes.SQUID_INK, s.mark.add(0, .1, 0), 50, 1.4); for (LivingEntity e : foes(s, s.mark, 3)) { slow(e, 24, 6); hit(s, e, i == 3 ? 6 : 2, 0); } sfx(s, SoundEvents.HONEY_BLOCK_SLIDE, .4f); }),
                a("through_the_wall", 40, at(10, 26), 2, 16, 130, 3, (s, t, i) -> { fx(s, ParticleTypes.SQUID_INK, s.position().add(0, 1, 0), 40, .5); if (i == 0) { teleport(s, around(t, 1.2, 180), t); slow(t, 20, 3); } else { hit(s, t, 11, .2); effect(t, MobEffects.WITHER, 60, 0); } sfx(s, SoundEvents.SCULK_BLOCK_SPREAD, .4f); }),
                a("old_smile", 46, at(12, 32), 0, 12, 190, 2, (s, t, i) -> { for (LivingEntity e : cone(s, 12, 50)) if (i == 0) { terror(s, e, 80); slow(e, 40, 3); } else { hit(s, e, 6, 0); strip(e); } sfx(s, SoundEvents.VILLAGER_AMBIENT, .4f); }),
                bind("pocket_dimension", 60, at(10, 20, 32, 40, 52), 180, .3, 0, true, 2, 8, ParticleTypes.SQUID_INK, SoundEvents.PORTAL_TRIGGER, .5f, (s, t, i) -> { effect(t, MobEffects.DARKNESS, 80, 0); blind(t, 40); if (i == 4) toss(t, .6); }),
                BACK_HUG, MANY_HANDS, CEILING, SWALLOW);
            // --- SCP-939: 目の無い群れの捕食者。犠牲者の声で呼び、記憶を奪う息を吐く ---
            case "scp_939" -> List.of(
                a("lit_fangs", 28, at(7, 13, 20), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 40)) hit(s, e, i == 2 ? 7 : 4, 0); sfx(s, SoundEvents.PHANTOM_BITE, .4f + i * .1f); }),
                a("with_many_voices", 46, at(12, 28), 3, 16, 210, 2, (s, t, i) -> { if (t instanceof Mob m) m.playAmbientSound(); for (LivingEntity e : foes(s, s.position(), 14)) if (i == 0) { if (e instanceof Mob m) m.getNavigation().moveTo(s, 1); effect(e, MobEffects.DARKNESS, 60, 0); } else if (e.distanceTo(s) < 6) hit(s, e, 9, .4); else madness(s, e, 100); }),
                a("forgetful_breath", 44, at(12, 20, 28, 36), 0, 8, 160, 3, (s, t, i) -> { fx(s, ParticleTypes.CLOUD, ahead(s, 1.6 + i * 1.4).add(0, .8, 0), 26, .8); for (LivingEntity e : cone(s, 8, 45)) { hit(s, e, i == 3 ? 4 : 2, 0); effect(e, MobEffects.CONFUSION, 120, 0); weak(e, 100); if (e instanceof Mob m && light(e)) m.setTarget(null); } sfx(s, SoundEvents.FIRE_EXTINGUISH, .4f); }),
                a("the_pack", 42, at(8, 15, 22, 31), 2, 15, 150, 3, (s, t, i) -> { teleport(s, around(t, 1.8, 60 + i * 120), t); push(s, dir(s, t).scale(.5)); hit(s, t, i == 3 ? 6 : 3, .1); fx(s, ParticleTypes.CRIT, t.position().add(0, .8, 0), 10, .3); sfx(s, SoundEvents.RAVAGER_ATTACK, 1.2f + i * .1f); }),
                a("low_pounce", 34, at(9, 19), 3, 11, 100, 3, (s, t, i) -> { if (i == 0) leap(s, t, .42); else { for (LivingEntity e : foes(s, s.position(), 2.8)) { hit(s, e, 10, .3); slow(e, 40, 3); } dust(s, 24); sfx(s, SoundEvents.RAVAGER_ATTACK, .8f); } }),
                bind("carried_off", 54, at(8, 16, 24, 32, 44), WALK, 1.5, .4, false, 3, 8, ParticleTypes.DAMAGE_INDICATOR, SoundEvents.PHANTOM_BITE, .4f, (s, t, i) -> { if (i > 0 && i < 4) push(s, facing(s).scale(i % 2 == 0 ? .4 : -.4)); if (i == 4) fling(s, t, 1.2, .4); }),
                PIN_DOWN, CIRCLING, SWALLOW, TWITCH_STEP);

            // --- 借りる怪物: 持ち味に合う4つを足す ---
            case "rift_evil" -> List.of(PIN_DOWN, THROAT, TWITCH_STEP, MANY_HANDS);
            case "rift_goat" -> List.of(PIN_DOWN, WALL_SLAM, CIRCLING, COUNTDOWN);
            case "rift_goat_evil" -> List.of(THROAT, SWALLOW, CEILING, CIRCLING);
            case "rift_maebi" -> List.of(BACK_HUG, HEAD_VICE, TWITCH_STEP, CIRCLING);
            case "rift_goat_jester" -> List.of(PUPPET, WALL_SLAM, HEAD_VICE, COUNTDOWN);
            case "rift_jester" -> List.of(PUPPET, BACK_HUG, COUNTDOWN, CIRCLING);
            case "rift_quad" -> List.of(PIN_DOWN, SWALLOW, WALL_SLAM, TWITCH_STEP);
            case "rift_quad_red" -> List.of(PIN_DOWN, CEILING, MANY_HANDS, CIRCLING);
            case "rift_red_light" -> List.of(COUNTDOWN, HEAD_VICE, TWITCH_STEP, THROAT);
            case "rift_spotted" -> List.of(BACK_HUG, PIN_DOWN, CIRCLING, TWITCH_STEP);
            case "rift_just_run" -> List.of(WALL_SLAM, THROAT, COUNTDOWN, TWITCH_STEP);
            case "rift_screamer" -> List.of(HEAD_VICE, SWALLOW, THROAT, MANY_HANDS);
            case "rift_hello" -> List.of(BACK_HUG, CEILING, THROAT, COUNTDOWN);
            case "rift_shy_guy" -> List.of(PIN_DOWN, HEAD_VICE, WALL_SLAM, CIRCLING);
            case "rift_unknown" -> List.of(BACK_HUG, PUPPET, TWITCH_STEP, MANY_HANDS);
            case "rift_anxiety" -> List.of(MANY_HANDS, HEAD_VICE, CIRCLING, THROAT);
            case "rift_our_fun" -> List.of(PUPPET, CEILING, SWALLOW, COUNTDOWN);
            case "rift_tortura" -> List.of(THROAT, HEAD_VICE, PIN_DOWN, PUPPET);
            case "rift_like_life" -> List.of(BACK_HUG, THROAT, COUNTDOWN, MANY_HANDS);
            case "rift_light" -> List.of(SWALLOW, TWITCH_STEP, HEAD_VICE, CIRCLING);
            case "rift_watcher" -> List.of(TWITCH_STEP, BACK_HUG, HEAD_VICE, COUNTDOWN);
            case "rift_luster" -> List.of(SWALLOW, THROAT, WALL_SLAM, CEILING);
            case "rift_horns" -> List.of(WALL_SLAM, PIN_DOWN, THROAT, MANY_HANDS);
            case "rift_climber" -> List.of(CEILING, PIN_DOWN, BACK_HUG, CIRCLING);
            case "rift_goat_bad" -> List.of(WALL_SLAM, THROAT, MANY_HANDS, COUNTDOWN);
            case "rift_real_2" -> List.of(CEILING, BACK_HUG, TWITCH_STEP, HEAD_VICE);
            case "rift_boiled_case" -> List.of(THROAT, TWITCH_STEP, SWALLOW, COUNTDOWN);
            case "rift_boiled" -> List.of(HEAD_VICE, SWALLOW, MANY_HANDS, PIN_DOWN);
            case "rift_creator" -> List.of(PUPPET, HEAD_VICE, COUNTDOWN, CEILING);
            case "rift_doctor" -> List.of(PIN_DOWN, HEAD_VICE, BACK_HUG, PUPPET);
            case "rift_blood" -> List.of(SWALLOW, MANY_HANDS, PIN_DOWN, THROAT);
            case "rift_yellow" -> List.of(CIRCLING, HEAD_VICE, WALL_SLAM, BACK_HUG);
            case "rift_locust" -> List.of(CEILING, SWALLOW, CIRCLING, PIN_DOWN);
            case "rift_star_eye" -> List.of(MANY_HANDS, PUPPET, SWALLOW, TWITCH_STEP);
            case "rift_blindfolded" -> List.of(CIRCLING, THROAT, BACK_HUG, PIN_DOWN);
            case "rift_wrapped" -> List.of(SWALLOW, BACK_HUG, MANY_HANDS, TWITCH_STEP);
            case "rift_boy_bath" -> List.of(PIN_DOWN, MANY_HANDS, SWALLOW, BACK_HUG);
            case "rift_peeker" -> List.of(TWITCH_STEP, BACK_HUG, HEAD_VICE, CIRCLING);
            case "rift_observed" -> List.of(TWITCH_STEP, CEILING, THROAT, COUNTDOWN);
            case "rift_crack" -> List.of(SWALLOW, MANY_HANDS, HEAD_VICE, COUNTDOWN);
            case "rift_grin" -> List.of(SWALLOW, HEAD_VICE, PUPPET, TWITCH_STEP);
            default -> List.of();
        };
    }
    static List<Attack> join(List<Attack> own, String id) { return Stream.of(own, of(id), CruelMoves.of(id), CounterMoves.of(id), PreyMoves.of(id)).flatMap(List::stream).toList(); }
}
