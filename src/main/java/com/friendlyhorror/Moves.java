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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 攻撃の部品。普通のダメージは必ず {@link #hit} を通るので、敵以外には当たらず一撃死も起きない。例外は {@link #annihilate} だけ。 */
public final class Moves {
    private Moves() {}
    /** 1発で削れるのは最大体力のこの割合まで。 */
    public static final float MAX_HIT_RATIO = .6f;

    public static void hit(HorrorAlly s, LivingEntity t, double dmg, double kb) {
        if (!HorrorAlly.isHostile(t) || !t.isAlive()) return;
        float d = Math.min((float) (dmg * FriendlyHorror.DAMAGE.get() * Bond.power(s)), Math.max(2, t.getMaxHealth() * MAX_HIT_RATIO));
        if (s.ward() != null) t.setLastHurtByPlayer(s.ward()); // 経験値とレアドロップを守った相手に渡す
        t.invulnerableTime = 0; Vec3 still = t.getDeltaMovement(); float before = t.getHealth() + t.getAbsorptionAmount();
        boolean ok = d > 0 && (t instanceof EnderDragon g ? g.hurt(g.head, s.damageSources().explosion(s, s), d) : t.hurt(s.damageSources().mobAttack(s), d)); // ドラゴンは爆発扱いでないとモブの攻撃を受け付けない
        if (d > 0 && t.isAlive()) { // 何度当てても減らない敵は「傷つかない敵」とみなす → HorrorAlly の確定キル
            if (t.getHealth() + t.getAbsorptionAmount() < before) t.getPersistentData().remove("fh_immune");
            else if (!Foes.shielded(t)) t.getPersistentData().putInt("fh_immune", t.getPersistentData().getInt("fh_immune") + 1);
        }
        if (ok && kb <= 0) t.setDeltaMovement(still); // バニラは必ず少し押し戻す。連続技の途中で相手が離れて空振りに見えるのを防ぐ
        if (ok && kb > 0) t.knockback(kb, s.getX() - t.getX(), s.getZ() - t.getZ());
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
        e.addEffect(new MobEffectInstance(FriendlyHorror.TERROR.get(), ticks), source); Dread.add(e, 12, source instanceof HorrorAlly a ? a : null);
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
    // --- 残酷な攻撃の傷 ---
    /** 傷を負わせる。失った部位は、その後の戦い方にも響く。つかめない大型は、体を壊せず出血だけになる。 */
    static void wound(HorrorAlly s, LivingEntity t, Gore g) {
        if (!HorrorAlly.isHostile(t)) return;
        blood(s, t, g == Gore.CUT ? 8 : 22); bleed(t, g.parts > 0 || g == Gore.GUT || g == Gore.THROAT);
        if (!light(t)) { s.gore(t, Gore.CUT); return; }
        s.gore(t, g); for (LivingEntity e : foes(s, t.position(), 8)) if (e == t || e.hasLineOfSight(t)) Dread.add(e, e == t ? 10 : 7, s); // 壊されていく仲間から、目が離せない
        var d = t.getPersistentData(); int had = d.getInt("fh_gore"), now = had | g.parts; d.putInt("fh_gore", now);
        if ((now & 3) != (had & 3)) { effect(t, MobEffects.WEAKNESS, 600, (now & 3) == 3 ? 1 : 0); for (HumanoidArm a : HumanoidArm.values()) if ((g.parts & (a == HumanoidArm.RIGHT ? 1 : 2)) != 0) disarm(t, a); }
        if ((now & 12) != (had & 12)) effect(t, MobEffects.MOVEMENT_SLOWDOWN, 600, (now & 12) == 12 ? 4 : 2);
        switch (g) {
            case EYES, FACE -> { blind(t, 200); var r = t.getAttribute(Attributes.FOLLOW_RANGE); if (r != null && r.getModifier(SIGHTLESS) == null) r.addTransientModifier(new AttributeModifier(SIGHTLESS, "fh_sightless", -.8, AttributeModifier.Operation.MULTIPLY_TOTAL)); }
            case THROAT, JAW -> { if (!(t instanceof net.minecraft.world.entity.monster.Creeper)) t.setSilent(true); } // 声の出ない匠は、守る相手にとっても危ない
            case NECK, BEND, CRUSH, WRING -> pinned(t, 50);
            case FLAY, GUT, THIN, ROT -> weak(t, 300);
            default -> {}
        }
    }
    private static final java.util.UUID SIGHTLESS = java.util.UUID.fromString("6d0f8f0e-3f0e-4c0f-9a51-6f1d1c7b0e21");
    /** 腕ごと武器を失う。物は消さず、その場に落とす。 */
    static void disarm(LivingEntity t, HumanoidArm a) {
        EquipmentSlot e = a == t.getMainArm() ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND; var i = t.getItemBySlot(e);
        if (!i.isEmpty()) { t.spawnAtLocation(i.copy()); t.setItemSlot(e, net.minecraft.world.item.ItemStack.EMPTY); }
    }
    static void bleed(LivingEntity t, boolean deep) {
        var m = t.getEffect(FriendlyHorror.BLEEDING.get()); effect(t, FriendlyHorror.BLEEDING.get(), 140, Math.min(2, (m == null ? 0 : m.getAmplifier()) + (deep && m != null ? 1 : 0)));
    }
    /** 出血。1秒ごとに少しずつ減り、いずれ止まる。直後の攻撃を弾かないよう、無敵時間は元に戻す。 */
    static void drip(net.minecraft.world.entity.Mob m, int amp) {
        if (m.tickCount % 6 == 0) spray((ServerLevel) m.level(), m, m.getPersistentData().getInt("fh_ink"), 2 + amp);
        if (m.tickCount % 20 != 0 || !HorrorAlly.isHostile(m)) return;
        int was = m.invulnerableTime; m.invulnerableTime = 0; m.hurt(m.damageSources().generic(), (float) ((1 + amp * .5) * FriendlyHorror.DAMAGE.get())); m.invulnerableTime = was;
    }
    static void blood(HorrorAlly s, LivingEntity t, int n) {
        t.getPersistentData().putInt("fh_ink", Gore.ink(s.kind, t)); if (s.level() instanceof ServerLevel l) spray(l, t, Gore.ink(s.kind, t), n);
        sfx(s, Gore.bony(t) ? net.minecraft.sounds.SoundEvents.BONE_BLOCK_BREAK : net.minecraft.sounds.SoundEvents.SLIME_BLOCK_BREAK, .6f);
    }
    /** 血を見たくない人には送らない。 */
    private static void splash(ServerLevel l, ParticleOptions o, double x, double y, double z, int n, double a, double b, double c, double v) { for (var p : l.players()) if (Prefs.sees(p)) l.sendParticles(p, o, false, x, y, z, n, a, b, c, v); }
    private static void spray(ServerLevel l, LivingEntity t, int ink, int n) {
        Vec3 c = t.position().add(0, t.getBbHeight() * .55, 0); double w = t.getBbWidth() * .3;
        splash(l, new net.minecraft.core.particles.DustParticleOptions(Vec3.fromRGB24(ink).toVector3f(), 1.1f), c.x, c.y, c.z, n, w, .3, w, .02);
        var b = ink == 0x780808 ? net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK : Gore.bony(t) ? net.minecraft.world.level.block.Blocks.BONE_BLOCK : null;
        if (b != null) splash(l, new BlockParticleOption(ParticleTypes.BLOCK, b.defaultBlockState()), c.x, c.y, c.z, n, w, .25, w, .12);
    }

    /** 引きずられた体の跡。 */
    static void smear(ServerLevel l, LivingEntity t) {
        int ink = Gore.bony(t) ? 0xb8b09a : t.getPersistentData().contains("fh_ink") ? t.getPersistentData().getInt("fh_ink") : 0x780808;
        splash(l, new net.minecraft.core.particles.DustParticleOptions(Vec3.fromRGB24(ink).toVector3f(), 1.8f), t.getX(), t.getY() + .06, t.getZ(), 5, .25, 0, .25, 0);
    }

    /** 敵に付いている強化を消す。 */
    static void strip(LivingEntity e) { for (MobEffectInstance m : List.copyOf(e.getActiveEffects())) if (m.getEffect().isBeneficial()) e.removeEffect(m.getEffect()); }

    /** 顔を突き付ける瞬間。即死ではないが、相手は震え上がり、見ていた敵もすくむ。 */
    static void scare(HorrorAlly s, LivingEntity t, double dmg, ParticleOptions p) {
        Face f = jumpscare(s, t); if (f == Face.FEINT) s.later(7, () -> voice(s)); else if (f != Face.STILL) voice(s); // 静止型は、音がしない事が怖い
        hit(s, t, dmg, .9); terror(s, t, f == Face.STILL ? 120 : 80); fx(s, p, t.position().add(0, .2, 0), 24, .6); // 迫る顔を隠さないよう足元に
        for (LivingEntity e : foes(s, t.position(), 6)) if (e != t) terror(s, e, 50);
    }
    /** 顔が目の前へ来る瞬間。相手は息をのんで跳ね上がる。 */
    static Face jumpscare(HorrorAlly s, LivingEntity t) {
        Face f = s.startFace(t); boolean free = s.held() == null;
        if (HorrorAlly.isHostile(t)) pinned(t, 14);
        if (f == Face.TURN && free) teleport(s, behind(t, 1.1), t);
        if (f == Face.PULL && free) pull(s, t, .3); else if (free && light(t) && HorrorAlly.isHostile(t)) { t.setDeltaMovement(dir(s, t).scale(.08).add(0, .22, 0)); t.hurtMarked = true; }
        if (f == Face.SNAP && free) s.later(6, () -> push(s, facing(s).scale(-.5)));
        lookAt(t, s); Dread.add(t, 25, s); return f;
    }
    /** ジャンプスケアの入り: 鼻先に現れ、目をそらせなくする。deg=0 が相手の正面。 */
    /** 相手のそばに立つ距離。原作どおり2倍の体のフォールス・ハイドラは、相手を踏まないように離れる。 */
    static double off(HorrorAlly s, double r) { return s.kind == Kind.FALSE_HYDRA ? 3 : r; }
    static void ambush(HorrorAlly s, LivingEntity t, int ticks, double deg) { pinned(t, ticks); teleport(s, around(t, off(s, .9), deg), t); lookAt(t, s); }
    static void lookAt(LivingEntity t, HorrorAlly s) {
        if (!light(t) || !(t instanceof net.minecraft.world.entity.Mob m)) return; // ボス級は振り向かない
        float y = yaw(t, s); t.setYRot(y); t.yHeadRot = y; t.yBodyRot = y; m.getLookControl().setLookAt(s, 180, 180);
    }
    /** ジャンプスケアの間、相手を立ちすくませる。 */
    static void pinned(LivingEntity t, int ticks) { slow(t, ticks, light(t) ? 9 : 2); weak(t, ticks); }
    /** 拘束: つかんで動きを封じる。つかめない大型は、足止めだけになる。 */
    static void seize(HorrorAlly s, LivingEntity t, int ticks, double fwd, double up, boolean floor) {
        pinned(t, ticks); terror(s, t, ticks); if (s.distanceTo(t) > 3.5) teleport(s, around(t, 1.1, 0), t);
        grab(s, t, fwd, up); if (floor) s.floor();
    }
    /** 拘束を解いて投げ飛ばす。 */
    static void fling(HorrorAlly s, LivingEntity t, double out, double up) {
        s.release(); if (light(t) && HorrorAlly.isHostile(t)) { t.setDeltaMovement(facing(s).scale(out).add(0, up, 0)); t.hurtMarked = true; }
    }
    /** 相手を引き寄せる。 */
    static void pull(HorrorAlly s, LivingEntity t, double k) { if (light(t) && HorrorAlly.isHostile(t)) { t.setDeltaMovement(dir(t, s).scale(Math.min(1.6, s.distanceTo(t) * k)).add(0, .24, 0)); t.hurtMarked = true; } }
    /** 確定キル。無敵・ダメージ無効・生物でない物にも効く。必ず消えるので、狙えない敵と傷つかない敵にだけ使う。 */
    static void annihilate(HorrorAlly s, Entity e) {
        Vec3 at = e.position().add(0, Math.min(1.2, e.getBbHeight() / 2), 0); e.setInvulnerable(false);
        if (e instanceof LivingEntity l && l.isAlive()) {
            if (s.ward() != null) l.setLastHurtByPlayer(s.ward());
            l.invulnerableTime = 0; l.hurt(s.damageSources().mobAttack(s), Float.MAX_VALUE);
            if (!l.isDeadOrDying()) { l.setHealth(0); l.die(s.damageSources().mobAttack(s)); }
        }
        e.discard();
        fx(s, ParticleTypes.SQUID_INK, at, 60, .6); fx(s, ParticleTypes.SOUL, at, 20, .5); fx(s, ParticleTypes.DAMAGE_INDICATOR, at, 12, .5);
        s.playSound(net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM, .9f, .6f); voice(s);
    }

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
    static float yaw(Entity a, Entity b) { return (float) (Mth.atan2(b.getZ() - a.getZ(), b.getX() - a.getX()) * Mth.RAD_TO_DEG) - 90; }
    static void face(HorrorAlly s, Entity t) {
        float y = yaw(s, t);
        s.setYRot(y); s.yBodyRot = y; s.yHeadRot = y;
    }

    // --- 演出 ---
    static void fx(HorrorAlly s, ParticleOptions p, Vec3 at, int n, double spread) { if (s.level() instanceof ServerLevel l) l.sendParticles(p, at.x, at.y, at.z, n, spread, spread * .6, spread, .02); }
    static void wave(HorrorAlly s, double r, ParticleOptions p) { for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12; fx(s, p, s.position().add(Math.cos(a) * r, .4, Math.sin(a) * r), 1, .05); } }
    static void dust(HorrorAlly s, int n) { BlockState b = s.getBlockStateOn(); if (!b.isAir()) fx(s, new BlockParticleOption(ParticleTypes.BLOCK, b), s.position().add(0, .2, 0), n, 1.1); }
    static void sfx(HorrorAlly s, SoundEvent e, float pitch) { s.playSound(e, .9f, pitch); }
    /** 味方の体から離れた所で鳴らす音。VOICE はバニラが使わない枠なので、音量設定(Settings)の目印になる。 */
    static void sound(Entity at, SoundEvent e, float v, float pitch) { sound(at.level(), at.position(), e, v, pitch); }
    static void sound(net.minecraft.world.level.Level l, Vec3 p, SoundEvent e, float v, float pitch) { l.playSound(null, p.x, p.y, p.z, e, net.minecraft.sounds.SoundSource.VOICE, v, pitch); }
    static void voice(HorrorAlly s) { s.playSound(FriendlyHorror.sound(s.kind, "attack"), 1.3f, 1); }
    /** 見た目だけの落雷。延焼も周囲への被害も無い。 */
    static void bolt(Entity at) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(at.level()); if (b == null) return;
        b.moveTo(at.position()); b.setVisualOnly(true); at.level().addFreshEntity(b);
    }
}
