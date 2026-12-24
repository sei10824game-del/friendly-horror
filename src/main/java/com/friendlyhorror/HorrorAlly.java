package com.friendlyhorror;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 味方ホラー全種の共通本体。種類ごとの違いは {@link Kind} が持つ。 */
public class HorrorAlly extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> APPEARING = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle"), WALK = RawAnimation.begin().thenLoop("walk"), RUN = RawAnimation.begin().thenLoop("run"),
            CRAWL = RawAnimation.begin().thenLoop("crawl"), APPEAR = RawAnimation.begin().thenPlayAndHold("appear");
    private static final int APPEAR_TICKS = 24, VANISH_TICKS = 20, OMEN_TICKS = 28;

    public final Kind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID owner;
    /** 名札やスポーンエッグで出した個体は立ち去らない。 */
    private boolean stay;
    /** ベリティが変身した姿なら、戦いの後に元へ戻る。 */
    private boolean transformed;
    private int appear, leave, idle, omen, rest, stuck, attackTick;
    private boolean met;
    private final int[] readyAt;
    private Attack current, last;
    private LivingEntity victim, held;
    private double holdForward, holdUp;
    private final Set<UUID> struck = new HashSet<>();
    /** 投擲などで狙いを付けた地点。 */
    Vec3 mark;
    private boolean low; // クライアント: 頭上が低くて立てない

    public HorrorAlly(EntityType<? extends HorrorAlly> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind; readyAt = new int[kind.attacks.size()];
        setMaxUpStep(1.1f); setPersistenceRequired();
    }

    // ---------------------------------------------------------------- 敵味方
    /** 攻撃してよい相手か。敵対モブと、プレイヤー側を襲っている中立モブだけ。 */
    public static boolean isHostile(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof HorrorAlly || e instanceof Player || e instanceof AbstractVillager) return false;
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return false;
        if (e instanceof NeutralMob && e instanceof Mob m) return e.getPersistentData().getLong("fh_foe") > e.level().getGameTime() || isProtected(m.getTarget());
        return e instanceof Enemy;
    }
    static boolean isProtected(Entity e) { return e instanceof Player || e instanceof HorrorAlly || e instanceof AbstractVillager || e instanceof OwnableEntity o && o.getOwnerUUID() != null; }

    public Player ward() { Player p = owner == null ? null : level().getPlayerByUUID(owner); return p != null && p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < 96 * 96 ? p : null; }
    public UUID ownerId() { return owner; }
    public LivingEntity held() { return held; }
    /** 1回の攻撃で同じ敵に当てるのを1度きりにする時に使う。 */
    boolean firstHit(LivingEntity e) { return struck.add(e.getUUID()); }
    boolean busy() { return current != null || appear > 0 || leave > 0; }

    void arrive(Player p, LivingEntity foe) {
        owner = p == null ? null : p.getUUID(); appear = APPEAR_TICKS; entityData.set(APPEARING, true);
        if (foe != null) { setTarget(foe); Moves.face(this, foe); }
    }

    @Override public boolean canAttack(LivingEntity e) { return isHostile(e) && super.canAttack(e); }
    @Override public void setTarget(LivingEntity e) { super.setTarget(e == null || isHostile(e) ? e : null); }

    // ---------------------------------------------------------------- 行動
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .8) { @Override public boolean canUse() { return getTarget() == null && !busy() && super.canUse(); } });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override protected void customServerAiStep() {
        if (appear > 0) { navigation.stop(); if (--appear == 0) entityData.set(APPEARING, false); return; }
        if (leave > 0) { navigation.stop(); if (--leave == 0) { Moves.fx(this, ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 30, .5); discard(); } return; }
        carry();
        if (tickCount % 10 == 0) provoke();
        if (current != null) { attackStep(); return; }
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || !isHostile(t) || t.distanceToSqr(this) > 48 * 48)) { setTarget(null); t = null; }
        if (t == null && tickCount % 5 == 0) { setTarget(findFoe()); t = getTarget(); }
        if (t != null) { idle = 0; if (!shift(t)) fight(t); } else rest();
    }

    /** 守る相手を狙っている敵を最優先、次に近い敵。 */
    private LivingEntity findFoe() {
        Player p = ward(); LivingEntity best = null; double score = 1e9;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(24, 12, 24), HorrorAlly::isHostile)) {
            double d = e.distanceTo(this) - (p != null && e instanceof Mob m && m.getTarget() == p ? 12 : 0);
            if (d < score && e.isAlive() && (d < 4 || hasLineOfSight(e))) { best = e; score = d; }
        }
        return best;
    }

    private void rest() {
        setSprinting(false); omen = 0; Player p = ward();
        if (transformed && idle > 60) { become(Kind.VERITY); return; }
        if (!stay && !hasCustomName() && ++idle > FriendlyHorror.LEAVE_AFTER.get() * 20) { depart(); return; }
        if (stay || hasCustomName()) idle = Math.min(idle + 1, 100);
        if (p == null || tickCount % 10 != 0) return;
        double d = distanceTo(p);
        if (d > 22) Moves.teleport(this, Moves.around(p, 3, random.nextInt(360)), p); else if (d > 7) navigation.moveTo(p, d > 12 ? 1.3 : 1);
    }
    public void depart() {
        if (leave > 0) return;
        release(); stopRiding(); current = null; leave = VANISH_TICKS; triggerAnim("act", "vanish"); playSound(FriendlyHorror.sound(kind, "vanish"), 1, 1);
    }

    private void fight(LivingEntity t) {
        getLookControl().setLookAt(t, 40, 40);
        double d = Math.max(0, distanceTo(t) - t.getBbWidth() / 2);
        if (!met) { met = true; if (d > 3.5) { glare(t); return; } }
        if (omen > 0) { navigation.stop(); setSprinting(false); if (--omen == 0 && stuck > 0) { stuck = 0; pullDown(t); } return; }
        if (rest > 0) rest--;
        else { Attack a = choose(t, d); if (a != null) { begin(a, t); return; } }
        setSprinting(d > 4);
        double before = navigation.isDone() ? 1 : 0;
        if (tickCount % 5 == 0) navigation.moveTo(t, 1.15);
        stuck = d > 3 && before == 1 || !hasLineOfSight(t) ? stuck + 1 : Math.max(0, stuck - 2);
        if (stuck > 50) {
            stuck = 0;
            if (!Moves.teleport(this, Moves.around(t, 2, random.nextInt(360)), t)) { glare(t); stuck = 1; } // 空中や足場の無い敵は睨んで引きずり下ろす
        }
    }
    /** 最初に敵と目が合った時の「間」。首をかしげて凝視し、敵を怯えさせる。 */
    private void glare(LivingEntity t) {
        omen = OMEN_TICKS; Moves.face(this, t); triggerAnim("act", "omen"); playSound(FriendlyHorror.sound(kind, "omen"), 1.2f, 1); Moves.terror(this, t, 50);
    }
    private void pullDown(LivingEntity t) {
        if (distanceTo(t) > 32) { setTarget(null); return; }
        Moves.hit(this, t, 5, 0); Moves.fx(this, ParticleTypes.LARGE_SMOKE, t.position(), 20, .5);
        t.setDeltaMovement(position().subtract(t.position()).normalize().scale(1.3)); t.hurtMarked = true;
    }

    private Attack choose(LivingEntity t, double d) {
        List<Attack> l = kind.attacks; int sum = 0; int[] w = new int[l.size()];
        for (int i = 0; i < w.length; i++) {
            Attack a = l.get(i);
            if (tickCount < readyAt[i] || d < a.min() || d > a.max() || !a.when().test(this) || a != last && d > 4 && !hasLineOfSight(t)) continue;
            sum += w[i] = a == last ? 1 : a.weight() * 4; // 同じ技の連発を避ける
        }
        if (sum == 0) return null;
        int r = random.nextInt(sum), i = 0; while ((r -= w[i]) >= 0) i++;
        return l.get(i);
    }
    /** GameTest からも直接呼ぶ。 */
    void begin(Attack a, LivingEntity t) {
        appear = 0; entityData.set(APPEARING, false); omen = 0; met = true;
        current = last = a; victim = t; attackTick = 0; mark = null; struck.clear(); readyAt[kind.attacks.indexOf(a)] = tickCount + a.cd();
        navigation.stop(); setSprinting(false); Moves.face(this, t); triggerAnim("act", a.id());
    }
    private void attackStep() {
        attackTick++; navigation.stop();
        if (!victim.isAlive() || !isHostile(victim)) { // 相手が倒れたら、残りの動きは近くの敵へ
            release(); stopRiding(); LivingEntity n = findFoe();
            if (n == null || n.distanceTo(this) > current.max() + 2) { if (attackTick >= current.len()) end(); return; }
            victim = n;
        }
        if (held == null && !isPassenger()) { getLookControl().setLookAt(victim, 40, 40); if (attackTick < current.hits()[current.hits().length - 1]) Moves.face(this, victim); }
        for (int i = 0; i < current.hits().length; i++) if (current.hits()[i] == attackTick) current.act().run(this, victim, i);
        if (attackTick >= current.len()) end();
    }
    private void end() { release(); stopRiding(); current = null; victim = null; rest = 4 + random.nextInt(8); }

    void hold(LivingEntity e, double forward, double up) { held = e; holdForward = forward; holdUp = up; }
    void release() { if (held != null) { held.fallDistance = 0; held = null; } }
    /** つかんだ敵を手元に留める。壁の中へは押し込まない。 */
    private void carry() {
        if (held == null) return;
        if (!held.isAlive() || held.distanceToSqr(this) > 49) { release(); return; }
        double f = holdForward + Math.signum(holdForward) * held.getBbWidth() / 2;
        Vec3 to = position().add(Moves.facing(this).scale(f)).add(0, holdUp, 0);
        if (level().noCollision(held, held.getBoundingBox().move(to.subtract(held.position())).deflate(.05))) held.setPos(to);
        held.setDeltaMovement(Vec3.ZERO); held.fallDistance = 0;
    }

    /** 周囲の敵対モブにこちらを敵と認識させる(通常の標的AIを持たないモブ用)と、スライムの接触ダメージ。 */
    private void provoke() {
        for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(14, 6, 14), HorrorAlly::isHostile)) {
            if (m.getTarget() == null && !m.hasEffect(FriendlyHorror.TERROR.get()) && m.hasLineOfSight(this)) {
                if (m instanceof Warden w) w.increaseAngerAt(this, 40, false);
                else if (m.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, this);
            }
            if (m instanceof Slime s && s.getTarget() == this && s.getAttribute(Attributes.ATTACK_DAMAGE) != null && s.getBoundingBox().inflate(.2).intersects(getBoundingBox()))
                hurt(damageSources().mobAttack(s), (float) s.getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
    }

    // ---------------------------------------------------------------- ベリティの変身
    private boolean shift(LivingEntity t) {
        if (kind != Kind.VERITY) return false;
        Player p = ward();
        if (getHealth() > getMaxHealth() * .5f && (p == null || p.getHealth() > p.getMaxHealth() * .4f)) return false;
        become(Kind.VERITY_DEMON); return true;
    }
    HorrorAlly become(Kind k) {
        HorrorAlly n = FriendlyHorror.TYPES.get(k).get().create(level()); if (n == null) return null;
        n.moveTo(getX(), getY(), getZ(), getYRot(), 0); n.owner = owner; n.stay = stay; n.transformed = k == Kind.VERITY_DEMON; n.met = true;
        if (hasCustomName()) n.setCustomName(getCustomName());
        n.setHealth(n.getMaxHealth() * Math.max(.6f, getHealth() / getMaxHealth())); n.appear = APPEAR_TICKS; n.entityData.set(APPEARING, true); n.setTarget(getTarget());
        Moves.fx(this, ParticleTypes.SQUID_INK, position().add(0, .8, 0), 40, .6); level().addFreshEntity(n); n.playSound(FriendlyHorror.sound(k, "omen"), 1.4f, 1); discard();
        return n;
    }

    // ---------------------------------------------------------------- 耐久・操作
    @Override public boolean hurt(DamageSource s, float amount) {
        Entity by = s.getEntity();
        if (by instanceof HorrorAlly || s.is(DamageTypes.IN_WALL) || s.is(DamageTypeTags.IS_FALL)) return false;
        if (by instanceof Player p && !p.isShiftKeyDown()) return false; // 乱戦での誤爆防止。スニーク中なら攻撃できる
        return super.hurt(s, amount);
    }
    @Override public void die(DamageSource s) { release(); stopRiding(); super.die(s); }
    @Override protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (!p.isShiftKeyDown() || !p.getItemInHand(hand).isEmpty() || hand != InteractionHand.MAIN_HAND || owner != null && !owner.equals(p.getUUID())) return super.mobInteract(p, hand);
        if (!level().isClientSide) depart();
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance d, MobSpawnType type, SpawnGroupData g, CompoundTag tag) {
        if (type == MobSpawnType.SPAWN_EGG || type == MobSpawnType.COMMAND || type == MobSpawnType.DISPENSER) { stay = true; arrive(l.getNearestPlayer(this, 16), null); }
        return super.finalizeSpawn(l, d, type, g, tag);
    }
    /** 元MODが無く独自デザインで出ている時は、名前も独自のものにする。 */
    @Override protected Component getTypeName() { return kind.donor() == null || ModList.get().isLoaded(kind.donor()) ? super.getTypeName() : Component.translatable(getType().getDescriptionId() + ".alt"); }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean isPushable() { return held == null && super.isPushable(); }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(APPEARING, false); }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); if (owner != null) t.putUUID("Ward", owner); t.putBoolean("Stay", stay); t.putBoolean("Transformed", transformed); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); owner = t.hasUUID("Ward") ? t.getUUID("Ward") : null; stay = t.getBoolean("Stay"); transformed = t.getBoolean("Transformed"); }

    @Override protected SoundEvent getAmbientSound() { return FriendlyHorror.sound(kind, "ambient"); }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return FriendlyHorror.sound(kind, "hurt"); }
    @Override protected SoundEvent getDeathSound() { return FriendlyHorror.sound(kind, "death"); }
    @Override public int getAmbientSoundInterval() { return 240; }

    // ---------------------------------------------------------------- アニメーション
    @Override public void aiStep() {
        super.aiStep();
        if (level().isClientSide && kind.tall > 2.5f && tickCount % 4 == 0)
            low = !level().noCollision(this, new AABB(getX() - .25, getY() + getBbHeight(), getZ() - .25, getX() + .25, getY() + kind.tall - .1, getZ() + .25));
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar r) {
        r.add(new AnimationController<>(this, "move", 4, s -> s.setAndContinue(entityData.get(APPEARING) ? APPEAR : low ? CRAWL : !s.isMoving() ? IDLE : isSprinting() ? RUN : WALK)));
        AnimationController<HorrorAlly> act = new AnimationController<>(this, "act", 2, s -> PlayState.STOP);
        for (Attack a : kind.attacks) act.triggerableAnim(a.id(), RawAnimation.begin().thenPlay(a.id()));
        r.add(act.triggerableAnim("omen", RawAnimation.begin().thenPlay("omen")).triggerableAnim("vanish", RawAnimation.begin().thenPlayAndHold("vanish")));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
