package com.friendlyhorror;

import com.google.common.collect.MapMaker;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 敵の恐怖(0..100)。付け回され、顔を突き付けられ、仲間の死を見るたびに積み重なり、放っておけば毎秒1ずつ落ち着く。
 * 不安: 立ち止まって振り返る → 怯え: 震えて後ずさり、仲間に身を寄せる → 恐慌: 種類ごとに取り乱して逃げる → 崩壊: うずくまって動けない。
 * ボスと巨体は怯えの手前で止まる。一度崩れると30秒は崩れないので、動けないままにはならない。
 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID)
final class Dread {
    private Dread() {}
    static final int UNEASY = 25, SCARED = 50, PANIC = 75, BROKEN = 100, BROKEN_TICKS = 110;
    /** うずくまる姿勢を見る側へ伝える印。凍えの震えと同じ値を借りる。 */
    static final int COWER = 1000;
    private static final class Fear { float v; long broken, spent, look; Vec3 at; HorrorAlly by; }
    private static final Map<Mob, Fear> MIND = new MapMaker().weakKeys().makeMap();

    static float of(LivingEntity e) { Fear f = e instanceof Mob ? MIND.get(e) : null; return f == null ? 0 : f.v; }
    static boolean broken(LivingEntity e) { Fear f = e instanceof Mob ? MIND.get(e) : null; return f != null && f.broken > e.level().getGameTime(); }
    /** 逃げ惑っているか。追う側は、走らなくなる。 */
    static boolean prey(LivingEntity e) { return Moves.light(e) && e.hasEffect(FriendlyHorror.TERROR.get()); }

    static void add(LivingEntity e, float n, HorrorAlly by) {
        if (!(e instanceof Mob m) || m.level().isClientSide || !m.isAlive() || !HorrorAlly.isHostile(m)) return;
        Fear f = MIND.computeIfAbsent(m, x -> new Fear()); long now = m.level().getGameTime(); if (f.broken > now) return;
        float was = f.v; f.v = Math.min(!Moves.light(m) ? SCARED - 1 : now < f.spent ? BROKEN - 1 : BROKEN, was + (Moves.light(m) ? n : n / 3)); if (by != null) f.by = by;
        if (f.v >= BROKEN) { f.broken = now + BROKEN_TICKS; if (by != null) by.haunt(m); }
        else if (was < PANIC && f.v >= PANIC) panic(m, by);
    }

