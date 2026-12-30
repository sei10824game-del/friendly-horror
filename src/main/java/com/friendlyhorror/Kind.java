package com.friendlyhorror;

import static com.friendlyhorror.Attack.at;
import static com.friendlyhorror.Moves.*;
import static com.friendlyhorror.RiftMoves.*;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/** 味方ホラーの種類。体力・速さ・全攻撃はここに集約する。 */
public enum Kind {
    HEROBRINE("herobrine", 100, 8, .30, .6f, 1.95f, 2f, 0x00a8a8, 0xffffff, List.of(
        a("blink_slash", 24, at(4, 10, 16), 0, 14, 90, 3, (s, t, i) -> {
            if (i == 0) teleport(s, behind(t, 1.5), t); else { hit(s, t, i == 1 ? 5 : 7, i == 1 ? .1 : .7); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .7f); } }),
        a("lightning", 30, at(18), 3, 18, 140, 2, (s, t, i) -> { bolt(t); for (LivingEntity e : foes(s, t.position(), 2.5)) { hit(s, e, 8, .2); terror(s, e, 50); } }),
        a("white_stare", 36, at(8, 28), 2, 14, 200, 2, (s, t, i) -> { for (LivingEntity e : cone(s, 14, 40)) { if (i == 0) terror(s, e, 70); else hit(s, e, 4, 0); fx(s, ParticleTypes.END_ROD, e.getEyePosition(), 6, .3); } }),
        a("levitate_slam", 34, at(6, 26), 1, 10, 160, 2, (s, t, i) -> {
            if (i == 0) lift(s, t, 20); else { t.removeEffect(MobEffects.LEVITATION); t.setDeltaMovement(0, -1.6, 0); t.hurtMarked = true; hit(s, t, 9, 0); ring(s, t.position(), 3, 3, .5); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.3f); } }),
        a("flame_line", 28, at(12, 14, 16, 18, 20), 0, 9, 130, 2, (s, t, i) -> { Vec3 p = ahead(s, 1.6 + i * 1.7); fx(s, ParticleTypes.SOUL_FIRE_FLAME, p, 24, .5); sfx(s, SoundEvents.FIRECHARGE_USE, .8f); for (LivingEntity e : foes(s, p, 1.5)) { hit(s, e, 4, .1); e.setSecondsOnFire(4); } }),
        a("white_out", 32, at(6, 18), 1, 16, 240, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 26, 0); else { scare(s, t, 9, ParticleTypes.END_ROD); blind(t, 50); } }))),

    ENTITY_303("entity_303", 80, 4, .34, .6f, 1.95f, 2f, 0xdededf, 0xff1e18, List.of(
        a("glitch_combo", 26, at(7, 14, 18), 0, 3, 24, 4, (s, t, i) -> { hit(s, t, i == 2 ? 6 : 3, i == 2 ? .8 : 0); fx(s, ParticleTypes.ELECTRIC_SPARK, t.position().add(0, 1, 0), 10, .4); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .6f); }),
        a("lag_freeze", 40, at(9, 34), 2, 11, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 10)) { if (i == 0) { slow(e, 26, 9); weak(e, 40); } else hit(s, e, 6, .2); fx(s, ParticleTypes.ELECTRIC_SPARK, e.position().add(0, 1, 0), 12, .5); } sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), i == 0 ? .5f : 2); }),
        a("corrupt_ground", 30, at(12, 16, 20), 0, 7, 140, 3, (s, t, i) -> { double r = 2.2 + i * 2; wave(s, r, ParticleTypes.ELECTRIC_SPARK); for (LivingEntity e : foes(s, s.position(), r + .6)) if (s.firstHit(e)) { hit(s, e, 6, .5); terror(s, e, 40); } sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f + i * .3f); }),
        a("noclip_uppercut", 32, at(12, 18), 2, 16, 150, 3, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 1.2, 180), t); return; } for (LivingEntity e : foes(s, ahead(s, 1), 1.9)) { hit(s, e, 7, 0); toss(e, .8); } dust(s, 30); }),
        a("delete_key", 34, at(6, 9, 12, 20), 0, 14, 170, 3, (s, t, i) -> { if (i < 3) { sfx(s, SoundEvents.UI_BUTTON_CLICK.value(), 1.8f); fx(s, ParticleTypes.SQUID_INK, t.position().add(0, 1, 0), 4, .4); return; } strip(t); hit(s, t, 8, 0); fx(s, ParticleTypes.POOF, t.position().add(0, 1, 0), 24, .5); }),
        a("crash_screen", 38, at(4, 10, 16, 26), 1, 16, 240, 2, (s, t, i) -> { if (i < 3) { ambush(s, t, 26, new int[]{120, 240, 0}[i]); sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), .5f + i * .5f); } else { strip(t); scare(s, t, 9, ParticleTypes.ELECTRIC_SPARK); } }))),

    NULL_ENTITY("null_entity", 80, 6, .30, .6f, 1.95f, 2f, 0x050507, 0x2a2a30, List.of(
        a("void_touch", 24, at(11), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 30)) { hit(s, e, 6, .2); blind(e, 40); } fx(s, ParticleTypes.SQUID_INK, ahead(s, 1.8).add(0, 1.2, 0), 14, .4); }),
        a("shadow_hands", 36, at(12, 18, 24), 1, 10, 150, 3, (s, t, i) -> { for (LivingEntity e : foes(s, t.position(), 3)) { slow(e, 30, 6); hit(s, e, 4, 0); fx(s, ParticleTypes.SQUID_INK, e.position().add(0, .3, 0), 14, .5); } sfx(s, SoundEvents.SCULK_BLOCK_SPREAD, .5f); }),
        a("blackout", 34, at(14, 24), 0, 12, 260, 2, (s, t, i) -> { if (i == 0) voice(s); for (LivingEntity e : foes(s, s.position(), 11)) { blind(e, 70); terror(s, e, 70); if (i == 1) hit(s, e, 4, 0); } fx(s, ParticleTypes.SQUID_INK, s.position().add(0, 1, 0), 60, 3); }),
        a("null_slip", 28, at(6, 16), 2, 16, 120, 3, (s, t, i) -> { if (i == 0) teleport(s, behind(t, 1.4), t); else for (LivingEntity e : foes(s, ahead(s, 1.2), 1.9)) hit(s, e, 9, .4); }),
        a("erase", 40, at(10, 20, 30), 0, 9, 220, 2, (s, t, i) -> { strip(t); weak(t, 120); hit(s, t, i == 2 ? 6 : 2, 0); fx(s, ParticleTypes.SMOKE, t.position().add(0, 1, 0), 30, .5); sfx(s, SoundEvents.WARDEN_HEARTBEAT, 1.2f); }),
        a("you_are_next", 42, at(10, 28), 1, 16, 250, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 34, 0); sfx(s, SoundEvents.WARDEN_HEARTBEAT, .7f); } else { scare(s, t, 10, ParticleTypes.SQUID_INK); blind(t, 60); } }))),

    STEVE_DWELLER("steve_dweller", 80, 3, .39, .6f, 1.95f, 2f, 0x00a8a8, 0x4a0408, List.of(
        a("jaw_bite", 22, at(9, 13), 0, 2.8, 22, 4, (s, t, i) -> { hit(s, t, 5, .1); s.heal(1); sfx(s, SoundEvents.PHANTOM_BITE, .5f); fx(s, ParticleTypes.CRIT, t.getEyePosition(), 10, .3); }),
        a("rabbit_chase", 28, at(4, 7, 10, 13, 16, 19), 3, 14, 90, 4, (s, t, i) -> { Vec3 d = dir(s, t); push(s, d.scale(.95).add(d.yRot((float) (Math.PI / 2)).scale(s.distanceTo(t) > 4 ? i % 2 == 0 ? .35 : -.35 : 0))); for (LivingEntity e : foes(s, s.position(), 2)) hit(s, e, 4, .2); }),
        a("hole_ambush", 34, at(12, 19), 2, 18, 140, 3, (s, t, i) -> { if (i == 0) { teleport(s, around(t, 1, 120), t); return; } for (LivingEntity e : foes(s, s.position(), 2.3)) { hit(s, e, 8, 0); toss(e, .55); } dust(s, 40); }),
        a("distorted_scream", 34, at(11, 17, 23), 0, 10, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.SONIC_BOOM); for (LivingEntity e : foes(s, s.position(), 10)) { terror(s, e, 70); hit(s, e, 2, .3); } }),
        a("soul_feast", 42, at(10, 18, 26, 34), 0, 2.8, 180, 2, (s, t, i) -> { if (i == 0) { grab(s, t, .9, .2); return; } hit(s, t, 4, 0); s.heal(3); fx(s, ParticleTypes.SOUL, t.position().add(0, 1, 0), 10, .4); sfx(s, SoundEvents.PHANTOM_BITE, .4f); if (i == 3) s.release(); }),
        a("hungry_maw", 34, at(8, 20), 1, 14, 240, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 26, 0); else { scare(s, t, 10, ParticleTypes.CRIT); s.heal(4); } }))),

    GREEN_STEVE("green_steve", 95, 7, .29, .6f, 1.95f, 2f, 0x3aa03a, 0x1c4a1c, List.of(
        a("heavy_punch", 20, at(9), 0, 3, 22, 4, (s, t, i) -> { hit(s, t, 7, 1.1); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .6f); }),
        a("swell_blast", 34, at(8, 24), 0, 4, 170, 3, (s, t, i) -> { if (i == 0) { voice(s); return; } fx(s, ParticleTypes.EXPLOSION, s.position().add(0, 1, 0), 6, 1.4); sfx(s, SoundEvents.GENERIC_EXPLODE, .9f); ring(s, s.position(), 4.6, 9, 1.4); }),
        a("tnt_toss", 28, at(12, 24), 4, 14, 120, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); fx(s, ParticleTypes.FLAME, s.mark, 12, .3); sfx(s, SoundEvents.TNT_PRIMED, 1); return; } Vec3 p = s.mark == null ? t.position() : s.mark; fx(s, ParticleTypes.EXPLOSION, p.add(0, .5, 0), 5, 1); sfx(s, SoundEvents.GENERIC_EXPLODE, 1); ring(s, p, 3.2, 8, .9); }),
        a("shoulder_rush", 28, at(9, 12, 15, 18, 21), 3, 12, 110, 3, (s, t, i) -> { push(s, dir(s, t).scale(.72)); for (LivingEntity e : foes(s, ahead(s, .8), 1.7)) if (s.firstHit(e)) hit(s, e, 7, 1.2); dust(s, 6); }),
        a("hello_brother", 36, at(8, 23), 2, 12, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 11)) { if (i == 0) slow(e, 40, 3); else { terror(s, e, 90); hit(s, e, 3, 0); } } if (i == 1) voice(s); }),
        a("peekaboo", 38, at(8, 26), 1, 14, 240, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 34, 180); else { scare(s, t, 8, ParticleTypes.EXPLOSION); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.3f); } }))),

    GIANT_ALEX("giant_alex", 120, 10, .28, 1.1f, 2.9f, 12f, 0xe08a2e, 0x8c1414, List.of(
        a("footfall", 30, at(17), 0, 4.5, 40, 4, (s, t, i) -> { Vec3 p = ahead(s, 1.6); for (LivingEntity e : foes(s, p, 3)) { hit(s, e, 9, .3); slow(e, 50, 3); } fx(s, ParticleTypes.CLOUD, p, 30, 1.4); dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f); }),
        a("palm_sweep", 32, at(14, 17), 0, 5, 34, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 5.6, 80)) if (s.firstHit(e)) hit(s, e, 8, 1); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 3).add(0, 1, 0), 5, 1.2); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); }),
        a("pluck_drop", 56, at(16, 41), 0, 4.4, 200, 2, (s, t, i) -> { if (i == 0) { grab(s, t, 1.3, 3.6); hit(s, t, 2, 0); terror(s, t, 60); } else { s.release(); t.setDeltaMovement(facing(s).scale(.3).add(0, -1.4, 0)); t.hurtMarked = true; hit(s, t, 9, 0); ring(s, t.position(), 2.5, 3, .5); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.1f); } }),
        a("fog_gaze", 40, at(16, 30), 2, 16, 240, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 15)) { if (i == 0) slow(e, 60, 3); else { terror(s, e, 90); hit(s, e, 3, 0); } } fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.position().add(0, 2, 0), 40, 3.5); }),
        a("double_slam", 36, at(20), 0, 4.6, 130, 3, (s, t, i) -> { Vec3 p = ahead(s, 2.6); fx(s, ParticleTypes.EXPLOSION, p, 4, 1); for (LivingEntity e : foes(s, p, 3.4)) { hit(s, e, 10, .4); toss(e, .5); } dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, .5f); }),
        a("sky_face", 44, at(8, 26), 1, 9, 260, 2, (s, t, i) -> { if (i == 0) { pinned(t, 36); lookAt(t, s); } else { scare(s, t, 11, ParticleTypes.CLOUD); ring(s, t.position(), 3, 3, .8); dust(s, 40); } }))),

    WHITE_ENDERMAN("white_enderman", 80, 5, .33, .6f, 1.95f, 3.1f, 0xf0f2f4, 0x46ff6e, List.of(
        a("reach_slam", 22, at(10), 0, 3.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.1, 45)) hit(s, e, 7, .3); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .8f); }),
        a("blink_barrage", 34, at(5, 8, 13, 16, 21, 24), 1, 14, 120, 3, (s, t, i) -> { if (i % 2 == 0) teleport(s, around(t, 1.6, 60 + i * 60), t); else hit(s, t, 4, .1); fx(s, ParticleTypes.HAPPY_VILLAGER, s.position().add(0, 1.4, 0), 10, .5); }),
        a("jaw_scream", 34, at(12, 18, 24), 0, 10, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.HAPPY_VILLAGER); for (LivingEntity e : foes(s, s.position(), 10)) { terror(s, e, 70); hit(s, e, 2, .2); } }),
        a("block_hurl", 30, at(15, 19), 3, 12, 90, 3, (s, t, i) -> { if (i == 0) { s.mark = t.position(); sfx(s, SoundEvents.ENDER_PEARL_THROW, .5f); return; } Vec3 p = s.mark == null ? t.position() : s.mark; fx(s, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), p.add(0, 1, 0), 40, .6); sfx(s, SoundEvents.GRAVEL_BREAK, .7f); ring(s, p, 2, 7, .7); }),
        a("warp_drop", 30, at(8, 18), 0, 4, 160, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 2, 0); fx(s, ParticleTypes.PORTAL, t.position(), 30, .5); toss(t, .95); sfx(s, SoundEvents.ENDERMAN_TELEPORT, 1.4f); } else { if (light(t)) { t.setDeltaMovement(0, -1.5, 0); t.hurtMarked = true; } hit(s, t, 8, 0); dust(s, 20); } }),
        a("unhinged_face", 36, at(6, 20), 1, 16, 240, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 28, 0); else scare(s, t, 9, ParticleTypes.REVERSE_PORTAL); }))),

    CAVE_DWELLER("cave_dweller", 80, 4, .32, .7f, 1.95f, 3.1f, 0x6b6037, 0x1c0a0a, List.of(
        a("claw_rake", 22, at(8, 13), 0, 3, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.4, 60)) hit(s, e, 5, .2); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.6).add(0, 1.2, 0), 1, 0); }),
        a("pounce", 28, at(9, 16), 3, 9, 110, 3, (s, t, i) -> { if (i == 0) leap(s, t, .5); else { for (LivingEntity e : foes(s, s.position(), 2.6)) { hit(s, e, 7, .3); slow(e, 40, 3); } dust(s, 20); } }),
        a("neck_bite", 24, at(12, 16), 0, 2.6, 80, 3, (s, t, i) -> { hit(s, t, i == 0 ? 6 : 3, 0); s.heal(3); fx(s, ParticleTypes.CRIT, t.getEyePosition(), 12, .3); sfx(s, SoundEvents.PHANTOM_BITE, .5f); }),
        a("shriek", 30, at(10, 16, 22), 0, 9, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.SCULK_SOUL); for (LivingEntity e : foes(s, s.position(), 9)) { terror(s, e, 60); if (i == 2) hit(s, e, 3, .4); } }),
        a("drag_dark", 40, at(10, 16, 22, 28, 34), 0, 3.2, 170, 2, (s, t, i) -> {
            if (i == 0) { grab(s, t, -1.3, 0); hit(s, t, 3, 0); blind(t, 80); } else if (i < 4) { if (s.held() != null) push(s, facing(s).scale(.55)); hit(s, t, 2, 0); fx(s, ParticleTypes.LARGE_SMOKE, s.position(), 12, .4); }
            else { s.release(); hit(s, t, 6, .8); } }),
        a("lights_out", 42, at(6, 26), 1, 14, 250, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 34, 0); blind(t, 20); sfx(s, SoundEvents.FIRE_EXTINGUISH, .5f); } else scare(s, t, 11, ParticleTypes.LARGE_SMOKE); }))),

    GOATMAN("goatman", 110, 6, .30, .8f, 1.95f, 4f, 0x9c8275, 0x4a1c1c, List.of(
        a("horn_charge", 30, at(10, 12, 14, 16, 18, 20, 22, 24), 4, 13, 130, 4, (s, t, i) -> { push(s, dir(s, t).scale(.62)); for (LivingEntity e : foes(s, ahead(s, 1), 1.8)) if (s.firstHit(e)) { hit(s, e, 9, 1.4); sfx(s, SoundEvents.GOAT_RAM_IMPACT, .6f); } dust(s, 6); }),
        a("antler_toss", 22, at(10), 0, 3, 80, 3, (s, t, i) -> { hit(s, t, 6, .3); if (light(t)) { t.setDeltaMovement(t.getDeltaMovement().add(0, .85, 0)); t.hurtMarked = true; } sfx(s, SoundEvents.GOAT_SCREAMING_RAM_IMPACT, .7f); }),
        a("maul", 26, at(8, 13, 19), 0, 3, 30, 4, (s, t, i) -> { if (i < 2) for (LivingEntity e : cone(s, 3.2, 60)) hit(s, e, 4, .1); else { hit(s, t, 6, .4); sfx(s, SoundEvents.PHANTOM_BITE, .4f); } }),
        a("mimic_call", 40, at(10, 20, 30), 4, 16, 240, 2, (s, t, i) -> { if (i == 0) s.playSound(FriendlyHorror.sound(s.kind, "ambient"), 1.5f, .9f); for (LivingEntity e : foes(s, s.position(), 16)) if (e instanceof Mob m) { m.setTarget(s); m.getNavigation().moveTo(s, 1.1); weak(e, 100); } wave(s, 2 + i * 2, ParticleTypes.NOTE); }),
        a("quake_stomp", 28, at(16), 0, 4, 140, 3, (s, t, i) -> { ring(s, s.position(), 4.5, 7, .8); for (LivingEntity e : foes(s, s.position(), 4.5)) slow(e, 60, 2); dust(s, 50); sfx(s, SoundEvents.GENERIC_EXPLODE, .6f); }),
        a("turn_around", 42, at(6, 26), 1, 14, 250, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 34, 0); sfx(s, SoundEvents.VILLAGER_AMBIENT, .5f); } else { scare(s, t, 10, ParticleTypes.SOUL); toss(t, .4); } }))),

    FOG_MAN("fog_man", 90, 6, .27, .7f, 1.95f, 2.9f, 0x241a02, 0xff6a6a, List.of(
        a("long_swipe", 22, at(10), 0, 4.2, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.6, 80)) hit(s, e, 6, .5); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 2.2).add(0, 1.2, 0), 2, .4); }),
        a("fog_veil", 34, at(14, 22, 30), 0, 10, 260, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 9)) { blind(e, 80); terror(s, e, 50); if (i == 2) hit(s, e, 2, 0); } fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.position().add(0, 1, 0), 40, 3.2); if (i == 0) voice(s); }),
        a("crawl_lunge", 28, at(9, 14, 18), 3, 9, 100, 3, (s, t, i) -> { if (i == 0) leap(s, t, .18); else for (LivingEntity e : foes(s, ahead(s, 1), 2.2)) { hit(s, e, i == 1 ? 4 : 6, 0); slow(e, 50, 4); } }),
        a("devour", 36, at(12, 18, 24, 30), 0, 3, 190, 2, (s, t, i) -> { if (i == 0) grab(s, t, 1.1, 1.4); hit(s, t, i == 3 ? 5 : 3, 0); s.heal(1); fx(s, ParticleTypes.DAMAGE_INDICATOR, t.getEyePosition(), 3, .3); sfx(s, SoundEvents.PHANTOM_BITE, .5f); if (i == 3) { s.release(); t.knockback(.9, s.getX() - t.getX(), s.getZ() - t.getZ()); } }),
        a("from_behind", 30, at(9, 20), 2, 16, 150, 3, (s, t, i) -> { if (i == 0) teleport(s, behind(t, 1.6), t); else { for (LivingEntity e : foes(s, ahead(s, 1.4), 2)) hit(s, e, 9, .4); dust(s, 20); } }),
        a("out_of_the_fog", 42, at(6, 26), 1, 16, 250, 2, (s, t, i) -> { fx(s, ParticleTypes.CLOUD, t.position().add(0, 1, 0), 70, 1.6); if (i == 0) ambush(s, t, 34, 0); else scare(s, t, 10, ParticleTypes.CLOUD); }))),

    VERITY("verity", 60, 2, .34, .6f, .9f, .9f, 0xffd93b, 0x141414, List.of(
        a("bounce_tackle", 18, at(5, 9), 0, 6, 26, 4, (s, t, i) -> { if (i == 0) leap(s, t, .3); else { for (LivingEntity e : foes(s, s.position(), 1.9)) hit(s, e, 5, .7); sfx(s, SoundEvents.SLIME_ATTACK, 1.4f); } }),
        a("happy_song", 40, at(10, 18, 26, 34), 0, 9, 160, 3, (s, t, i) -> { if (i == 0) voice(s); fx(s, ParticleTypes.NOTE, s.position().add(0, 1.2, 0), 8, .8); wave(s, 2 + i * 2, ParticleTypes.NOTE); for (LivingEntity e : foes(s, s.position(), 8)) { hit(s, e, 2, .1); slow(e, 40, 1); } }),
        a("know_everything", 30, at(14), 0, 24, 300, 2, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 24)) { effect(e, MobEffects.GLOWING, 200, 0); weak(e, 160); fx(s, ParticleTypes.ENCHANT, e.getEyePosition(), 10, .5); } sfx(s, SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f); }),
        new Attack("helper_heal", 30, at(15), 0, 32, 240, 80, s -> s.ward() != null && s.ward().distanceTo(s) < 14 && s.ward().getHealth() < s.ward().getMaxHealth() * .7f, (s, t, i) -> { Player p = s.ward(); if (p == null) return; effect(p, MobEffects.REGENERATION, 100, 1); effect(p, MobEffects.DAMAGE_RESISTANCE, 100, 0); fx(s, ParticleTypes.HEART, p.getEyePosition(), 6, .5); sfx(s, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2f); }),
        a("wrong_smile", 38, at(8, 24), 0, 12, 240, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 32, 0); sfx(s, SoundEvents.NOTE_BLOCK_CHIME.value(), .5f); } else scare(s, t, 7, ParticleTypes.FLASH); }))),

    VERITY_DEMON("verity_demon", 90, 6, .33, .7f, 1.95f, 5.2f, 0x141414, 0xe08a1e, List.of(
        a("twin_slash", 20, at(7, 12), 0, 3.4, 22, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.6, 60)) hit(s, e, 6, .2); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.7).add(0, 1.3, 0), 1, 0); }),
        a("grab_throw", 35, at(10, 24), 0, 3.2, 120, 3, (s, t, i) -> { if (i == 0) { grab(s, t, .5, 2.2); hit(s, t, 3, 0); } else { boolean had = s.held() != null; s.release(); if (had) { t.setDeltaMovement(facing(s).scale(1.5).add(0, .35, 0)); t.hurtMarked = true; } hit(s, t, 7, 0); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f); } }),
        a("window_leap", 26, at(9, 15), 4, 11, 110, 3, (s, t, i) -> { if (i == 0) leap(s, t, .55); else { ring(s, s.position(), 2.8, 7, .5); sfx(s, SoundEvents.GLASS_BREAK, .6f); dust(s, 20); } }),
        a("feast", 36, at(12, 18, 24, 30), 0, 2.8, 170, 2, (s, t, i) -> { if (i == 0) grab(s, t, .9, 0); hit(s, t, 3, 0); s.heal(2); terror(s, t, 30); sfx(s, SoundEvents.GENERIC_EAT, .5f); fx(s, ParticleTypes.CRIT, t.position().add(0, .6, 0), 10, .3); if (i == 3) s.release(); }),
        a("face_to_face", 36, at(6, 20), 0, 14, 240, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 28, 0); else { scare(s, t, 11, ParticleTypes.SQUID_INK); slow(t, 60, 2); } }))),

    PARALLEL_STALKER("parallel_stalker", 85, 5, .33, .7f, 1.95f, 6.2f, 0x111111, 0xd8d8d8, List.of(
        a("far_grab", 32, at(10, 18, 24), 2, 9, 120, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 3, 0); if (light(t)) { t.setDeltaMovement(dir(t, s).scale(Math.min(1.6, s.distanceTo(t) * .24)).add(0, .25, 0)); t.hurtMarked = true; } } else if (i == 1) grab(s, t, 1.2, .8); else { s.release(); hit(s, t, 7, .4); dust(s, 14); } }),
        a("rift_scream", 34, at(12, 18, 24), 0, 9, 220, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.REVERSE_PORTAL); for (LivingEntity e : foes(s, s.position(), 9)) { terror(s, e, 60); hit(s, e, 2, .2); } }),
        a("rift_step", 30, at(5, 8, 11, 14, 17, 20), 1, 12, 130, 3, (s, t, i) -> { if (i % 2 == 0) teleport(s, around(t, 1.7, i * 60 + 90), t); else hit(s, t, 4, .05); fx(s, ParticleTypes.REVERSE_PORTAL, s.position().add(0, 1, 0), 16, .4); }),
        a("fold_crush", 30, at(18), 0, 3.6, 90, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 4, 70)) { hit(s, e, 8, 0); slow(e, 60, 3); } fx(s, ParticleTypes.CRIT, ahead(s, 1.8).add(0, 1.2, 0), 24, .4); sfx(s, SoundEvents.ANVIL_LAND, .5f); }),
        a("afterimage", 26, at(8, 11, 14, 17), 0, 3.2, 50, 4, (s, t, i) -> { hit(s, t, 3, i == 3 ? .7 : 0); Vec3 o = dir(s, t).yRot((float) (Math.PI / 2)).scale(i % 2 == 0 ? .9 : -.9); fx(s, ParticleTypes.PORTAL, s.position().add(o).add(0, 1, 0), 18, .3); }),
        a("overlap", 36, at(6, 20), 1, 16, 240, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 28, 0); else scare(s, t, 10, ParticleTypes.REVERSE_PORTAL); }))),

    KUCHISAKE("kuchisake", 75, 4, .35, .6f, 1.95f, 2.1f, 0xa0141e, 0xf0f0f0, List.of(
        a("snip", 20, at(9, 14), 0, 3, 22, 4, (s, t, i) -> { hit(s, t, 5, .1); sfx(s, SoundEvents.SHEEP_SHEAR, .7f); }),
        a("hundred_dash", 34, at(5, 8, 13, 16, 21, 24), 3, 13, 130, 3, (s, t, i) -> { if (i % 2 == 0) push(s, dir(s, t).scale(1.15)); else { for (LivingEntity e : foes(s, s.position(), 2.4)) hit(s, e, 5, .1); fx(s, ParticleTypes.SWEEP_ATTACK, s.position().add(0, 1, 0), 2, .5); } }),
        a("am_i_pretty", 50, at(10, 34), 1, 8, 260, 2, (s, t, i) -> { if (i == 0) { s.playSound(FriendlyHorror.sound(s.kind, "omen"), 1, 1.2f); for (LivingEntity e : cone(s, 9, 60)) slow(e, 30, 6); } else { voice(s); for (LivingEntity e : cone(s, 9, 60)) { terror(s, e, 90); hit(s, e, 6, .3); } fx(s, ParticleTypes.ANGRY_VILLAGER, s.getEyePosition(), 6, .5); } }),
        a("scissor_throw", 32, at(10, 13, 16, 20, 23), 3, 9, 110, 3, (s, t, i) -> { Vec3 p = ahead(s, new double[]{2, 4.5, 6.8, 4.5, 2}[i]).add(0, 1, 0); fx(s, ParticleTypes.CRIT, p, 10, .3); for (LivingEntity e : foes(s, p.add(0, -.8, 0), 1.7)) hit(s, e, 4, 0); sfx(s, SoundEvents.TRIDENT_THROW, 1.3f); }),
        a("slit_combo", 26, at(7, 12, 19), 0, 3.2, 60, 3, (s, t, i) -> { for (LivingEntity e : cone(s, 3.4, 50)) hit(s, e, i == 2 ? 6 : 4, i == 2 ? .5 : 0); fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.5).add(0, 1.2, 0), 1, 0); }),
        a("even_like_this", 40, at(8, 26), 0, 10, 250, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 34, 0); sfx(s, SoundEvents.WITCH_CELEBRATE, .7f); } else { scare(s, t, 9, ParticleTypes.CRIT); sfx(s, SoundEvents.SHEEP_SHEAR, .5f); } }))),

    TEKETEKE("teketeke", 65, 5, .38, .8f, .9f, 1.2f, 0x1e2440, 0x8c1a22, List.of(
        a("sickle_reap", 20, at(9), 0, 2.8, 24, 4, (s, t, i) -> { for (LivingEntity e : foes(s, s.position(), 2.9)) { hit(s, e, 6, .1); slow(e, 60, 2); } fx(s, ParticleTypes.SWEEP_ATTACK, ahead(s, 1.2).add(0, .4, 0), 2, .4); }),
        a("elbow_dash", 26, at(4, 8, 12, 16, 20), 3, 12, 90, 4, (s, t, i) -> { push(s, dir(s, t).scale(.85)); for (LivingEntity e : foes(s, s.position(), 1.9)) hit(s, e, 3, .15); sfx(s, SoundEvents.WOOD_HIT, 1.4f); }),
        a("latch_stab", 44, at(8, 14, 20, 26, 32, 38), 0, 4, 200, 2, (s, t, i) -> { if (i == 0) { if (light(t) && !t.isPassenger() && t.getPassengers().isEmpty()) s.startRiding(t, true); } hit(s, t, 3, 0); fx(s, ParticleTypes.CRIT, t.getEyePosition(), 6, .3); if (i == 5) s.stopRiding(); }),
        a("spin_saw", 30, at(8, 12, 16, 20, 24), 0, 3.5, 120, 3, (s, t, i) -> { push(s, dir(s, t).scale(.35)); for (LivingEntity e : foes(s, s.position(), 2.7)) hit(s, e, 3, .25); fx(s, ParticleTypes.SWEEP_ATTACK, s.position().add(0, .5, 0), 3, .9); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f); }),
        a("knock", 30, at(6, 12, 18), 3, 11, 210, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.CRIT); for (LivingEntity e : foes(s, s.position(), 11)) { terror(s, e, 50); slow(e, 60, 1); } }),
        a("floor_grab", 32, at(6, 18), 0, 12, 230, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 26, 0); dust(s, 20); } else { scare(s, t, 9, ParticleTypes.CRIT); slow(t, 80, 3); } }))),

    HACHISHAKU("hachishaku", 100, 6, .29, .7f, 1.95f, 2.7f, 0xf2f2ee, 0x2c283e, List.of(
        a("popopo", 40, at(10, 20, 30), 3, 13, 260, 2, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 12)) if (e instanceof Mob m) { m.getNavigation().moveTo(s, .8); weak(e, 100); hit(s, e, 2, 0); fx(s, ParticleTypes.NOTE, e.getEyePosition(), 2, .3); } }),
        a("cold_embrace", 44, at(12, 18, 24, 30, 36), 0, 3, 170, 3, (s, t, i) -> { if (i == 0) grab(s, t, .8, .5); hit(s, t, 4, 0); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 60)); fx(s, ParticleTypes.SNOWFLAKE, t.position().add(0, 1, 0), 14, .5); if (i == 4) s.release(); }),
        a("hat_boomerang", 34, at(10, 14, 18, 22, 26), 3, 9, 100, 3, (s, t, i) -> { Vec3 p = ahead(s, new double[]{2.2, 4.6, 6.8, 4.6, 2.2}[i]); fx(s, ParticleTypes.CLOUD, p.add(0, 1.4, 0), 6, .3); for (LivingEntity e : foes(s, p, 1.8)) hit(s, e, 4, .1); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f); }),
        a("long_slap", 22, at(10), 0, 4.2, 26, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 4.4, 75)) hit(s, e, 8, .5); sfx(s, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .7f); }),
        a("looming_stomp", 30, at(18), 0, 3.4, 90, 3, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.2), 2.4)) { hit(s, e, 8, 0); slow(e, 50, 4); } dust(s, 26); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.1f); }),
        a("window_visit", 42, at(8, 26), 0, 14, 250, 2, (s, t, i) -> { if (i == 0) { ambush(s, t, 34, 0); voice(s); } else { scare(s, t, 9, ParticleTypes.SNOWFLAKE); t.setTicksFrozen(Math.min(300, t.getTicksFrozen() + 120)); } }))),

    KUNEKUNE("kunekune", 75, 5, .34, .6f, 1.95f, 2.3f, 0xeef0f4, 0x3c404e, List.of(
        a("whip", 20, at(8, 13), 0, 4.8, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 5, 35)) hit(s, e, 5, .3); sfx(s, SoundEvents.FISHING_BOBBER_THROW, .6f); }),
        a("madness", 44, at(22), 2, 12, 300, 3, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 11)) { madness(s, e, 160); fx(s, ParticleTypes.WITCH, e.getEyePosition(), 12, .4); } }),
        a("coil_bind", 40, at(10, 18, 26, 34), 0, 3.2, 150, 3, (s, t, i) -> { if (i == 0) grab(s, t, .9, 0); hit(s, t, 3, 0); slow(t, 40, 5); weak(t, 80); if (i == 3) s.release(); }),
        a("ripple", 26, at(14), 0, 5, 120, 3, (s, t, i) -> { ring(s, s.position(), 5.5, 4, 1.2); wave(s, 3, ParticleTypes.CLOUD); wave(s, 5, ParticleTypes.CLOUD); sfx(s, SoundEvents.PUFFER_FISH_BLOW_UP, .5f); }),
        a("backbend", 26, at(15), 0, 3.4, 70, 3, (s, t, i) -> { for (LivingEntity e : foes(s, ahead(s, 1.8), 2)) hit(s, e, 8, .3); dust(s, 14); }),
        a("you_understood", 44, at(10, 30), 1, 14, 280, 2, (s, t, i) -> { if (i == 0) ambush(s, t, 36, 0); else { scare(s, t, 8, ParticleTypes.WITCH); for (LivingEntity e : foes(s, t.position(), 5)) if (e != t) madness(s, e, 100); } }))),

    // --- 独自デザイン。元になった怪物のMODが入っていれば、その姿は元MODに描いてもらう。技は ExtraMoves ---
    KNELL("knell", 120, 8, .34, .95f, 2.6f, 3.4f, 0x7a5a2c, 0x4fa08a, List.of()),
    SHOWMAN("showman", 95, 5, .33, .7f, 2.3f, 2.7f, 0x4a1c50, 0xe0b040, List.of()),
    BORROWED_VOICE("borrowed_voice", 90, 7, .32, .75f, 2.2f, 2.4f, 0x8e8c88, 0xe8782a, List.of()),
    ABADDON("abaddon", 150, 12, .33, .95f, 2.6f, 3.2f, 0x34363c, 0xa8d83a, List.of()),
    DOORWALKER("doorwalker", 130, 11, .3, .95f, 2.5f, 2.9f, 0x5e2a1c, 0xc8983c, List.of()),
    // --- 実在のホラーキャラクター(MIT / CC BY / CC BY-SA)。技は ExtraMoves、最後の式は助けに来る条件 ---
    PALE_HOUND("pale_hound", 105, 6, .34, .8f, 1.95f, 4.1f, 0xb8b0a4, 0x1a1616, h -> h.sky() && h.cold()),
    SMILER("smiler", 90, 5, .33, .8f, 1.95f, 2.7f, 0x1c1c1e, 0xf8f8f0, h -> h.dark() && h.torch()),
    HOUND("hound", 80, 5, .37, 1f, 1.2f, 1.3f, 0x6a5e34, 0x14100e, h -> h.near(9) && h.stare()),
    SKIN_STEALER("skin_stealer", 105, 7, .31, .7f, 1.95f, 2.2f, 0xa07a3c, 0xf0e8d0, h -> h.dressed()),
    PARTYGOER("partygoer", 100, 6, .33, .7f, 2.2f, 2.5f, 0xecc42a, 0xc41e22, h -> h.count() >= 5),
    FACELING("faceling", 85, 4, .32, .6f, 1.95f, 2f, 0xdebca4, 0x34384a, h -> h.village()),
    CLUMP("clump", 120, 8, .31, 1.3f, 2.1f, 2.4f, 0x8a2c2c, 0xf4f0ec, h -> h.tight()),
    CONFUSING_DWELLER("confusing_dweller", 100, 5, .34, .8f, 2.6f, 4.6f, 0x060606, 0xc01414, h -> h.night() && h.woods()),
    HOWLER("howler", 115, 6, .33, .8f, 2.6f, 5.6f, 0x0a0a0c, 0xe01010, h -> h.night() && h.count() >= 3 && !h.near(12)),
    BANSHEE("banshee", 80, 3, .33, .7f, 1.95f, 2.5f, 0x08080a, 0xe8c8cc, h -> h.hp(.35f) && h.count() >= 2),
    PEEKER("peeker", 85, 5, .3, .9f, 1.95f, 2.1f, 0x222222, 0xf0f0f0, h -> h.near().getY() - h.p().getY() >= 4),
    SCP_096("scp_096", 120, 6, .36, .7f, 2.2f, 2.5f, 0xe2dcd4, 0x5a1010, h -> h.near() instanceof net.minecraft.world.entity.monster.RangedAttackMob && !h.near(6)),
    SCP_049("scp_049", 110, 8, .28, .7f, 1.95f, 2.2f, 0x222026, 0xcec6b4, h -> h.foes().stream().filter(m -> m.getMobType() == MobType.UNDEAD).count() >= 3),
    SCP_106("scp_106", 115, 7, .27, .7f, 1.95f, 2.1f, 0x48403a, 0x0a090a, h -> h.worn()),
    SCP_939("scp_939", 110, 6, .36, 1.2f, 1.6f, 1.7f, 0x961e1e, 0xff6046, h -> h.night() && h.p().isSprinting()),

    // --- The Parallel Stalker (twixxel) の怪物たち。素材は同梱せず、元MODがある時だけ登録して借りる ---
    R_EVIL("rift_evil", new Rift("stalker_run", "stalker_run_evil", false, 99, "stalker.js_evil", h -> h.night() && h.near(6)), 95, 5, 0.33, 6.19f, 0x080808, 0xd01818, List.of(REND, BEHIND, BLOOD, HOWL, JUMPSCARE)),
    R_GOAT("rift_goat", new Rift("stalker_goat", "stalker_goat", true, 109, "stalker.js_goat", h -> h.sky() && h.count() >= 3), 110, 6, 0.33, 6.81f, 0x0c0a08, 0x9a7a50, List.of(REND, RAM, DRAG, LUNGE, JUMPSCARE)),
    R_GOAT_EVIL("rift_goat_evil", new Rift("stalker_siguiente", "stalker_goatevil_nuevo", true, 109, "stalker.js_goatevil", h -> h.hp(.5f) && h.count() >= 2), 115, 6, 0.33, 6.81f, 0x080808, 0xf4f4f4, List.of(RAM, LONG_ARM, BONE_BREAK, HOWL, JUMPSCARE)),
    R_MAEBI("rift_maebi", new Rift("stalker_maebi_sig", "stalker_goatevil_nuevo", true, 109, "stalker.js_goatevil", h -> h.hunted() >= 200 && h.p().isCrouching()), 90, 4, 0.36, 6.81f, 0xf4f4f4, 0x080808, List.of(LUNGE, BEHIND, QUESTION, REND, JUMPSCARE)),
    R_GOAT_JESTER("rift_goat_jester", new Rift("stalker_goat_jester", "stalker_goat_jester", true, 43, "stalker.js_goat_jester", h -> h.kills() >= 6), 85, 4, 0.35, 2.69f, 0x141210, 0xb09a60, List.of(DANCE, RAM, FRENZY, REND, JUMPSCARE)),
    R_JESTER("rift_jester", new Rift("stalker_jester", "stalker_jester", true, 38, "stalker.js_jester", h -> h.p().level().isRaining() && h.count() >= 2), 80, 4, 0.33, 2.38f, 0x101010, 0xc8b888, List.of(DANCE, GIANT_BITE, BEHIND, HOWL, JUMPSCARE)),
    R_QUAD("rift_quad", new Rift("stalker_quad", "stalker_quad", true, 92, "stalker.js_redlight", h -> h.count() >= 5), 100, 6, 0.34, 5.75f, 0x0a0a0a, 0xd8c8a8, List.of(LUNGE, GIANT_BITE, DRAG, HOWL, JUMPSCARE)),
    R_QUAD_RED("rift_quad_red", new Rift("stalker_quad_red", "stalker_quad_red", true, 97, "stalker.js_quad_red", h -> h.p().isOnFire() || h.near().isOnFire()), 105, 5, 0.35, 6.06f, 0x140404, 0xe01010, List.of(LUNGE, BLOOD, FRENZY, REND, JUMPSCARE)),
    R_RED_LIGHT("rift_red_light", new Rift("stalker_redlight", "stalker_redlight", true, 50, "stalker.js_redlight", h -> h.near(9) && h.p().getDeltaMovement().horizontalDistanceSqr() < 1e-4), 90, 5, 0.32, 3.12f, 0x0c0c0c, 0xff3020, List.of(RED_LIGHT, REND, LUNGE, HOWL, JUMPSCARE)),
    R_SPOTTED("rift_spotted", new Rift("stalker_spotted", "stalker_spotted", true, 62, "stalker.js_spotted", h -> h.near(12) && Moves.dir(h.p(), h.near()).dot(Moves.facing(h.p())) < -.3), 95, 5, 0.34, 3.88f, 0x0c0c0c, 0xe0c8a0, List.of(BONE_BREAK, GIANT_BITE, LUNGE, REND, JUMPSCARE)),
    R_JUST_RUN("rift_just_run", new Rift("stalker_solocorre", "stalker_solocorre", false, 71, "stalker.solocorre_grito", h -> h.p().isSprinting() && h.near(10)), 80, 4, 0.39, 4.44f, 0x101010, 0xf0dcb8, List.of(FRENZY, LUNGE, REND, HOWL, JUMPSCARE)),
    R_SCREAMER("rift_screamer", new Rift("stalker_screamer", "stalker_screamer", true, 78, "stalker.js_screamer", h -> h.near(3)), 100, 5, 0.32, 4.88f, 0x1c1a08, 0xb89a20, List.of(HOWL, BONE_BREAK, REND, LONG_ARM, JUMPSCARE)),
    R_HELLO("rift_hello", new Rift("stalker_hello", "stalker_hello", true, 107, "stalker.js_hello", h -> h.p().getMainHandItem().isEmpty() && h.count() >= 2), 110, 6, 0.31, 6.69f, 0x0a0a0a, 0xe8e8e8, List.of(GREET, LONG_ARM, REND, DROP, JUMPSCARE)),
    R_SHY_GUY("rift_shy_guy", new Rift("stalker_smiler", "stalker_smiler", true, 29, "stalker.js_smiler", h -> h.near(8) && Moves.dir(h.p(), h.near()).dot(Moves.facing(h.p())) > .97), 90, 5, 0.38, 1.81f, 0x0c0c0c, 0xffffff, List.of(FRENZY, GIANT_BITE, DRAG, HOWL, JUMPSCARE)),
    R_UNKNOWN("rift_unknown", new Rift("stalker_unknown", "stalker_unknown", true, 35, "stalker.js_unknown", h -> h.p().getY() < 0), 85, 5, 0.33, 2.19f, 0x101010, 0xa8a8a8, List.of(BLINK, BEHIND, REND, HOWL, JUMPSCARE)),
    R_ANXIETY("rift_anxiety", new Rift("stalker_ansiedad", "stalker_ansiedad", false, 72, "stalker.js_ansiedad", h -> h.hp(.4f) && h.p().getFoodData().getFoodLevel() <= 8), 100, 5, 0.33, 4.5f, 0x600808, 0x100000, List.of(BLOOD, QUESTION, REND, HOWL, JUMPSCARE)),
    R_OUR_FUN("rift_our_fun", new Rift("stalker_diversion", "stalker_diversion", true, 192, "stalker.diversion_voz_en", h -> h.types() >= 3), 105, 4, 0.31, 12.0f, 0xf0f0ea, 0x801010, List.of(LONG_ARM, BONE_BREAK, DANCE, DROP, JUMPSCARE)),
    R_TORTURA("rift_tortura", new Rift("stalker_tortura", "stalker_tortura", false, 64, "stalker.js_tortura", h -> h.p().hasEffect(MobEffects.POISON) || h.p().hasEffect(MobEffects.WITHER)), 95, 6, 0.32, 4.0f, 0x0a0a0a, 0xf0f0f0, List.of(BONE_BREAK, SURGERY, REND, BEHIND, JUMPSCARE)),
    R_LIKE_LIFE("rift_like_life", new Rift("stalker_vida", "stalker_vida", false, 56, "stalker.js_vida", h -> h.night() && h.hp(.45f)), 95, 4, 0.33, 3.5f, 0x060606, 0x3a3a3a, List.of(QUESTION, REND, SHROUD, HOWL, JUMPSCARE)),
    R_LIGHT("rift_light", new Rift("stalker_luz", "stalker_luz", false, 32, "stalker.js_luz", h -> h.p().level().getMaxLocalRawBrightness(h.p().blockPosition()) <= 2), 80, 4, 0.32, 2.0f, 0x241c40, 0xb8e0f0, List.of(FLASH, GAZE, SHROUD, BLINK, JUMPSCARE)),
    R_WATCHER("rift_watcher", new Rift("stalker_watcher", "stalker_watcher", false, 56, "stalker.watcher", h -> h.near().distanceTo(h.p()) > 18), 90, 5, 0.32, 3.5f, 0x0a0a0a, 0xf0c8b8, List.of(GAZE, LONG_ARM, BEHIND, REND, JUMPSCARE)),
    R_LUSTER("rift_luster", new Rift("stalker_lc", "stalker_lc", false, 98, "stalker.lc_voz_en", h -> h.night() && h.p().level().getMaxLocalRawBrightness(h.p().blockPosition()) >= 10), 105, 6, 0.35, 2.91f, 0x181818, 0xe0c890, List.of(FLASH, REND, GIANT_BITE, LUNGE, JUMPSCARE)),
    R_HORNS("rift_horns", new Rift("stalker_cuernos", "stalker_cuernos", false, 104, "stalker.cu_voz_en", h -> h.near() instanceof Raider), 110, 7, 0.34, 2.85f, 0x080808, 0x404040, List.of(RAM, REND, HOWL, DROP, JUMPSCARE)),
    R_CLIMBER("rift_climber", new Rift("stalker_trepador", "stalker_trepador", false, 49, "stalker.js_goat", h -> h.near() instanceof Spider || h.p().onClimbable()), 85, 4, 0.36, 3.06f, 0x0a0a0a, 0x887058, List.of(DROP, LONG_ARM, REND, LUNGE, JUMPSCARE)),
    R_GOAT_BAD("rift_goat_bad", new Rift("stalker_craneo", "stalker_craneo", false, 102, "stalker.js_goat", h -> h.near().getMobType() == MobType.UNDEAD && h.count() >= 4), 115, 7, 0.33, 2.8f, 0x101010, 0xe8e0d0, List.of(RAM, BONE_BREAK, REND, QUESTION, JUMPSCARE)),
    R_REAL_2("rift_real_2", new Rift("stalker_goat_real2", "stalker_goat_ventana2", false, 105, "stalker.goat_v2_hey", h -> h.p().getY() > 110), 100, 5, 0.33, 6.56f, 0x0c0a0a, 0xa06838, List.of(GREET, DROP, REND, DRAG, JUMPSCARE)),
    R_BOILED_CASE("rift_boiled_case", new Rift("stalker_observer", "stalker_observer", false, 115, "stalker.js_observer", h -> h.p().isInWaterOrRain() && !h.p().level().isDay()), 100, 5, 0.31, 7.19f, 0x0a0808, 0x7a2018, List.of(BOIL, GAZE, LONG_ARM, HOWL, JUMPSCARE)),
    R_BOILED("rift_boiled", new Rift("boiled", "boiled", false, 45, "stalker.boiled_aparece", h -> h.p().level().dimensionType().ultraWarm() || h.p().isInLava()), 110, 6, 0.31, 2.81f, 0x0c0808, 0xb03020, List.of(BOIL, SHROUD, LONG_ARM, GAZE, JUMPSCARE)),
    R_CREATOR("rift_creator", new Rift("creador", "creador", false, 30, "stalker.js_hello", h -> h.near().getMaxHealth() >= 100), 90, 5, 0.33, 1.88f, 0xffffff, 0xe0e0e0, List.of(REWRITE, BLINK, FLASH, REND, JUMPSCARE)),
    R_DOCTOR("rift_doctor", new Rift("doctor_nowhere", "doctor_nowhere", false, 68, "stalker.doctor_espera", h -> h.p().getActiveEffects().stream().anyMatch(e -> !e.getEffect().isBeneficial())), 95, 5, 0.33, 4.25f, 0x0c0c0c, 0xc04848, List.of(SURGERY, BEHIND, LONG_ARM, SHROUD, JUMPSCARE)),
    R_BLOOD("rift_blood", new Rift("criatura_sangre", "criatura_sangre", false, 99, "stalker.sangre_aparece", h -> h.p().hurtTime > 0 && h.hp(.6f)), 110, 6, 0.33, 6.19f, 0x080404, 0xc01010, List.of(BLOOD, REND, FRENZY, HOWL, JUMPSCARE)),
    R_YELLOW("rift_yellow", new Rift("criatura_amarilla", "criatura_amarilla", false, 99, "stalker.amarilla_aparece", h -> !h.night() && h.count() >= 2), 100, 5, 0.33, 6.19f, 0x080808, 0xf0a010, List.of(SWARM, LONG_ARM, DROP, REND, JUMPSCARE)),
    R_LOCUST("rift_locust", new Rift("the_locust", "the_locust", false, 102, "stalker.locust_chase", h -> h.count() >= 7), 115, 6, 0.32, 6.38f, 0x1c1612, 0x6a5444, List.of(SWARM, REND, BONE_BREAK, HOWL, JUMPSCARE)),
    R_STAR_EYE("rift_star_eye", new Rift("estrella_ojo", "estrella_ojo_mira", false, 58, "stalker.estrella_voz_en", h -> h.night() && h.sky() && !h.p().level().isRaining()), 95, 4, 0.30, 3.62f, 0x14120e, 0xf0f060, List.of(GAZE, FLASH, SHROUD, REWRITE, JUMPSCARE)),
    R_BLINDFOLDED("rift_blindfolded", new Rift("twixxel.vendado", "vendado/vendado", false, 46, "stalker.vendado_huesos", h -> h.p().hasEffect(MobEffects.BLINDNESS) || h.p().hasEffect(MobEffects.DARKNESS) || h.near().isInvisible()), 90, 5, 0.34, 2.88f, 0x0c0c0c, 0xe8e0d8, List.of(BLINK, BEHIND, REND, QUESTION, JUMPSCARE)),
    R_WRAPPED("rift_wrapped", new Rift("stalker_envuelto", "stalker_envuelto_ojos", false, 43, "stalker.js_luz_respira", h -> h.p().isFreezing() || h.p().level().getBiome(h.p().blockPosition()).value().coldEnoughToSnow(h.p().blockPosition())), 95, 6, 0.30, 2.69f, 0x060606, 0x282828, List.of(SHROUD, GAZE, DROP, HOWL, JUMPSCARE)),
    R_BOY_BATH("rift_boy_bath", new Rift("stalker_boybath2", "stalker_boybath2", false, 55, "stalker.boybath_grito", h -> h.p().isInWater()), 85, 6, 0.33, 3.44f, 0xe8e8e0, 0x303030, List.of(DRAG, BONE_BREAK, GREET, REND, JUMPSCARE)),
    R_PEEKER("rift_peeker", new Rift("stalker_peeker", "stalker_peeker", false, 43, "stalker.peeker_scream", h -> h.hiding() >= 40), 85, 4, 0.34, 2.69f, 0x0a0a0a, 0x9a9080, List.of(BEHIND, LONG_ARM, GIANT_BITE, REND, JUMPSCARE)),
    R_OBSERVED("rift_observed", new Rift("stalker_observado", "stalker_observado", false, 99, "stalker.js_run", h -> h.hunted() >= 240), 100, 5, 0.32, 6.19f, 0x0a0a0a, 0x883018, List.of(GAZE, REND, DRAG, BEHIND, JUMPSCARE)),
    R_CRACK("rift_crack", new Rift("stalker_crack1", "stalker_crack1", false, 24, "stalker.js_crack1", h -> !h.sky() && h.p().getY() < h.p().level().getSeaLevel() && h.count() >= 2), 75, 8, 0.33, 1.5f, 0x181818, 0x888888, List.of(GIANT_BITE, GAZE, BLINK, HOWL, JUMPSCARE)),
    R_GRIN("rift_grin", new Rift("stalker_crack2", "stalker_crack2", false, 24, "stalker.js_crack2", h -> !h.sky() && h.p().getY() >= h.p().level().getSeaLevel()), 75, 8, 0.34, 1.5f, 0x101010, 0xf8f8f8, List.of(GIANT_BITE, FRENZY, DANCE, BEHIND, JUMPSCARE)),

    // --- 統合版アドオン Stalker Virus Nopah の30種。素材は同梱せず、プレイヤーが置いた .mcaddon から読む ({@link Addon})。技は VirusMoves ---
    V_NARRATOR("virus_narrator", new Rift("esc_narrador", "narrador", 80, 1, "esc.voz_here", "esc.voz_peek", h -> h.hiding() >= 200), 100, 6, .33, 0x2a2224, 0x7a3a3a),
    V_CHASER("virus_chaser", new Rift("esc_perseguidor", "perseguidor", 80, 1, "esc.voz_closer", "esc.voz_here", h -> h.p().isSprinting() && h.near(9)), 130, 10, .32, 0x1e1a1c, 0xc8b8b8),
    V_DOOR("virus_door", new Rift("esc_door_stalker", "door_stalker", 41.6f, 1.92f, "esc.comeoutside", "esc.knock", h -> h.door() && h.count() >= 2), 95, 6, .33, 0x2a2224, 0x6a4a2a),
    V_CORNER("virus_corner", new Rift("esc_corner_watcher", "corner_watcher", 27.2f, 2.94f, "esc.voz_see_you", "esc.voz_hi", h -> h.tight() && h.unseen()), 90, 8, .31, 0x241e20, 0x9a5a5a),
    V_WINDOW("virus_window", new Rift("esc_ws5", "white", 36.5f, 2.17f, "esc.voz_ws_laugh", "esc.knock", h -> h.window() && h.night()), 115, 8, .34, 0x26262c, 0xb8a040),
    V_BEHIND("virus_behind", new Rift("esc_virus_stalker", "virus_stalker", 80, 1, "esc.voz_watching", "esc.voz_here", h -> !h.sky() && h.unseen() && h.dark()), 120, 7, .36, 0x20202a, 0xd8c49a),
    V_NOPAH("virus_nopah", new Rift("esc_nv1", "nv1", 80, 1, "esc.voz_nv_final", "esc.voz_nv_stop", h -> h.hp(.35f) && h.count() >= 3), 160, 9, .34, 0x1a1a20, 0xc02a48),
    V_HORNED("virus_horned", new Rift("horned", "horned", 57.7f, 1.39f, "tm.groan", "dd.ambient", h -> h.count() == 1 && h.near().getMaxHealth() > 30), 115, 6, .34, 0x26262c, 0x7a6440),
    V_WHITE("virus_white", new Rift("white", "white", 36.5f, 2.17f, "rm.scream", "tm.groan", h -> h.cold() && h.count() >= 2), 135, 9, .35, 0x1c1c22, 0xf0f0e8),
    V_TORMENTOR("virus_tormentor", new Rift("stalker", "stalker", 60.5f, 1.32f, "dd.scare", "tm.groan", h -> h.count() >= 4 && h.types() >= 3), 130, 7, .35, 0x22222a, 0x8a7048),
    V_DARKNESS("virus_darkness", new Rift("demon", "demon", 55.1f, 1.47f, "dd.scare", "dd.ambient", h -> h.dark() && h.hiding() >= 100), 125, 7, .33, 0x121216, 0xe0d8cc),
    V_HEADLESS("virus_headless", new Rift("tm_stalker", "tm_stalker", 77.5f, 1.04f, "tm.groan", "dd.ambient", h -> h.near() instanceof net.minecraft.world.entity.monster.AbstractSkeleton && h.sky()), 85, 4, .34, 0x2a2a2e, 0xe8e8ec),
    V_SKULL("virus_skull", new Rift("tm_bird", "tm_bird", 52.3f, 1, "dd.scare", "tm.groan", h -> h.near().getY() > h.p().getY() + 2.5), 110, 9, .33, 0x1e1e24, 0xe2cfa0),
    V_RUNNER("virus_runner", new Rift("tm_demon", "tm_demon", 74.5f, 1.06f, "tm.groan", "dd.ambient", h -> h.near(3) && h.hp(.6f)), 120, 7, .37, 0x18181c, 0xd0c8bc),
    V_RED_MASK("virus_red_mask", new Rift("rm_mask", "rm_mask", 51.6f, 1.56f, "rm.scream", "rm.laugh", h -> h.dressed() && h.night()), 105, 5, .35, 0x1c1416, 0xe01828),
    V_PROTEST_GRAY("virus_protest_gray", new Rift("pr_gray", "pr_gray", 24, 1, "pr.bite", "pr.bite", h -> !h.night() && h.sky() && h.count() >= 3), 36, 2, .36, 0x2a2a30, 0xe08010),
    V_PROTEST_SKULL("virus_protest_skull", new Rift("pr_skull", "pr_skull", 24, 1, "pr.bite", "pr.bite", h -> h.foes().stream().anyMatch(m -> m.isBaby() || m.isPassenger())), 36, 2, .38, 0x2a2a30, 0xe8d0a0),
    V_PROTEST_HORN("virus_protest_horn", new Rift("pr_horn", "pr_horn", 20, 1, "pr.bite", "pr.bite", h -> h.p().getFoodData().getFoodLevel() <= 8), 40, 3, .37, 0x2a2a30, 0x8a7a28),
    V_DEVOURER("virus_devourer", new Rift("dv_devourer", "dv_devourer", 59.9f, 1.47f, "dd.scare", "tm.groan", h -> h.kills() >= 3), 150, 9, .32, 0x16161a, 0xb8b4ac),
    V_YELLING("virus_yelling", new Rift("sv_stalker", "sv_stalker_calm", 73.6f, 1.09f, "rm.scream", "tm.groan", h -> h.p().hurtTime > 0 && h.count() >= 2), 115, 6, .34, 0x1a1a1c, 0xb8a838),
    V_GREAT_HORNED("virus_great_horned", new Rift("sv_horned", "stalker", 105.6f, 1, "tm.groan", "dd.ambient", h -> h.open() && h.count() >= 4), 180, 11, .31, 0x202028, 0x9a7c50),
    V_POOR("virus_poor", new Rift("sv_poor", "sv_poor", 56, 1, "tm.groan", "esc.voz_watching", h -> h.alone() && h.unseen()), 95, 6, .33, 0x0c0c0e, 0x8a6848),
    V_ORIGINAL("virus_original", new Rift("sv_original", "sv_original", 64, 1, "tm.groan", "esc.voz_hello", h -> h.p().getActiveEffects().stream().anyMatch(e -> !e.getEffect().isBeneficial())), 110, 6, .33, 0x0a0a0c, 0xd8d4bc),
    V_LUSTER("virus_luster", new Rift("sv_luster", "sv_luster", 58, 1, "rm.scream", "esc.voz_hi", h -> h.hp(.3f) && h.alone()), 80, 3, .37, 0x18181a, 0xe0a8a0),
    V_COMBINED("virus_combined", new Rift("sv_deformed", "sv_deformed", 56, 1, "rm.laugh", "tm.groan", h -> h.count() == 3 && h.types() == 1), 140, 9, .29, 0x101014, 0xd81828),
    V_CAVE("virus_cave", new Rift("sv_cave", "sv_cave", 50, 1, "dd.scare", "esc.voz_watching", h -> !h.sky() && h.count() >= 3), 135, 8, .35, 0x0e0e12, 0xf0f0f0),
    V_WOUNDED("virus_wounded", new Rift("sv_yelling_new", "sv_yelling_new", 72, 1, "rm.scream", "tm.groan", h -> h.worn() && h.hp(.6f)), 85, 4, .35, 0x181410, 0xa02020),
    V_FINAL("virus_final", new Rift("sv_final", "sv_final", 96, 1, "esc.voz_nv_final", "esc.voz_nv_stop", h -> h.count() >= 8 || h.count() >= 3 && h.p().level().isThundering()), 220, 13, .27, 0x08080a, 0xd8d8e0),
    V_TALL_ONE("virus_tall_one", new Rift("skeleton", "skeleton", 19.2f, 1, "tm.groan", "esc.voz_hi", h -> h.near().getBbHeight() < 1), 40, 2, .38, 0x222226, 0xc8b040),
    V_BIRD("virus_bird", new Rift("bird", "bird", 8, 1, "pr.bite", "pr.bite", h -> h.near(8) && !h.p().level().getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, h.p().getBoundingBox().inflate(12, 4, 12)).isEmpty()), 24, 1, .4, 0x2a2a34, 0xa89838),

    // --- Crawling Dread の4体。元MODがあれば姿も動きも元MODのもの、無ければ独自デザイン ---
    HAULER("hauler", 140, 12, .29, 1.5f, 2.4f, 5.2f, 0x3a4a46, 0x84683a, h -> h.night() && h.sky() && h.hunted() >= 100 && h.count() >= 2),
    PICKETT("pickett", 125, 8, .33, 1.2f, 2.2f, 4.4f, 0x8e2822, 0xdece9e, h -> !h.sky() && h.p().getY() < h.p().level().getSeaLevel() && h.near(10) && h.unseen()),
    TANGLE("tangle", 95, 5, .35, .9f, 2.2f, 3, 0x141416, 0x801a18, h -> h.near(14) && h.window()),
    TRUE_FORM("true_form", 200, 14, .26, 1.6f, 3f, 17, 0x4a423c, 0x96541e, h -> h.open() && (h.count() >= 7 || h.near().getMaxHealth() >= 80)),

    // --- The Midnight Lurker(MIT)の3体。元の姿のまま ---
    MIDNIGHT_LURKER("midnight_lurker", 105, 5, .34, .7f, 2.4f, 2.6f, 0x1c1c1c, 0xb8b8b8, h -> h.midnight()),
    OMINEYE("omineye", 150, 10, .27, 1.3f, 2.6f, 3, 0x2a2a2a, 0xe8e8e8, h -> h.seen() >= 4),
    OBFUSCATED("obfuscated", 85, 4, .35, .6f, 2.4f, 2.9f, 0x1a1a1e, 0x5a2a7a, h -> h.p().isCrouching() && h.near(8)),
    // --- The Deep Void(MIT)の8体。元の姿のまま ---
    VOID_STALKER("void_stalker", 120, 6, .36, .8f, 2.6f, 3.7f, 0x0c0c0e, 0xf0f0f0, h -> !h.sky() && h.p().level().getMaxLocalRawBrightness(h.p().blockPosition()) <= 2 && h.near(16)),
    SOUL_WEAVER("soul_weaver", 130, 8, .31, 1.3f, 2.2f, 5.2f, 0x101012, 0xb02418, h -> h.foes().stream().filter(m -> m instanceof net.minecraft.world.entity.monster.AbstractSkeleton).count() >= 2),
    MASKED_HUNTER("masked_hunter", 115, 7, .36, 1, 2.3f, 4.1f, 0x141414, 0x8a8a70, h -> h.near(12) && h.camp()),
    FALSE_HYDRA("false_hydra", 150, 8, .22, 2.4f, 3.4f, 8.8f, 0x8c94a4, 0x8a1414, h -> h.sky() && h.village() && h.count() >= 3),
    MANIAC("maniac", 95, 6, .3, .6f, 1.95f, 2.9f, 0x201c1a, 0xd89a30, h -> h.p().getMainHandItem().isEmpty() && h.count() >= 2),
    DEATH_MAW("death_maw", 110, 9, .33, 1.4f, 1.4f, 3.6f, 0x141416, 0x8c8c94, h -> h.near(10) && h.sand()),
    HOLLOWED("hollowed", 100, 3, .28, .9f, 2.6f, 7, 0x3c3a30, 0x6e6a54, h -> h.bog() && h.count() >= 2),
    FORSAKEN("forsaken", 90, 5, .36, .9f, 1.9f, 3.4f, 0x3a3630, 0xd8d0b8, h -> h.hp(.5f) && h.alone()),
    // --- Creatures of Petrichor(MIT)の Shade ---
    WOOD_SHADE("wood_shade", 100, 6, .33, .8f, 2.6f, 3, 0x3e2c20, 0xf0a020, h -> !h.night() && h.woods() && h.count() >= 2);

    public final String id;
    public final int hp, armor, egg1, egg2;
    public final double speed;
    /** width/height は当たり判定、tall は見た目の高さ(天井が低いと這う)。判定は戸口を通れる大きさに留める。 */
    public final float width, height, tall;
    public final List<Attack> attacks;
    /** 元MODから借りる怪物だけが持つ情報。 */
    public final Rift rift;
    /** 助けに来る条件。条件を Events が直接見る種類は null。 */
    public final Predicate<Hunt> call;
    /** pack=素材の持ち主, geo/tex=その中の素材名, side=横向きの板で出来ている, px=素材の高さ, zoom=元の描画倍率, voice=叫び声, omen=現れる前触れの音, call=助けに来る条件。 */
    public record Rift(String pack, String geo, String tex, boolean side, float px, float zoom, String voice, String omen, Predicate<Hunt> call) {
        Rift(String geo, String tex, boolean side, int px, String voice, Predicate<Hunt> call) { this("twixxel", geo, tex, side, px, 1, voice, "stalker.js_crack1", call); }
        Rift(String geo, String tex, float px, float zoom, String voice, String omen, Predicate<Hunt> call) { this(Addon.NS, geo, tex, false, px, zoom, voice, omen, call); }
        /** 平たい板で出来た The Parallel Stalker の怪物。アドオンの方は立体。 */
        boolean flat() { return !pack.equals(Addon.NS); }
        boolean here() { return flat() ? ModList.get().isLoaded(pack) : Addon.present(); }
    }
    /** その形を使う種類がいるか。姿の変わる2種は、変わる先も含む。 */
    static boolean borrows(String geo) { return geo.matches("esc_nv[1-6]|esc_ws1") || Arrays.stream(values()).anyMatch(k -> k.rift != null && k.rift.geo().equals(geo)); }
    /** プレイヤーが敵に狙われている状況。near は一番近い敵。 */
    public record Hunt(Player p, List<Mob> foes, Mob near, int hunted, int hiding, boolean sky) {
        int count() { return foes.size(); }
        int types() { return (int) foes.stream().map(Mob::getType).distinct().count(); }
        int kills() { var d = p.getPersistentData(); return p.level().getGameTime() - d.getLong("fh_kill_at") < 200 ? d.getInt("fh_kills") : 0; }
        boolean near(double d) { return near.distanceTo(p) < d; }
        boolean hp(float ratio) { return p.getHealth() < p.getMaxHealth() * ratio; }
        boolean night() { return !p.level().isDay(); }
        /** 一番近い敵が背後から忍び寄っている。 */
        boolean unseen() { return p.getViewVector(1).dot(near.position().subtract(p.position()).normalize()) < -.3; }
        /** 一番近い敵が扉のそばまで来ている。 */
        boolean door() { return BlockPos.betweenClosedStream(near.blockPosition().offset(-2, -1, -2), near.blockPosition().offset(2, 1, 2)).anyMatch(b -> p.level().getBlockState(b).getBlock() instanceof DoorBlock); }
        boolean cold() { return p.getTicksFrozen() > 0 || p.level().getBiome(p.blockPosition()).value().coldEnoughToSnow(p.blockPosition()); }
        boolean dark() { return p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7; }
        /** 松明やランタンなど、光るブロックを手に持っている。 */
        boolean torch() { return p.isHolding(i -> i.getItem() instanceof net.minecraft.world.item.BlockItem b && b.getBlock().defaultBlockState().getLightEmission() > 0); }
        /** 一番近い敵と、真正面から目が合っている。 */
        boolean stare() { return p.getViewVector(1).dot(near.getEyePosition().subtract(p.getEyePosition()).normalize()) > .96 && p.hasLineOfSight(near); }
        /** 何かを着込んだ敵がいる。 */
        boolean dressed() { return foes.stream().anyMatch(m -> java.util.stream.StreamSupport.stream(m.getArmorSlots().spliterator(), false).anyMatch(i -> !i.isEmpty())); }
        boolean village() { return !p.level().getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class, p.getBoundingBox().inflate(24, 8, 24)).isEmpty(); }
        /** 目の高さの周囲8マスのうち、半分以上が壁。 */
        boolean tight() { BlockPos e = BlockPos.containing(p.getEyePosition()); return BlockPos.betweenClosedStream(e.offset(-1, 0, -1), e.offset(1, 0, 1)).filter(b -> p.level().getBlockState(b).isSolidRender(p.level(), b)).count() >= 4; }
        boolean woods() { return p.level().getBiome(p.blockPosition()).is(net.minecraft.tags.BiomeTags.IS_FOREST); }
        /** 壊れかけの防具を着ている。 */
        boolean worn() { for (var i : p.getArmorSlots()) if (i.isDamageableItem() && i.getDamageValue() > i.getMaxDamage() * .7) return true; return false; }
        /** 近くに窓がある。 */
        boolean window() { BlockPos e = BlockPos.containing(p.getEyePosition()); return BlockPos.betweenClosedStream(e.offset(-5, -1, -5), e.offset(5, 2, 5)).anyMatch(b -> p.level().getBlockState(b).is(net.minecraftforge.common.Tags.Blocks.GLASS) || p.level().getBlockState(b).is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES)); }
        /** 真夜中の前後。 */
        boolean midnight() { long t = p.level().getDayTime() % 24000; return t >= 17000 && t <= 19000; }
        /** プレイヤーが丸見えになっている敵の数。 */
        long seen() { return foes.stream().filter(m -> m.getSensing().hasLineOfSight(p)).count(); }
        /** 近くに焚き火か寝床がある。 */
        boolean camp() { return BlockPos.betweenClosedStream(p.blockPosition().offset(-6, -1, -6), p.blockPosition().offset(6, 2, 6)).anyMatch(b -> { var s = p.level().getBlockState(b); return s.is(net.minecraft.tags.BlockTags.CAMPFIRES) || s.is(net.minecraft.tags.BlockTags.BEDS); }); }
        /** 砂の上に立っている。 */
        boolean sand() { return p.level().getBlockState(p.getOnPos()).is(net.minecraft.tags.BlockTags.SAND); }
        /** 沼かジャングル。 */
        boolean bog() { var b = p.level().getBiome(p.blockPosition()); return b.is(net.minecraftforge.common.Tags.Biomes.IS_SWAMP) || b.is(net.minecraft.tags.BiomeTags.IS_JUNGLE); }
        /** 助けてくれる者が、近くに誰も居ない。 */
        boolean alone() { return p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(24, 8, 24), e -> e != p && e.isAlive() && (e instanceof Player o && !o.isSpectator() || e instanceof HorrorAlly || e instanceof net.minecraft.world.entity.npc.AbstractVillager || e instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerUUID() != null)).isEmpty(); }
        /** 周りに背の高い物が無い、開けた地上。 */
        boolean open() { return sky && roomy(p); }
        boolean abyss() { return p.level().dimension() == Level.NETHER || !sky && p.getY() < 0; } // 平坦な世界は地表も y<0 なので、空が見えるかも見る
    }

    Kind(String id, int hp, int armor, double speed, float width, float height, float tall, int egg1, int egg2, List<Attack> attacks) { this(id, null, null, hp, armor, speed, width, height, tall, egg1, egg2, attacks); }
    Kind(String id, int hp, int armor, double speed, float width, float height, float tall, int egg1, int egg2, Predicate<Hunt> call) { this(id, null, call, hp, armor, speed, width, height, tall, egg1, egg2, List.of()); }
    Kind(String id, Rift rift, int hp, int armor, double speed, float tall, int egg1, int egg2, List<Attack> attacks) { this(id, rift, rift.call(), hp, armor, speed, .7f, 1.95f, tall, egg1, egg2, attacks); }
    /** アドオンから借りる種類。背丈は元の描画と同じで、小さい者は当たり判定も小さい。 */
    Kind(String id, Rift rift, int hp, int armor, double speed, int egg1, int egg2) { this(id, rift, rift.call(), hp, armor, speed, rift.px() < 10 ? .5f : .7f, Math.min(1.95f, Math.max(.7f, rift.px() * rift.zoom() / 16)), rift.px() * rift.zoom() / 16, egg1, egg2, List.of()); }
    Kind(String id, Rift rift, Predicate<Hunt> call, int hp, int armor, double speed, float width, float height, float tall, int egg1, int egg2, List<Attack> attacks) {
        this.rift = rift; this.call = call; this.id = id; this.hp = hp; this.armor = armor; this.speed = speed; this.width = width; this.height = height; this.tall = tall; this.egg1 = egg1; this.egg2 = egg2; this.attacks = ExtraMoves.join(attacks, id);
    }
    private static Attack a(String id, int len, int[] hits, double min, double max, int cd, int weight, Attack.Act act) { return new Attack(id, len, hits, min, max, cd, weight, s -> true, act); }

    AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.ARMOR, armor).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, .4);
    }
    /** 元と同じ大きさにする倍率。元MODの描画倍率と、設定に書かれた身長(ジャイアント・アレックス12ブロック、八尺様の八尺、SCP-049の1.9m)から決めた。借りる怪物は tall がそのまま元の高さ。 */
    public float grow() { return switch (this) { case CAVE_DWELLER, PALE_HOUND -> 1.3f; case GOATMAN, HOWLER, VERITY_DEMON -> 1.5f; case BANSHEE -> 1.2f; case GIANT_ALEX -> 2.36f; case HAULER -> 1.83f; case PICKETT -> 1.16f; case TANGLE -> 1.3f; case TRUE_FORM -> 1.26f; case PARALLEL_STALKER, FALSE_HYDRA -> 2; case HACHISHAKU -> .86f; case SCP_049 -> .93f; case VERITY -> .87f; case MIDNIGHT_LURKER, OBFUSCATED -> .975f; default -> 1; }; }
    /** 素材を実行時に借りる元MOD。無ければ null。 */
    public String donor() { return rift != null ? rift.pack() : switch (this) { case VERITY, VERITY_DEMON -> "verity"; case PARALLEL_STALKER -> "twixxel"; default -> null; }; }
    /** 姿を元MODに描いてもらう種類の、元の生き物の登録名。 */
    private String originalId() { return switch (this) {
        case KNELL -> "long_horse:long_horse"; case DOORWALKER -> "the_knocker:knocker"; case BORROWED_VOICE -> ".*mimicer.*";
        case SHOWMAN -> ".*(hatted_?guest|cat_?in_?the_?hat).*"; case HAULER -> "animhorror:hauler"; case PICKETT -> "animhorror:pickett"; case TANGLE -> "animhorror:silverback"; case TRUE_FORM -> "animhorror:true_form"; case ABADDON -> "[^:]*apollyon[^:]*:.*(damned|fallen|infector|apollyon).*"; default -> null; }; }
    /** 元MODの骨組みに状態を渡せば、技まで元の動きで見せられる種類(Crawling Dread)。 */
    public boolean puppet() { return originalId() != null && originalId().startsWith("animhorror:"); }
    /** Crawling Dread が入っている時に鳴らす、その怪物自身の声。無ければ null。順は ambient, omen, attack, hurt, death, vanish。 */
    String cry(String e) {
        if (!puppet() || original() == null) return null;
        String[] s = (switch (this) { case HAULER -> "idle distant screech hurt death hiss_big"; case PICKETT -> "cave_oink cave_oink oink_yes hurt death rattle"; case TANGLE -> "chatter tangle_howl tangle_howl tangle_squeak glitch tangle_scrape"; default -> "tf_servo tf_roar tf_roar hurt death tf_step"; }).split(" ");
        return "greeter." + s[List.of("ambient", "omen", "attack", "hurt", "death", "vanish").indexOf(e)];
    }
    /** 頭上に屋根が無い(木の葉は数えない)。 */
    static boolean outdoors(Player p) { return p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) <= p.getEyeY(); }
    /** 山のような体が立てる場所か。半径6マスの8方向とも、頭上が開けている。 */
    static boolean roomy(Player p) {
        if (!outdoors(p)) return false;
        for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; if (p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.getX() + Math.cos(a) * 6), (int) Math.floor(p.getZ() + Math.sin(a) * 6)) > p.getY() + 3) return false; }
        return true;
    }
    private Optional<EntityType<?>> original;
    /** 元の生き物の種類。元MODが無い、または当てはまるものが無ければ null。 */
    // ponytail: 登録名の文字で探す。Mimicer/Hatted Guest/Apollyon は実物の登録名を未確認なので、違っていたら originalId に足す
    public EntityType<?> original() {
        if (original == null) { String id = originalId(); original = id == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.entrySet().stream().filter(e -> e.getKey().location().toString().matches(id) && DefaultAttributes.hasSupplier(e.getValue()))
                .min(Comparator.comparing(e -> { String s = e.getKey().location().getPath(); return (s.contains("damned") ? 0 : 100) + s.length(); })).map(e -> e.getValue()); }
        return original.orElse(null);
    }
    /** 元の姿(名前)で出られず、独自デザインの姿と名前になるか。 */
    public boolean substitute() { return originalId() != null ? original() == null : rift == null && donor() != null && !ModList.get().isLoaded(donor()); } // 借りる種類は、元が無ければ居ないので、代わりの姿は無い
    String titleKey() { return "entity." + FriendlyHorror.ID + "." + id + (substitute() ? ".alt" : ""); }
    net.minecraft.network.chat.Component title() { return net.minecraft.network.chat.Component.translatable(titleKey()); }
    /** 元の素材だけで出来ている種類は、その素材が手元に無ければ存在しない。 */
    public boolean present() { return rift == null || rift.here(); }
    static List<Kind> all() { return Arrays.stream(values()).filter(Kind::present).toList(); }
}
