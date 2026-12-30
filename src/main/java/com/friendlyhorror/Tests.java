package com.friendlyhorror;

import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    /** FH_QUICK=1 なら、種類や技ごとの大量の試験を省く。直している途中の確認用。 */
    private static final boolean QUICK = System.getenv("FH_QUICK") != null;

    private static HorrorAlly ally(GameTestHelper h, Kind k, double x, double z) { return h.spawn(FriendlyHorror.TYPES.get(k).get(), new Vec3(x, 2, z)); }
    /** 棒立ちで丈夫な敵。 */
    private static Husk dummy(GameTestHelper h, double x, double z, double hp) {
        Husk m = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z)); m.setBaby(false); m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp); m.setHealth((float) hp); return m;
    }
    private static Player player(GameTestHelper h, double x, double z) {
        Player p = h.makeMockSurvivalPlayer(); Vec3 v = h.absoluteVec(new Vec3(x, 2, z)); p.moveTo(v.x, v.y, v.z, 0, 0); return p;
    }

    /** 前の試験の残りを片付け、周りの洞窟に敵が自然に湧いて味方を連れ出すのも止める。 */
    private static void sweep(GameTestHelper h) { h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, h.getLevel().getServer()); List<Mob> l = new ArrayList<>(); h.getLevel().getAllEntities().forEach(e -> { if (e instanceof Mob m) l.add(m); }); l.forEach(Mob::discard); }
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

    /** 試験サーバーは全速で時間を進めるので、試験場の読み込みが終わるまで少し休む。そうしないと、読み込み前に制限時間が過ぎる。 */
    private static void waitForChunks(net.minecraftforge.event.TickEvent.LevelTickEvent e) {
        if (e.phase == net.minecraftforge.event.TickEvent.Phase.END && e.level instanceof net.minecraft.server.level.ServerLevel l && l.getForcedChunks().longStream().anyMatch(c -> !l.areEntitiesLoaded(c)))
            java.util.concurrent.locks.LockSupport.parkNanos(20_000_000);
    }

    /** 試験場は自然の地形の中に掘られるので、天井の砂利が崩れて村人が埋まることがある。攻撃とは無関係なので、落ちる前に消す。 */
    private static void noCaveIn(net.minecraftforge.event.entity.EntityJoinLevelEvent e) { if (e.getEntity() instanceof net.minecraft.world.entity.item.FallingBlockEntity) e.setCanceled(true); }

    /** 全種類・全攻撃: 敵に効き目があり、村人は無傷、最後まで動いて止まる。 */
    /** 借りる怪物は元MODの骨格の寸法そのまま(1ブロック=16)、他も出典の身長から外れないこと。 */
    @GameTest(template = ARENA, batch = "size")
    public static void sizesMatchTheOriginals(GameTestHelper h) {
        for (Kind k : Kind.all()) h.assertTrue(k.rift == null || !k.titleKey().endsWith(".alt"), k.id + " の名前が、代わりの姿の物になる");
        for (Kind k : Kind.values()) if (k.rift != null && k.rift.flat()) { float own = k == Kind.R_LUSTER ? .475f : k == Kind.R_HORNS || k == Kind.R_GOAT_BAD ? .4385f : 1; h.assertTrue(Math.abs(k.tall - k.rift.px() * own / 16) < .02, k.id + " の高さが元と違う " + k.tall); }
        h.assertTrue(Kind.GIANT_ALEX.tall == 12 && Math.abs(Kind.PARALLEL_STALKER.tall - 6.2f) < .01 && Kind.TRUE_FORM.tall == 17 && Kind.HAULER.tall == 5.2f && Kind.PICKETT.tall == 4.4f && Kind.TANGLE.tall == 3, "身長が出典と違う");
        // 同梱した12体は、元モデルの骨と寸法そのまま。立ち・歩きの間の一番高い所を測った値(ブロック)と比べる
        java.util.Map.of(Kind.MIDNIGHT_LURKER, 2.66f, Kind.OMINEYE, 3.02f, Kind.OBFUSCATED, 2.86f, Kind.VOID_STALKER, 3.71f, Kind.SOUL_WEAVER, 5.15f, Kind.MASKED_HUNTER, 4.05f, Kind.FALSE_HYDRA, 8.76f, Kind.MANIAC, 2.92f, Kind.DEATH_MAW, 3.62f, Kind.HOLLOWED, 6.99f).forEach((k, t) -> h.assertTrue(Math.abs(k.tall - t) < .1 && k.grow() == (k == Kind.MIDNIGHT_LURKER || k == Kind.OBFUSCATED ? .975f : k == Kind.FALSE_HYDRA ? 2 : 1), k.id + " の高さが元と違う " + k.tall));
        // アドオンの30種は、元の描画で見える高さ(素材の高さ×描画倍率)。素材そのものとの照合は tools/nopah.py がする
        java.util.Map.of(Kind.V_NARRATOR, 5f, Kind.V_CHASER, 5f, Kind.V_WINDOW, 4.95f, Kind.V_DEVOURER, 5.5f, Kind.V_GREAT_HORNED, 6.6f, Kind.V_FINAL, 6f, Kind.V_LUSTER, 3.62f, Kind.V_PROTEST_GRAY, 1.5f, Kind.V_TALL_ONE, 1.2f, Kind.V_BIRD, .5f).forEach((k, t) -> h.assertTrue(Math.abs(k.tall - t) < .05 && k.grow() == 1, k.id + " の高さが元と違う " + k.tall));
        h.assertTrue(Math.abs(Kind.FORSAKEN.tall - 3.41f) < .1 && Math.abs(Kind.WOOD_SHADE.tall - 2.96f) < .1, "高さが元と違う"); h.succeed();
    }

    @GameTestGenerator
    public static List<TestFunction> attacks() {
        if (QUICK) return List.of();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Tests::waitForChunks);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Tests::noCaveIn);
        List<TestFunction> out = new ArrayList<>();
        for (Kind k : Kind.all()) for (Attack a : k.attacks)
            out.add(new TestFunction("attacks_" + k.id, k.id + "." + a.id(), FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 160, 20, true, h -> attack(h, k, a)));
        return out;
    }
    private static void attack(GameTestHelper h, Kind k, Attack a) {
        double d = Math.max(1.6, Math.min(5, (a.min() + Math.min(a.max(), 7)) / 2));
        HorrorAlly s = ally(h, k, 8, 5); Husk t = dummy(h, 8, 5 + d, 60); t.setYRot(180); LivingEntity v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(9.2, 2, 5 + d / 2));
        if (a.id().equals("helper_heal")) { // これだけは回復技。模擬プレイヤーは世界に登録されないので、条件だけ確かめる
            h.assertTrue(!a.when().test(s), "守る相手が居ないのに回復しようとした"); s.discard(); h.succeed(); return;
        }
        h.runAfterDelay(4, () -> s.begin(a, t));
        boolean[] acted = {false};
        double[] top = {0}, reach = {0}; h.onEachTick(() -> { reach[0] = Math.max(reach[0], s.holdReach()); if (s.held() != t) top[0] = Math.max(top[0], h.relativeVec(t.position()).y - 2); });
        int[] kept = {0}; h.onEachTick(() -> { if (s.held() == t && t.distanceTo(s) < Math.max(4.5 * Math.max(1, k.grow()), s.holdReach() + 1.5)) kept[0]++; });
        float[] aside = {0}; int[] since = {0}; h.onEachTick(() -> { since[0] = s.held() == t ? since[0] + 1 : 0; if (since[0] > 5) aside[0] = Math.max(aside[0], Math.abs(net.minecraft.util.Mth.wrapDegrees(s.yHeadRot - s.getYRot()))); });
        h.onEachTick(() -> acted[0] |= t.getHealth() < 60 || t.hasEffect(FriendlyHorror.TERROR.get()) || t.hasEffect(FriendlyHorror.MADNESS.get()) || !t.getActiveEffects().isEmpty());
        h.runAfterDelay(4 + a.len() + 4, () -> {
            h.assertTrue(acted[0], "敵に何の効果も無かった"); h.assertTrue(t.isAlive(), "体力60の敵が1回の攻撃で倒れた");
            h.assertTrue(v.getHealth() == v.getMaxHealth(), "村人に当たった " + v.getHealth() + " " + v.getLastDamageSource() + " 位置" + h.relativeVec(v.position()) + " " + h.getLevel().getBlockState(BlockPos.containing(v.getEyePosition()))); h.assertTrue(s.held() == null && !s.isPassenger(), "つかんだまま");
            h.assertTrue(aside[0] < 20, "捕まえたままよそ見をした " + aside[0] + "度");
            int need = a.hits()[a.hits().length - 1] - a.hits()[0] - 2; h.assertTrue(kept[0] >= need || !ExtraMoves.BINDS.contains(a.id()), "拘束が続いていない " + kept[0] + "/" + need + "tick"); h.assertTrue(t.getPose() == net.minecraft.world.entity.Pose.STANDING, "倒れたまま放した " + t.getPose());
            h.assertTrue(top[0] < Math.max(6 * Math.max(1, k.grow()), reach[0] + 2) || a.id().equals("antler_toss") || a.id().equals("empty_floor"), "高く放る技ではないのに浮き上がった " + top[0] + " " + t.getActiveEffects() + " 周り" + h.getLevel().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(14)).stream().map(e -> e.getName().getString() + h.relativeVec(e.position())).toList());
            s.discard(); t.discard(); v.discard(); h.succeed();
        });
    }

    /** 殴られた直後だけ反撃技が使え、たまにかわすが、かわし続けはしない。倒した後は見せつけ、倒れる時は倒れきってから消える。 */
    @GameTest(template = ARENA, batch = "manners", timeoutTicks = 200)
    public static void strikesBackAndDies(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.HEROBRINE, 8, 8); Husk z = dummy(h, 8, 10, 60), other = dummy(h, 11, 8, 60); Attack back = s.kind.attacks.stream().filter(a -> CounterMoves.IDS.contains(a.id())).findFirst().orElseThrow();
        h.assertTrue(!back.when().test(s), "殴られていないのに反撃できる");
        h.runAfterDelay(30, () -> {
            s.setNoAi(true); s.setTarget(z); int hits = 0;
            for (int i = 0; i < 20; i++) { s.invulnerableTime = 0; float hp = s.getHealth(); s.hurt(s.damageSources().mobAttack(z), 1); if (s.getHealth() < hp) hits++; }
            h.assertTrue(hits >= 19, "かわしすぎ 命中" + hits + "/20"); h.assertTrue(back.when().test(s), "殴られたのに反撃できない");
            s.setNoAi(false); Moves.hit(s, z, 36, 0); Moves.hit(s, z, 36, 0); h.assertTrue(!z.isAlive(), "倒せていない");
        });
        boolean[] awe = {false}; h.onEachTick(() -> awe[0] |= other.hasEffect(FriendlyHorror.TERROR.get()));
        h.runAfterDelay(110, () -> { h.assertTrue(awe[0], "倒したのを見ていた敵が怯えていない"); other.discard(); s.invulnerableTime = 0; s.setTarget(null); s.hurt(s.damageSources().magic(), 9999); h.assertTrue(s.isDeadOrDying(), "倒れない"); });
        h.runAfterDelay(135, () -> h.assertTrue(!s.isRemoved(), "倒れきる前に消えた")); h.runAfterDelay(160, () -> { h.assertTrue(s.isRemoved(), "倒れたまま残った"); h.succeed(); });
    }

    /** 危なくない時でも、離れた敵を付け回しに来る。近くの敵に狙われている時・待ち時間の間は来ない。 */
    @GameTest(template = ARENA, batch = "stalk", timeoutTicks = 60)
    public static void stalkerComesForFarFoe(GameTestHelper h) { sweep(h);
        ServerPlayer p = join(h, 2, 2); Husk far = dummy(h, 13, 13, 60);
        try {
            Husk near = dummy(h, 4, 4, 60); near.setTarget(p); h.assertTrue(Events.stalk(p) == null, "危ない時に、遠くの敵を付け回しに来た"); near.discard();
            HorrorAlly a = Events.stalk(p); h.assertTrue(a != null && a.stalking() && a.getTarget() == far, "付け回しに来ない"); h.assertTrue(a.distanceTo(far) > 5, "敵に近すぎる " + a.distanceTo(far)); h.assertTrue(!a.seenBy(far), "敵の目の前に現れた");
            h.assertTrue(Events.stalk(p) == null, "待ち時間なしで続けて来た");
        } finally { quit(p); }
        h.succeed();
    }
    /** 全種類が、敵に気付かれずに少しずつ近寄り、最後は近くから襲う。 */
    @GameTestGenerator
    public static List<TestFunction> stalks() {
        if (QUICK) return List.of();
        List<TestFunction> out = new ArrayList<>();
        for (Kind k : Kind.all()) out.add(new TestFunction("stalk_" + k.id, "stalk." + k.id, FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 1200, 20, true, h -> stalk(h, k)));
        return out;
    }
    private static void stalk(GameTestHelper h, Kind k) { sweep(h);
        Husk t = dummy(h, 8, 12, 60); t.setYRot(0); t.setYHeadRot(0); t.setNoAi(false); t.goalSelector.removeAllGoals(g -> true); // 自分からは歩かないが、敵を見つければ襲い、物音には振り返る
        HorrorAlly s = FriendlyHorror.TYPES.get(k).get().create(h.getLevel()); h.assertTrue(s.lurkNear(null, t), "隠れる場所が無い"); h.getLevel().addFreshEntity(s);
        boolean[] ended = {false};
        h.onEachTick(() -> {
            if (ended[0]) return;
            if (s.stalking()) { h.assertTrue(t.getTarget() != s, "付け回し中に気付かれた"); h.assertTrue(t.getHealth() == 60, "忍び寄る途中で傷つけた"); return; }
            ended[0] = true; h.assertTrue(s.tickCount > 60, "いきなり襲った " + s.tickCount); h.assertTrue(s.distanceTo(t) < 5, "離れたまま終わった " + s.distanceTo(t) + " 歳" + s.tickCount + " 標的" + s.getTarget() + " 恐怖" + Dread.of(t) + " 味方" + h.getLevel().getEntitiesOfClass(HorrorAlly.class, t.getBoundingBox().inflate(40)));
            h.runAfterDelay(80, () -> { h.assertTrue(t.getHealth() < 60 || !t.getActiveEffects().isEmpty(), "襲っていない"); sweep(h); h.succeed(); }); // 残すと、次のテストの敵まで狩りに行く
        });
    }
    /** 付け回しの途中でも、守る相手が危なくなれば、すぐにやめて駆けつける。 */
    @GameTest(template = ARENA, batch = "stalk_rescue", timeoutTicks = 60)
    public static void stalkerDropsPreyToRescue(GameTestHelper h) { sweep(h);
        ServerPlayer p = join(h, 2, 2); Husk far = dummy(h, 13, 13, 60); HorrorAlly s = FriendlyHorror.TYPES.get(Kind.KUCHISAKE).get().create(h.getLevel()); boolean ok = s.lurkNear(p, far); h.getLevel().addFreshEntity(s);
        if (!ok) { quit(p); h.fail("隠れる場所が無い"); }
        Husk[] n = {null}; h.runAfterDelay(30, () -> { if (!s.stalking()) { quit(p); h.fail("危なくないのにやめた"); } n[0] = dummy(h, 4, 4, 60); n[0].setTarget(p); });
        h.runAfterDelay(45, () -> { Husk near = n[0]; boolean still = s.stalking(); LivingEntity t = s.getTarget(); quit(p); h.assertTrue(!still && t == near, "助けに来ない " + still + " " + t); h.succeed(); });
    }

    /** 仲間が殺されるのを見た敵は怯え、最後の1体はもっと怖がる。壁の向こうの敵は、それほど怖がらない。 */
    @GameTest(template = ARENA, batch = "dread_witness", timeoutTicks = 60)
    public static void witnessesDread(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.HEROBRINE, 3, 3); s.setNoAi(true); Husk a = dummy(h, 5, 5, 10), saw = dummy(h, 8, 8, 60), wall = dummy(h, 13, 13, 60);
        for (int x = 9; x < 16; x++) for (int y = 2; y < 6; y++) { h.setBlock(new BlockPos(x, y, 11), net.minecraft.world.level.block.Blocks.STONE); h.setBlock(new BlockPos(11, y, x), net.minecraft.world.level.block.Blocks.STONE); }
        h.runAfterDelay(5, () -> {
            Moves.hit(s, a, 6, 0); Moves.hit(s, a, 6, 0); h.assertTrue(!a.isAlive(), "倒せていない"); h.assertTrue(Dread.of(saw) >= 30, "見ていた敵が怖がらない " + Dread.of(saw)); h.assertTrue(Dread.of(wall) < Dread.of(saw), "見えない敵の方が怖がった");
            float was = Dread.of(saw); wall.discard(); Husk b = dummy(h, 6, 6, 10); Moves.hit(s, b, 6, 0); Moves.hit(s, b, 6, 0); h.assertTrue(Dread.of(saw) >= was + 50, "最後の1体が、余計に怖がらない " + Dread.of(saw)); sweep(h); h.succeed();
        });
    }
    /** 怯えた獲物への技は全種類にあり、落ち着いた敵とボスには出ず、怯えた敵には出る。 */
    @GameTest(template = ARENA, batch = "prey_when", timeoutTicks = 60)
    public static void preyMovesNeedFear(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.HEROBRINE, 3, 3); s.setNoAi(true); Husk t = dummy(h, 6, 6, 60); var big = h.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(12, 2, 12));
        for (Kind k : Kind.all()) h.assertTrue(k.attacks.stream().filter(a -> PreyMoves.IDS.contains(a.id())).count() == 1, k.id + " に怯えた敵への技が無い");
        Attack a = s.kind.attacks.stream().filter(x -> PreyMoves.IDS.contains(x.id())).findFirst().orElseThrow();
        h.assertTrue(!a.when().test(s), "相手が居ないのに使おうとした"); s.setTarget(t); h.assertTrue(!a.when().test(s), "落ち着いた敵に使おうとした"); Dread.add(t, 60, s); h.assertTrue(a.when().test(s), "怯えた敵に使わない");
        s.setTarget(big); Moves.terror(s, big, 60); Dread.add(big, 200, s); h.assertTrue(!a.when().test(s), "ボスに使おうとした"); sweep(h); h.succeed();
    }
    /** 恐慌は種類ごとに違い、崩壊すると動けないが、必ず立ち直り、しばらくは崩れない。恐怖だけで傷つくことはない。 */
    @GameTest(template = ARENA, batch = "dread_break", timeoutTicks = 260)
    public static void dreadBreaksThenHeals(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.SCP_096, 1, 1); s.setNoAi(true); Mob bow = h.spawn(EntityType.SKELETON, new Vec3(5, 2, 5)), ender = h.spawn(EntityType.ENDERMAN, new Vec3(8, 2, 8)); bow.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
        var creeper = h.spawn(EntityType.CREEPER, new Vec3(3, 2, 12)); creeper.setSwellDir(1); Husk weak = dummy(h, 12, 4, 60); var big = h.spawnWithNoFreeWill(EntityType.RAVAGER, new Vec3(12, 2, 12));
        h.runAfterDelay(2, () -> {
            ender.getPersistentData().putLong("fh_foe", h.getLevel().getGameTime() + 400); Vec3 was = ender.position(); for (Mob m : List.of(bow, ender, creeper)) Dread.add(m, 80, s);
            h.assertTrue(bow.getMainHandItem().isEmpty(), "弓を落とさない"); h.assertTrue(creeper.getSwellDir() < 0, "匠の導火線が消えない"); h.assertTrue(bow.hasEffect(FriendlyHorror.TERROR.get()), "逃げ出さない"); h.assertTrue(ender.position().distanceTo(was) > 3 || !h.getLevel().noCollision(ender), "エンダーマンが跳ばない " + ender.position().distanceTo(was));
            for (int i = 0; i < 20; i++) Dread.add(big, 100, s); h.assertTrue(Dread.of(big) < Dread.SCARED && !Dread.broken(big), "巨体の心が折れた");
            Dread.add(weak, 100, s); h.assertTrue(Dread.broken(weak), "崩れない");
        });
        h.runAfterDelay(60, () -> { h.assertTrue(weak.getTicksFrozen() > 900 || weak.tickCount % 40 < 3, "うずくまらない " + weak.getTicksFrozen()); h.assertTrue(s.haunted() == weak, "影に囲まれない"); });
        h.runAfterDelay(130, () -> { h.assertTrue(!Dread.broken(weak), "立ち直らない"); h.assertTrue(weak.getHealth() == 60, "怖がっただけで傷ついた " + weak.getHealth()); Dread.add(weak, 100, s); h.assertTrue(!Dread.broken(weak), "すぐまた崩れた"); });
        h.runAfterDelay(200, () -> { h.assertTrue(s.haunted() == null, "影が消えない"); sweep(h); h.succeed(); });
    }
    /** 逃げる敵の行く手に立つ。遺体はしばらく残り、引きずられ・沈み・吸い上げられて、必ず消える。 */
    @GameTest(template = ARENA, batch = "dread_chase", timeoutTicks = 140)
    public static void cutsOffPreyAndTakesBody(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.KUCHISAKE, 2, 8); s.setNoAi(true); Husk t = dummy(h, 6, 8, 60);
        h.runAfterDelay(4, () -> { t.setDeltaMovement(.2, 0, 0); h.assertTrue(s.cutOff(t), "先回りできない"); h.assertTrue(s.getX() > t.getX() + 2, "行く手に居ない"); t.setDeltaMovement(Vec3.ZERO); });
        HorrorAlly[] by = {ally(h, Kind.HOUND, 2, 2), ally(h, Kind.SCP_106, 7, 2), ally(h, Kind.HEROBRINE, 12, 2)}; Husk[] v = {dummy(h, 3, 4, 8), dummy(h, 8, 4, 8), dummy(h, 13, 4, 8)}; Vec3[] at = new Vec3[3];
        for (HorrorAlly a : by) a.setNoAi(true);
        var slime = h.spawnWithNoFreeWill(EntityType.SLIME, new Vec3(8, 2, 13)); slime.setSize(2, true);
        h.runAfterDelay(10, () -> { for (int i = 0; i < 9 && slime.isAlive(); i++) Moves.hit(by[1], slime, 9, 0); h.assertTrue(!slime.isAlive(), "スライムを倒せていない"); for (int i = 0; i < 3; i++) { Moves.hit(by[i], v[i], 9, 0); Moves.hit(by[i], v[i], 9, 0); h.assertTrue(!v[i].isAlive(), "倒せていない"); } });
        h.runAfterDelay(34, () -> { h.assertTrue(slime.isRemoved(), "スライムの分裂が遅れた"); for (int i = 0; i < 3; i++) { h.assertTrue(!v[i].isRemoved(), "遺体がすぐ消えた"); at[i] = v[i].position(); } });
        h.runAfterDelay(66, () -> { h.assertTrue(v[0].position().distanceTo(at[0]) > 1, "引きずられない"); h.assertTrue(v[1].getY() < at[1].y - .5, "沈まない"); h.assertTrue(v[2].getY() > at[2].y + .5, "吸い上げられない"); });
        h.runAfterDelay(90, () -> { for (Husk x : v) h.assertTrue(x.isRemoved(), "遺体が残った"); sweep(h); h.succeed(); });
    }
    /** 普通に戦っている中でも、逃げる敵を走って追わず、行く手へ回り込む。 */
    @GameTest(template = ARENA, batch = "dread_hunt", timeoutTicks = 4000) // つかみ続けて敵が離れない間は回り込まないので、長めに待つ
    public static void walksDownFleeingFoe(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.KUCHISAKE, 3, 3); Husk t = h.spawn(EntityType.HUSK, new Vec3(6, 2, 6)); while (t.getId() % 3 == 0) { t.discard(); t = h.spawn(EntityType.HUSK, new Vec3(6, 2, 6)); } // 3体に1体は、逃げずに立ちすくむ
        Husk e = t; t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(140); t.setHealth(140);
        h.onEachTick(() -> { if (e.isAlive()) { e.setHealth(140); e.addEffect(new MobEffectInstance(FriendlyHorror.TERROR.get(), 40)); s.setTarget(e); } });
        h.succeedWhen(() -> { h.assertTrue(s.nextCut > 0, "逃げる敵の先へ回り込まない"); sweep(h); });
    }
    /** 群れは、はぐれた者から一匹ずつ消える。1体仕留めると、次の獲物を付け回す。 */
    @GameTest(template = ARENA, batch = "dread_one_by_one", timeoutTicks = 1200)
    public static void picksOffOneByOne(GameTestHelper h) { sweep(h);
        Husk a = dummy(h, 3, 3, 12), b = dummy(h, 12, 12, 12), c = dummy(h, 13, 13, 12); h.assertTrue(Events.loner(new ArrayList<>(List.of(b, a, c))) == a, "はぐれ者を選ばない"); c.discard();
        HorrorAlly s = FriendlyHorror.TYPES.get(Kind.KUCHISAKE).get().create(h.getLevel()); h.assertTrue(s.lurkNear(null, a), "隠れる場所が無い"); h.getLevel().addFreshEntity(s);
        h.succeedWhen(() -> { h.assertTrue(!a.isAlive() && s.stalking() && s.getTarget() == b, "次の獲物へ移らない"); sweep(h); });
    }

    /** 全種類が、人の手を借りずに自分で敵を見つけて倒す。 */
    @GameTestGenerator
    public static List<TestFunction> fights() {
        if (QUICK) return List.of();
        List<TestFunction> out = new ArrayList<>();
        for (Kind k : Kind.all()) out.add(new TestFunction("fights_" + k.id, "fight." + k.id, FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 900, 20, true, h -> {
            HorrorAlly s = ally(h, k, 4, 4); Husk t = h.spawn(EntityType.HUSK, new Vec3(11, 2, 11)); t.setBaby(false);
            h.onEachTick(() -> { Vec3 v = h.relativeVec(t.position()); if (t.isAlive() && (Math.abs(v.x - 8) > 14 || Math.abs(v.z - 8) > 14)) t.setPos(h.absoluteVec(new Vec3(8, 2, 8))); }); // 読み込み範囲の外では敵の時間が止まり、傷つかなくなる
            h.succeedWhen(() -> { if (!t.isAlive()) com.mojang.logging.LogUtils.getLogger().info("撃破 {} {}tick", k.id, s.tickCount); h.assertTrue(!t.isAlive(), "まだ倒していない 体力" + t.getHealth() + " 敵" + h.relativeVec(t.position()) + " 自分" + h.relativeVec(s.position()) + " 生存" + s.isAlive() + " 消滅" + t.isRemoved() + " tick" + s.tickCount + "/" + t.tickCount + " 標的" + (s.getTarget() == t)); s.discard(); });
        }));
        return out;
    }

    /** 普通の敵は、味方ホラーを自分から狙う。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 200, batch = "one01")
    public static void hostilesTargetAllies(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.HEROBRINE, 4, 4); s.setNoAi(true); Mob z = h.spawn(EntityType.HUSK, new Vec3(10, 2, 10)), k = h.spawn(EntityType.PILLAGER, new Vec3(12, 2, 4));
        h.succeedWhen(() -> h.assertTrue(z.getTarget() == s && k.getTarget() == s, "狙っていない"));
    }

    /** 一撃の上限: 倍率を上げても、満タンの敵は1発では倒れない。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one02")
    public static void noOneShot(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.GIANT_ALEX, 4, 4); s.setNoAi(true); Husk t = dummy(h, 8, 8, 20);
        Moves.hit(s, t, 9999, 0); h.assertTrue(t.isAlive() && t.getHealth() < 20, "体力 " + t.getHealth()); h.succeed();
    }

    /** 味方ホラーも普通に倒れる。味方同士とプレイヤーの誤爆では傷つかない。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one03")
    public static void alliesAreMortal(GameTestHelper h) { sweep(h);
        HorrorAlly a = ally(h, Kind.NULL_ENTITY, 4, 4), b = ally(h, Kind.GOATMAN, 8, 4); a.setNoAi(true); b.setNoAi(true); Player p = player(h, 6, 6); Husk z = dummy(h, 10, 10, 20);
        a.hurt(a.damageSources().mobAttack(b), 10); a.hurt(a.damageSources().playerAttack(p), 10); h.assertTrue(a.getHealth() == a.getMaxHealth(), "味方の攻撃が当たった");
        a.hurt(a.damageSources().mobAttack(z), 500); h.assertTrue(a.isDeadOrDying(), "倒れない"); h.succeed();
    }

    /** プレイヤー・村人・なついた動物・怒っていない中立モブは敵とみなさない。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one04")
    public static void onlyFoes(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.KUCHISAKE, 4, 4); s.setNoAi(true); Player p = player(h, 6, 6);
        Mob golem = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new Vec3(8, 2, 8)), pig = h.spawnWithNoFreeWill(EntityType.ZOMBIFIED_PIGLIN, new Vec3(10, 2, 8)), vil = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(10, 2, 4));
        for (LivingEntity e : List.of(p, golem, pig, vil)) { float hp = e.getHealth(); Moves.hit(s, e, 5, 1); s.setTarget(e); h.assertTrue(e.getHealth() == hp && s.getTarget() == null, e.getName().getString() + " を攻撃した"); }
        pig.setTarget(p); h.assertTrue(HorrorAlly.isHostile(pig), "プレイヤーを襲う中立モブは敵のはず"); h.succeed();
    }

    /** 恐怖: 敵は標的を失う。効き目が切れてもすぐには掛け直せない。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 200, batch = "one05")
    public static void terrorBreaksWill(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.NULL_ENTITY, 4, 4); s.setNoAi(true); Mob z = h.spawn(EntityType.HUSK, new Vec3(8, 2, 8)); z.setTarget(s); float hp = z.getHealth(); Moves.terror(s, z, 60);
        h.runAfterDelay(50, () -> { h.assertTrue(z.getTarget() == null, "まだ狙っている"); h.assertTrue(z.getHealth() == hp, "震えで傷ついた"); });
        h.runAfterDelay(70, () -> { Moves.terror(s, z, 60); h.assertTrue(!z.hasEffect(FriendlyHorror.TERROR.get()), "連続で怯えた"); h.succeed(); });
    }

    /** 狂気: 敵同士が争う。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 300, batch = "one06")
    public static void madnessTurnsFoes(GameTestHelper h) { sweep(h);
        Mob a = h.spawn(EntityType.HUSK, new Vec3(5, 2, 5)), b = h.spawn(EntityType.HUSK, new Vec3(8, 2, 8)); a.addEffect(new MobEffectInstance(FriendlyHorror.MADNESS.get(), 280));
        h.succeedWhen(() -> h.assertTrue(b.getHealth() < b.getMaxHealth(), "争っていない"));
    }

    // ---------------------------------------------------------------- 出現条件
    private static void came(GameTestHelper h, Player p, Kind k) {
        List<HorrorAlly> l = h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14), a -> a.kind == k && p.getUUID().equals(a.ownerId()));
        h.assertTrue(l.size() == 1, k.id + " が " + l.size() + "体 登場処理=" + p.getPersistentData().contains("fh_" + k.id) + " 読込済=" + h.getLevel().areEntitiesLoaded(p.chunkPosition().toLong()) + " 体力=" + p.getHealth() + " 位置" + h.relativeVec(p.position()) + " 敵" + h.getLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24)).stream().map(m -> m.getType().toShortString() + h.relativeVec(m.position())).toList()); l.forEach(HorrorAlly::discard);
    }
    private static void hurtBy(Player p, Mob m, float n) { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(m), n); }

    @GameTest(setupTicks = 20, template = ARENA, batch = "one07")
    public static void herobrineComesNearDeath(GameTestHelper h) { sweep(h);
        Player p = player(h, 8, 8); Husk z = dummy(h, 8, 11, 20); hurtBy(p, z, 5); h.assertTrue(h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14)).isEmpty(), "まだ早い");
        p.setHealth(7); hurtBy(p, z, 2); came(h, p, Kind.HEROBRINE); h.succeed();
    }
    @GameTest(setupTicks = 20, template = ARENA, batch = "one08")
    public static void verityComesWhenBackstabbed(GameTestHelper h) { sweep(h); Player p = player(h, 8, 8); hurtBy(p, dummy(h, 8, 5, 20), 1); came(h, p, Kind.VERITY); h.succeed(); }
    @GameTest(setupTicks = 20, template = ARENA, batch = "one09")
    public static void goatmanAndHachishakuComeForTheWeak(GameTestHelper h) { sweep(h);
        ServerPlayer p = join(h, 3, 3); try { Husk z = dummy(h, 8, 11, 20); Mob v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(8, 2, 8)), c = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(10, 2, 8)); c.setBaby(true);
        v.hurt(v.damageSources().mobAttack(z), 1); came(h, p, Kind.GOATMAN); p.getPersistentData().remove("fh_any"); c.hurt(c.damageSources().mobAttack(z), 1); came(h, p, Kind.HACHISHAKU); h.succeed(); } finally { quit(p); }
    }
    @GameTest(setupTicks = 20, template = ARENA, batch = "one10")
    public static void situationsBringDifferentKinds(GameTestHelper h) { sweep(h);
        {
        Player p = player(h, 8, 8); openSky(h, p); List<Mob> foes = new ArrayList<>(); for (int i = 0; i < 6; i++) { Husk z = dummy(h, 3 + i * 2, 12, 20); z.setTarget(p); foes.add(z); }
        Runnable clear = () -> p.getPersistentData().remove("fh_any");
        Events.check(p, false); came(h, p, Kind.GIANT_ALEX); clear.run();
        p.setHealth(10); p.setSprinting(true); Events.check(p, false); came(h, p, Kind.TEKETEKE); p.setSprinting(false); clear.run();
        p.getPersistentData().putInt("fh_hunted", 300); Events.check(p, false); came(h, p, Kind.PARALLEL_STALKER); clear.run(); p.getPersistentData().putInt("fh_hunted", 0);
        p.setShiftKeyDown(true); p.setPose(net.minecraft.world.entity.Pose.CROUCHING); p.getPersistentData().putInt("fh_hiding", 60); Events.check(p, false); came(h, p, Kind.STEVE_DWELLER); p.setPose(net.minecraft.world.entity.Pose.STANDING); clear.run();
        var c = h.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(8, 2, 10)); c.setTarget(p); c.setSwellDir(1); Events.check(p, false); came(h, p, Kind.KUNEKUNE); c.discard(); clear.run();
        var arrow = new net.minecraft.world.entity.projectile.Arrow(h.getLevel(), foes.get(0)); p.setHealth(20); p.invulnerableTime = 0; p.hurt(p.damageSources().arrow(arrow, foes.get(0)), 1); came(h, p, Kind.ENTITY_303); clear.run();
        p.invulnerableTime = 0; p.hurt(p.damageSources().explosion(foes.get(0), foes.get(0)), 1); came(h, p, Kind.GREEN_STEVE); clear.run();
        var e = h.spawnWithNoFreeWill(EntityType.ENDERMAN, new Vec3(12, 2, 8)); e.setTarget(p); came(h, p, Kind.WHITE_ENDERMAN);
        Events.check(p, false); h.assertTrue(h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14)).isEmpty(), "待ち時間を無視して出た"); h.succeed(); }
    }
    /** 残酷な攻撃: 全種が持ち、手足を失った敵は武器を落として出血するが、それだけでは死なず、血はいずれ止まる。ボスの体は壊せない。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "gore", timeoutTicks = 400)
    public static void crueltyLeavesWounds(GameTestHelper h) { sweep(h);
        for (Kind k : Kind.all()) h.assertTrue(k.attacks.stream().anyMatch(a -> CruelMoves.IDS.contains(a.id())), k.id + " に残酷な技が無い");
        HorrorAlly s = ally(h, Kind.SCP_096, 8, 5); Husk t = dummy(h, 8, 7, 60); t.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
        Attack a = Kind.SCP_096.attacks.stream().filter(x -> x.id().equals("until_nothing_is_left")).findFirst().orElseThrow(); h.runAfterDelay(4, () -> s.begin(a, t));
        Mob w = h.spawnWithNoFreeWill(EntityType.WITHER_SKELETON, new Vec3(3, 2, 12)); w.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300); w.setHealth(300); w.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_SWORD));
        h.runAfterDelay(8 + a.len(), () -> {
            h.assertTrue(t.isAlive(), "1回の攻撃で倒れた"); h.assertTrue(t.getPersistentData().getInt("fh_gore") == 15, "手足が残っている " + t.getPersistentData().getInt("fh_gore")); h.assertTrue(t.getMainHandItem().isEmpty(), "腕が無いのに武器を持っている");
            h.assertTrue(!h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, t.getBoundingBox().inflate(8), i -> i.getItem().is(net.minecraft.world.item.Items.IRON_AXE)).isEmpty(), "武器が消えた");
            h.assertTrue(t.hasEffect(FriendlyHorror.BLEEDING.get()), "出血していない"); Moves.wound(s, w, Gore.ARM_R); h.assertTrue(w.getPersistentData().getInt("fh_gore") == 0 && !w.getMainHandItem().isEmpty(), "ボス級の体を壊した"); s.discard(); w.discard();
            float now = t.getHealth(); h.runAfterDelay(170, () -> { h.assertTrue(t.isAlive() && t.getHealth() < now, "出血で減っていない " + now + "→" + t.getHealth()); h.assertTrue(!t.hasEffect(FriendlyHorror.BLEEDING.get()), "血が止まらない"); t.discard(); h.succeed(); });
        });
    }
    /** 後から足した5種の出現条件: 背後の敵・3種類の敵・同種3体・ネザー/深層・扉のそばの敵。どの種類も拘束技を1つ以上持つ。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one14")
    public static void newcomersArrive(GameTestHelper h) { sweep(h);
        for (Kind k : Kind.values()) h.assertTrue(k.attacks.size() >= 8 && k.attacks.stream().anyMatch(a -> ExtraMoves.BINDS.contains(a.id())), k.id + " の技が足りない " + k.attacks.size());
        h.getLevel().setDayTime(6000); h.getLevel().updateSkyBrightness(); Player p = player(h, 8, 8); openSky(h, p); Runnable clear = () -> p.getPersistentData().remove("fh_any"); p.setYRot(0); p.setYHeadRot(0); p.setXRot(0);
        Husk a = dummy(h, 8, 4, 20); a.setTarget(p); Events.check(p, false); came(h, p, Kind.KNELL); clear.run();
        a.setPos(h.absoluteVec(new Vec3(8, 2, 12))); Husk b = dummy(h, 6, 12, 20); b.setTarget(p); Events.check(p, false);
        h.assertTrue(h.getLevel().getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(14)).isEmpty(), "条件を満たさないのに出た");
        Husk c = dummy(h, 10, 12, 20); c.setTarget(p); Events.check(p, false); came(h, p, Kind.BORROWED_VOICE); clear.run();
        Mob s = h.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(5, 2, 11)), z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(11, 2, 11)); s.setTarget(p); z.setTarget(p); Events.check(p, false); came(h, p, Kind.SHOWMAN); clear.run();
        var door = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState(); BlockPos at = h.absolutePos(new BlockPos(8, 1, 13)); h.getLevel().setBlock(at, door, 18); h.getLevel().setBlock(at.above(), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 18); Events.check(p, false); came(h, p, Kind.DOORWALKER); clear.run();
        h.setBlock(new BlockPos(8, 6, 8), net.minecraft.world.level.block.Blocks.STONE); Events.check(p, false); came(h, p, Kind.ABADDON);
        h.succeed();
    }
    /** 実在のキャラクター15種: 何も起きていない時は来ず、それぞれの条件を満たすと来る。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one15")
    public static void knownCharactersAnswerTheirCalls(GameTestHelper h) { sweep(h);
        var l = h.getLevel(); Player p = player(h, 8, 8); openSky(h, p); var tag = p.getPersistentData(); p.setYRot(0); p.setYHeadRot(0); p.setXRot(0);
        java.util.function.Function<Mob[], Kind.Hunt> hunt = f -> Events.look(p, new ArrayList<>(List.of(f)), 0, 0);
        java.util.function.BiConsumer<Kind, Mob[]> call = (k, f) -> { tag.remove("fh_any"); Kind.Hunt x = hunt.apply(f); h.assertTrue(k.call.test(x), k.id + " の条件が成り立たない 空=" + x.sky() + " 高さ" + l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ()) + "/" + p.getEyeY() + " 凍え=" + p.getTicksFrozen() + " 寒さ=" + x.cold()); HorrorAlly a = Events.summon(p, k, x.near()); h.assertTrue(a != null && a.kind == k, k.id + " が来ない"); a.discard(); };
        java.util.function.BiConsumer<Long, Runnable> at = (t, r) -> { long d = l.getDayTime(); try { l.setDayTime(t); l.updateSkyBrightness(); r.run(); } finally { l.setDayTime(d); l.updateSkyBrightness(); } };
        Husk side = dummy(h, 1, 8, 20), front = dummy(h, 8, 13, 20), up = dummy(h, 3, 3, 20), far = dummy(h, 1, 1, 20), e = dummy(h, 2, 13, 20); up.setPos(up.getX(), up.getY() + 5, up.getZ());
        at.accept(6000L, () -> { for (Kind k : Kind.values()) if (k.call != null && k.rift == null) h.assertTrue(!k.call.test(hunt.apply(new Mob[]{side})), k.id + " が理由もなく来る"); });
        p.setTicksFrozen(200); call.accept(Kind.PALE_HOUND, new Mob[]{side}); p.setTicksFrozen(0);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, front.getEyePosition()); call.accept(Kind.HOUND, new Mob[]{front});
        front.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); call.accept(Kind.SKIN_STEALER, new Mob[]{side, front});
        call.accept(Kind.PARTYGOER, new Mob[]{side, front, up, far, e}); call.accept(Kind.SCP_049, new Mob[]{side, front, far}); call.accept(Kind.PEEKER, new Mob[]{up});
        Mob v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(12, 2, 12)); call.accept(Kind.FACELING, new Mob[]{side}); v.discard();
        call.accept(Kind.SCP_096, new Mob[]{h.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(1, 2, 12))});
        p.setHealth(p.getMaxHealth() * .3f); call.accept(Kind.BANSHEE, new Mob[]{side, front}); p.setHealth(p.getMaxHealth());
        ItemStack boots = new ItemStack(Items.IRON_BOOTS); boots.setDamageValue(boots.getMaxDamage() - 5); p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, boots); call.accept(Kind.SCP_106, new Mob[]{side}); p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, ItemStack.EMPTY);
        at.accept(18000L, () -> {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH)); call.accept(Kind.SMILER, new Mob[]{side}); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setSprinting(true); call.accept(Kind.SCP_939, new Mob[]{side}); p.setSprinting(false);
            for (Mob m : List.of(side, far, e)) m.setPos(p.getX() + 13, p.getY(), p.getZ()); call.accept(Kind.HOWLER, new Mob[]{side, far, e});
            BlockPos b = p.blockPosition(); var c = l.getServer().createCommandSourceStack().withSuppressedOutput(); String box = "fillbiome %d %d %d %d %d %d ".formatted(b.getX() - 4, b.getY() - 2, b.getZ() - 4, b.getX() + 4, b.getY() + 4, b.getZ() + 4);
            l.getServer().getCommands().performPrefixedCommand(c, box + "minecraft:forest"); try { call.accept(Kind.CONFUSING_DWELLER, new Mob[]{side}); } finally { l.getServer().getCommands().performPrefixedCommand(c, box + "minecraft:plains"); } });
        BlockPos eye = BlockPos.containing(p.getEyePosition()); for (BlockPos b : List.of(eye.offset(1, 0, 0), eye.offset(-1, 0, 0), eye.offset(1, 0, 1), eye.offset(-1, 0, 1))) l.setBlock(b, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        call.accept(Kind.CLUMP, new Mob[]{side}); h.succeed();
    }
    /** 深淵から来た12体: それぞれの条件を満たすと来て、条件が欠けると来ない。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one18")
    public static void deepOnesAnswerTheirCalls(GameTestHelper h) { sweep(h);
        var l = h.getLevel(); Player p = player(h, 8, 8); openSky(h, p); p.setYRot(0); p.setYHeadRot(0); p.setXRot(0); BlockPos at = p.blockPosition();
        Husk a = dummy(h, 3, 8, 20), b = dummy(h, 8, 13, 20), c = dummy(h, 13, 8, 20), d = dummy(h, 8, 3, 20); Mob s1 = h.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(4, 2, 12)), s2 = h.spawnWithNoFreeWill(EntityType.STRAY, new Vec3(12, 2, 12));
        java.util.function.BiPredicate<Kind, List<Mob>> comes = (k, f) -> k.call.test(Events.look(p, new ArrayList<>(f), 0, 0)); long day = l.getDayTime();
        java.util.function.BiConsumer<Kind, List<Mob>> yes = (k, f) -> h.assertTrue(comes.test(k, f), k.id + " が条件を満たしても来ない"), no = (k, f) -> h.assertTrue(!comes.test(k, f), k.id + " が条件なしで来る");
        java.util.function.Consumer<String> biome = n -> l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack().withSuppressedOutput(), "fillbiome %d %d %d %d %d %d minecraft:%s".formatted(at.getX() - 4, at.getY() - 2, at.getZ() - 4, at.getX() + 4, at.getY() + 4, at.getZ() + 4, n));
        java.util.function.BiConsumer<BlockPos, net.minecraft.world.level.block.Block> put = (q, k) -> l.setBlock(q, k.defaultBlockState(), 2);
        try {
            l.setDayTime(6000); l.updateSkyBrightness();
            yes.accept(Kind.OMINEYE, List.of(a, b, c, d)); no.accept(Kind.OMINEYE, List.of(a, b, c)); yes.accept(Kind.SOUL_WEAVER, List.of(s1, s2)); no.accept(Kind.SOUL_WEAVER, List.of(s1, a));
            p.setPose(net.minecraft.world.entity.Pose.CROUCHING); yes.accept(Kind.OBFUSCATED, List.of(a)); p.setPose(net.minecraft.world.entity.Pose.STANDING); no.accept(Kind.OBFUSCATED, List.of(a));
            no.accept(Kind.MASKED_HUNTER, List.of(a)); put.accept(at.offset(3, 0, 3), net.minecraft.world.level.block.Blocks.CAMPFIRE); yes.accept(Kind.MASKED_HUNTER, List.of(a)); l.removeBlock(at.offset(3, 0, 3), false);
            yes.accept(Kind.MANIAC, List.of(a, b)); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD)); no.accept(Kind.MANIAC, List.of(a, b));
            no.accept(Kind.FALSE_HYDRA, List.of(a, b, c)); Mob v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(12, 2, 4)); yes.accept(Kind.FALSE_HYDRA, List.of(a, b, c)); p.setHealth(p.getMaxHealth() * .4f); no.accept(Kind.FORSAKEN, List.of(a)); v.discard(); yes.accept(Kind.FORSAKEN, List.of(a)); p.setHealth(p.getMaxHealth()); no.accept(Kind.FORSAKEN, List.of(a));
            no.accept(Kind.DEATH_MAW, List.of(a)); put.accept(p.getOnPos(), net.minecraft.world.level.block.Blocks.SAND); yes.accept(Kind.DEATH_MAW, List.of(a)); put.accept(p.getOnPos(), net.minecraft.world.level.block.Blocks.STONE);
            try { biome.accept("forest"); yes.accept(Kind.WOOD_SHADE, List.of(a, b)); no.accept(Kind.HOLLOWED, List.of(a, b)); biome.accept("swamp"); yes.accept(Kind.HOLLOWED, List.of(a, b)); no.accept(Kind.WOOD_SHADE, List.of(a, b)); } finally { biome.accept("plains"); }
            no.accept(Kind.MIDNIGHT_LURKER, List.of(a)); l.setDayTime(18000); l.updateSkyBrightness(); yes.accept(Kind.MIDNIGHT_LURKER, List.of(a)); l.setDayTime(14000); l.updateSkyBrightness(); no.accept(Kind.MIDNIGHT_LURKER, List.of(a)); no.accept(Kind.VOID_STALKER, List.of(a));
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) if (q.getY() > at.getY() + 1 || q.getX() != at.getX() || q.getZ() != at.getZ()) put.accept(q.immutable(), net.minecraft.world.level.block.Blocks.STONE);
        } finally { l.setDayTime(day); l.updateSkyBrightness(); }
        h.runAfterDelay(20, () -> { h.assertTrue(comes.test(Kind.VOID_STALKER, List.of(a)), "真っ暗でも来ない 明るさ" + l.getMaxLocalRawBrightness(at)); h.succeed(); });
    }
    /** Crawling Dread の4体: それぞれの状況で来る。山のような体は、開けた所にしか来ず、守る相手が屋内へ入れば帰る。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one17", timeoutTicks = 400)
    public static void crawlingDreadAnswersItsCalls(GameTestHelper h) { sweep(h);
        var l = h.getLevel(); ServerPlayer p = join(h, 8, 8);
        try {
            Husk side = dummy(h, 1, 8, 20), front = dummy(h, 8, 13, 20), boss = dummy(h, 3, 13, 90); p.setYRot(0); p.setYHeadRot(0); side.setPos(p.getX(), p.getY(), p.getZ() - 6);
            java.util.function.BiPredicate<Kind, List<Mob>> comes = (k, f) -> k.call.test(Events.look(p, new ArrayList<>(f), 200, 0));
            Runnable roof = () -> { for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) l.setBlock(p.blockPosition().offset(x, 9, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2); }; roof.run(); // 試験場の場所は毎回変わるので、屋根は自分で作る
            h.assertTrue(!comes.test(Kind.TRUE_FORM, List.of(boss)), "頭上が塞がっているのに巨体が来る"); h.assertTrue(!comes.test(Kind.PICKETT, List.of(front)), "目の前に見えている敵なのに来る");
            h.assertTrue(comes.test(Kind.PICKETT, List.of(side)) == p.getY() < l.getSeaLevel(), "地下の死角で来ない 高さ" + p.getY());
            h.assertTrue(!comes.test(Kind.TANGLE, List.of(front)), "窓が無いのに来る"); BlockPos w = p.blockPosition().offset(3, 1, 0); l.setBlock(w, net.minecraft.world.level.block.Blocks.GLASS_PANE.defaultBlockState(), 3); h.assertTrue(comes.test(Kind.TANGLE, List.of(front)), "窓があるのに来ない"); l.removeBlock(w, false);
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = l.getMaxBuildHeight() - 1; y > p.getY() + 1; y--) { BlockPos b = new BlockPos(p.getBlockX() + x, y, p.getBlockZ() + z); if (!l.isEmptyBlock(b)) l.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2); }
            h.assertTrue(comes.test(Kind.TRUE_FORM, List.of(boss)), "開けた所に大物が居るのに来ない"); h.assertTrue(!comes.test(Kind.TRUE_FORM, List.of(front)), "小物1体に巨体が来る");
            long d = l.getDayTime(); try { l.setDayTime(18000); l.updateSkyBrightness(); h.assertTrue(comes.test(Kind.HAULER, List.of(side, front)), "夜に追われ続けても来ない"); l.setDayTime(6000); l.updateSkyBrightness(); h.assertTrue(!comes.test(Kind.HAULER, List.of(side, front)), "昼に来る"); } finally { l.setDayTime(d); l.updateSkyBrightness(); }
            HorrorAlly a = ally(h, Kind.TRUE_FORM, 8, 5); a.arrive(p, null); h.assertTrue(Kind.roomy(p), "開けているはず"); roof.run();
            h.assertTrue(!Kind.roomy(p), "屋根があるのに開けている扱い");
            h.runAfterDelay(200, () -> { try { h.assertTrue(a.isRemoved(), "屋内まで付いて来た"); h.succeed(); } finally { quit(p); } });
        } catch (RuntimeException e) { quit(p); throw e; }
    }
    /** アドオンから来る30体: 穏やかな昼は来ず、それぞれの条件を満たすと来る(条件だけなら、アドオンが無くても確かめられる)。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "virus")
    public static void virusAnswersItsCalls(GameTestHelper h) { sweep(h);
        var l = h.getLevel(); Player p = player(h, 8, 8); openSky(h, p); p.setYRot(0); p.setYHeadRot(0); p.setXRot(0); BlockPos at = p.blockPosition(); java.util.Set<Kind> came = new java.util.HashSet<>(); long day = l.getDayTime();
        Husk front = dummy(h, 8, 13, 20), side = dummy(h, 1, 8, 20), behind = dummy(h, 8, 4, 20), left = dummy(h, 14, 10, 20); Mob bow = h.spawnWithNoFreeWill(EntityType.SKELETON, new Vec3(4, 2, 13)), web = h.spawnWithNoFreeWill(EntityType.SPIDER, new Vec3(12, 2, 13));
        java.util.function.BiPredicate<Kind, List<Mob>> comes = (k, f) -> k.call.test(Events.look(p, new ArrayList<>(f), 0, 0));
        java.util.function.BiConsumer<Kind, List<Mob>> yes = (k, f) -> { h.assertTrue(comes.test(k, f), k.id + " が条件を満たしても来ない"); came.add(k); };
        java.util.function.BiConsumer<BlockPos, net.minecraft.world.level.block.Block> put = (q, k) -> l.setBlock(q, k.defaultBlockState(), 2);
        java.util.function.Consumer<Long> time = t -> { l.setDayTime(t); l.updateSkyBrightness(); };
        java.util.function.Consumer<String> biome = n -> l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack().withSuppressedOutput(), "fillbiome %d %d %d %d %d %d minecraft:%s".formatted(at.getX() - 4, at.getY() - 2, at.getZ() - 4, at.getX() + 4, at.getY() + 4, at.getZ() + 4, n));
        var stone = net.minecraft.world.level.block.Blocks.STONE; var air = net.minecraft.world.level.block.Blocks.AIR; var feet = net.minecraft.world.entity.EquipmentSlot.FEET;
        try {
            time.accept(6000L); biome.accept("plains"); for (Kind k : Kind.values()) if (k.id.startsWith("virus_")) h.assertTrue(!comes.test(k, List.of(side)), k.id + " が理由もなく来る");
            for (Kind k : List.of(Kind.V_NARRATOR, Kind.V_DARKNESS)) { if (k == Kind.V_DARKNESS) time.accept(18000L); h.assertTrue(k.call.test(Events.look(p, new ArrayList<>(List.of(side)), 0, 200)), k.id + " が隠れていても来ない"); came.add(k); }
            yes.accept(Kind.V_POOR, List.of(behind)); h.assertTrue(!comes.test(Kind.V_BEHIND, List.of(behind)), "空の下なのに来る");
            put.accept(at.above(4), stone); yes.accept(Kind.V_BEHIND, List.of(behind)); yes.accept(Kind.V_CAVE, List.of(side, front, left)); put.accept(at.above(4), air);
            h.assertTrue(!comes.test(Kind.V_WINDOW, List.of(side)), "窓が無いのに来る"); put.accept(at.offset(3, 1, 0), net.minecraft.world.level.block.Blocks.GLASS); yes.accept(Kind.V_WINDOW, List.of(side)); put.accept(at.offset(3, 1, 0), air);
            front.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); yes.accept(Kind.V_RED_MASK, List.of(side, front)); time.accept(6000L); h.assertTrue(!comes.test(Kind.V_RED_MASK, List.of(side, front)), "昼なのに来る"); yes.accept(Kind.V_PROTEST_GRAY, List.of(side, front, left));
            yes.accept(Kind.V_COMBINED, List.of(side, front, left)); h.assertTrue(!comes.test(Kind.V_COMBINED, List.of(side, front, web)), "同じ種類が3体ではない"); yes.accept(Kind.V_TORMENTOR, List.of(side, front, bow, web)); yes.accept(Kind.V_HEADLESS, List.of(bow)); yes.accept(Kind.V_FINAL, List.of(side, front, left, behind, bow, web, side, front));
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = l.getMaxBuildHeight() - 1; y > p.getY() + 1; y--) { BlockPos b = new BlockPos(p.getBlockX() + x, y, p.getBlockZ() + z); if (!l.isEmptyBlock(b)) put.accept(b, air); } yes.accept(Kind.V_GREAT_HORNED, List.of(side, front, left, behind));
            p.setSprinting(true); yes.accept(Kind.V_CHASER, List.of(front)); p.setSprinting(false); biome.accept("snowy_plains"); yes.accept(Kind.V_WHITE, List.of(side, front)); biome.accept("plains");
            BlockPos d = front.blockPosition().offset(1, 0, 1); var door = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState(); l.setBlock(d, door, 18); yes.accept(Kind.V_DOOR, List.of(side, front)); l.setBlock(d, air.defaultBlockState(), 18);
            BlockPos eye = BlockPos.containing(p.getEyePosition()); List<BlockPos> walls = List.of(eye.offset(1, 0, 0), eye.offset(-1, 0, 0), eye.offset(1, 0, 1), eye.offset(-1, 0, 1)); walls.forEach(b -> put.accept(b, stone)); yes.accept(Kind.V_CORNER, List.of(behind)); walls.forEach(b -> put.accept(b, air));
            Husk big = dummy(h, 3, 3, 60); yes.accept(Kind.V_HORNED, List.of(big)); big.setPos(big.getX(), p.getY() + 4, big.getZ()); yes.accept(Kind.V_SKULL, List.of(big)); Husk kid = dummy(h, 5, 12, 20); kid.setBaby(true); yes.accept(Kind.V_PROTEST_SKULL, List.of(kid));
            Mob mite = h.spawnWithNoFreeWill(EntityType.SILVERFISH, new Vec3(3, 2, 10)); yes.accept(Kind.V_TALL_ONE, List.of(mite)); mite.discard(); var cow = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(12, 2, 5)); yes.accept(Kind.V_BIRD, List.of(side)); cow.discard();
            p.setHealth(p.getMaxHealth() * .25f); yes.accept(Kind.V_LUSTER, List.of(side)); yes.accept(Kind.V_NOPAH, List.of(side, front, left)); Husk grab = dummy(h, 8, 10, 20); yes.accept(Kind.V_RUNNER, List.of(grab)); grab.discard();
            ItemStack boots = new ItemStack(Items.IRON_BOOTS); boots.setDamageValue(boots.getMaxDamage() - 5); p.setItemSlot(feet, boots); yes.accept(Kind.V_WOUNDED, List.of(side)); p.setItemSlot(feet, ItemStack.EMPTY); p.setHealth(p.getMaxHealth());
            p.hurtTime = 5; yes.accept(Kind.V_YELLING, List.of(side, front)); p.hurtTime = 0; p.getFoodData().setFoodLevel(6); yes.accept(Kind.V_PROTEST_HORN, List.of(side)); p.getFoodData().setFoodLevel(20);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200)); yes.accept(Kind.V_ORIGINAL, List.of(side)); p.removeAllEffects();
            p.getPersistentData().putLong("fh_kill_at", l.getGameTime()); p.getPersistentData().putInt("fh_kills", 3); yes.accept(Kind.V_DEVOURER, List.of(side));
        } finally { l.setDayTime(day); l.updateSkyBrightness(); biome.accept("plains"); }
        h.assertTrue(came.size() == 30, "確かめていない種類がある " + came.size()); h.succeed();
    }
    /** ジャンプスケア: どの種類も3つ以上の型を持つ。顔は敵の目の前に出てから引っ込み、敵は目をそらせない。向き直るだけの時に、相手を跳ね上げない。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one16")
    public static void facesComeAndGo(GameTestHelper h) { sweep(h);
        for (Kind k : Kind.all()) { var f = k.attacks.stream().filter(a -> Face.has(a.id()) || a.id().equals("jumpscare")).map(a -> Face.of(k, a.id())).collect(java.util.stream.Collectors.toSet()); h.assertTrue(f.size() >= 3, k.id + " の型が少ない " + f); }
        for (Face f : Face.values()) { float far = 0; for (float x = 0; x < Face.TICKS; x += .25f) far = Math.max(far, f.at(x)[0]); h.assertTrue(far > .99f && Math.abs(f.at(Face.TICKS)[0]) < .05f, f + " が届かないか、戻らない"); }
        HorrorAlly s = ally(h, Kind.HEROBRINE, 8, 5); Husk t = dummy(h, 8, 8, 60); Player p = player(h, 3, 3); Moves.face(s, p); Moves.face(s, t); h.assertTrue(p.getDeltaMovement().y <= 0 && t.getDeltaMovement().y <= 0 && s.face() == null, "向いただけで驚かせた");
        Attack a = s.kind.attacks.stream().filter(x -> x.id().equals("white_out")).findFirst().orElseThrow(); int hit = a.hits()[a.hits().length - 1]; h.runAfterDelay(2, () -> s.begin(a, t));
        h.runAfterDelay(2 + hit + 5, () -> { Vec3 to = s.getEyePosition().subtract(t.getEyePosition()).normalize(); h.assertTrue(s.face() == Face.STILL && s.faced() == t, "顔が出ていない " + s.face()); h.assertTrue(t.getViewVector(1).dot(new Vec3(to.x, 0, to.z).normalize()) > .7, "目をそらしている"); });
        h.runAfterDelay(2 + hit + Face.TICKS + 4, () -> { h.assertTrue(s.face() == null || s.faced() != t || !s.kind.equals(Kind.HEROBRINE), "顔が出たまま"); h.assertTrue(t.isAlive(), "即死した"); s.discard(); h.succeed(); });
    }
    /** 実際のサーバープレイヤーでしか起きない条件: 連続撃破・敵がいて眠れない・夜の群れ・暗い地下。 */
    @GameTest(setupTicks = 20, template = ARENA, batch = "one11")
    public static void serverPlayerSituations(GameTestHelper h) { sweep(h);
        { var l = h.getLevel(); var p = join(h, 8, 8); openSky(h, p);
        try {
            Runnable clear = () -> p.getPersistentData().remove("fh_any");
            for (int i = 0; i < 4; i++) { Husk z = dummy(h, 5 + i * 2, 12, 1); z.hurt(z.damageSources().playerAttack(p), 50); } came(h, p, Kind.KUCHISAKE); clear.run();
            l.setDayTime(18000); l.updateSkyBrightness(); List<Mob> f = new ArrayList<>(); for (int i = 0; i < 4; i++) { Husk z = dummy(h, 4 + i * 2, 11, 20); z.setTarget(p); f.add(z); }
            Events.check(p, false); came(h, p, Kind.FOG_MAN); clear.run();
            Events.sleeping(new net.minecraftforge.event.entity.player.PlayerSleepInBedEvent(p, java.util.Optional.of(p.blockPosition()))); came(h, p, Kind.NULL_ENTITY); clear.run();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(new BlockPos(x, 6, z), net.minecraft.world.level.block.Blocks.STONE);
            h.runAfterDelay(20, () -> { try { clear.run(); while (f.size() > 2) f.remove(2).discard(); f.forEach(z -> z.setTarget(p)); Events.check(p, false); came(h, p, Kind.CAVE_DWELLER); h.succeed(); } finally { l.setDayTime(1000); quit(p); } });
        } catch (RuntimeException x) { l.setDayTime(1000); quit(p); throw x; } }
    }

    /** ベリティは傷つくと変身し、敵がいなくなると戻る。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 500, batch = "one12")
    public static void verityTransformsAndCalmsDown(GameTestHelper h) { sweep(h);
        HorrorAlly v = ally(h, Kind.VERITY, 5, 5); Husk z = dummy(h, 11, 11, 300); v.setHealth(20); boolean[] turned = {false};
        h.succeedWhen(() -> {
            List<HorrorAlly> l = h.getLevel().getEntitiesOfClass(HorrorAlly.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(20), a -> a.kind == Kind.VERITY || a.kind == Kind.VERITY_DEMON);
            if (!turned[0] && l.stream().anyMatch(a -> a.kind == Kind.VERITY_DEMON)) { turned[0] = true; z.discard(); }
            h.assertTrue(turned[0] && l.size() == 1 && l.get(0).kind == Kind.VERITY, "変身=" + turned[0] + " " + l);
        });
    }
    /** ベリティは、傷ついた守る相手を戦いの最中に自分から回復する。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 400, batch = "heal")
    public static void verityHealsWard(GameTestHelper h) {
        sweep(h); ServerPlayer p = join(h, 4, 4); p.setHealth(12); p.getFoodData().setFoodLevel(10); // 満腹による自然回復は止める
        var a = FriendlyHorror.TYPES.get(Kind.VERITY).get().create(h.getLevel()); Vec3 v = h.absoluteVec(new Vec3(6, 2, 6)); a.moveTo(v.x, v.y, v.z, 0, 0); Husk z = dummy(h, 11, 11, 400); a.arrive(p, z); h.getLevel().addFreshEntity(a);
        h.onEachTick(p::doTick); // 通信相手がいないので、プレイヤーの時間は手で進める
        h.succeedWhen(() -> { h.assertTrue(p.getHealth() >= 14, "体力 " + p.getHealth() + " 効果" + p.getActiveEffects() + " ベリティ" + h.relativeVec(a.position()) + " 消滅" + a.isRemoved() + " tick" + a.tickCount + " 標的" + (a.getTarget() == z) + " 守る相手" + (a.ward() == p)); quit(p); });
    }
    /** ボスにも攻撃が通り、つかんだり投げたりはできない。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 200, batch = "boss")
    public static void bossesCanBeHurt(GameTestHelper h) {
        sweep(h); HorrorAlly s = ally(h, Kind.GOATMAN, 4, 4); s.setNoAi(true);
        for (EntityType<? extends Mob> t : List.of(EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.WARDEN)) {
            Mob b = h.spawnWithNoFreeWill(t, new Vec3(9, 2, 9)); float hp = b.getHealth(); Moves.hit(s, b, 9, 1); Moves.grab(s, b, 1, 1);
            h.assertTrue(b.getHealth() < hp && b.getHealth() >= hp - 9.01f, t.toShortString() + " " + hp + "→" + b.getHealth()); h.assertTrue(s.held() == null && !Moves.light(b), "ボスをつかんだ"); b.discard();
        }
        h.succeed();
    }

    /** 戦いが終わったら立ち去る。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 900, batch = "one13")
    public static void leavesWhenDone(GameTestHelper h) { sweep(h); HorrorAlly a = ally(h, Kind.TEKETEKE, 8, 8); h.succeedWhen(() -> h.assertTrue(a.isRemoved(), "まだ居る")); }

    // ---------------------------------------------------------------- 他MODのホラーへの対処
    /** 無敵の敵と、当てても傷つかない敵は、引き寄せて必ず倒す。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 1200, batch = "doom1") // 耐性を剥がす技が先に当たると、確定キルではなく普通に削り切るので長めに待つ
    public static void invulnerableFoesAreKilled(GameTestHelper h) { sweep(h);
        Husk a = dummy(h, 12, 12, 100), b = dummy(h, 12, 4, 100); a.setInvulnerable(true); b.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 9999, 4));
        HorrorAlly s = ally(h, Kind.HEROBRINE, 4, 8);
        h.succeedWhen(() -> { h.assertTrue(a.isRemoved(), "無敵の敵が残っている"); h.assertTrue(b.isRemoved() || b.isDeadOrDying(), "傷つかない敵が残っている " + b.getPersistentData().getInt("fh_immune") + " 体力" + b.getHealth()); s.discard(); });
    }
    /** 普通の敵やバニラのボスは、確定キルの対象にならない。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 100, batch = "doom2")
    public static void ordinaryFoesAreNotDoomed(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.GOATMAN, 4, 4); s.setNoAi(true);
        for (EntityType<? extends Mob> t : List.of(EntityType.HUSK, EntityType.CREEPER, EntityType.WITHER, EntityType.WARDEN, EntityType.SHULKER, EntityType.ENDER_DRAGON)) {
            Mob m = h.spawnWithNoFreeWill(t, new Vec3(9, 2, 9)); for (int i = 0; i < 6; i++) Moves.hit(s, m, .5, 0);
            h.assertTrue(!Foes.untouchable(m), t.toShortString() + " が確定キルの対象になった"); m.discard();
        }
        h.succeed();
    }
    /** 生物でないホラーも、目の前へ引きずり出して消す。村人や普通の乗り物は無事。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 300, batch = "doom3")
    public static void nonLivingHorrorIsErased(GameTestHelper h) { sweep(h);
        Foes.HORROR.put(EntityType.BOAT, true); var boat = h.spawn(EntityType.BOAT, new Vec3(12, 2, 12)); var cart = h.spawn(EntityType.MINECART, new Vec3(12, 2, 4)); Mob v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(8, 2, 12));
        HorrorAlly s = ally(h, Kind.NULL_ENTITY, 4, 8); double[] near = {99}; h.onEachTick(() -> { if (!boat.isRemoved()) near[0] = Math.min(near[0], boat.distanceTo(s)); });
        h.succeedWhen(() -> { h.assertTrue(boat.isRemoved(), "残っている"); Foes.HORROR.remove(EntityType.BOAT); h.assertTrue(near[0] < 3, "引き寄せていない " + near[0]); h.assertTrue(!cart.isRemoved() && v.isAlive(), "無関係の物を消した"); cart.discard(); s.discard(); });
    }
    /** 敵対モブとして作られていなくても、ホラーと分かる種類と、こちら側を傷つけたモブは敵。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 100, batch = "doom4")
    public static void unusualFoesAreRecognised(GameTestHelper h) { sweep(h);
        Mob pig = h.spawnWithNoFreeWill(EntityType.PIG, new Vec3(8, 2, 8)), cow = h.spawnWithNoFreeWill(EntityType.COW, new Vec3(10, 2, 8)), v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(6, 2, 8));
        h.assertTrue(!HorrorAlly.isHostile(pig) && !HorrorAlly.isHostile(cow), "ただの動物を敵とみなした");
        Foes.HORROR.put(EntityType.PIG, true); h.assertTrue(HorrorAlly.isHostile(pig), "ホラー種なのに敵とみなさない"); h.assertTrue(!Foes.untouchable(pig), "倒せるホラーまで確定キルの対象にした"); pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); h.assertTrue(Foes.untouchable(pig), "実質不死のホラーを見逃した"); Foes.HORROR.remove(EntityType.PIG);
        v.hurt(v.damageSources().mobAttack(cow), 1); h.assertTrue(HorrorAlly.isHostile(cow), "村人を襲ったのに敵とみなさない"); h.succeed();
    }
    /** 画面を奪うジャンプスケア: カメラ指示は届かず、味方が身代わりになり、プレイヤーは死なず、犯人は消える。監視カメラなどは邪魔しない。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 400, batch = "scare")
    public static void jumpscareIsTaken(GameTestHelper h) { sweep(h); ServerPlayer p = join(h, 4, 4); p.setHealth(20);
        var out = ((io.netty.channel.embedded.EmbeddedChannel) p.connection.connection.channel()).outboundMessages(); java.util.function.BooleanSupplier cam = () -> out.stream().anyMatch(m -> m instanceof net.minecraft.network.protocol.game.ClientboundSetCameraPacket);
        var boat = h.spawn(EntityType.BOAT, new Vec3(6, 2, 4)); HorrorAlly a = ally(h, Kind.HACHISHAKU, 11, 11); float hp = a.getHealth(); out.clear();
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCameraPacket(boat));
        h.runAfterDelay(5, () -> { h.assertTrue(cam.getAsBoolean() && !a.occupied(), "ホラーと無関係のカメラを止めた"); out.clear(); Foes.HORROR.put(EntityType.BOAT, true); p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCameraPacket(boat)); });
        h.runAfterDelay(12, () -> { h.assertTrue(!cam.getAsBoolean(), "カメラを奪われた"); h.assertTrue(a.occupied(), "身代わりになっていない"); p.kill(); h.assertTrue(p.isAlive(), "ジャンプスケアで死んだ"); h.assertTrue(!net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingAttackEvent(p, p.damageSources().cactus(), 2)), "普通のダメージまで防いだ"); });
        h.runAfterDelay(110, () -> { Foes.HORROR.remove(EntityType.BOAT); boolean gone = boat.isRemoved(); quit(p); h.assertTrue(gone, "犯人が残っている"); h.assertTrue(a.isAlive() && a.getHealth() < hp, "身代わりの傷 " + a.getHealth()); a.discard(); h.succeed(); });
    }
    /** 隠れながら付いて来る: 見つめられたら姿を消し、普段はプレイヤーの視界に入らない。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 700, batch = "lurk")
    public static void lurksOutOfSight(GameTestHelper h) { sweep(h); ServerPlayer p = join(h, 8, 8);
        for (int[] q : new int[][]{{2, 2}, {13, 3}, {3, 13}, {13, 13}, {8, 1}, {1, 8}}) for (int y = 1; y < 5; y++) h.setBlock(new BlockPos(q[0], y + 1, q[1]), net.minecraft.world.level.block.Blocks.OAK_LOG);
        HorrorAlly a = ally(h, Kind.HEROBRINE, 11, 8); a.arrive(p, null); int[] seen = {0, 0}; Vec3[] at = {null};
        h.onEachTick(() -> { p.doTick(); if (a.tickCount > 60 && a.tickCount <= 260) { seen[1]++; if (a.seenBy(p)) seen[0]++; } });
        h.runAfterDelay(290, () -> { Vec3 o = h.absoluteVec(new Vec3(4, 2, 10)); a.teleportTo(o.x, o.y, o.z); at[0] = o; p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, a.getEyePosition()); });
        h.runAfterDelay(340, () -> { double moved = a.position().distanceTo(at[0]); boolean alive = !a.isRemoved(); quit(p); a.discard(); h.assertTrue(alive, "居なくなった"); h.assertTrue(seen[0] < seen[1] / 3, "見え過ぎ " + seen[0] + "/" + seen[1]); h.assertTrue(moved > 2, "見つめられても消えない " + moved); h.succeed(); });
    }
    /** 元MODから借りる怪物は、状況に応じていろいろな種類が来る(元MODがある時だけ)。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 100, batch = "rifts")
    public static void borrowedKindsAnswerSituations(GameTestHelper h) { sweep(h); List<Kind> all = Kind.all().stream().filter(k -> k.rift != null).toList(); if (all.isEmpty()) { h.succeed(); return; }
        var l = h.getLevel(); ServerPlayer p = join(h, 8, 8); java.util.Set<Kind> came = new java.util.HashSet<>();
        try {
            openSky(h, p); l.setDayTime(18000); l.updateSkyBrightness(); p.setHealth(6);
            for (int i = 0; i < 8; i++) { Mob z = i % 3 == 0 ? h.spawnWithNoFreeWill(EntityType.PILLAGER, new Vec3(2 + i * 1.6, 2, 13)) : i % 3 == 1 ? h.spawnWithNoFreeWill(EntityType.SPIDER, new Vec3(2 + i * 1.6, 2, 13)) : dummy(h, 2 + i * 1.6, 13, 20); z.setTarget(p); }
            for (int i = 0; i < 60; i++) { p.getPersistentData().remove("fh_any"); Events.check(p); for (HorrorAlly a : l.getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(20))) { if (a.kind.rift != null) came.add(a.kind); a.discard(); } }
        } finally { l.setDayTime(1000); quit(p); }
        h.assertTrue(came.size() >= 5, "来た種類 " + came); h.succeed();
    }

    // ================================================================ 連携技・なじみ度・召喚
    /** 27組すべて: 片方が始めると、もう片方も同時に始め、両方が当て、体力100の敵は生き残り、最後は手を放す。 */
    @GameTestGenerator
    public static List<TestFunction> duos() {
        if (QUICK) return List.of();
        List<TestFunction> out = new ArrayList<>();
        for (DuoMoves.Duo d : DuoMoves.ALL) if (Kind.all().stream().filter(k -> k.id.equals(d.a()) || k.id.equals(d.b())).count() == 2) out.add(new TestFunction("duos", "duo." + d.id(), FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 200, 20, true, h -> {
            Player p = player(h, 1, 1); java.util.function.Function<String, Kind> of = id -> Kind.all().stream().filter(k -> k.id.equals(id)).findFirst().orElseThrow();
            HorrorAlly a = ally(h, of.apply(d.a()), 8, 3), b = ally(h, of.apply(d.b()), 12, 5); Husk t = dummy(h, 8, 8, 100); t.setYRot(180); LivingEntity v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(11, 2, 8));
            Attack m = a.kind.attacks.stream().filter(x -> x.id().equals(d.id())).findFirst().orElseThrow(); java.util.Set<net.minecraft.world.entity.Entity> hit = new java.util.HashSet<>(); double[] top = {0, 0}; int[] both = {0};
            h.assertTrue(!m.when().test(a), "仲間でもないのに連携しようとした"); a.arrive(p, null); b.arrive(p, null);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingDamageEvent e) -> { if (e.getEntity() == t) hit.add(e.getSource().getEntity()); }); // 同じ瞬間に当たっても、両方数える
            h.onEachTick(() -> { if (a.act() != null && a.act().id().equals(d.id()) && b.act() != null && b.act().id().equals(d.id())) both[0]++;
                if (a.held() != t && b.held() != t) top[0] = Math.max(top[0], h.relativeVec(t.position()).y - 2); });
            h.runAfterDelay(30, () -> { h.assertTrue(m.when().test(a), "相棒が居るのに連携できない"); a.begin(m, t); h.assertTrue(b.mate == a && a.mate == b, "相棒が乗って来ない"); });
            h.runAfterDelay(30 + d.len() + 4, () -> {
                com.mojang.logging.LogUtils.getLogger().info("連携 {} 傷 {} 高さ {}", d.id(), 100 - t.getHealth(), top[0]);
                h.assertTrue(both[0] > d.len() - 6, "同時に動いていない " + both[0]); h.assertTrue(hit.contains(a) && hit.contains(b), "当てていない方が居る " + hit); h.assertTrue(t.isAlive(), "体力100の敵が1回で倒れた");
                h.assertTrue(v.getHealth() == v.getMaxHealth(), "村人に当たった " + v.getLastDamageSource()); h.assertTrue(a.held() == null && b.held() == null && a.mate == null && b.mate == null, "離れていない"); h.assertTrue(t.getPose() == net.minecraft.world.entity.Pose.STANDING, "倒れたまま");
                a.discard(); b.discard(); t.discard(); v.discard(); h.succeed(); });
        }));
        return out;
    }
    /** 専用の組でなくても、捕まえている敵は仲間が反対側から打つ。待っている間だけ呼べる専用の組は、52種すべてに居る。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 900, batch = "assist")
    public static void othersStrikeTheHeld(GameTestHelper h) { sweep(h); Player p = player(h, 1, 1);
        for (Kind k : Kind.all()) { if (k.rift == null || !k.rift.flat()) h.assertTrue(!DuoMoves.partners(k.id).isEmpty(), k.id + " に相棒が居ない"); h.assertTrue(k.attacks.size() < 64, k.id + " の技が多すぎて送れない");
            h.assertTrue(k.attacks.stream().anyMatch(x -> ExtraMoves.BINDS.contains(x.id())) && DuoMoves.helps(k).stream().filter(x -> x.when().test(ally(h, k, 14, 14))).count() >= 2, k.id + " は助太刀し合えない"); } sweep(h);
        HorrorAlly a = ally(h, Kind.HEROBRINE, 8, 5), b = ally(h, Kind.KNELL, 12, 5); a.arrive(p, null); b.arrive(p, null); Husk t = dummy(h, 8, 8, 900); boolean[] helped = {false};
        Attack g = a.kind.attacks.stream().filter(x -> ExtraMoves.BINDS.contains(x.id())).findFirst().orElseThrow(); h.onEachTick(() -> { if (a.tickCount > 30 && a.act() == null) a.begin(g, t); }); // 仲間も自分で戦っているので、手が空くまで何度か捕まえる
        h.onEachTick(() -> helped[0] |= b.mate == a && a.act() != null && b.act() != null && Moves.dir(t, a).dot(Moves.dir(t, b)) < 0);
        h.succeedWhen(() -> h.assertTrue(helped[0], "仲間が手を貸さない 敵" + h.relativeVec(t.position()) + " A" + h.relativeVec(a.position()) + a.act() + " B" + h.relativeVec(b.position()) + b.act() + " 相棒" + (b.mate == a) + " 参加" + b.joins() + " 次" + (a.nextAssist - a.tickCount) + " 消滅" + a.isRemoved() + b.isRemoved()));
    }
    /** 燃えている敵を怯えさせても、うずくまる姿勢は出て、消火の音は連打されない(凍ったまま tick に入ると、バニラが鳴らす)。 */
    @GameTest(template = ARENA, batch = "burning", timeoutTicks = 60)
    public static void burningFoesCowerQuietly(GameTestHelper h) { sweep(h);
        HorrorAlly s = ally(h, Kind.HEROBRINE, 3, 3); Husk t = dummy(h, 8, 8, 60); t.setSecondsOnFire(20); Dread.add(t, 100, s); h.assertTrue(Dread.broken(t), "崩れない"); int[] n = {0, 0};
        java.util.function.Consumer<LivingEvent.LivingTickEvent> pose = e -> { if (e.getEntity() == t && t.getTicksFrozen() >= Dread.COWER) n[0]++; }, noise = e -> { if (e.getEntity() == t && t.getRemainingFireTicks() > 0 && t.getTicksFrozen() > 0) n[1]++; };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, LivingEvent.LivingTickEvent.class, pose); MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingEvent.LivingTickEvent.class, noise);
        h.runAfterDelay(40, () -> { MinecraftForge.EVENT_BUS.unregister(pose); MinecraftForge.EVENT_BUS.unregister(noise); h.assertTrue(n[0] > 20, "燃えていると、うずくまらない " + n[0]); h.assertTrue(n[1] == 0, "消火の音が鳴る " + n[1]); sweep(h); h.succeed(); });
    }
    /** 相棒が揃って戦えば、放っておいても連携技が出る。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 1500, batch = "pairs")
    public static void pairsTeamUpInRealFights(GameTestHelper h) { sweep(h); Player p = player(h, 1, 1); HorrorAlly a = ally(h, Kind.HEROBRINE, 6, 5), b = ally(h, Kind.NULL_ENTITY, 10, 5); a.arrive(p, null); b.arrive(p, null); Husk t = dummy(h, 8, 9, 900);
        h.succeedWhen(() -> { h.assertTrue(a.act() != null && DuoMoves.has(a.act().id()) && b.act() != null && DuoMoves.has(b.act().id()) && b.mate == a, "連携技が出ない"); com.mojang.logging.LogUtils.getLogger().info("自然に連携 {}tick 敵の体力 {}", a.tickCount, t.getHealth()); });
    }
    /** なじみ度: 一緒に倒すと上がり、殴ると下がり、死んでも残る。段階ごとに待ち・力・贈り物・見守り・救援が変わる。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 100, batch = "bond")
    public static void bondsGrow(GameTestHelper h) { sweep(h); ServerPlayer p = join(h, 8, 8); var l = h.getLevel(); Kind k = Kind.TEKETEKE;
        try {
            HorrorAlly a = ally(h, k, 10, 8); a.arrive(p, null); Husk z = dummy(h, 11, 8, 1); a.killedEntity(l, z); h.assertTrue(Bond.points(p, k) == 1, "仲間が倒しても上がらない " + Bond.points(p, k)); z.discard();
            Husk y = dummy(h, 12, 8, 1); y.hurt(y.damageSources().playerAttack(p), 50); h.assertTrue(Bond.points(p, k) == 2, "そばで倒しても上がらない " + Bond.points(p, k));
            Bond.add(p, k, 8); h.assertTrue(Bond.level(p, k) == 1, "10点で顔見知りにならない"); p.setShiftKeyDown(true); a.hurt(a.damageSources().playerAttack(p), 1); p.setShiftKeyDown(false); h.assertTrue(Bond.points(p, k) == 7, "殴っても下がらない " + Bond.points(p, k));
            long slow = Bond.wait(p, k, 100); Bond.add(p, k, 30); h.assertTrue(Bond.wait(p, k, 100) < slow && Bond.power(a) > 1.09, "なじんでも変わらない"); h.assertTrue(Bond.points(p, Kind.VERITY) == 0, "別の種類まで上がった");
            Bond.gift(a); h.assertTrue(!l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(6)).isEmpty(), "贈り物が無い"); a.discard();
            ServerPlayer q = new ServerPlayer(l.getServer(), l, new com.mojang.authlib.GameProfile(p.getUUID(), "tester")); q.restoreFrom(p, false); h.assertTrue(Bond.points(q, k) == Bond.points(p, k), "死ぬと消える");
            h.assertTrue(Events.visit(p) == null, "なじみなのに見守りに来た"); Bond.add(p, k, 60); HorrorAlly w = Events.visit(p); h.assertTrue(w != null && w.kind == k && w.distanceTo(p) > 7, "見守りに来ない " + w); w.discard();
            Husk t = dummy(h, 8, 12, 20); p.getPersistentData().putLong("fh_any", l.getGameTime() + 9999); p.getPersistentData().remove("fh_" + k.id); h.assertTrue(Events.rescue(p, t) == null, "相棒なのに駆けつけた"); Bond.add(p, k, 200);
            Player m = player(h, 8, 8); Bond.add(m, k, 200); m.setHealth(6); hurtBy(m, t, 1); came(h, m, k); h.succeed(); // 入ったばかりの本物のプレイヤーは、しばらく傷つかない
        } finally { quit(p); }
    }
    /** 全種類: 鏡の作り方と贈り物があり、呼べて、離れても付いて来て、出直しても傷は残り、倒れたら終わり。しまった者は出て来ない。 */
    @GameTestGenerator
    public static List<TestFunction> summons() {
        if (QUICK) return List.of();
        List<TestFunction> out = new ArrayList<>();
        for (Kind k : Kind.all()) out.add(new TestFunction("summons", "summon." + k.id, FriendlyHorror.ID + ":" + ARENA, Rotation.NONE, 160, 20, true, h -> { ServerPlayer p = join(h, 8, 8); var l = h.getLevel(); // 並べて走らせるので、よその怪物は消さない
            Runnable check = () -> { var r = l.getServer().getRecipeManager().byKey(FriendlyHorror.rl(k.id + "_mirror")).orElseThrow(); h.assertTrue(r.getResultItem(l.registryAccess()).getItem() instanceof Summon.Mirror m && m.kind == k && r.getIngredients().size() >= 3 && r.getIngredients().stream().noneMatch(i -> i.isEmpty()), "作り方がおかしい");
                h.assertTrue(l.getServer().getLootData().getLootTable(FriendlyHorror.rl("gifts/" + k.id)) != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "贈り物が無い"); };
            try {
                check.run(); if (k == Kind.TRUE_FORM || k == Kind.FALSE_HYDRA) { Summon.use(p, k); h.assertTrue(Kind.roomy(p) || Summon.live(p, k) == null, "屋内に巨体を呼んだ"); clear(h, p); }
                Summon.use(p, k); HorrorAlly a = Summon.live(p, k); h.assertTrue(a != null && a.bound() && a.ownerId().equals(p.getUUID()) && !a.shouldBeSaved(), "呼べない"); a.setHealth(a.getMaxHealth() * .5f); Summon.sync(p);
                h.assertTrue(Summon.live(p, k) == a, "近くに居るのに出し直した"); Summon.quit(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p)); h.assertTrue(a.isRemoved() && Summon.live(p, k) == null, "抜けたのに残っている");
                Summon.sync(p); HorrorAlly b = Summon.live(p, k); h.assertTrue(b != null && b != a && Math.abs(b.getHealth() - b.getMaxHealth() * .5f) < 1.5, "入り直しても戻らない " + b);
                Vec3 far = b.position().add(0, 0, 90); b.setPos(far); Summon.sync(p); HorrorAlly c = Summon.live(p, k); h.assertTrue(c != null && c != b && b.isRemoved() && c.distanceTo(p) < 12, "はぐれたまま"); // 遠くに置いて来た時
                p.setShiftKeyDown(true); Summon.use(p, k); p.setShiftKeyDown(false); Summon.sync(p); h.assertTrue(Summon.live(p, k) == null, "しまったのに出て来る");
                Summon.use(p, k); HorrorAlly d = Summon.live(p, k); h.assertTrue(d != null, "しまった者を出せない"); d.hurt(d.damageSources().fellOutOfWorld(), 99999); h.assertTrue(!d.isAlive(), "倒せない");
                Summon.sync(p); h.assertTrue(Summon.live(p, k) == null && Summon.book(p).isEmpty(), "倒れたのに戻って来る"); Summon.use(p, k); h.assertTrue(Summon.live(p, k) == null, "待たずに呼べた");
                Bond.tag(p, "fh_dead").putLong(Bond.key(k), 0); Summon.use(p, k); h.assertTrue(Summon.live(p, k) != null, "待っても呼べない"); h.succeed();
            } finally { quit(p); }
        }));
        return out;
    }
    private static void clear(GameTestHelper h, Player p) { var l = h.getLevel(); for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = l.getMaxBuildHeight() - 1; y > p.getY() + 1; y--) { BlockPos b = new BlockPos(p.getBlockX() + x, y, p.getBlockZ() + z); if (!l.isEmptyBlock(b)) l.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2); } }
    /** 呼んだ者は、敵が居なくても立ち去らず、上限があり、変身しても同じ1体。祭壇は形が揃った時だけ働く。 */
    @GameTest(setupTicks = 20, template = ARENA, timeoutTicks = 1300, batch = "stays")
    public static void summonedStayUntilDeath(GameTestHelper h) { sweep(h); ServerPlayer p = join(h, 8, 8); p.setInvulnerable(true); var l = h.getLevel(); var B = new Object() { void set(int x, int y, int z, net.minecraft.world.level.block.Block b) { h.setBlock(new BlockPos(x, y, z), b); } };
        try {
            for (Kind k : List.of(Kind.VERITY, Kind.GOATMAN, Kind.KNELL, Kind.SMILER)) Summon.use(p, k); h.assertTrue(Summon.live(p, Kind.KNELL) != null && Summon.live(p, Kind.SMILER) == null, "上限が効かない");
            HorrorAlly v = Summon.live(p, Kind.VERITY).become(Kind.VERITY_DEMON); Summon.sync(p); h.assertTrue(Summon.live(p, Kind.VERITY) == v && l.getEntitiesOfClass(HorrorAlly.class, p.getBoundingBox().inflate(30)).size() == 3, "変身で増えた"); v.discard(); Summon.sync(p);
            HorrorAlly w = Summon.live(p, Kind.VERITY); h.assertTrue(w != null && w.kind == Kind.VERITY_DEMON && w.transformed(), "怒ったまま戻らない"); Summon.putAway(p, w);
            var N = net.minecraft.world.level.block.Blocks.AIR; BlockPos rack = h.absolutePos(new BlockPos(3, 5, 3)); for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) B.set(x, 3, z, net.minecraft.world.level.block.Blocks.GOLD_BLOCK); B.set(3, 4, 3, net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE); B.set(3, 5, 3, net.minecraft.world.level.block.Blocks.NETHERRACK);
            h.assertTrue(!Summon.shrine(l, rack), "灯りの無い祭壇が働いた"); for (int[] q : new int[][]{{2, 3}, {4, 3}, {3, 2}, {3, 4}}) B.set(q[0], 4, q[1], net.minecraft.world.level.block.Blocks.REDSTONE_TORCH); h.assertTrue(Summon.shrine(l, rack), "祭壇が働かない");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FLINT_AND_STEEL));
            net.minecraftforge.common.ForgeHooks.onRightClickBlock(p, net.minecraft.world.InteractionHand.MAIN_HAND, rack, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(rack), net.minecraft.core.Direction.UP, rack, false)); h.assertTrue(Summon.live(p, Kind.HEROBRINE) != null, "火を付けても来ない");
        } catch (RuntimeException e) { quit(p); throw e; }
        h.runAfterDelay(1000, () -> { try { for (Kind k : List.of(Kind.HEROBRINE, Kind.GOATMAN, Kind.KNELL)) h.assertTrue(Summon.live(p, k) != null, k.id + " が立ち去った"); h.succeed(); } finally { quit(p); sweep(h); } });
    }
}
