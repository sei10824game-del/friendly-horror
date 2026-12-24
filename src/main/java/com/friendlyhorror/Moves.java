package com.friendlyhorror;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 攻撃の部品。ダメージは必ず {@link #hit} を通るので、敵以外には当たらず一撃死も起きない。 */
public final class Moves {
    private Moves() {}
    /** 1発で削れるのは最大体力のこの割合まで。 */
    public static final float MAX_HIT_RATIO = .6f;

    public static void hit(HorrorAlly s, LivingEntity t, double dmg, double kb) {
        if (!HorrorAlly.isHostile(t) || !t.isAlive()) return;
        float d = Math.min((float) (dmg * FriendlyHorror.DAMAGE.get()), Math.max(2, t.getMaxHealth() * MAX_HIT_RATIO));
        if (s.ward() != null) t.setLastHurtByPlayer(s.ward()); // 経験値とレアドロップを守った相手に渡す
        t.invulnerableTime = 0;
        if (d > 0 && t.hurt(s.damageSources().mobAttack(s), d) && kb > 0) t.knockback(kb, s.getX() - t.getX(), s.getZ() - t.getZ());
    }
    static List<LivingEntity> foes(HorrorAlly s, Vec3 c, double r) {
        return s.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(c.add(0, 1, 0), r * 2, r * 2 + 1, r * 2),
                e -> HorrorAlly.isHostile(e) && e.isAlive() && e.getBoundingBox().distanceToSqr(c.add(0, .8, 0)) <= r * r);
    }
    static List<LivingEntity> cone(HorrorAlly s, double range, double halfDeg) {
        Vec3 f = facing(s); double cos = Math.cos(Math.toRadians(halfDeg));
        List<LivingEntity> l = foes(s, s.position(), range);
        l.removeIf(e -> e.distanceTo(s) > 1.2 && dir(s, e).dot(f) < cos);
        return l;
    }
    static void ring(HorrorAlly s, Vec3 c, double r, double dmg, double kb) { for (LivingEntity e : foes(s, c, r)) hit(s, e, dmg, kb); }

    // --- 状態異常 ---
    static void effect(LivingEntity e, MobEffect m, int ticks, int amp) { e.addEffect(new MobEffectInstance(m, ticks, amp)); }
    static void slow(LivingEntity e, int ticks, int amp) { effect(e, MobEffects.MOVEMENT_SLOWDOWN, ticks, amp); }
    static void weak(LivingEntity e, int ticks) { effect(e, MobEffects.WEAKNESS, ticks, 0); }
    static void blind(LivingEntity e, int ticks) { effect(e, MobEffects.BLINDNESS, ticks, 0); if (e instanceof net.minecraft.world.entity.Mob m && light(m)) m.setTarget(null); }
    /** 恐怖: 敵は戦意を失って震え、逃げるか立ちすくむ。解けた後しばらくは効かないので、怯えさせ続けることはできない。 */
    public static void terror(Entity source, LivingEntity e, int ticks) {
        long now = e.level().getGameTime(); var d = e.getPersistentData();
        if (!HorrorAlly.isHostile(e) || now < d.getLong("fh_brave")) return;
        d.putLong("fh_brave", now + ticks + 120);
        e.addEffect(new MobEffectInstance(FriendlyHorror.TERROR.get(), ticks), source);
    }
    /** 狂気: 敵同士で争わせる。 */
    static void madness(HorrorAlly s, LivingEntity e, int ticks) {
        if (!light(e)) return;
        e.removeEffect(FriendlyHorror.TERROR.get());
        e.addEffect(new MobEffectInstance(FriendlyHorror.MADNESS.get(), ticks), s);
    }
    /** 持ち上げたり操ったりできる相手か。ボス級と巨体には効かない。 */
    static boolean light(LivingEntity e) { return e.getMaxHealth() < 150 && e.getBbWidth() <= 1.6f; }

    static void toss(LivingEntity e, double up) { if (light(e)) { e.setDeltaMovement(e.getDeltaMovement().x, up, e.getDeltaMovement().z); e.hurtMarked = true; } }
    /** 敵に付いている強化を消す。 */
    static void strip(LivingEntity e) { for (MobEffectInstance m : List.copyOf(e.getActiveEffects())) if (m.getEffect().isBeneficial()) e.removeEffect(m.getEffect()); }

    // --- 移動 ---
    static Vec3 facing(Entity e) { return Vec3.directionFromRotation(0, e.getYRot()); }
    static Vec3 dir(Entity a, Entity b) { Vec3 v = b.position().subtract(a.position()).multiply(1, 0, 1); return v.lengthSqr() < 1e-4 ? facing(a) : v.normalize(); }
    static Vec3 ahead(Entity e, double d) { return e.position().add(facing(e).scale(d)); }
    static Vec3 behind(LivingEntity t, double d) { return t.position().subtract(facing(t).scale(d + t.getBbWidth() / 2)); }
    static Vec3 around(LivingEntity t, double d, double deg) { return t.position().add(facing(t).yRot((float) Math.toRadians(deg)).scale(d + t.getBbWidth() / 2)); }
    static void push(HorrorAlly s, Vec3 v) { s.setDeltaMovement(v.x, s.onGround() ? .12 : s.getDeltaMovement().y, v.z); s.hasImpulse = true; }
    static void leap(HorrorAlly s, LivingEntity t, double up) { Vec3 v = dir(s, t).scale(Math.min(1.5, s.distanceTo(t) * .19)); s.setDeltaMovement(v.x, up, v.z); s.hasImpulse = true; }
    static void grab(HorrorAlly s, LivingEntity t, double fwd, double up) { if (light(t) && HorrorAlly.isHostile(t) && s.distanceTo(t) < 4.5) s.hold(t, fwd, up); }
    static void lift(HorrorAlly s, LivingEntity t, int ticks) { terror(s, t, ticks + 10); if (light(t)) effect(t, MobEffects.LEVITATION, ticks, 4); fx(s, ParticleTypes.PORTAL, t.position(), 30, .5); }
    /** 立てる場所だけを返す。見つからなければ null。 */
    static Vec3 stand(Level l, Vec3 p, EntityType<?> type) {
        for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
            BlockPos b = BlockPos.containing(p.x, p.y + dy, p.z); Vec3 q = new Vec3(p.x, b.getY(), p.z);
            if (!l.isLoaded(b)) return null;
            BlockState floor = l.getBlockState(b.below());
            if (!floor.getCollisionShape(l, b.below()).isEmpty() && l.getFluidState(b).isEmpty() && l.noCollision(type.getAABB(q.x, q.y, q.z))) return q;
        }
        return null;
    }
    static boolean teleport(HorrorAlly s, Vec3 to, Entity look) {
        Vec3 p = stand(s.level(), to, s.getType()); if (p == null) return false;
        fx(s, ParticleTypes.LARGE_SMOKE, s.position().add(0, 1, 0), 20, .4);
        s.stopRiding(); s.teleportTo(p.x, p.y, p.z); face(s, look);
        fx(s, ParticleTypes.LARGE_SMOKE, p.add(0, 1, 0), 20, .4); sfx(s, FriendlyHorror.sound(s.kind, "vanish"), 1.2f);
        return true;
    }
    static void face(HorrorAlly s, Entity t) {
        float y = (float) (Mth.atan2(t.getZ() - s.getZ(), t.getX() - s.getX()) * Mth.RAD_TO_DEG) - 90;
        s.setYRot(y); s.yBodyRot = y; s.yHeadRot = y;
    }

    // --- 演出 ---
    static void fx(HorrorAlly s, ParticleOptions p, Vec3 at, int n, double spread) { if (s.level() instanceof ServerLevel l) l.sendParticles(p, at.x, at.y, at.z, n, spread, spread * .6, spread, .02); }
    static void wave(HorrorAlly s, double r, ParticleOptions p) { for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12; fx(s, p, s.position().add(Math.cos(a) * r, .4, Math.sin(a) * r), 1, .05); } }
    static void dust(HorrorAlly s, int n) { BlockState b = s.getBlockStateOn(); if (!b.isAir()) fx(s, new BlockParticleOption(ParticleTypes.BLOCK, b), s.position().add(0, .2, 0), n, 1.1); }
    static void sfx(HorrorAlly s, SoundEvent e, float pitch) { s.playSound(e, .9f, pitch); }
    static void voice(HorrorAlly s) { s.playSound(FriendlyHorror.sound(s.kind, "attack"), 1.3f, 1); }
    /** 見た目だけの落雷。延焼も周囲への被害も無い。 */
    static void bolt(Entity at) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(at.level()); if (b == null) return;
        b.moveTo(at.position()); b.setVisualOnly(true); at.level().addFreshEntity(b);
    }
}
