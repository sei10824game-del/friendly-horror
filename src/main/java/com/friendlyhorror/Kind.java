package com.friendlyhorror;

import static com.friendlyhorror.Attack.at;
import static com.friendlyhorror.Moves.*;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 味方ホラーの種類。体力・速さ・全攻撃はここに集約する。 */
public enum Kind {
    HEROBRINE("herobrine", 100, 8, .30, .6f, 1.95f, 2f, 0x00a8a8, 0xffffff, List.of(
        a("blink_slash", 24, at(4, 10, 16), 0, 14, 90, 3, (s, t, i) -> {
            if (i == 0) teleport(s, behind(t, 1.5), t); else { hit(s, t, i == 1 ? 5 : 7, i == 1 ? .1 : .7); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .7f); } }),
        a("lightning", 30, at(18), 3, 18, 140, 2, (s, t, i) -> { bolt(t); for (LivingEntity e : foes(s, t.position(), 2.5)) { hit(s, e, 8, .2); terror(s, e, 50); } }),
        a("white_stare", 36, at(8, 28), 2, 14, 200, 2, (s, t, i) -> { for (LivingEntity e : cone(s, 14, 40)) { if (i == 0) terror(s, e, 70); else hit(s, e, 4, 0); fx(s, ParticleTypes.END_ROD, e.getEyePosition(), 6, .3); } }),
        a("levitate_slam", 34, at(6, 26), 1, 10, 160, 2, (s, t, i) -> {
            if (i == 0) lift(s, t, 20); else { t.removeEffect(MobEffects.LEVITATION); t.setDeltaMovement(0, -1.6, 0); t.hurtMarked = true; hit(s, t, 9, 0); ring(s, t.position(), 3, 3, .5); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.3f); } }),
        a("flame_line", 28, at(12, 14, 16, 18, 20), 0, 9, 130, 2, (s, t, i) -> { Vec3 p = ahead(s, 1.6 + i * 1.7); fx(s, ParticleTypes.SOUL_FIRE_FLAME, p, 24, .5); sfx(s, SoundEvents.FIRECHARGE_USE, .8f); for (LivingEntity e : foes(s, p, 1.5)) { hit(s, e, 4, .1); e.setSecondsOnFire(4); } }))),

    ENTITY_303("entity_303", 80, 4, .34, .6f, 1.95f, 2f, 0xdededf, 0xff1e18, List.of(
        a("glitch_combo", 26, at(7, 14, 18), 0, 3, 24, 4, (s, t, i) -> { hit(s, t, i == 2 ? 6 : 3, i == 2 ? .8 : 0); fx(s, ParticleTypes.ELECTRIC_SPARK, t.position().add(0, 1, 0), 10, .4); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .6f); }),
        a("lag_freeze", 40, at(9, 34), 2, 11, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 10)) { if (i == 0) { slow(e, 26, 9); weak(e, 40); } else hit(s, e, 6, .2); fx(s, ParticleTypes.ELECTRIC_SPARK, e.position().add(0, 1, 0), 12, .5); } sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), i == 0 ? .5f : 2); }),
        a("corrupt_ground", 30, at(12, 16, 20), 0, 7, 140, 3, (s, t, i) -> { double r = 2.2 + i * 2; wave(s, r, ParticleTypes.ELECTRIC_SPARK); for (LivingEntity e : foes(s, s.position(), r + .6)) if (s.firstHit(e)) { hit(s, e, 6, .5); terror(s, e, 40); } sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f + i * .3f); }),
        a("noclip_uppercut", 32, at(12, 18), 2, 16, 150, 3, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 1.2, 180), t); return; } for (LivingEntity e : foes(s, ahead(s, 1), 1.9)) { hit(s, e, 7, 0); toss(e, .8); } dust(s, 30); }),
        a("delete_key", 34, at(6, 9, 12, 20), 0, 14, 170, 3, (s, t, i) -> { if (i < 3) { sfx(s, SoundEvents.UI_BUTTON_CLICK.value(), 1.8f); fx(s, ParticleTypes.SQUID_INK, t.position().add(0, 1, 0), 4, .4); return; } strip(t); hit(s, t, 8, 0); fx(s, ParticleTypes.POOF, t.position().add(0, 1, 0), 24, .5); }))),

    NULL_ENTITY("null_entity", 75, 5, .30, .6f, 1.95f, 2f, 0x050507, 0x2a2a30, List.of(
        a("void_touch", 24, at(11), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 30)) { hit(s, e, 6, .2); blind(e, 40); } fx(s, ParticleTypes.SQUID_INK, ahead(s, 1.8).add(0, 1.2, 0), 14, .4); }),
        a("shadow_hands", 36, at(12, 18, 24), 1, 10, 150, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3)) { slow(e, 30, 6); hit(s, e, 3, 0); fx(s, ParticleTypes.SQUID_INK, e.position().add(0, .3, 0), 14, .5); } sfx(s, SoundEvents.SCULK_BLOCK_SPREAD, .5f); }),
        a("blackout", 34, at(14, 24), 0, 12, 260, 2, (s, t, i) -> { if (i == 0) voice(s); for (LivingEntity e : foes(s, s.position(), 11)) { blind(e, 70); terror(s, e, 70); if (i == 1) hit(s, e, 4, 0); } fx(s, ParticleTypes.SQUID_INK, s.position().add(0, 1, 0), 60, 3); }),
        a("null_slip", 28, at(6, 16), 2, 16, 120, 3, (s, t, i) -> { if (i == 0) teleport(s, behind(t, 1.4), t); else for (LivingEntity e : foes(s, ahead(s, 1.2), 1.9)) hit(s, e, 9, .4); }),
        a("erase", 40, at(10, 20, 30), 0, 9, 220, 2, (s, t, i) -> { strip(t); weak(t, 120); hit(s, t, i == 2 ? 6 : 2, 0); fx(s, ParticleTypes.SMOKE, t.position().add(0, 1, 0), 30, .5); sfx(s, SoundEvents.WARDEN_HEARTBEAT, 1.2f); }))),

    STEVE_DWELLER("steve_dweller", 80, 3, .39, .6f, 1.95f, 2f, 0x00a8a8, 0x4a0408, List.of(
        a("jaw_bite", 22, at(9, 13), 0, 2.8, 22, 4, (s, t, i) -> { hit(s, t, 5, .1); s.heal(1); sfx(s, SoundEvents.PHANTOM_BITE, .5f); fx(s, ParticleTypes.CRIT, t.getEyePosition(), 10, .3); }),
        a("rabbit_chase", 28, at(4, 7, 10, 13, 16, 19), 3, 14, 90, 4, (s, t, i) -> { Vec3 d = dir(s, t); push(s, d.scale(.95).add(d.yRot((float) (Math.PI / 2)).scale(s.distanceTo(t) > 4 ? i % 2 == 0 ? .35 : -.35 : 0))); for (LivingEntity e : foes(s, s.position(), 2)) hit(s, e, 4, .2); }),
        a("hole_ambush", 34, at(12, 19), 2, 18, 140, 3, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 1, 120), t); return; } for (LivingEntity e : foes(s, s.position(), 2.3)) { hit(s, e, 8, 0); toss(e, .55); } dust(s, 40); }),
        a("distorted_scream", 34, at(11, 17, 23), 0, 10, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.SONIC_BOOM); for (LivingEntity e : foes(s, s.position(), 10)) { terror(s, e, 70); hit(s, e, 2, .3); } }),
        a("soul_feast", 42, at(10, 18, 26, 34), 0, 2.8, 180, 2, (s, t, i) -> { if (i == 0) { grab(s, t, .9, .2); return; } hit(s, t, 4, 0); s.heal(3); fx(s, ParticleTypes.SOUL, t.position().add(0, 1, 0), 10, .4); sfx(s, SoundEvents.PHANTOM_BITE, .4f); if (i == 3) s.release(); }))),

    GREEN_STEVE("green_steve", 95, 7, .29, .6f, 1.95f, 2f, 0x3aa03a, 0x1c4a1c, List.of(
        a("heavy_punch", 20, at(9), 0, 3, 22, 4, (s, t, i) -> { hit(s, t, 7, 1.1); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .6f); }),
        a("swell_blast", 34, at(8, 24), 0, 4, 170, 3, (s, t, i) -> { if (i == 0) { voice(s); return; } fx(s, ParticleTypes.EXPLOSION, s.position().add(0, 1, 0), 6, 1.4); sfx(s, SoundEvents.GENERIC_EXPLODE, .9f); ring(s, s.position(), 4.6, 9, 1.4); }),
        a("tnt_toss", 28, at(12, 24), 4, 14, 120, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); fx(s, ParticleTypes.FLAME, s.mark, 12, .3); sfx(s, SoundEvents.TNT_PRIMED, 1); return; } Vec3 p = s.mark == null ? t.position() : s.mark; fx(s, ParticleTypes.EXPLOSION, p.add(0, .5, 0), 5, 1); sfx(s, SoundEvents.GENERIC_EXPLODE, 1); ring(s, p, 3.2, 8, .9); }),
        a("shoulder_rush", 28, at(9, 12, 15, 18, 21), 3, 12, 110, 3, (s, t, i) -> { push(s, dir(s, t).scale(.72)); for (LivingEntity e : foes(s, ahead(s, .8), 1.7)) if (s.firstHit(e)) hit(s, e, 7, 1.2); dust(s, 6); }),
        a("hello_brother", 36, at(8, 23), 2, 12, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 11)) { if (i == 0) slow(e, 40, 3); else { terror(s, e, 90); hit(s, e, 3, 0); } } if (i == 1) voice(s); }))),

    GIANT_ALEX("giant_alex", 120, 8, .25, 1.1f, 2.9f, 4.9f, 0xe08a2e, 0x8c1414, List.of(
        a("footfall", 30, at(17), 0, 4.5, 60, 4, (s, t, i) -> { Vec3 p = ahead(s, 1.6); for (LivingEntity e : foes(s, p, 3)) { hit(s, e, 9, .3); slow(e, 50, 3); } fx(s, ParticleTypes.CLOUD, p, 30, 1.4); dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f); }),
        a("palm_sweep", 32, at(14, 17), 0, 5, 50, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 5.6, 80)) if (s.firstHit(e)) hit(s, e, 7, 1.7); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 3).add(0, 1, 0), 5, 1.2); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); }),
        a("pluck_drop", 56, at(16, 41), 0, 4.4, 200, 2, (s, t, i) -> { if (i == 0) { grab(s, t, 1.6, 3.2); hit(s, t, 2, 0); terror(s, t, 60); } else { s.release(); t.setDeltaMovement(facing(s).scale(.3).add(0, -1.4, 0)); t.hurtMarked = true; hit(s, t, 9, 0); ring(s, t.position(), 2.5, 3, .5); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.1f); } }),
        a("fog_gaze", 40, at(16, 30), 2, 16, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 15)) { if (i == 0) slow(e, 60, 3); else { terror(s, e, 90); hit(s, e, 3, 0); } } fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.position().add(0, 2, 0), 40, 3.5); }),
        a("double_slam", 36, at(20), 0, 4.6, 130, 3, (s, t, i) -> { Vec3 p = ahead(s, 2.6); fx(s, ParticleTypes.EXPLOSION, p, 4, 1); for (LivingEntity e : foes(s, p, 3.4)) { hit(s, e, 10, .4); toss(e, .5); } dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, .5f); }))),

    WHITE_ENDERMAN("white_enderman", 75, 3, .33, .6f, 1.95f, 3.1f, 0xf0f2f4, 0x46ff6e, List.of(
        a("reach_slam", 22, at(10), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.1, 45)) hit(s, e, 7, .3); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .8f); }),
        a("blink_barrage", 34, at(5, 8, 13, 16, 21, 24), 1, 14, 120, 3, (s, t, i) -> { if (i % 2 == 0) teleport(s, around(t, 1.6, 60 + i * 60), t); else hit(s, t, 4, .1); fx(s, ParticleTypes.HAPPY_VILLAGER, s.position().add(0, 1.4, 0), 10, .5); }),
        a("jaw_scream", 34, at(12, 18, 24), 0, 10, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.HAPPY_VILLAGER); for (LivingEntity e : foes(s, s.position(), 10)) { terror(s, e, 70); hit(s, e, 2, .2); } }),
        a("block_hurl", 30, at(15, 19), 3, 12, 90, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); sfx(s, SoundEvents.ENDER_PEARL_THROW, .5f); return; } Vec3 p = s.mark == null ? t.position() : s.mark; fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), p.add(0, 1, 0), 40, .6); sfx(s, SoundEvents.GRAVEL_BREAK, .7f); ring(s, p, 2, 7, .7); }),
        a("warp_drop", 30, at(8, 18), 0, 4, 160, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 2, 0); fx(s, ParticleTypes.PORTAL, t.position(), 30, .5); toss(t, .95); sfx(s, SoundEvents.ENDERMAN_TELEPORT, 1.4f); } else { if (light(t)) { t.setDeltaMovement(0, -1.5, 0); t.hurtMarked = true; } hit(s, t, 8, 0); dust(s, 20); } }))),

    CAVE_DWELLER("cave_dweller", 80, 4, .32, .7f, 1.95f, 2.6f, 0x6b6037, 0x1c0a0a, List.of(
        a("claw_rake", 22, at(8, 13), 0, 3, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.4, 60)) hit(s, e, 5, .2); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.6).add(0, 1.2, 0), 1, 0); }),
        a("pounce", 28, at(9, 16), 3, 9, 110, 3, (s, t, i) -> { if (i == 0) leap(s, t, .5); else { for (LivingEntity e : foes(s, s.position(), 2.6)) { hit(s, e, 7, .3); slow(e, 40, 3); } dust(s, 20); } }),
        a("neck_bite", 24, at(12, 16), 0, 2.6, 80, 3, (s, t, i) -> { hit(s, t, i == 0 ? 6 : 3, 0); s.heal(3); fx(s, ParticleTypes.CRIT, t.getEyePosition(), 12, .3); sfx(s, SoundEvents.PHANTOM_BITE, .5f); }),
        a("shriek", 30, at(10, 16, 22), 0, 9, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.SCULK_SOUL); for (LivingEntity e : foes(s, s.position(), 9)) { terror(s, e, 60); if (i == 2) hit(s, e, 3, .4); } }),
        a("drag_dark", 40, at(10, 16, 22, 28, 34), 0, 3.2, 170, 2, (s, t, i) -> {
            if (i == 0) { grab(s, t, -1.3, 0); hit(s, t, 3, 0); blind(t, 80); } else if (i < 4) { if (s.held() != null) push(s, facing(s).scale(.55)); hit(s, t, 2, 0); fx(s, ParticleTypes.LARGE_SMOKE, s.position(), 12, .4); }
            else { s.release(); hit(s, t, 6, .8); } }))),

    GOATMAN("goatman", 110, 6, .30, .8f, 1.95f, 2.6f, 0x9c8275, 0x4a1c1c, List.of(
        a("horn_charge", 30, at(10, 12, 14, 16, 18, 20, 22, 24), 4, 13, 130, 4, (s, t, i) -> { push(s, dir(s, t).scale(.62)); for (LivingEntity e : foes(s, ahead(s, 1), 1.8)) if (s.firstHit(e)) { hit(s, e, 9, 1.4); sfx(s, SoundEvents.GOAT_RAM_IMPACT, .6f); } dust(s, 6); }),
        a("antler_toss", 22, at(10), 0, 3, 80, 3, (s, t, i) -> { hit(s, t, 6, .3); if (light(t)) { t.setDeltaMovement(t.getDeltaMovement().add(0, .85, 0)); t.hurtMarked = true; } sfx(s, SoundEvents.GOAT_SCREAMING_RAM_IMPACT, .7f); }),
        a("maul", 26, at(8, 13, 19), 0, 3, 30, 4, (s, t, i) -> { if (i < 2) for (LivingEntity e : cone(s, 3.2, 60)) hit(s, e, 4, .1); else { hit(s, t, 6, .4); sfx(s, SoundEvents.PHANTOM_BITE, .4f); } }),
        a("mimic_call", 40, at(10, 20, 30), 4, 16, 240, 2, (s, t, i) -> { if (i == 0) s.playSound(FriendlyHorror.sound(s.kind, "ambient"), 1.5f, .9f); for (LivingEntity e : foes(s, s.position(), 16)) if (e instanceof Mob m) { m.setTarget(s); m.getNavigation().moveTo(s, 1.1); weak(e, 100); } wave(s, 2 + i * 2, ParticleTypes.NOTE); }),
        a("quake_stomp", 28, at(16), 0, 4, 140, 3, (s, t, i) -> { ring(s, s.position(), 4.5, 7, .8); for (LivingEntity e : foes(s, s.position(), 4.5)) slow(e, 60, 2); dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f); }))),

    FOG_MAN("fog_man", 90, 6, .27, .7f, 1.95f, 2.9f, 0x241a02, 0xff6a6a, List.of(
        a("long_swipe", 22, at(10), 0, 4.2, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.6, 80)) hit(s, e, 6, .5); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 2.2).add(0, 1.2, 0), 2, .4); }),
        a("fog_veil", 34, at(14, 22, 30), 0, 10, 260, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 9)) { blind(e, 80); terror(s, e, 50); if (i == 2) hit(s, e, 2, 0); } fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.position().add(0, 1, 0), 40, 3.2); if (i == 0) voice(s); }),
        a("crawl_lunge", 28, at(9, 14, 18), 3, 9, 100, 3, (s, t, i) -> { if (i == 0) leap(s, t, .18); else for (LivingEntity e : foes(s, ahead(s, 1), 2.2)) { hit(s, e, i == 1 ? 4 : 6, 0); slow(e, 50, 4); } }),
        a("devour", 36, at(12, 18, 24, 30), 0, 3, 190, 2, (s, t, i) -> { if (i == 0) grab(s, t, 1.1, 1.4); hit(s, t, i == 3 ? 5 : 3, 0); s.heal(1); fx(s, ParticleTypes.DAMAGE_INDICATOR, t.getEyePosition(), 3, .3); sfx(s, SoundEvents.PHANTOM_BITE, .5f); if (i == 3) { s.release(); t.knockback(.9, s.getX() - t.getX(), s.getZ() - t.getZ()); } }),
        a("from_behind", 30, at(9, 20), 2, 16, 150, 3, (s, t, i) -> { if (i == 0) teleport(s, behind(t, 1.6), t); else { for (LivingEntity e : foes(s, ahead(s, 1.4), 2)) hit(s, e, 9, .4); dust(s, 20); } }))),

    VERITY("verity", 60, 2, .34, .6f, .9f, .9f, 0xffd93b, 0x141414, List.of(
        a("bounce_tackle", 18, at(5, 9), 0, 6, 26, 4, (s, t, i) -> { if (i == 0) leap(s, t, .3); else { for (LivingEntity e : foes(s, s.position(), 1.9)) hit(s, e, 5, .7); sfx(s, SoundEvents.SLIME_ATTACK, 1.4f); } }),
        a("happy_song", 40, at(10, 18, 26, 34), 0, 9, 160, 3, (s, t, i) -> { if (i == 0) voice(s); fx(s, ParticleTypes.NOTE, s.position().add(0, 1.2, 0), 8, .8); wave(s, 2 + i * 2, ParticleTypes.NOTE); for (LivingEntity e : foes(s, s.position(), 8)) { hit(s, e, 2, .1); slow(e, 40, 1); } }),
        a("know_everything", 30, at(14), 0, 24, 300, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 24)) { effect(e, MobEffects.GLOWING, 200, 0); weak(e, 160); fx(s, ParticleTypes.ENCHANT, e.getEyePosition(), 10, .5); } sfx(s, SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f); }),
        new Attack("helper_heal", 30, at(15), 0, 32, 240, 8, s -> s.ward() != null && s.ward().distanceTo(s) < 14 && s.ward().getHealth() < s.ward().getMaxHealth() * .7f, (s, t, i) -> { Player p = s.ward(); if (p == null) return; effect(p, MobEffects.REGENERATION, 100, 1); effect(p, MobEffects.DAMAGE_RESISTANCE, 100, 0); fx(s, ParticleTypes.HEART, p.getEyePosition(), 6, .5); sfx(s, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2f); }))),

    VERITY_DEMON("verity_demon", 90, 6, .33, .7f, 1.95f, 3.2f, 0x141414, 0xe08a1e, List.of(
        a("twin_slash", 20, at(7, 12), 0, 3.4, 22, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.6, 60)) hit(s, e, 6, .2); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.7).add(0, 1.3, 0), 1, 0); }),
        a("grab_throw", 35, at(10, 24), 0, 3.2, 120, 3, (s, t, i) -> { if (i == 0) { grab(s, t, .5, 2.2); hit(s, t, 3, 0); } else { boolean had = s.held() != null; s.release(); if (had) { t.setDeltaMovement(facing(s).scale(1.5).add(0, .35, 0)); t.hurtMarked = true; } hit(s, t, 7, 0); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }),
        a("window_leap", 26, at(9, 15), 4, 11, 110, 3, (s, t, i) -> { if (i == 0) leap(s, t, .55); else { ring(s, s.position(), 2.8, 7, .5); sfx(s, SoundEvents.GLASS_BREAK, .6f); dust(s, 20); } }),
        a("feast", 36, at(12, 18, 24, 30), 0, 2.8, 170, 2, (s, t, i) -> { if (i == 0) grab(s, t, .9, 0); hit(s, t, 3, 0); s.heal(2); terror(s, t, 30); sfx(s, SoundEvents.GENERIC_EAT, .5f); fx(s, ParticleTypes.CRIT, t.position().add(0, .6, 0), 10, .3); if (i == 3) s.release(); }))),

    PARALLEL_STALKER("parallel_stalker", 85, 5, .33, .7f, 1.95f, 3f, 0x111111, 0xd8d8d8, List.of(
        a("far_grab", 32, at(10, 18, 24), 2, 9, 120, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 3, 0); if (light(t)) { t.setDeltaMovement(dir(t, s).scale(Math.min(1.6, s.distanceTo(t) * .24)).add(0, .25, 0)); t.hurtMarked = true; } } else if (i == 1) grab(s, t, 1.2, .8); else { s.release(); hit(s, t, 7, .4); dust(s, 14); } }),
        a("rift_scream", 34, at(12, 18, 24), 0, 9, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.REVERSE_PORTAL); for (LivingEntity e : foes(s, s.position(), 9)) { terror(s, e, 60); hit(s, e, 2, .2); } }),
        a("rift_step", 30, at(5, 8, 11, 14, 17, 20), 1, 12, 130, 3, (s, t, i) -> { if (i % 2 == 0) teleport(s, around(t, 1.7, i * 60 + 90), t); else hit(s, t, 4, .05); fx(s, ParticleTypes.REVERSE_PORTAL, s.position().add(0, 1, 0), 16, .4); }),
        a("fold_crush", 30, at(18), 0, 3.6, 90, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 70)) { hit(s, e, 8, 0); slow(e, 60, 3); } fx(s, ParticleTypes.CRIT, ahead(s, 1.8).add(0, 1.2, 0), 24, .4); sfx(s, SoundEvents.ANVIL_LAND, .5f); }),
        a("afterimage", 26, at(8, 11, 14, 17), 0, 3.2, 50, 4, (s, t, i) -> { hit(s, t, 3, i == 3 ? .7 : 0); Vec3 o = dir(s, t).yRot((float) (Math.PI / 2)).scale(i % 2 == 0 ? .9 : -.9); fx(s, ParticleTypes.PORTAL, s.position().add(o).add(0, 1, 0), 18, .3); }))),

    KUCHISAKE("kuchisake", 70, 3, .35, .6f, 1.95f, 2.1f, 0xa0141e, 0xf0f0f0, List.of(
        a("snip", 20, at(9, 14), 0, 3, 22, 4, (s, t, i) -> { hit(s, t, 5, .1); sfx(s, SoundEvents.SHEEP_SHEAR, .7f); }),
        a("hundred_dash", 34, at(5, 8, 13, 16, 21, 24), 3, 13, 130, 3, (s, t, i) -> { if (i % 2 == 0) push(s, dir(s, t).scale(1.15)); else { for (LivingEntity e : foes(s, s.position(), 2.4)) hit(s, e, 5, .1); fx(s, ParticleTypes.SWEEP_ATTACK, s.position().add(0, 1, 0), 2, .5); } }),
        a("am_i_pretty", 50, at(10, 34), 1, 8, 260, 2, (s, t, i) -> { if (i == 0) { s.playSound(FriendlyHorror.sound(s.kind, "omen"), 1, 1.2f); for (LivingEntity e : cone(s, 9, 60)) slow(e, 30, 6); } else { voice(s); for (LivingEntity e : cone(s, 9, 60)) { terror(s, e, 90); hit(s, e, 6, .3); } fx(s, ParticleTypes.ANGRY_VILLAGER, s.getEyePosition(), 6, .5); } }),
        a("scissor_throw", 32, at(10, 13, 16, 20, 23), 3, 9, 110, 3, (s, t, i) -> { Vec3 p = ahead(s, new double[]{2, 4.5, 6.8, 4.5, 2}[i]).add(0, 1, 0); fx(s, ParticleTypes.CRIT, p, 10, .3); for (LivingEntity e : foes(s, p.add(0, -.8, 0), 1.7)) hit(s, e, 4, 0); sfx(s, SoundEvents.TRIDENT_THROW, 1.3f); }),
        a("slit_combo", 26, at(7, 12, 19), 0, 3.2, 60, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 3.4, 50)) hit(s, e, i == 2 ? 6 : 4, i == 2 ? .5 : 0); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.5).add(0, 1.2, 0), 1, 0); }))),

    TEKETEKE("teketeke", 55, 2, .38, .8f, .9f, 1.2f, 0x1e2440, 0x8c1a22, List.of(
        a("sickle_reap", 20, at(9), 0, 2.8, 24, 4, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 2.9)) { hit(s, e, 5, .1); slow(e, 60, 2); } fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.2).add(0, .4, 0), 2, .4); }),
        a("elbow_dash", 26, at(4, 8, 12, 16, 20), 3, 12, 90, 4, (s, t, i) -> { push(s, dir(s, t).scale(.85)); for (LivingEntity e : foes(s, s.position(), 1.9)) hit(s, e, 3, .15); sfx(s, SoundEvents.WOOD_HIT, 1.4f); }),
        a("latch_stab", 44, at(8, 14, 20, 26, 32, 38), 0, 4, 200, 2, (s, t, i) -> { if (i == 0) { if (light(t) && !t.isPassenger() && t.getPassengers().isEmpty()) s.startRiding(t, true); } hit(s, t, 3, 0); fx(s, ParticleTypes.CRIT, t.getEyePosition(), 6, .3); if (i == 5) s.stopRiding(); }),
        a("spin_saw", 30, at(8, 12, 16, 20, 24), 0, 3.5, 120, 3, (s, t, i) -> { push(s, dir(s, t).scale(.35)); for (LivingEntity e : foes(s, s.position(), 2.7)) hit(s, e, 3, .25); fx(s, ParticleTypes.SWEEP_ATTACK, s.position().add(0, .5, 0), 3, .9); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f); }),
        a("knock", 30, at(6, 12, 18), 3, 11, 210, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.CRIT); for (LivingEntity e : foes(s, s.position(), 11)) { terror(s, e, 50); slow(e, 60, 1); } }))),

    HACHISHAKU("hachishaku", 100, 3, .29, .7f, 1.95f, 2.8f, 0xf2f2ee, 0x2c283e, List.of(
        a("popopo", 40, at(10, 20, 30), 3, 13, 200, 3, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 12)) if (e instanceof Mob m) { m.getNavigation().moveTo(s, .8); weak(e, 100); hit(s, e, 1, 0); fx(s, ParticleTypes.NOTE, e.getEyePosition(), 2, .3); } }),
        a("cold_embrace", 44, at(12, 18, 24, 30, 36), 0, 3, 170, 3, (s, t, i) -> { if (i == 0) grab(s, t, .8, .5); hit(s, t, i == 4 ? 4 : 3, 0); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 60)); fx(s, ParticleTypes.SNOWFLAKE, t.position().add(0, 1, 0), 14, .5); if (i == 4) s.release(); }),
        a("hat_boomerang", 34, at(10, 14, 18, 22, 26), 3, 9, 100, 3, (s, t, i) -> { Vec3 p = ahead(s, new double[]{2.2, 4.6, 6.8, 4.6, 2.2}[i]); fx(s, ParticleTypes.CLOUD, p.add(0, 1.4, 0), 6, .3); for (LivingEntity e : foes(s, p, 1.8)) hit(s, e, 4, .1); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f); }),
        a("long_slap", 22, at(10), 0, 4.2, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.4, 75)) hit(s, e, 6, 1); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .7f); }),
        a("looming_stomp", 30, at(18), 0, 3.4, 90, 3, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.2), 2.4)) { hit(s, e, 8, 0); slow(e, 50, 4); } dust(s, 26); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.1f); }))),

    KUNEKUNE("kunekune", 65, 2, .30, .6f, 1.95f, 2.3f, 0xeef0f4, 0x3c404e, List.of(
        a("whip", 20, at(8, 13), 0, 4.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 5, 35)) hit(s, e, 4, .3); sfx(s, SoundEvents.FISHING_BOBBER_THROW, .6f); }),
        a("madness", 44, at(22), 2, 12, 300, 3, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 11)) { madness(s, e, 160); fx(s, ParticleTypes.WITCH, e.getEyePosition(), 12, .4); } }),
        a("coil_bind", 40, at(10, 18, 26, 34), 0, 3.2, 150, 3, (s, t, i) -> { if (i == 0) grab(s, t, .9, 0); hit(s, t, 3, 0); slow(t, 40, 5); weak(t, 80); if (i == 3) s.release(); }),
        a("ripple", 26, at(14), 0, 5, 120, 3, (s, t, i) -> { ring(s, s.position(), 5.5, 4, 1.2); wave(s, 3, ParticleTypes.CLOUD); wave(s, 5, ParticleTypes.CLOUD); sfx(s, SoundEvents.PUFFER_FISH_BLOW_UP, .5f); }),
        a("backbend", 26, at(15), 0, 3.4, 70, 3, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.8), 2)) hit(s, e, 8, .3); dust(s, 14); })));

    public final String id;
    public final int hp, armor, egg1, egg2;
    public final double speed;
    /** width/height は当たり判定、tall は見た目の高さ(天井が低いと這う)。 */
    public final float width, height, tall;
    public final List<Attack> attacks;

    Kind(String id, int hp, int armor, double speed, float width, float height, float tall, int egg1, int egg2, List<Attack> attacks) {
        this.id = id; this.hp = hp; this.armor = armor; this.speed = speed; this.width = width; this.height = height; this.tall = tall; this.egg1 = egg1; this.egg2 = egg2; this.attacks = attacks;
    }
    private static Attack a(String id, int len, int[] hits, double min, double max, int cd, int weight, Attack.Act act) { return new Attack(id, len, hits, min, max, cd, weight, s -> true, act); }

    AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.ARMOR, armor).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, .4);
    }
    /** 素材を実行時に借りる元MOD。無ければ null。 */
    public String donor() { return switch (this) { case VERITY, VERITY_DEMON -> "verity"; case PARALLEL_STALKER -> "twixxel"; default -> null; }; }
}
