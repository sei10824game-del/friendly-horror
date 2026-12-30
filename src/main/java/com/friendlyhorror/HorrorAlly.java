package com.friendlyhorror;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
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
    /** 物陰から覗く向き。0=覗いていない, 1=左, 2=右, 3=忍び足。 */
    private static final EntityDataAccessor<Integer> PEEK = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.INT);
    /** 迫っている顔の型と相手(相手の番号*16+型)。-1=なし。 */
    private static final EntityDataAccessor<Integer> FACE = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.INT);
    /** 今どの敵に、どの傷を負わせたか(敵のID << 6 | 同じ傷を続けて送るための反転 | 傷)。-1=なし */
    private static final EntityDataAccessor<Integer> GORE = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.INT);
    /** 影の輪に囲ませている敵。-1=なし */
    private static final EntityDataAccessor<Integer> HAUNT = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.INT);
    /** 今出している技(通し番号 << 6 | 技の番号+1)。下6桁が0なら無し。元MODの体を動かす時に使う */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.INT);
    /** 技の相手。正=つかんでいる, 負=狙っている, 0=なし(どちらも番号+1) */
    private static final EntityDataAccessor<Integer> PREY = SynchedEntityData.defineId(HorrorAlly.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle"), WALK = RawAnimation.begin().thenLoop("walk"), RUN = RawAnimation.begin().thenLoop("run"),
            CRAWL = RawAnimation.begin().thenLoop("crawl"), APPEAR = RawAnimation.begin().thenPlayAndHold("appear"), PEEK_L = RawAnimation.begin().thenLoop("peek_l"), PEEK_R = RawAnimation.begin().thenLoop("peek_r"),
            STALK = RawAnimation.begin().thenLoop("stalk"), FREEZE = RawAnimation.begin().thenLoop("freeze");
    private static final int APPEAR_TICKS = 24, VANISH_TICKS = 20, OMEN_TICKS = 28, SCARE_TICKS = 30, DOOM_HIT = 32, DOOM_TICKS = 44;

    public final Kind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID owner;
    /** 名札やスポーンエッグで出した個体は立ち去らない。 */
    private boolean stay;
    /** ベリティが変身した姿なら、戦いの後に元へ戻る。 */
    private boolean transformed;
    /** 鏡で呼ばれた個体。世界には保存せず、Summon の記録から出し直す。 */
    private boolean bound;
    /** 敵が居ないのに、遠くから見守りに来た。戦った個体と同じく、去る時に贈り物を置くことがある。 */
    private boolean visiting, fought;
    private int appear, leave, idle, omen, rest, stuck, attackTick;
    private boolean met;
    private final int[] readyAt;
    private Attack current, last;
    private LivingEntity victim, held;
    private double holdForward, holdUp;
    private int inside;
    private boolean floored;
    private final Set<UUID> struck = new HashSet<>();
    /** 投擲などで狙いを付けた地点。 */
    Vec3 mark;
    /** 確定キルの相手と進み具合。負の間は、身代わりにジャンプスケアを受けている。 */
    private Entity doomed;
    private int doom;
    /** 潜んでいる場所、覗く向き、そこに居る期限、見つめられた長さ。 */
    private Vec3 lair;
    private int lean, lairUntil, watched;
    /** 敵を付け回す残りの段階。4=遠くから見ている … 1=すぐ後ろ, 0=付け回していない。 */
    private int stalk, wary;
    private boolean there;
    /** 付け回して襲った後か。仕留めたら、次のはぐれ者へ移る。 */
    private boolean hunting;
    /** 連携技の相棒と、次に仲間へ打たせてよい時刻。 */
    HorrorAlly mate; int nextAssist;
    int nextCut; private int hauntLeft;
    static final int HAUNT_TICKS = 100;
    /** 倒した敵の方を向いて見せつける残り時間と、しぐさ・被弾・回避の次に出してよい時刻。 */
    private int gloat, nextGloat, nextFidget, nextFlinch, nextDodge;
    private Vec3 slain;
    private static final int GLOAT_TICKS = 40, FALL_TICKS = 34;
    boolean low; // クライアント: 頭上が低くて立てない

    public HorrorAlly(EntityType<? extends HorrorAlly> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind; readyAt = new int[kind.attacks.size()];
        setMaxUpStep(1.1f); setPersistenceRequired();
    }

    // ---------------------------------------------------------------- 敵味方
    /** 攻撃してよい相手か。敵対モブ・他MODのホラーと、プレイヤー側を襲っているモブすべて。 */
    public static boolean isHostile(Entity e) {
        if (!(e instanceof LivingEntity) || Foes.protectedFrom(e)) return false;
        if (e.getPersistentData().getLong("fh_foe") > e.level().getGameTime()) return true; // 最近こちら側を傷つけた
        return e instanceof Mob m && isProtected(m.getTarget()) || Foes.born(e);            // 今だれかを襲っているなら種族は問わない
    }
    static boolean isProtected(Entity e) { return e instanceof Player || e instanceof HorrorAlly || e instanceof AbstractVillager || e instanceof OwnableEntity o && o.getOwnerUUID() != null; }

    public Player ward() { Player p = owner == null ? null : level().getPlayerByUUID(owner); return p != null && p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < 96 * 96 ? p : null; }
    public UUID ownerId() { return owner; }
    public LivingEntity held() { return held; }
    /** 1回の攻撃で同じ敵に当てるのを1度きりにする時に使う。 */
    boolean firstHit(LivingEntity e) { return struck.add(e.getUUID()); }
    boolean busy() { return current != null || doomed != null || gloat > 0 || appear > 0 || leave > 0; }

    /** 今の動きをやめて、仲間の技に加われるか。まだ打っていないか、打ち終わった後なら加われる。 */
    boolean joins() { return mate == null && doomed == null && appear == 0 && leave == 0 && stalk == 0 && held == null && !isPassenger() && (current == null || attackTick < current.hits()[0] || attackTick > current.hits()[current.hits().length - 1]); }

    void arrive(Player p, LivingEntity foe) {
        owner = p == null ? null : p.getUUID(); appear = APPEAR_TICKS; entityData.set(APPEARING, true);
        if (foe != null) { setTarget(foe); Moves.face(this, foe); }
    }

    @Override public boolean canAttack(LivingEntity e) { return isHostile(e) && super.canAttack(e); }
    @Override public void setTarget(LivingEntity e) { super.setTarget(e == null || isHostile(e) ? e : null); }

    // ---------------------------------------------------------------- 行動
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .8) { @Override public boolean canUse() { return ward() == null && getTarget() == null && !busy() && super.canUse(); } });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override protected void customServerAiStep() {
        faceStep();
        if (appear > 0) { navigation.stop(); if (--appear == 0) entityData.set(APPEARING, false); return; }
        if (leave > 0) { navigation.stop(); if (--leave == 0) { Moves.fx(this, ParticleTypes.LARGE_SMOKE, position().add(0, 1, 0), 30, .5); discard(); } return; }
        if (doomed != null) { doomStep(); return; }
        carry();
        if (tickCount % 10 == 0 && stalk == 0) provoke();
        if ((kind == Kind.TRUE_FORM || kind == Kind.FALSE_HYDRA) && tickCount % 20 == 0 && ward() != null && (inside = Kind.outdoors(ward()) ? 0 : inside + 1) > 4) { if (bound) Summon.hide(ward(), this); else depart(); return; } // 山のような体は、家や洞窟まで付いて来ない
        if (current != null) { attackStep(); return; }
        if (tickCount % 10 == 0) { Entity u = findUntouchable(); if (u != null) { condemn(u, false); return; } }
        if (gloat()) return;
        LivingEntity t = getTarget();
        if (t != null && (!t.isAlive() || !isHostile(t) || t.distanceToSqr(this) > 48 * 48)) { setTarget(null); t = null; }
        if (t == null && hunting) { hunting = false; if (another()) return; }
        if (t == null && tickCount % 5 == 0) { setTarget(findFoe()); t = getTarget(); }
        if (t != null && stalk > 0) { idle = 0; stalk(t); return; }
        stalk = 0;
        if (t != null) { idle = 0; peek(0); lair = null; if (!shift(t)) fight(t); } else rest();
    }

    // ---------------------------------------------------------------- 確定キルとジャンプスケアの身代わり
    /** 狙えない・傷つかない敵のうち、守る相手に一番近いもの。 */
    private Entity findUntouchable() {
        Entity c = ward() != null ? ward() : this; long now = level().getGameTime();
        return level().getEntities(this, getBoundingBox().inflate(24, 12, 24), e -> !e.isRemoved() && Foes.untouchable(e) && e.getPersistentData().getLong("fh_doom") < now)
                .stream().min((a, b) -> Double.compare(a.distanceToSqr(c), b.distanceToSqr(c))).orElse(null);
    }
    /** 相手を目の前へ引きずり出して必ず消す。scare なら、その前に相手のジャンプスケアを身代わりに受ける。 */
    void condemn(Entity e, boolean scare) {
        release(); stopRiding(); current = null; victim = null; mate = null; omen = appear = 0; entityData.set(APPEARING, false); peek(0); idle = 0;
        navigation.stop(); setSprinting(false);
        doomed = e; doom = scare ? -SCARE_TICKS : 0; e.getPersistentData().putLong("fh_doom", level().getGameTime() + 100);
        Moves.fx(this, ParticleTypes.LARGE_SMOKE, e.position().add(0, 1, 0), 30, .5);
        for (int i = 0; i < 8; i++) { if (roomAhead(e)) break; setYRot(getYRot() + 45); } // 壁の無い向きへ引き出す
        yBodyRot = yHeadRot = getYRot();
        if (e instanceof Mob m) { m.setNoAi(true); m.setTarget(null); }
        e.stopRiding(); e.setNoGravity(true); pin();
        triggerAnim("act", scare ? "startled" : "annihilate");
        playSound(FriendlyHorror.sound(kind, scare ? "hurt" : "omen"), 1.4f, 1);
    }
    boolean occupied() { return doomed != null || leave > 0; }
    /** 身代わり。犯人の実体が無い(画面だけの)ジャンプスケアなら、驚いて傷を負うだけで終わる。 */
    void takeScare(Entity by) {
        if (by != null && !by.isRemoved()) { condemn(by, true); return; }
        appear = 0; entityData.set(APPEARING, false); triggerAnim("act", "startled"); playSound(FriendlyHorror.sound(kind, "hurt"), 1.4f, 1);
        super.hurt(damageSources().magic(), Math.min(getMaxHealth() * .3f, getHealth() - 1));
    }
    private Vec3 grip(Entity e) { return position().add(Moves.facing(this).scale((kind == Kind.FALSE_HYDRA ? 3.2 : 1.3) + Math.min(2, e.getBbWidth()) / 2)); }
    private boolean roomAhead(Entity e) { return level().noCollision(this, AABB.ofSize(grip(e).add(0, 1, 0), .6, 1.8, .6)); }
    private void pin() {
        Vec3 g = grip(doomed); float y = getYRot() + 180; double shake = doom < 0 || doom > 14 ? (random.nextDouble() - .5) * .12 : 0;
        doomed.moveTo(g.x + shake, g.y + (doom > 14 ? .35 : 0), g.z + shake, y, 0); doomed.setYHeadRot(y); doomed.setYBodyRot(y); doomed.setDeltaMovement(Vec3.ZERO); doomed.hurtMarked = true; doomed.fallDistance = 0;
    }
    private void doomStep() {
        navigation.stop(); doom++;
        if (doomed != null && !doomed.isRemoved()) pin();
        if (doom == -SCARE_TICKS + 8) { // 身代わりの一撃。重い傷にはなるが、これで死ぬことはない
            Moves.sfx(this, SoundEvents.WARDEN_SONIC_BOOM, 1.5f); super.hurt(damageSources().magic(), Math.min(getMaxHealth() * .3f, getHealth() - 1));
        }
        if (doom == 0) { triggerAnim("act", "annihilate"); playSound(FriendlyHorror.sound(kind, "omen"), 1.4f, 1); }
        if (doom == DOOM_HIT - 8 && doomed instanceof LivingEntity t) startFace(t);
        if (doom == DOOM_HIT && !doomed.isRemoved()) Moves.annihilate(this, doomed);
        if (doom >= DOOM_TICKS) { doomed = null; doom = 0; rest = 4; }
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
        if (!stay && !hasCustomName() && ++idle > Bond.linger(p, kind)) { if ((fought || visiting) && random.nextBoolean()) Bond.gift(this); depart(); return; }
        if (stay || hasCustomName()) idle = Math.min(idle + 1, 100);
        if (bound && tickCount % 60 == 0) heal(1); // 戦っていない間だけ、ゆっくり治る
        if (p != null) lurk(p); else { peek(0); if (navigation.isDone()) fidget(); }
    }

    // ---------------------------------------------------------------- 潜伏 (隠れて覗きながら付いて来る)
    private void peek(int way) { if (entityData.get(PEEK) != way) entityData.set(PEEK, way); }
    /** 見られている間は凝視したまま動かず、気付かれきる前に消える。見られていない間だけ、次の物陰へ移る。 */
    private void lurk(Player p) {
        double d = distanceTo(p);
        if (seenBy(p)) {
            navigation.stop(); Moves.face(this, p); getLookControl().setLookAt(p, 90, 90);
            if (++watched > (d < 7 ? 8 : 26) * (1 + Bond.level(p, kind))) { watched = 0; slip(hide(p), p); } // なじむほど、見られても長く居る
            return;
        }
        watched = Math.max(0, watched - 1);
        if (lair == null || tickCount > lairUntil || lair.distanceToSqr(p.position()) > 24 * 24) { peek(0); lair = hide(p); if (lair == null) return; }
        double far = Math.sqrt(position().distanceToSqr(lair));
        if (far <= 1.2) { navigation.stop(); setSprinting(false); Moves.face(this, p); getLookControl().setLookAt(p, 90, 90); peek(lean); if (lean == 0) fidget(); return; }
        peek(0); setSprinting(far > 5);
        if (d > 26 || tickCount % 10 == 0 && !navigation.moveTo(lair.x, lair.y, lair.z, 1.25)) slip(lair, p);
    }
    boolean seenBy(LivingEntity p) { return p.getViewVector(1).dot(getEyePosition().subtract(p.getEyePosition()).normalize()) > .55 && p.hasLineOfSight(this); }
    /** 音も無く居場所を変える。 */
    private void slip(Vec3 to, LivingEntity p) {
        if (to == null) return;
        Moves.fx(this, ParticleTypes.SMOKE, position().add(0, 1, 0), 12, .3); navigation.stop();
        teleportTo(to.x, to.y, to.z); lair = to; Moves.face(this, p);
    }
    /** 体は隠れるが少し身を乗り出せば覗ける場所を優先して選ぶ。たまに真後ろに立つ。 */
    private Vec3 hide(Player p) {
        lairUntil = tickCount + 160 + random.nextInt(240); lean = 0;
        if (!visiting && random.nextInt(6) == 0) { Vec3 b = Moves.stand(level(), Moves.behind(p, 3), getType()); if (b != null) { lairUntil = tickCount + 80; return b; } }
        return visiting ? cover(p, 15, 7) : cover(p, 7, 9);
    }
    /** 相手の正面を避けた、near マス以上離れた隠れ場所。 */
    private Vec3 cover(LivingEntity p, double near, double span) {
        lean = 0; Vec3 eye = p.getEyePosition(), best = null; double top = -9;
        for (int i = 0; i < 28; i++) {
            Vec3 q = Moves.stand(level(), Moves.around(p, near + random.nextDouble() * span, 58 + random.nextInt(245)), getType()); if (q == null) continue; // seenBy の視野(約57度)より外だけを探す
            Vec3 chest = q.add(0, 1.2, 0), side = q.subtract(p.position()).multiply(1, 0, 1).normalize().yRot(Mth.HALF_PI).scale(.9);
            boolean hidden = !open(eye, chest), l = open(eye, chest.add(side)), r = open(eye, chest.subtract(side));
            double s = random.nextDouble() + (hidden && (l || r) ? 4 : hidden ? 1 : 0) + (15 - level().getMaxLocalRawBrightness(BlockPos.containing(q))) / 15.;
            if (!level().getEntitiesOfClass(HorrorAlly.class, AABB.ofSize(q, 8, 6, 8), a -> a != this).isEmpty()) s -= 3; // 同じ物陰に固まらない
            if (s > top) { top = s; best = q; lean = !hidden ? 0 : l ? 1 : r ? 2 : 0; }
        }
        return best;
    }
    private boolean open(Vec3 a, Vec3 b) { return level().clip(new ClipContext(a, b, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS; }
    // ---------------------------------------------------------------- 付け回し (敵を遠くから見つめ、見られていない間だけ近寄る)
    private static final double[] RING = {0, 2, 6, 10.5, 16};
    boolean stalking() { return stalk > 0; }
    /** 一度でも襲いかかったか(クライアントでも分かる)。 */
    boolean fought() { return entityData.get(ACT) != 0; }
    /** 敵から遠い物陰に現れて、付け回しを始める。狭い所では、近い段階から始める。立てる場所が無ければ false。 */
    boolean lurkNear(Player p, LivingEntity t) {
        Vec3 at = prowl(t); if (at == null) return false;
        moveTo(at.x, at.y, at.z, 0, 0); arrive(p, t); return true;
    }
    /** 敵の居ない時に、遠くの物陰から見守りに来る。 */
    boolean visit(Player p) {
        visiting = true; Vec3 at = hide(p); if (at == null) return false;
        moveTo(at.x, at.y, at.z, 0, 0); arrive(p, null); lair = at; return true;
    }
    // --- 鏡で呼ばれた個体 ---
    boolean bound() { return bound; }
    boolean transformed() { return transformed; }
    void bind(Player p) { bound = stay = true; watched = -60; arrive(p, null); } // 呼ばれた時だけは、見つめられても3秒は消えない
    void restore(CompoundTag r, long now) { transformed = r.getBoolean("angry"); setHealth(Mth.clamp(r.getFloat("hp") + Math.max(0, now - r.getLong("at")) / 60, 1, getMaxHealth())); }
    void callTo(Player p) { stalk = 0; hunting = false; peek(0); if (doomed != null) return; end(); Vec3 v = null; for (int i = 0; i < 12 && v == null; i++) v = Moves.stand(level(), Moves.around(p, 2 + i * .2, i * 30), getType()); if (v != null) { slip(v, p); lairUntil = tickCount + 60; watched = -60; } }
    @Override public boolean shouldBeSaved() { return !bound && super.shouldBeSaved(); }
    @Override public boolean canChangeDimensions() { return !bound && super.canChangeDimensions(); }
    private Vec3 prowl(LivingEntity t) {
        Vec3 at = null; for (stalk = 5; at == null && --stalk > 1; ) at = cover(t, RING[stalk], RING[stalk] / 4); // stalk は見つかった段階で止まる
        if (at == null) stalk = 0; else { lair = at; there = false; lairUntil = tickCount + 200; met = true; }
        return at;
    }
    /** 1体仕留めた後、群れの次のはぐれ者を付け回す。残りの敵は、姿を見失う。 */
    private boolean another() {
        Player p = ward(); if (p != null && Events.threat(p) != null || stung()) return false;
        java.util.List<Mob> l = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(30, 12, 30), m -> m.isAlive() && isHostile(m) && (p == null || m.getTarget() != p)); Mob n = Events.loner(l);
        Vec3 at = n == null ? null : prowl(n); if (at == null) return false;
        for (Mob m : l) if (m.getTarget() == this) m.setTarget(null);
        setTarget(n); slip(at, n); return true;
    }
    private void stalk(LivingEntity t) {
        Player p = ward(); LivingEntity bad = stung() ? getLastHurtByMob() : tickCount % 5 == 0 && p != null ? Events.threat(p) : null;
        if (bad != null) { stalk = 0; peek(0); lair = null; setTarget(bad); return; } // 守る相手が危なければ、やめて駆けつける
        setSprinting(false); getLookControl().setLookAt(t, 90, 90);
        if (stalk < 3 && tickCount % (stalk * 12) == 0) { Moves.sound(t, SoundEvents.WARDEN_HEARTBEAT, .8f, 1.2f); Moves.fx(this, ParticleTypes.SPLASH, t.getEyePosition(), 4, .2); } // 近づくほど動悸が速くなる
        int left = lairUntil - tickCount;
        if (there && left == 26 && (stalk == 1 || random.nextFloat() < .4f)) { wary = tickCount + 26; playSound(level().getBlockState(blockPosition().below()).getSoundType(level(), blockPosition().below(), this).getStepSound(), .9f, .6f); } // 時々、気配を立てる。敵は音のした方を振り返る
        if (tickCount < wary && t instanceof Mob m && Moves.light(t)) { m.getNavigation().stop(); m.getLookControl().setLookAt(this, 14, 40); }
        if (seenBy(t)) { // 見られたら、足を上げたまま固まる。正体を見定められる前に消えて、もっと近くに居る
            if (stalk == 1) { pounce(t); return; } // 振り向いたら、もう目の前に居る
            navigation.stop(); Moves.face(this, t); peek(3); if (++watched > 16) { watched = 0; closer(t); if (stalk > 0) { slip(lair, t); there = false; } }
            return;
        }
        watched = Math.max(0, watched - 1);
        if (there) { navigation.stop(); Moves.face(this, t); peek(lean == 0 ? 3 : lean); if (left <= 0) closer(t); return; }
        if (lair.distanceToSqr(position()) < 1.4) { there = true; lairUntil = tickCount + (stalk == 1 ? 30 : 30 + stalk * 15 + random.nextInt(50)); return; }
        peek(3); if (left <= 0 || tickCount % 10 == 0 && !navigation.moveTo(lair.x, lair.y, lair.z, .65)) slip(lair, t);
    }
    /** 次の段階へ。真後ろまで来ていれば襲いかかる。 */
    private void closer(LivingEntity t) {
        there = false; lairUntil = tickCount + 160; Dread.add(t, 9, this);
        lair = --stalk > 1 ? cover(t, RING[stalk], RING[stalk] / 4) : stalk == 1 ? back(t) : null; if (stalk == 1) lean = 0;
        if (lair == null) pounce(t);
    }
    /** 真後ろ。壁などで立てなければ、そこから左右へずらす。 */
    private Vec3 back(LivingEntity t) {
        Vec3 v = null; for (int i = 0; i < 9 && v == null; i++) v = Moves.stand(level(), Moves.around(t, RING[1], 180 + (i % 2 == 0 ? 20 : -20) * i), getType());
        return v;
    }
    /** 付け回しの終わり。真後ろから、ジャンプスケアか拘束で始める。 */
    private void pounce(LivingEntity t) {
        stalk = 0; hunting = true; lair = null; peek(0); rest = 0; if (distanceTo(t) > 4 && back(t) != null) slip(back(t), t);
        double d = Math.max(0, distanceTo(t) - t.getBbWidth() / 2); Moves.terror(this, t, 50);
        List<Attack> l = kind.attacks.stream().filter(a -> (Face.has(a.id()) || ExtraMoves.BINDS.contains(a.id())) && d >= a.min() && d <= a.max() && a.when().test(this)).toList();
        if (!l.isEmpty()) begin(l.get(random.nextInt(l.size())), t);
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
        boolean prey = Dread.prey(t); // 逃げる相手は走って追わない。歩いているのに、逃げた先にもう居る
        if (prey && d > 6 && tickCount >= nextCut && t.getDeltaMovement().horizontalDistanceSqr() > 1e-3 && cutOff(t)) return;
        if (rest > 0) rest--;
        else { Attack a = choose(t, d); if (a != null) { begin(a, CounterMoves.IDS.contains(a.id()) ? getLastHurtByMob() : t); return; } }
        setSprinting(d > 4 && !prey);
        double before = navigation.isDone() ? 1 : 0;
        if (tickCount % 5 == 0) navigation.moveTo(t, prey ? .85 : 1.15);
        stuck = d > 3 && before == 1 || !hasLineOfSight(t) ? stuck + 1 : Math.max(0, stuck - 2);
        if (stuck > 50) {
            stuck = 0;
            if (!Moves.teleport(this, Moves.around(t, 2, random.nextInt(360)), t)) { glare(t); stuck = 1; } // 空中や足場の無い敵は睨んで引きずり下ろす
        }
    }
    /** 逃げていく敵の行く手に立つ。 */
    boolean cutOff(LivingEntity t) {
        Vec3 v = t.getDeltaMovement().multiply(1, 0, 1).normalize(), to = null; for (int i = 0; i < 3 && to == null; i++) to = Moves.stand(level(), t.position().add(v.scale(5 - i)), getType());
        if (to == null) return false;
        nextCut = tickCount + 100; slip(to, t); lair = null; if (t instanceof Mob m) m.getNavigation().stop(); glare(t); Dread.add(t, 20, this); return true;
    }
    /** 最初に敵と目が合った時の「間」。首をかしげて凝視し、敵を怯えさせる。 */
    private void glare(LivingEntity t) {
        omen = OMEN_TICKS; Moves.face(this, t); triggerAnim("act", "omen"); playSound(FriendlyHorror.sound(kind, "omen"), 1.2f, 1); Moves.terror(this, t, 50);
    }
    private void pullDown(LivingEntity t) {
        if (distanceTo(t) > 32) { setTarget(null); return; }
        Moves.hit(this, t, 5, 0); Moves.fx(this, ParticleTypes.LARGE_SMOKE, t.position(), 20, .5);
        if (!Moves.light(t)) return; // ボスは睨まれて傷つくだけ
        t.setDeltaMovement(position().subtract(t.position()).normalize().scale(1.3)); t.hurtMarked = true;
    }

    private Attack choose(LivingEntity t, double d) {
        List<Attack> l = kind.attacks; int sum = 0; int[] w = new int[l.size()];
        for (int i = 0; i < w.length; i++) {
            Attack a = l.get(i);
            if (tickCount < readyAt[i] || d < a.min() || d > a.max() || !a.when().test(this) || a != last && d > 4 && !hasLineOfSight(t)) continue;
            if (a.id().equals("helper_heal")) return a; // 守る相手が弱っている間しか候補に残らない。くじ引きにせず、すぐ治す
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
        navigation.stop(); setSprinting(false); Moves.face(this, t); triggerAnim("act", a.id()); entityData.set(ACT, (entityData.get(ACT) >> 6) + 1 << 6 | kind.attacks.indexOf(a) + 1);
        DuoMoves.join(this, a, t);
    }
    private void attackStep() {
        attackTick++; navigation.stop();
        if (!victim.isAlive() || !isHostile(victim)) { // 相手が倒れたら、残りの動きは近くの敵へ
            release(); stopRiding(); LivingEntity n = findFoe();
            if (n == null || n.distanceTo(this) > current.max() + 2) { if (attackTick >= current.len()) end(); return; }
            victim = n;
        }
        if (held == null && !isPassenger()) { getLookControl().setLookAt(victim, 40, 40); if (attackTick < current.hits()[current.hits().length - 1]) Moves.face(this, victim); }
        for (int i = 0; i < current.hits().length; i++) if (current.hits()[i] == attackTick) { swing(InteractionHand.MAIN_HAND); current.act().run(this, victim, i); if (current != null && i == current.hits().length - 1 && faceLeft == 0 && Face.has(current.id()) && victim.isAlive()) Moves.jumpscare(this, victim); }
        if (attackTick >= current.len()) end();
    }
    private void end() { release(); stopRiding(); current = null; victim = null; mate = null; rest = Math.max(4, faceLeft) + random.nextInt(8); }

    void hold(LivingEntity e, double forward, double up) { release(); held = e; double g = kind.grow(), w = e.getBbWidth() / 2, h = e.getBbHeight() / 2; holdForward = Math.signum(forward) * ((Math.abs(forward) + w) * g - w); holdUp = up > 0 ? (up + h) * g - h : up; } // 大きい体では、相手の体の中心が手の位置に来るように持つ
    /** つかんだ相手を仰向けに押し倒す。放すと起き上がる。 */
    void floor() { if (held != null && held.getPose() == Pose.STANDING) { floored = true; held.setPose(Pose.SLEEPING); } }
    void release() { if (held != null) { if (floored) held.setPose(Pose.STANDING); floored = false; held.fallDistance = (float) Math.min(0, 3 - holdUp); held = null; } } // 背の高い体から落としても、落下の痛みは増やさない
    double holdReach() { return Math.hypot(holdForward, holdUp); }
    /** つかんだ敵を手元に留める。壁の中へは押し込まない。 */
    private void carry() {
        if (held == null) return;
        double far = Math.max(7 * kind.grow(), holdReach() + 4); if (!held.isAlive() || held.distanceToSqr(this) > far * far) { release(); return; }
        double f = holdForward + Math.signum(holdForward) * held.getBbWidth() / 2;
        Vec3 to = position().add(Moves.facing(this).scale(f)).add(0, holdUp, 0);
        Vec3 way = to.subtract(held.position()); if (way.length() > 1.5) to = held.position().add(way.normalize().scale(1.5)); // 一瞬で手元へ飛ばさず、持ち上げていく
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
        n.moveTo(getX(), getY(), getZ(), getYRot(), 0); n.owner = owner; n.stay = stay; n.bound = bound; n.fought = fought; n.transformed = k == Kind.VERITY_DEMON; n.met = true;
        if (hasCustomName()) n.setCustomName(getCustomName());
        n.setHealth(n.getMaxHealth() * Math.max(.6f, getHealth() / getMaxHealth())); n.appear = APPEAR_TICKS; n.entityData.set(APPEARING, true); n.setTarget(getTarget());
        Moves.fx(this, ParticleTypes.SQUID_INK, position().add(0, .8, 0), 40, .6); level().addFreshEntity(n); n.playSound(FriendlyHorror.sound(k, "omen"), 1.4f, 1); discard();
        if (bound && level().getPlayerByUUID(owner) != null) Summon.keep(level().getPlayerByUUID(owner), n);
        return n;
    }

    // ---------------------------------------------------------------- 耐久・操作
    @Override public boolean hurt(DamageSource s, float amount) {
        Entity by = s.getEntity();
        if (by instanceof HorrorAlly || s.is(DamageTypes.IN_WALL) || s.is(DamageTypeTags.IS_FALL)) return false;
        if (by instanceof Player p && !p.isShiftKeyDown()) return false; // 乱戦での誤爆防止。スニーク中なら攻撃できる
        if (level().isClientSide) return super.hurt(s, amount);
        if (evade(s, by)) return false;
        boolean ok = super.hurt(s, amount); if (ok && by instanceof Player p) Bond.add(p, kind, -3);
        if (ok && isAlive()) { gloat = 0; if (still() && omen == 0 && tickCount >= nextFlinch) { nextFlinch = tickCount + 25; triggerAnim("act", by != null && Moves.dir(this, by).dot(Moves.facing(this)) < 0 ? "flinch_b" : "flinch"); } }
        return ok;
    }
    // ---------------------------------------------------------------- 仕草 (しぐさ・被弾・回避・見せつけ・倒れ方)
    private boolean still() { return current == null && doomed == null && appear == 0 && leave == 0; }
    /** たった今、敵に手を出された。反撃技はこの間だけ使える。 */
    boolean stung() { LivingEntity e = getLastHurtByMob(); return e != null && e.isAlive() && tickCount - getLastHurtByMobTimestamp() < 60 && isHostile(e) && distanceTo(e) < 24; }
    /** 手の空いている時だけ、たまに身をかわす。間隔があるので、かわし続けることはできない。 */
    private boolean evade(DamageSource s, Entity by) {
        if (!(by instanceof LivingEntity f) || getTarget() == null || !still() || omen > 0 || tickCount < nextDodge || s.is(DamageTypeTags.IS_EXPLOSION) || !isHostile(f) || random.nextFloat() > .4f) return false;
        boolean left = random.nextBoolean(); Vec3 v = Moves.dir(this, f).yRot(left ? Mth.HALF_PI : -Mth.HALF_PI);
        if (level().getBlockState(BlockPos.containing(position().add(v.scale(1.6))).below()).getCollisionShape(level(), blockPosition()).isEmpty()) return false; // 崖や溶岩へは跳ばない
        nextDodge = tickCount + 100; gloat = 0; rest = Math.max(rest, 7); setLastHurtByMob(f); navigation.stop();
        Moves.face(this, f); Moves.push(this, v.scale(.55)); triggerAnim("act", left ? "dodge_l" : "dodge_r"); Moves.dust(this, 6); return true;
    }
    @Override public boolean killedEntity(ServerLevel l, LivingEntity t) { slain = t.position(); fought = true; Bond.add(ward(), kind, mate == null ? 1 : 2); return super.killedEntity(l, t); }
    /** 倒した敵を見下ろして、残りの敵に見せつける。 */
    private boolean gloat() {
        if (slain != null) {
            if (gloat == 0 && tickCount >= nextGloat && slain.distanceToSqr(position()) < 64) {
                gloat = GLOAT_TICKS; nextGloat = tickCount + 300; Vec3 d = slain.subtract(position()); peek(0); setSprinting(false);
                if (d.horizontalDistanceSqr() > .04) { setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90); yBodyRot = yHeadRot = getYRot(); }
                triggerAnim("act", "gloat"); playSound(FriendlyHorror.sound(kind, "omen"), 1.1f, 1);
            }
            slain = null;
        }
        if (gloat == 0) return false;
        navigation.stop(); if (--gloat == GLOAT_TICKS / 2) for (LivingEntity e : Moves.foes(this, position(), 9)) Moves.terror(this, e, 60);
        return true;
    }
    /** 待っている間の、そのキャラらしいしぐさ。 */
    private void fidget() {
        if (tickCount < nextFidget) return;
        if (nextFidget > 0) triggerAnim("act", "fidget");
        nextFidget = tickCount + 200 + random.nextInt(260);
    }
    @Override protected void tickDeath() { if (++deathTime >= FALL_TICKS && !level().isClientSide && !isRemoved()) { level().broadcastEntityEvent(this, (byte) 60); remove(RemovalReason.KILLED); } }
    /** 足元が画面の外でも、背の高い体は描く。 */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(kind.tall * .5, 0, kind.tall * .5).expandTowards(0, kind.tall, 0); }
    @Override public void remove(RemovalReason r) { release(); super.remove(r); } // 消える時に、つかんだ相手を倒れたまま残さない
    @Override public void die(DamageSource s) { release(); stopRiding(); if (doomed != null && !doomed.isRemoved()) Moves.annihilate(this, doomed); super.die(s); if (!level().isClientSide) { triggerAnim("act", "fall"); if (bound) Summon.died(this); } } // 道連れ
    @Override protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (!p.getItemInHand(hand).isEmpty() || hand != InteractionHand.MAIN_HAND || owner != null && !owner.equals(p.getUUID())) return super.mobInteract(p, hand);
        if (level().isClientSide || leave > 0) return InteractionResult.sidedSuccess(level().isClientSide);
        if (!p.isShiftKeyDown()) Bond.show(p, this); else if (bound) Summon.putAway(p, this); else depart();
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance d, MobSpawnType type, SpawnGroupData g, CompoundTag tag) {
        if (type == MobSpawnType.SPAWN_EGG || type == MobSpawnType.COMMAND || type == MobSpawnType.DISPENSER) { stay = true; arrive(l.getNearestPlayer(this, 16), null); }
        return super.finalizeSpawn(l, d, type, g, tag);
    }
    /** 元MODが無く独自デザインで出ている時は、名前も独自のものにする。 */
    @Override public net.minecraft.sounds.SoundSource getSoundSource() { return net.minecraft.sounds.SoundSource.VOICE; } // Moves.sound と同じ目印
    @Override protected Component getTypeName() { return kind.title(); }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean isPushable() { return held == null && super.isPushable(); }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(APPEARING, false); entityData.define(PEEK, 0); entityData.define(FACE, -1); entityData.define(GORE, -1); entityData.define(HAUNT, -1); entityData.define(ACT, 0); entityData.define(PREY, 0); }
    int actAt;
    Attack act() { int i = entityData.get(ACT) & 63; return i == 0 ? null : kind.attacks.get(i - 1); }
    LivingEntity prey() { int i = entityData.get(PREY); return i != 0 && level().getEntity(Math.abs(i) - 1) instanceof LivingEntity e ? e : null; }
    boolean holding() { return entityData.get(PREY) > 0; }
    // --- ジャンプスケアの顔。faceAt と headAt は描画側だけが使う ---
    int hauntAt; int faceAt; float bow; org.joml.Vector3f headAt, waistAt; private int faceLeft; private final java.util.Map<Runnable, Integer> later = new java.util.LinkedHashMap<>();
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> k) { super.onSyncedDataUpdated(k); if (FACE.equals(k)) faceAt = tickCount; if (HAUNT.equals(k)) hauntAt = tickCount; if (ACT.equals(k)) actAt = tickCount;
        if (GORE.equals(k) && level().isClientSide && entityData.get(GORE) >= 0 && level().getEntity(entityData.get(GORE) >> 6) instanceof LivingEntity t) Gore.record(this, t, Gore.values()[entityData.get(GORE) & 31]);
    }
    // --- 残酷な攻撃の傷。1 tick に1つずつ、見ている人へ送る ---
    private final java.util.Queue<Integer> gore = new java.util.ArrayDeque<>(); private int flip;
    void gore(LivingEntity t, Gore g) { gore.add(t.getId() << 6 | g.ordinal()); }

    Face face() { int v = entityData.get(FACE); return v < 0 ? null : Face.values()[v & 15]; }
    Entity faced() { return level().getEntity(entityData.get(FACE) >> 4); }
    Face startFace(LivingEntity t) { Face f = Face.of(kind, current == null ? "" : current.id()); entityData.set(FACE, t.getId() << 4 | f.ordinal()); faceLeft = Face.TICKS; return f; }
    /** 心の折れた敵を、自分と同じ姿の影で囲む。 */
    void haunt(LivingEntity t) { if (hauntLeft > 0) return; hauntLeft = HAUNT_TICKS; entityData.set(HAUNT, t.getId()); Moves.sound(t, SoundEvents.SOUL_ESCAPE, 2, .5f); t.playSound(FriendlyHorror.sound(kind, "ambient"), 1.2f, .7f); }
    Entity haunted() { int i = entityData.get(HAUNT); return i < 0 ? null : level().getEntity(i); }
    void later(int ticks, Runnable r) { later.put(r, tickCount + ticks); }
    private void faceStep() {
        if (!gore.isEmpty()) entityData.set(GORE, gore.poll() | (flip ^= 32));
        if (faceLeft > 0 && --faceLeft == 0) entityData.set(FACE, -1);
        if (faceLeft > 4 && faced() instanceof LivingEntity t && isHostile(t)) Moves.lookAt(t, this); // 怯えて逃げ出す前に、目をそらせない間がある
        for (Runnable r : java.util.List.copyOf(later.keySet())) if (tickCount >= later.get(r)) { later.remove(r); r.run(); }
    }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); if (owner != null) t.putUUID("Ward", owner); t.putBoolean("Stay", stay); t.putBoolean("Transformed", transformed); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); owner = t.hasUUID("Ward") ? t.getUUID("Ward") : null; stay = t.getBoolean("Stay"); transformed = t.getBoolean("Transformed"); }

    @Override protected SoundEvent getAmbientSound() { return FriendlyHorror.sound(kind, "ambient"); }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return FriendlyHorror.sound(kind, "hurt"); }
    @Override protected SoundEvent getDeathSound() { return FriendlyHorror.sound(kind, "death"); }
    @Override public int getAmbientSoundInterval() { return 240; }

    // ---------------------------------------------------------------- アニメーション
    @Override public void aiStep() {
        super.aiStep(); updateSwingTime();
        if (!level().isClientSide && current != null && (held != null || isPassenger())) { yBodyRot = yHeadRot = getYRot(); setXRot(0); } // 捕まえている間に、よそ見をして体ごと横を向かない
        if (!level().isClientSide) { int i = entityData.get(ACT); if (current == null && (i & 63) != 0) entityData.set(ACT, i & ~63); entityData.set(PREY, held != null ? held.getId() + 1 : current != null && victim != null ? -victim.getId() - 1 : 0); }
        if (hauntLeft > 0 && --hauntLeft == 0) entityData.set(HAUNT, -1);
        if (level().isClientSide && kind.tall > 2.5f && tickCount % 4 == 0)
            low = BlockPos.betweenClosedStream(BlockPos.containing(getX(), getY() + getBbHeight() + .1, getZ()), BlockPos.containing(getX(), getY() + kind.tall + (kind == Kind.TANGLE ? .9 : -.1), getZ())).anyMatch(q -> !level().getBlockState(q).is(net.minecraft.tags.BlockTags.LEAVES) && !level().getBlockState(q).getCollisionShape(level(), q).isEmpty()); // 木の葉は押し分けて立つ
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar r) {
        r.add(new AnimationController<>(this, "move", 4, s -> s.setAndContinue(entityData.get(APPEARING) ? APPEAR : low ? CRAWL : entityData.get(PEEK) == 1 ? PEEK_L : entityData.get(PEEK) == 2 ? PEEK_R : entityData.get(PEEK) == 3 ? s.isMoving() ? STALK : FREEZE : !s.isMoving() ? IDLE : isSprinting() ? RUN : WALK)));
        AnimationController<HorrorAlly> act = new AnimationController<>(this, "act", 2, s -> PlayState.STOP);
        for (Attack a : kind.attacks) act.triggerableAnim(a.id(), RawAnimation.begin().thenPlay(a.id()));
        for (String n : new String[]{"omen", "startled", "annihilate", "fidget", "flinch", "flinch_b", "dodge_l", "dodge_r", "gloat"}) act.triggerableAnim(n, RawAnimation.begin().thenPlay(n));
        act.triggerableAnim("fall", RawAnimation.begin().thenPlayAndHold("fall"));
        r.add(act.triggerableAnim("vanish", RawAnimation.begin().thenPlayAndHold("vanish")));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
