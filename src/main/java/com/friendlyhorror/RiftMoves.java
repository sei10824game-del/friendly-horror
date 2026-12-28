package com.friendlyhorror;

import static com.friendlyhorror.Attack.at;
import static com.friendlyhorror.Moves.*;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.phys.Vec3;

/** The Parallel Stalker 由来の怪物たちが使う攻撃。平たい体用のモーションは tools/anims.py の rifts() が同じ id で作る。 */
final class RiftMoves {
    private RiftMoves() {}
    private static Attack a(String id, int len, int[] hits, double min, double max, int cd, int weight, Attack.Act act) { return new Attack(id, len, hits, min, max, cd, weight, s -> true, act); }

    // --- 多くの種が持つ基本技 ---
    static final Attack REND = a("rend", 22, at(8, 14), 0, 3.6, 24, 4, (s, t, i) -> { for (LivingEntity e : cone(s, 3.9, 55)) hit(s, e, i == 0 ? 5 : 6, i * .5); sfx(s, SoundEvents.PLAYER_ATTACK_SWEEP, .5f); }),
        LUNGE = a("lunge", 26, at(4, 12), 3, 11, 80, 3, (s, t, i) -> { if (i == 0) { leap(s, t, .42); return; } voice(s); for (LivingEntity e : foes(s, ahead(s, 1), 2.2)) { hit(s, e, 8, .4); slow(e, 30, 1); } }),
        HOWL = a("howl", 34, at(12, 22), 0, 9, 200, 2, (s, t, i) -> { if (i == 0) voice(s); wave(s, 3 + i * 3, ParticleTypes.SQUID_INK); for (LivingEntity e : foes(s, s.position(), 9)) { hit(s, e, 2, .6); if (i == 0) terror(s, e, 70); } });
    /** 目の前に突然現れ、画面いっぱいに迫る。元ネタのジャンプスケアだが即死はしない。 */
    static final Attack JUMPSCARE = a("jumpscare", 40, at(8, 22), 0, 16, 220, 3, (s, t, i) -> {
        if (i == 0) ambush(s, t, 34, 0); else scare(s, t, 9, ParticleTypes.SQUID_INK); });

