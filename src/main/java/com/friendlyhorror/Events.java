package com.friendlyhorror;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 出現条件と、敵に掛かる恐怖・狂気の中身。 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID)
public final class Events {
    private Events() {}

    // ================================================================ 出現
    /** 助けに来る。来られない理由(上限・再出現待ち・同種が既に居る・足場なし)があれば null。 */
    static HorrorAlly summon(Player p, Kind k, LivingEntity foe) {
        return free(p, k) ? enter(p, k, foe) : null;
    }
    private static boolean free(Player p, Kind k) { return free(p, k, k == Kind.HEROBRINE); } // 瀕死の救援だけは待たない
    private static boolean free(Player p, Kind k, boolean urgent) {
        Level l = p.level(); CompoundTag d = p.getPersistentData(); long now = l.getGameTime();
        if (l.isClientSide || !p.isAlive() || p.isSpectator() || !k.present() || k == Kind.TRUE_FORM && !Kind.roomy(p) || FriendlyHorror.DISABLED.get().contains(k.id)) return false;
        if (now < d.getLong("fh_" + k.id) || !urgent && now < d.getLong("fh_any")) return false;
        List<HorrorAlly> here = l.getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(64), a -> a.isAlive());
        if (here.stream().filter(a -> p.getUUID().equals(a.ownerId()) && !a.bound()).count() >= FriendlyHorror.MAX_ALLIES.get()) return false;
        return here.stream().noneMatch(a -> Bond.key(a.kind).equals(Bond.key(k)));
    }
    /** 今すぐ助けが要る時の、その相手。さっき傷つけてきた敵か、狙っている8マス以内の敵。居なければ null。 */
    static LivingEntity threat(Player p) {
        LivingEntity by = p.getLastHurtByMob();
        if (by != null && by.isAlive() && p.tickCount - p.getLastHurtByMobTimestamp() < 100 && HorrorAlly.isHostile(by)) return by;
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(8), m -> m.isAlive() && m.getTarget() == p && HorrorAlly.isHostile(m)).stream().min((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p))).orElse(null);
    }
    /** 仲間から一番離れている1体。群れは、はぐれた者から消える。 */
    static Mob loner(List<Mob> l) {
        Mob b = null; double far = -1;
        for (Mob m : l) { double d = 1e6 + m.getRandom().nextDouble(); for (Mob o : l) if (o != m) d = Math.min(d, o.distanceToSqr(m)); if (d > far) { far = d; b = m; } }
        return b;
    }
    /** 危なくない時でも、離れた所に敵が見えていれば、1体がその敵を付け回しに来る。敵から遠く、敵の見ていない所に現れる。 */
    static HorrorAlly stalk(Player p) {
        Level l = p.level(); CompoundTag d = p.getPersistentData(); long now = l.getGameTime(); int wait = FriendlyHorror.STALK_COOLDOWN.get();
        if (wait < 0 || now < d.getLong("fh_stalk") || threat(p) != null) return null;
        List<Mob> far = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40, 20, 40), m -> m.isAlive() && m.distanceTo(p) > 14 && HorrorAlly.isHostile(m) && p.hasLineOfSight(m));
        List<Kind> any = new ArrayList<>(Kind.all()); any.removeIf(k -> k == Kind.VERITY_DEMON || !free(p, k)); if (far.isEmpty() || any.isEmpty()) return null;
        Mob foe = loner(far); Kind k = any.get(p.getRandom().nextInt(any.size()));
        HorrorAlly a = FriendlyHorror.TYPES.get(k).get().create(l); if (a == null || !a.lurkNear(p, foe)) return null;
        l.addFreshEntity(a); d.putLong("fh_stalk", now + wait * 20L);
        if (k != Kind.HEROBRINE) d.putLong("fh_" + k.id, now + Bond.wait(p, k, FriendlyHorror.KIND_COOLDOWN.get())); // 瀕死の救援は、これで待たせない
        p.displayClientMessage(Component.translatable("stalk." + FriendlyHorror.ID, foe.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
        return a;
    }
    /** とりつかれた仲の者は、死にそうになれば、条件に関わらず1体が駆けつける。 */
    static HorrorAlly rescue(Player p, LivingEntity foe) {
        List<Kind> l = new ArrayList<>(Kind.all()); l.removeIf(k -> Bond.level(p, k) < Bond.RESCUE || !free(p, k, true)); if (l.isEmpty()) return null;
        return enter(p, l.get(p.getRandom().nextInt(l.size())), foe);
    }
    /** 相棒は、敵が居なくても、時々遠くから見守りに来る。 */
    static HorrorAlly visit(Player p) {
        List<Kind> l = new ArrayList<>(Kind.all()); l.removeIf(k -> k == Kind.VERITY_DEMON || Bond.level(p, k) < Bond.WATCH || !free(p, k)); if (l.isEmpty()) return null;
        Kind k = l.get(p.getRandom().nextInt(l.size())); HorrorAlly a = FriendlyHorror.TYPES.get(k).get().create(p.level()); if (a == null || !a.visit(p)) return null;
        p.level().addFreshEntity(a); p.getPersistentData().putLong("fh_" + k.id, p.level().getGameTime() + Bond.wait(p, k, FriendlyHorror.KIND_COOLDOWN.get()));
        a.playSound(FriendlyHorror.sound(k, "ambient"), 1.4f, .8f); p.displayClientMessage(Component.translatable("bond." + FriendlyHorror.ID + ".watch").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
        return a;
    }
    /** 戦っている者の相棒を呼び込む。揃えば連携技が出る。 */
    static HorrorAlly partner(Player p, LivingEntity foe) {
        for (HorrorAlly a : p.level().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(32), a -> a.isAlive() && p.getUUID().equals(a.ownerId()) && !a.stalking() && a.getTarget() != null))
            for (Kind k : Kind.all()) if (DuoMoves.partners(a.kind.id).contains(k.id)) { HorrorAlly b = summon(p, k, foe); if (b != null) return b; }
        return null;
    }
    /** 条件や上限を見ずに登場させる。 */
    static HorrorAlly enter(Player p, Kind k, LivingEntity foe) {
        Level l = p.level(); CompoundTag d = p.getPersistentData(); long now = l.getGameTime();
        var type = FriendlyHorror.TYPES.get(k).get(); Vec3 at = null;
        LivingEntity c = foe != null && foe.distanceTo(p) < 24 ? foe : p;
        for (int i = 0; i < 16 && at == null; i++) at = Moves.stand(l, i == 0 && c == foe ? Moves.behind(foe, 3) : Moves.around(i < 8 ? c : p, 2.5 + i % 8 * .6, p.getRandom().nextInt(360)), type); // まず敵の背後。足場が無ければプレイヤーのそば
        HorrorAlly a = at == null ? null : type.create(l); if (a == null) return null;
        a.moveTo(at.x, at.y, at.z, 0, 0); a.arrive(p, foe); l.addFreshEntity(a);
        d.putLong("fh_" + k.id, now + Bond.wait(p, k, FriendlyHorror.KIND_COOLDOWN.get())); d.putLong("fh_any", now + FriendlyHorror.ANY_COOLDOWN.get() * 20L);
        a.playSound(FriendlyHorror.sound(k, "omen"), 1.6f, 1);
        p.displayClientMessage(Component.translatable("arrive." + FriendlyHorror.ID + "." + k.id).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
        if (k == Kind.HEROBRINE) { Moves.effect(p, MobEffects.DAMAGE_RESISTANCE, 120, 1); Moves.effect(p, MobEffects.REGENERATION, 120, 1); }
        return a;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void damaged(LivingDamageEvent e) {
        LivingEntity v = e.getEntity(); Entity by = e.getSource().getEntity();
        if (v.level().isClientSide) return;
        if (by instanceof HorrorAlly && v instanceof NeutralMob) v.getPersistentData().putLong("fh_foe", v.level().getGameTime() + 200); // 一度交戦した中立モブとは決着まで戦う
        if (by instanceof Mob && HorrorAlly.isProtected(v) && !Foes.protectedFrom(by)) by.getPersistentData().putLong("fh_foe", v.level().getGameTime() + 600); // こちら側を傷つけたモブは、種族を問わず敵
        if (!(by instanceof LivingEntity foe)) return;
        if (v instanceof Player p) {
            if (!HorrorAlly.isHostile(foe)) return;
            if (p.getHealth() - e.getAmount() <= p.getMaxHealth() * .35f) { summon(p, Kind.HEROBRINE, foe); rescue(p, foe); }
            if (e.getSource().is(DamageTypeTags.IS_EXPLOSION)) summon(p, Kind.GREEN_STEVE, foe);
            else if (e.getSource().getDirectEntity() instanceof Projectile) summon(p, Kind.ENTITY_303, foe);
            else if (Moves.dir(p, foe).dot(Moves.facing(p)) < -.3) summon(p, Kind.VERITY, foe);
        } else if (HorrorAlly.isHostile(foe)) {
            Kind k = v instanceof OwnableEntity o && o.getOwnerUUID() != null || v instanceof Animal && v.isBaby() || v instanceof AbstractVillager && v.isBaby() ? Kind.HACHISHAKU
                    : v instanceof AbstractVillager || v instanceof IronGolem || v instanceof Animal ? Kind.GOATMAN : null;
            Player p = k == null ? null : v.level().getNearestPlayer(v, 28);
            if (p != null) summon(p, k, foe);
        }
    }

    @SubscribeEvent
    static void killed(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !HorrorAlly.isHostile(e.getEntity())) return;
        CompoundTag d = p.getPersistentData(); long now = p.level().getGameTime();
        int n = now - d.getLong("fh_kill_at") < 200 ? d.getInt("fh_kills") + 1 : 1; // 10秒以内に次を倒すと連続扱い
        d.putInt("fh_kills", n); d.putLong("fh_kill_at", now);
        if (n >= 4) summon(p, Kind.KUCHISAKE, nearestHunter(p, 24));
        for (HorrorAlly a : p.level().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(20), a -> a.isAlive() && p.getUUID().equals(a.ownerId()))) Bond.add(p, a.kind, 1); // そばで見ていた者とも、なじむ
    }

    @SubscribeEvent
    static void sleeping(PlayerSleepInBedEvent e) {
        Player p = e.getEntity(); if (p.level().isClientSide || p.level().isDay()) return;
        p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(8, 5, 8), m -> HorrorAlly.isHostile(m) && m.isPreventingPlayerRest(p)).stream().findFirst().ifPresent(m -> summon(p, Kind.NULL_ENTITY, m));
    }

    private static LivingEntity nearestHunter(Player p, double r) {
        LivingEntity b = null;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(r), HorrorAlly::isHostile)) if (b == null || m.distanceToSqr(p) < b.distanceToSqr(p)) b = m;
        return b;
    }

    @SubscribeEvent
    static void watch(TickEvent.PlayerTickEvent e) { if (e.phase == TickEvent.Phase.END && e.player.tickCount % 10 == 0 && !e.player.level().isClientSide) check(e.player); }
    /** 0.5秒ごとに、プレイヤーを狙っている敵の数や状況を見る。 */
    static void check(Player p) { check(p, true); }
    static void check(Player p, boolean borrowed) {
        Level l = p.level(); CompoundTag d = p.getPersistentData();
        List<Mob> hunters = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32, 16, 32), m -> m.isAlive() && (m.getTarget() == p || Foes.horror(m)) && HorrorAlly.isHostile(m)); // 他MODのホラーは標的を持たないので、居るだけで狙われている扱い
        int hunted = hunters.isEmpty() ? Math.max(0, d.getInt("fh_hunted") - 20) : d.getInt("fh_hunted") + 10;
        int hiding = !hunters.isEmpty() && p.isCrouching() ? d.getInt("fh_hiding") + 10 : 0;
        d.putInt("fh_hunted", hunted); d.putInt("fh_hiding", hiding);
        if (borrowed && p.getRandom().nextInt(40) == 0) stalk(p); // 平均20秒に1回の機会
        if (borrowed && hunters.isEmpty() && p.getRandom().nextInt(300) == 0) visit(p); // 平均2分半に1回の機会
        Kind.Hunt hunt = look(p, hunters, hunted, hiding); if (hunt == null) return;
        Mob near = hunt.near(); int n = hunters.size(); boolean sky = hunt.sky();
        if (borrowed && p.getRandom().nextInt(20) == 0) partner(p, near); // 平均10秒に1回の機会
        if (borrowed && p.getRandom().nextBoolean()) rifts(hunt); // どちらが先に見つけるかは運次第
        for (Mob m : hunters) if (m instanceof Creeper c && c.getSwellDir() > 0 && c.distanceTo(p) < 8) { summon(p, Kind.KUNEKUNE, c); break; }
        if (p.isSprinting() && p.getHealth() < p.getMaxHealth() * .7f && near.distanceTo(p) < 14) summon(p, Kind.TEKETEKE, near);
        if (hiding >= 60) summon(p, Kind.STEVE_DWELLER, near);
        if (hunt.abyss() && n >= 3) summon(p, Kind.ABADDON, near); // 地底の暗闇ではケイブ・ドゥエラーの条件も満たすので、条件の厳しい方を先に見る
        if (!sky && p.getY() < l.getSeaLevel() && l.getMaxLocalRawBrightness(p.blockPosition()) <= 7 && n >= 2) summon(p, Kind.CAVE_DWELLER, near);
        if (sky && n >= 6) summon(p, Kind.GIANT_ALEX, near);
        if (sky && n >= 4 && (!l.isDay() || l.isRaining())) summon(p, Kind.FOG_MAN, near);
        if (hunted >= 300) summon(p, Kind.PARALLEL_STALKER, near);
        if (hunt.unseen() && hunt.near(9)) summon(p, Kind.KNELL, near);
        if (hunt.types() >= 3) summon(p, Kind.SHOWMAN, near);
        if (n >= 3 && hunt.types() == 1) summon(p, Kind.BORROWED_VOICE, near);
        if (hunt.near(16) && hunt.door()) summon(p, Kind.DOORWALKER, near);
        if (n >= 8) { List<Kind> any = new ArrayList<>(Kind.all()); any.remove(Kind.VERITY_DEMON); Collections.shuffle(any); for (Kind k : any) if (summon(p, k, near) != null) break; }
        if (borrowed) rifts(hunt);
    }
    static Kind.Hunt look(Player p, List<Mob> hunters, int hunted, int hiding) {
        if (hunters.isEmpty()) return null;
        hunters.sort((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p)));
        return new Kind.Hunt(p, hunters, hunters.get(0), hunted, hiding, Kind.outdoors(p));
    }
    /** 元MODから借りた怪物と実在のキャラクターたちは、条件に合うものの中から無作為に1体。 */
    private static void rifts(Kind.Hunt h) {
        List<Kind> l = new ArrayList<>(Kind.all()); l.removeIf(k -> k.call == null || !k.call.test(h)); Collections.shuffle(l);
        for (Kind k : l) if (summon(h.p(), k, h.near()) != null) return;
    }

    // ================================================================ 敵対関係・恐怖・狂気
    @SubscribeEvent
    static void join(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && e.getEntity() instanceof Mob m && Foes.born(m) && m.getAttribute(Attributes.FOLLOW_RANGE) != null)
            m.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(m, HorrorAlly.class, 10, true, false, a -> !((HorrorAlly) a).stalking()));
    }

    private static boolean terrified(LivingEntity e) { return e.hasEffect(FriendlyHorror.TERROR.get()) && Moves.light(e); }

    @SubscribeEvent
    static void retarget(LivingChangeTargetEvent e) {
        LivingEntity m = e.getEntity(), t = e.getNewTarget(); if (t == null || m.level().isClientSide || m instanceof HorrorAlly) return;
        if (terrified(m) || t instanceof HorrorAlly a && a.stalking()) { e.setCanceled(true); return; } // 付け回されていることには、襲われるまで気付かない
        if (m.hasEffect(FriendlyHorror.MADNESS.get()) && !(t instanceof Enemy)) { e.setCanceled(true); return; }
        if (m instanceof EnderMan && t instanceof Player p) summon(p, Kind.WHITE_ENDERMAN, m);
    }

    @SubscribeEvent
    static void suffer(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof Mob m) || m.level().isClientSide || m.getActiveEffects().isEmpty()) return;
        if (m.hasEffect(FriendlyHorror.BLEEDING.get())) Moves.drip(m, m.getEffect(FriendlyHorror.BLEEDING.get()).getAmplifier());
        if (m.hasEffect(FriendlyHorror.TERROR.get())) {
            if (!Moves.light(m)) { if (m.tickCount % 20 == 0) Moves.slow(m, 25, 1); return; } // ボス級は怯むだけ
            if (m.getRemainingFireTicks() <= 0) m.setTicksFrozen(146); // 震えの見た目だけ借りる(凍結ダメージは Dread が止める)
            m.setTarget(null); m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            if (m instanceof Creeper c) c.setSwellDir(-1);
            if (m.getId() % 3 == 0) { m.getNavigation().stop(); m.setXRot(50); } // 3体に1体は逃げられず立ちすくむ
            else if (m instanceof PathfinderMob q && m.tickCount % 10 == 0) {
                HorrorAlly a = m.level().getEntitiesOfClass(HorrorAlly.class, m.getBoundingBox().inflate(16)).stream().findFirst().orElse(null);
                Vec3 to = a == null ? null : DefaultRandomPos.getPosAway(q, 12, 6, a.position()); if (to != null) m.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
            }
        } else if (m.hasEffect(FriendlyHorror.MADNESS.get()) && m.tickCount % 10 == 0) {
            if (m.getTarget() instanceof Enemy && m.getTarget().isAlive()) return;
            m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(12), o -> o != m && o.isAlive() && o instanceof Enemy && HorrorAlly.isHostile(o))
                    .stream().min((a, b) -> Double.compare(a.distanceToSqr(m), b.distanceToSqr(m))).ifPresent(m::setTarget);
        }
    }
}
