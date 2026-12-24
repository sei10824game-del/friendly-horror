package com.friendlyhorror;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** 自動テスト (gradlew runGameTestServer)。通常プレイ中には動かない。 */
@GameTestHolder(FriendlyHorror.ID)
@PrefixGameTestTemplate(false)
public class Tests {
    private static final String ARENA = "arena";

    private static HorrorAlly ally(GameTestHelper h, Kind k, double x, double z) { return h.spawn(FriendlyHorror.TYPES.get(k).get(), new Vec3(x, 2, z)); }
    /** 棒立ちで丈夫な敵。 */
    private static Husk dummy(GameTestHelper h, double x, double z, double hp) {
        Husk m = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z)); m.setBaby(false); m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp); m.setHealth((float) hp); return m;
    }
    private static Player player(GameTestHelper h, double x, double z) {
        Player p = h.makeMockSurvivalPlayer(); Vec3 v = h.absoluteVec(new Vec3(x, 2, z)); p.moveTo(v.x, v.y, v.z, 0, 0); return p;
    }

    private static void sweep(GameTestHelper h) { List<Mob> l = new ArrayList<>(); h.getLevel().getAllEntities().forEach(e -> { if (e instanceof Mob m) l.add(m); }); l.forEach(Mob::discard); }
    /** 通信相手の無い、本物のサーバープレイヤー。使い終わったら {@link #quit}。 */
    private static ServerPlayer join(GameTestHelper h, double x, double z) {
        var l = h.getLevel(); var p = new ServerPlayer(l.getServer(), l, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "tester"));
        var c = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(c);
        l.getServer().getPlayerList().placeNewPlayer(c, p); p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 v = h.absoluteVec(new Vec3(x, 2, z)); p.teleportTo(v.x, v.y, v.z); return p;
    }
    private static void quit(ServerPlayer p) { p.server.getPlayerList().remove(p); }

    /** 試験場は地下にあるので、屋外の条件を試す時は頭上に縦穴を開ける。 */
    private static void openSky(GameTestHelper h, Player p) { for (int y = h.getLevel().getMaxBuildHeight() - 1; y > p.getEyeY(); y--) { BlockPos b = new BlockPos(p.getBlockX(), y, p.getBlockZ()); if (!h.getLevel().isEmptyBlock(b)) h.getLevel().setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2); } }

    /** 全種類・全攻撃: 敵に効き目があり、村人は無傷、最後まで動いて止まる。 */
    @GameTestGenerator
    public static List<TestFunction> attacks() {
        List<TestFunction> out = new ArrayList<>();
        for (Kind k : Kind.values()) for (Attack a : k.attacks)
            out.add(new TestFunction("attacks_" + k.id, k.id + "." + a.id(), FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 160, 0, true, h -> attack(h, k, a)));
        return out;
    }
    private static void attack(GameTestHelper h, Kind k, Attack a) {
        double d = Math.max(1.6, Math.min(5, (a.min() + Math.min(a.max(), 7)) / 2));
        HorrorAlly s = ally(h, k, 8, 5); Husk t = dummy(h, 8, 5 + d, 60); LivingEntity v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(9.2, 2, 5 + d / 2));
        if (a.id().equals("helper_heal")) { // これだけは回復技。模擬プレイヤーは世界に登録されないので、条件だけ確かめる
            h.assertTrue(!a.when().test(s), "守る相手が居ないのに回復しようとした"); s.discard(); h.succeed(); return;
        }
        h.runAfterDelay(4, () -> s.begin(a, t));
        boolean[] acted = {false};
        h.onEachTick(() -> acted[0] |= t.getHealth() < 60 || t.hasEffect(FriendlyHorror.TERROR.get()) || t.hasEffect(FriendlyHorror.MADNESS.get()) || !t.getActiveEffects().isEmpty());
        h.runAfterDelay(4 + a.len() + 4, () -> {
            h.assertTrue(acted[0], "敵に何の効果も無かった"); h.assertTrue(t.isAlive(), "体力60の敵が1回の攻撃で倒れた");
            h.assertTrue(v.getHealth() == v.getMaxHealth(), "村人に当たった"); h.assertTrue(s.held() == null && !s.isPassenger(), "つかんだまま"); s.discard(); t.discard(); v.discard(); h.succeed();
        });
    }

    /** 全種類が、人の手を借りずに自分で敵を見つけて倒す。 */
    @GameTestGenerator
    public static List<TestFunction> fights() {
        List<TestFunction> out = new ArrayList<>();
        for (Kind k : Kind.values()) out.add(new TestFunction("fights_" + k.id, "fight." + k.id, FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 900, 0, true, h -> {
            HorrorAlly s = ally(h, k, 4, 4); Husk t = h.spawn(EntityType.HUSK, new Vec3(11, 2, 11)); t.setBaby(false);
            h.succeedWhen(() -> { h.assertTrue(!t.isAlive(), "まだ倒していない"); s.discard(); });
        }));
        return out;
    }

    /** 普通の敵は、味方ホラーを自分から狙う。 */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "one01")
    public static void hostilesTargetAllies(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.HEROBRINE, 4, 4); s.setNoAi(true); Mob z = h.spawn(EntityType.HUSK, new Vec3(10, 2, 10)), k = h.spawn(EntityType.PILLAGER, new Vec3(12, 2, 4));
        h.succeedWhen(() -> h.assertTrue(z.getTarget() == s && k.getTarget() == s, "狙っていない"));
    }

    /** 一撃の上限: 倍率を上げても、満タンの敵は1発では倒れない。 */
    @GameTest(template = ARENA, batch = "one02")
    public static void noOneShot(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.GIANT_ALEX, 4, 4); s.setNoAi(true); Husk t = dummy(h, 8, 8, 20);
        Moves.hit(s, t, 9999, 0); h.assertTrue(t.isAlive() && t.getHealth() < 20, "体力 " + t.getHealth()); h.succeed();
    }

    /** 味方ホラーも普通に倒れる。味方同士とプレイヤーの誤爆では傷つかない。 */
    @GameTest(template = ARENA, batch = "one03")
    public static void alliesAreMortal(GameTestHelper h) { sweep(h);
        HorrorAlly a = ally(h, Kind.NULL_ENTITY, 4, 4), b = ally(h, Kind.GOATMAN, 8, 4); a.setNoAi(true); b.setNoAi(true); Player p = player(h, 6, 6); Husk z = dummy(h, 10, 10, 20);
        a.hurt(a.damageSources().mobAttack(b), 10); a.hurt(a.damageSources().playerAttack(p), 10); h.assertTrue(a.getHealth() == a.getMaxHealth(), "味方の攻撃が当たった");
        a.hurt(a.damageSources().mobAttack(z), 500); h.assertTrue(a.isDeadOrDying(), "倒れない"); h.succeed();
    }

    /** プレイヤー・村人・なついた動物・怒っていない中立モブは敵とみなさない。 */
    @GameTest(template = ARENA, batch = "one04")
    public static void onlyFoes(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.KUCHISAKE, 4, 4); s.setNoAi(true); Player p = player(h, 6, 6);
        Mob golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(8, 2, 8)), pig = h.spawnWithNoFreeWill(EntityType.ZOMBIFIED_PIGLIN, new Vec3(10, 2, 8)), vil = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(10, 2, 4));
        for (LivingEntity e : List.of(p, golem, pig, vil)) { float hp = e.getHealth(); Moves.hit(s, e, 5, 1); s.setTarget(e); h.assertTrue(e.getHealth() == hp && s.getTarget() == null, e.getName().getString() + " を攻撃した"); }
        pig.setTarget(p); h.assertTrue(HorrorAlly.isHostile(pig), "プレイヤーを襲う中立モブは敵のはず"); h.succeed();
    }

    /** 恐怖: 敵は標的を失う。効き目が切れてもすぐには掛け直せない。 */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "one05")
    public static void terrorBreaksWill(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.NULL_ENTITY, 4, 4); s.setNoAi(true); Mob z = h.spawn(EntityType.HUSK, new Vec3(8, 2, 8)); z.setTarget(s); float hp = z.getHealth(); Moves.terror(s, z, 60);
        h.runAfterDelay(50, () -> { h.assertTrue(z.getTarget() == null, "まだ狙っている"); h.assertTrue(z.getHealth() == hp, "震えで傷ついた"); });
        h.runAfterDelay(70, () -> { Moves.terror(s, z, 60); h.assertTrue(!z.hasEffect(FriendlyHorror.TERROR.get()), "連続で怯えた"); h.succeed(); });
    }

    /** 狂気: 敵同士が争う。 */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "one06")
    public static void madnessTurnsFoes(GameTestHelper h) { sweep(h);
        Mob a = h.spawn(EntityType.HUSK, new Vec3(5, 2, 5)), b = h.spawn(EntityType.HUSK, new Vec3(8, 2, 8)); a.addEffect(new MobEffectInstance(FriendlyHorror.MADNESS.get(), 280));
        h.succeedWhen(() -> h.assertTrue(b.getHealth() < b.getMaxHealth(), "争っていない"));
    }

    // ---------------------------------------------------------------- 出現条件
    private static void came(GameTestHelper h, Player p, Kind k) {
        List<HorrorAlly> l = h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14), a -> a.kind == k && p.getUUID().equals(a.ownerId()));
        h.assertTrue(l.size() == 1, k.id + " が " + l.size() + "体"); l.forEach(HorrorAlly::discard);
    }
    private static void hurtBy(Player p, Mob m, float n) { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(m), n); }

    @GameTest(template = ARENA, batch = "one07")
    public static void herobrineComesNearDeath(GameTestHelper h) { sweep(h);
        Player p = player(h, 8, 8); Husk z = dummy(h, 8, 11, 20); hurtBy(p, z, 5); h.assertTrue(h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14)).isEmpty(), "まだ早い");
        p.setHealth(7); hurtBy(p, z, 2); came(h, p, Kind.HEROBRINE); h.succeed();
    }
    @GameTest(template = ARENA, batch = "one08")
    public static void verityComesWhenBackstabbed(GameTestHelper h) { sweep(h); Player p = player(h, 8, 8); hurtBy(p, dummy(h, 8, 5, 20), 1); came(h, p, Kind.VERITY); h.succeed(); }
    @GameTest(template = ARENA, batch = "one09")
    public static void goatmanAndHachishakuComeForTheWeak(GameTestHelper h) { sweep(h);
        ServerPlayer p = join(h, 3, 3); try { Husk z = dummy(h, 8, 11, 20); Mob v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(8, 2, 8)), c = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(10, 2, 8)); c.setBaby(true);
        v.hurt(v.damageSources().mobAttack(z), 1); came(h, p, Kind.GOATMAN); p.getPersistentData().remove("fh_any"); c.hurt(c.damageSources().mobAttack(z), 1); came(h, p, Kind.HACHISHAKU); h.succeed(); } finally { quit(p); }
    }
    @GameTest(template = ARENA, batch = "one10")
    public static void situationsBringDifferentKinds(GameTestHelper h) { sweep(h);
        {
        Player p = player(h, 8, 8); openSky(h, p); List<Mob> foes = new ArrayList<>(); for (int i = 0; i < 6; i++) { Husk z = dummy(h, 3 + i * 2, 12, 20); z.setTarget(p); foes.add(z); }
        Runnable clear = () -> p.getPersistentData().remove("fh_any");
        Events.check(p); came(h, p, Kind.GIANT_ALEX); clear.run();
        p.setHealth(10); p.setSprinting(true); Events.check(p); came(h, p, Kind.TEKETEKE); p.setSprinting(false); clear.run();
        p.getPersistentData().putInt("fh_hunted", 300); Events.check(p); came(h, p, Kind.PARALLEL_STALKER); clear.run(); p.getPersistentData().putInt("fh_hunted", 0);
        p.setShiftKeyDown(true); p.setPose(net.minecraft.world.entity.Pose.CROUCHING); p.getPersistentData().putInt("fh_hiding", 60); Events.check(p); came(h, p, Kind.STEVE_DWELLER); p.setPose(net.minecraft.world.entity.Pose.STANDING); clear.run();
        var c = h.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(8, 2, 10)); c.setTarget(p); c.setSwellDir(1); Events.check(p); came(h, p, Kind.KUNEKUNE); c.discard(); clear.run();
        var arrow = new net.minecraft.world.entity.projectile.Arrow(h.getLevel(), foes.get(0)); p.setHealth(20); p.invulnerableTime = 0; p.hurt(p.damageSources().arrow(arrow, foes.get(0)), 1); came(h, p, Kind.ENTITY_303); clear.run();
        p.invulnerableTime = 0; p.hurt(p.damageSources().explosion(foes.get(0), foes.get(0)), 1); came(h, p, Kind.GREEN_STEVE); clear.run();
        var e = h.spawnWithNoFreeWill(EntityType.ENDERMAN, new Vec3(12, 2, 8)); e.setTarget(p); came(h, p, Kind.WHITE_ENDERMAN);
        Events.check(p); h.assertTrue(h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14)).isEmpty(), "待ち時間を無視して出た"); h.succeed(); }
    }
    /** 実際のサーバープレイヤーでしか起きない条件: 連続撃破・敵がいて眠れない・夜の群れ・暗い地下。 */
    @GameTest(template = ARENA, batch = "one11")
    public static void serverPlayerSituations(GameTestHelper h) { sweep(h);
        { var l = h.getLevel(); var p = join(h, 8, 8); openSky(h, p);
        try {
            Runnable clear = () -> p.getPersistentData().remove("fh_any");
            for (int i = 0; i < 4; i++) { Husk z = dummy(h, 5 + i * 2, 12, 1); z.hurt(z.damageSources().playerAttack(p), 50); } came(h, p, Kind.KUCHISAKE); clear.run();
            l.setDayTime(18000); l.updateSkyBrightness(); List<Mob> f = new ArrayList<>(); for (int i = 0; i < 4; i++) { Husk z = dummy(h, 4 + i * 2, 11, 20); z.setTarget(p); f.add(z); }
            Events.check(p); came(h, p, Kind.FOG_MAN); clear.run();
            Events.sleeping(new net.minecraftforge.event.entity.player.PlayerSleepInBedEvent(p, java.util.Optional.of(p.blockPosition()))); came(h, p, Kind.NULL_ENTITY); clear.run();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(new BlockPos(x, 6, z), net.minecraft.world.level.block.Blocks.STONE);
            h.runAfterDelay(20, () -> { try { clear.run(); f.forEach(z -> z.setTarget(p)); Events.check(p); came(h, p, Kind.CAVE_DWELLER); h.succeed(); } finally { l.setDayTime(1000); quit(p); } });
        } catch (RuntimeException x) { l.setDayTime(1000); quit(p); throw x; } }
    }

    /** ベリティは傷つくと変身し、敵がいなくなると戻る。 */
    @GameTest(template = ARENA, timeoutTicks = 500, batch = "one12")
    public static void verityTransformsAndCalmsDown(GameTestHelper h) { sweep(h);
        HorrorAlly v = ally(h, Kind.VERITY, 5, 5); Husk z = dummy(h, 11, 11, 300); v.setHealth(20); boolean[] turned = {false};
        h.succeedWhen(() -> {
            List<HorrorAlly> l = h.getLevel().getEntitiesOfClass(HorrorAlly.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(20), a -> a.kind == Kind.VERITY || a.kind == Kind.VERITY_DEMON);
            if (!turned[0] && l.stream().anyMatch(a -> a.kind == Kind.VERITY_DEMON)) { turned[0] = true; z.discard(); }
            h.assertTrue(turned[0] && l.size() == 1 && l.get(0).kind == Kind.VERITY, "変身=" + turned[0] + " " + l);
        });
    }
    /** 戦いが終わったら立ち去る。 */
    @GameTest(template = ARENA, timeoutTicks = 900, batch = "one13")
    public static void leavesWhenDone(GameTestHelper h) { sweep(h); HorrorAlly a = ally(h, Kind.TEKETEKE, 8, 8); h.succeedWhen(() -> h.assertTrue(a.isRemoved(), "まだ居る")); }
}