    // --- 持ち味の技 ---
    static final Attack DRAG = a("drag", 40, at(10, 20, 30), 0, 4, 170, 3, (s, t, i) -> { if (i == 0) grab(s, t, -1.6, 0); if (light(t)) push(s, facing(s).scale(.7)); hit(s, t, 5, 0); dust(s, 20); if (i == 2) s.release(); }),
        BEHIND = a("behind", 30, at(8, 20), 2, 16, 130, 3, (s, t, i) -> { if (i == 0) { teleport(s, behind(t, 1.2), t); sfx(s, SoundEvents.SOUL_ESCAPE, .4f); } else for (LivingEntity e : foes(s, ahead(s, 1), 2)) { hit(s, e, 9, .3); blind(e, 30); } }),
        DROP = a("drop", 32, at(8, 20), 2, 14, 140, 3, (s, t, i) -> { if (i == 0) teleport(s, around(t, .8, 90), t); else { ring(s, s.position(), 3, 8, .4); dust(s, 40); sfx(s, SoundEvents.GENERIC_EXPLODE, 1.4f); } }),
        RED_LIGHT = a("red_light", 44, at(10, 20, 30, 40), 0, 13, 210, 3, (s, t, i) -> { // だるまさんがころんだ: 動いた敵だけ撃たれる
            sfx(s, SoundEvents.NOTE_BLOCK_BIT.value(), i % 2 == 0 ? .5f : .7f);
            for (LivingEntity e : foes(s, s.position(), 13)) { boolean moved = e.position().subtract(e.xo, e.position().y, e.zo).multiply(1, 0, 1).lengthSqr() > 4e-4; if (moved) { hit(s, e, 5, 0); fx(s, ParticleTypes.DAMAGE_INDICATOR, e.getEyePosition(), 5, .3); } else slow(e, 16, 3); } }),
        RAM = a("ram", 30, at(8, 12, 16, 20), 2, 12, 100, 3, (s, t, i) -> { push(s, dir(s, t).scale(1.05)); for (LivingEntity e : foes(s, s.position(), 2)) if (s.firstHit(e)) { hit(s, e, 8, 1.4); toss(e, .5); } dust(s, 12); }),
        BONE_BREAK = a("bone_break", 36, at(12, 20, 28), 0, 3.4, 180, 3, (s, t, i) -> { if (i == 0) grab(s, t, .9, .4); hit(s, t, 5, 0); slow(t, 80, 2); weak(t, 80); sfx(s, SoundEvents.SKELETON_HURT, .4f); fx(s, ParticleTypes.CRIT, t.position().add(0, 1, 0), 14, .3); if (i == 2) s.release(); }),
        BLOOD = a("blood", 32, at(10, 16, 22), 0, 8, 150, 3, (s, t, i) -> { double r = 2.5 + i * 2; wave(s, r, ParticleTypes.DAMAGE_INDICATOR); for (LivingEntity e : foes(s, s.position(), r + .8)) if (s.firstHit(e)) { hit(s, e, 6, .2); s.heal(3); } sfx(s, SoundEvents.HONEY_BLOCK_SLIDE, .4f); }),
        SWARM = a("swarm", 40, at(8, 16, 24, 32), 1, 12, 170, 3, (s, t, i) -> { Vec3 c = t.position(); fx(s, ParticleTypes.SMOKE, c.add(0, 1, 0), 60, 1.2); for (LivingEntity e : foes(s, c, 3)) { hit(s, e, 3, 0); slow(e, 30, 1); weak(e, 60); } sfx(s, SoundEvents.BEE_LOOP_AGGRESSIVE, .5f); }),
        GAZE = a("gaze", 44, at(14, 34), 2, 16, 220, 3, (s, t, i) -> { if (i == 0) { voice(s); lookAt(t, s); } for (LivingEntity e : foes(s, s.position(), 14)) if (dir(e, s).dot(facing(e)) > -.2) { effect(e, MobEffects.GLOWING, 120, 0); if (i == 0) terror(s, e, 60); else hit(s, e, 8, 0); fx(s, ParticleTypes.END_ROD, e.getEyePosition(), 6, .3); } }), // 目を合わせた敵だけに効く
        BOIL = a("boil", 34, at(12, 22), 0, 5.5, 140, 3, (s, t, i) -> { fx(s, ParticleTypes.CAMPFIRE_COSY_SMOKE, s.position().add(0, 1, 0), 30, 1.6); for (LivingEntity e : foes(s, s.position(), 5)) { hit(s, e, 4, .5); e.setSecondsOnFire(4); } sfx(s, SoundEvents.FIRE_EXTINGUISH, .5f); }),
        SURGERY = a("surgery", 34, at(10, 16, 22, 28), 0, 3.4, 130, 3, (s, t, i) -> { hit(s, t, 4, 0); weak(t, 100); slow(t, 60, i); strip(t); sfx(s, SoundEvents.SHEEP_SHEAR, .6f); fx(s, ParticleTypes.WITCH, t.getEyePosition(), 6, .2); }),
        REWRITE = a("rewrite", 30, at(14), 1, 14, 190, 3, (s, t, i) -> { strip(t); hit(s, t, 9, 0); if (light(t)) toss(t, 1); for (LivingEntity e : foes(s, t.position(), 3)) if (e != t) hit(s, e, 4, .3); fx(s, ParticleTypes.POOF, t.position().add(0, 1, 0), 40, .7); sfx(s, SoundEvents.BEACON_DEACTIVATE, 1.6f); }),
        GREET = a("greet", 34, at(16, 26), 0, 6, 120, 3, (s, t, i) -> { if (i == 0) { slow(t, 30, 4); terror(s, t, 30); sfx(s, SoundEvents.VILLAGER_AMBIENT, .4f); } else { for (LivingEntity e : foes(s, ahead(s, 1.6), 2.6)) hit(s, e, 9, .7); dust(s, 24); } }),
        DANCE = a("dance", 44, at(22), 2, 12, 280, 2, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, s.position(), 10)) { madness(s, e, 140); fx(s, ParticleTypes.NOTE, e.getEyePosition(), 3, .4); } }),
        FLASH = a("flash", 30, at(14), 0, 11, 160, 3, (s, t, i) -> { fx(s, ParticleTypes.FLASH, s.position().add(0, 1.6, 0), 1, 0); for (LivingEntity e : foes(s, s.position(), 11)) { blind(e, 70); hit(s, e, e.getMobType() == MobType.UNDEAD ? 8 : 5, 0); if (e.getMobType() == MobType.UNDEAD) e.setSecondsOnFire(3); } sfx(s, SoundEvents.BEACON_ACTIVATE, 1.8f); }),
        FRENZY = a("frenzy", 36, at(8, 14, 20, 26, 32), 0, 7, 120, 3, (s, t, i) -> { if (i == 0) voice(s); push(s, dir(s, t).scale(.6)); for (LivingEntity e : cone(s, 3, 60)) hit(s, e, 4, .05); sfx(s, SoundEvents.PLAYER_ATTACK_STRONG, .5f + i * .1f); }),
        BLINK = a("blink", 34, at(8, 16, 24), 1, 14, 150, 3, (s, t, i) -> { teleport(s, around(t, 1.1, new int[]{180, 90, 0}[i]), t); hit(s, t, i == 2 ? 6 : 4, .1); sfx(s, SoundEvents.ENDERMAN_TELEPORT, .4f); }),
        SHROUD = a("shroud", 36, at(10, 18, 26), 0, 3.4, 170, 3, (s, t, i) -> { if (i == 0) grab(s, t, .3, 0); hit(s, t, 4, 0); blind(t, 40); slow(t, 40, 4); fx(s, ParticleTypes.SQUID_INK, t.position().add(0, 1, 0), 24, .5); if (i == 2) s.release(); }),
        QUESTION = a("question", 40, at(14, 30), 0, 8, 190, 3, (s, t, i) -> { if (i == 0) { voice(s); slow(t, 40, 5); terror(s, t, 40); } else { boolean weary = t.getHealth() < t.getMaxHealth() * .5f; hit(s, t, weary ? 14 : 7, .4); fx(s, ParticleTypes.SOUL, t.position().add(0, 1, 0), 20, .4); } }),
        LONG_ARM = a("long_arm", 26, at(12, 18), 3, 11, 90, 3, (s, t, i) -> { if (i == 0) { hit(s, t, 5, 0); if (light(t)) { t.setDeltaMovement(dir(t, s).scale(1.1).add(0, .3, 0)); t.hurtMarked = true; } sfx(s, SoundEvents.FISHING_BOBBER_RETRIEVE, .5f); } else for (LivingEntity e : foes(s, ahead(s, 1), 2.4)) hit(s, e, 4, .4); }),
        GIANT_BITE = a("giant_bite", 36, at(18), 0, 5, 130, 3, (s, t, i) -> { voice(s); for (LivingEntity e : foes(s, ahead(s, 1.4), 2.8)) { hit(s, e, 10, .5); terror(s, e, 40); } sfx(s, SoundEvents.EVOKER_FANGS_ATTACK, .5f); });
}