    /** 恐慌に陥る瞬間。取り乱し方は、敵の種類ごとに違う。 */
    private static void panic(Mob m, HorrorAlly by) {
        m.addEffect(new MobEffectInstance(FriendlyHorror.TERROR.get(), 90), by); m.playAmbientSound();
        Vec3 away = by == null ? Moves.facing(m).scale(-1) : Moves.dir(by, m); ServerLevel l = (ServerLevel) m.level(); Vec3 c = m.position().add(0, m.getBbHeight() * .6, 0);
        if (m instanceof Creeper p) { p.setSwellDir(-1); Moves.sound(m, SoundEvents.FIRE_EXTINGUISH, .8f, 1.4f); l.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 14, .2, .3, .2, .02); } // 導火線の火が消える
        else if (m instanceof EnderMan) for (int i = 0; i < 20; i++) { Vec3 q = m.position().add(away.yRot((m.getRandom().nextFloat() - .5f) * (2 + i * .2f)).scale(15 - i * .5)); if (m.randomTeleport(q.x, q.y, q.z, true)) { Moves.sound(m, SoundEvents.ENDERMAN_TELEPORT, 1, 1.3f); break; } } // 跳んで逃げる。先回りされるとも知らずに
        else if (m instanceof Spider) { m.setDeltaMovement(away.scale(.7).add(0, .5, 0)); m.hurtMarked = true; Moves.sound(m, SoundEvents.SPIDER_HURT, 1, 1.6f); }
        else if (m instanceof Slime) { m.setDeltaMovement(away.scale(.5).add(0, .55, 0)); m.hurtMarked = true; }
        else if (m instanceof Blaze) { m.setDeltaMovement(away.scale(.3).add(0, -.4, 0)); m.hurtMarked = true; Moves.sound(m, SoundEvents.FIRE_EXTINGUISH, 1, .7f); l.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 20, .3, .5, .3, .01); }
        else Moves.disarm(m, m.getMainArm()); // 武器を取り落とす
    }

    @SubscribeEvent static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        for (Mob m : List.copyOf(MIND.keySet())) { Fear f = MIND.get(m); if (f != null && (m.isRemoved() || !m.isAlive() || !step(m, f, m.level().getGameTime()))) MIND.remove(m); }
        for (Body b : List.copyOf(BODIES)) if (!b.step()) BODIES.remove(b);
    }
    @SubscribeEvent static void stopped(ServerStoppedEvent e) { MIND.clear(); BODIES.clear(); }

    /** 震えとうずくまりは凍結の値を借りている。燃えている体が凍っていると、バニラが毎tick消火の音を鳴らすので、その前に消しておく(姿勢は step が付け直す)。 */
    @SubscribeEvent static void thaw(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent e) { if (e.getEntity() instanceof Mob m && m.getRemainingFireTicks() > 0 && MIND.containsKey(m)) m.setTicksFrozen(0); }

    private static boolean step(Mob m, Fear f, long now) {
        if (f.broken > now) {
            m.getNavigation().stop(); m.setTarget(null); m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET); m.setXRot(55); m.setTicksFrozen(COWER); if (m instanceof Creeper c) c.setSwellDir(-1);
            if (m.tickCount % 34 == 0) m.playAmbientSound();
            if (f.broken == now + 1) { f.v = 45; f.spent = now + 600; m.setTicksFrozen(0); } return true;
        }
        if ((f.v -= .05f) <= 0) return false;
        if (!HorrorAlly.isHostile(m) || m.hasEffect(FriendlyHorror.TERROR.get())) return true; // 逃げている間は Events が動かす
        if (f.look > now && f.at != null) { m.getNavigation().stop(); m.getLookControl().setLookAt(f.at.x, f.at.y, f.at.z, 16, 40); return true; }
        if (f.v >= SCARED && m.tickCount % 60 < 24) m.setTicksFrozen(146);
        if (f.v >= UNEASY && now > f.look + 70 && m.getRandom().nextInt(80) == 0) { glance(m, f, m.getEyePosition().add(Moves.facing(m).yRot(2.2f + m.getRandom().nextFloat() * 1.9f).scale(6)), now); return true; } // 誰も居ないはずの後ろを振り返る
        if (f.v >= SCARED && m instanceof PathfinderMob q && m.tickCount % 10 == 0) {
            HorrorAlly a = m.level().getEntitiesOfClass(HorrorAlly.class, m.getBoundingBox().inflate(6), x -> !x.stalking()).stream().findFirst().orElse(null);
            if (a != null) { if (m.getRandom().nextBoolean()) { Vec3 to = DefaultRandomPos.getPosAway(q, 6, 3, a.position()); if (to != null) m.getNavigation().moveTo(to.x, to.y, to.z, .9); m.getLookControl().setLookAt(a, 30, 30); } }
            else if (m.getTarget() == null) m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(10), o -> o != m && o.isAlive() && HorrorAlly.isHostile(o)).stream()
                    .min((x, y) -> Double.compare(x.distanceToSqr(m), y.distanceToSqr(m))).filter(o -> o.distanceTo(m) > 2.2).ifPresent(o -> m.getNavigation().moveTo(o, .9)); // 仲間に身を寄せる
        }
        return true;
    }
    /** 震えは凍えの見た目を借りているだけなので、凍結では傷つかない。 */
    @SubscribeEvent static void frost(net.minecraftforge.event.entity.living.LivingAttackEvent e) { if (e.getSource().is(net.minecraft.world.damagesource.DamageTypes.FREEZE) && of(e.getEntity()) > 0 && !e.getEntity().isInPowderSnow) e.setCanceled(true); }
    private static void glance(Mob m, Fear f, Vec3 at, long now) { f.at = at; f.look = now + 22; }

    // ---------------------------------------------------------------- 目撃と遺体
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void killed(LivingDeathEvent e) {
        LivingEntity v = e.getEntity(); if (v.level().isClientSide || !(e.getSource().getEntity() instanceof HorrorAlly a) || !(v instanceof Mob)) return;
        List<Mob> near = new ArrayList<>(v.level().getEntitiesOfClass(Mob.class, v.getBoundingBox().inflate(16, 8, 16), m -> m != v && m.isAlive() && HorrorAlly.isHostile(m)));
        for (Mob m : near) {
            boolean saw = m.hasLineOfSight(v); add(m, (saw ? 34 : 12) + (near.size() == 1 ? 20 : 0), a); // 最後に残った1体は、もっと怖い
            Fear f = MIND.get(m); if (f != null) glance(m, f, v.getEyePosition(), v.level().getGameTime());
        }
        if (Moves.light(v) && !v.isPassenger() && !(v instanceof Slime) && "minecraft".equals(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(v.getType()).getNamespace())) BODIES.add(new Body(v, a)); // スライムは体が消える時に分裂するので、沈めると子が地中に湧いてしまう
    }
    private static final List<Body> BODIES = new ArrayList<>();
    private static final Set<Kind> SINK = EnumSet.of(Kind.NULL_ENTITY, Kind.SMILER, Kind.SCP_106, Kind.BORROWED_VOICE, Kind.CLUMP, Kind.ABADDON, Kind.FACELING, Kind.VERITY_DEMON, Kind.SHOWMAN, Kind.DOORWALKER, Kind.SCP_049, Kind.MIDNIGHT_LURKER, Kind.VOID_STALKER, Kind.DEATH_MAW, Kind.FALSE_HYDRA, Kind.HOLLOWED, Kind.FORSAKEN),
            RISE = EnumSet.of(Kind.HEROBRINE, Kind.ENTITY_303, Kind.WHITE_ENDERMAN, Kind.BANSHEE, Kind.KUNEKUNE, Kind.VERITY, Kind.HACHISHAKU, Kind.PARALLEL_STALKER, Kind.FOG_MAN, Kind.PEEKER, Kind.KNELL, Kind.SOUL_WEAVER, Kind.MASKED_HUNTER);
    /** 殺された敵の体。すぐには消えず、殺した者に応じて、闇へ引きずられる・黒い水たまりへ沈む・宙へ吸い上げられる。 */
    private static final class Body {
        final LivingEntity v; final HorrorAlly by; final int way; final Vec3 to; int age;
        Body(LivingEntity v, HorrorAlly by) { this.v = v; this.by = by; way = SINK.contains(by.kind) ? 1 : RISE.contains(by.kind) ? 2 : by.kind.rift != null ? by.kind.ordinal() % 3 : 0; to = Moves.dir(v, by).yRot(by.getRandom().nextFloat() - .5f).scale(.24); }
        boolean step() {
            if (v.isRemoved() || !v.isDeadOrDying()) return false;
            if (++age > 62) return false; v.deathTime = Math.min(v.deathTime, 17); if (age < 26) return true;
            ServerLevel l = (ServerLevel) v.level(); v.setDeltaMovement(Vec3.ZERO); v.setNoGravity(true); Vec3 p = v.position();
            if (way == 0) { // 見えない手に足をつかまれ、地面を擦って闇へ
                v.noPhysics = false; v.move(net.minecraft.world.entity.MoverType.SELF, to.scale(Math.min(1, (age - 25) / 10.)).add(0, -.1, 0)); if (age % 3 == 0) Moves.smear(l, v);
                if (age == 26) Moves.sound(v, SoundEvents.GRAVEL_STEP, 1, .5f); if (age % 9 == 0) Moves.sound(v, SoundEvents.GRAVEL_STEP, .9f, .6f); if (age > 56) l.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + .2, p.z, 6, .4, .1, .4, 0);
            } else if (way == 1) { v.noPhysics = true; v.setPos(p.x, p.y - .035, p.z); l.sendParticles(ParticleTypes.SQUID_INK, p.x, Math.ceil(p.y) + .05, p.z, 5, .45, 0, .45, 0); if (age % 12 == 0) Moves.sound(v, SoundEvents.HONEY_BLOCK_SLIDE, .9f, .5f); }
            else { v.noPhysics = true; v.setPos(p.x, p.y + .012 * (age - 25), p.z); l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, 4, .3, .1, .3, .02); if (age == 27) Moves.sound(v, SoundEvents.PORTAL_TRIGGER, .35f, 1.6f); }
            return true;
        }
    }
}
