package com.friendlyhorror;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** なじみ度。一緒に敵を倒すほど上がり、段階ごとに行動が変わる。プレイヤーに保存され、死んでも残る。 */
final class Bond {
    private Bond() {}
    /** 段階1〜4に要る点数。見知らぬ怪物 → 顔見知り → なじみ → 相棒 → とりつかれた仲。 */
    static final int[] NEED = {10, 30, 80, 200};
    static final int GIFTS = 2, WATCH = 3, RESCUE = 4;

    /** 死んでも消えない保存場所。 */
    static CompoundTag tag(Player p, String name) {
        CompoundTag all = p.getPersistentData(), keep = all.getCompound(Player.PERSISTED_NBT_TAG), t = keep.getCompound(name);
        all.put(Player.PERSISTED_NBT_TAG, keep); keep.put(name, t); return t;
    }
    /** ベリティは、怒った姿になっても同じ1体。 */
    static String key(Kind k) { return (k == Kind.VERITY_DEMON ? Kind.VERITY : k).id; }
    static int points(Player p, Kind k) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("fh_bond").getInt(key(k)); }
    static int level(Player p, Kind k) { if (p == null) return 0; int n = points(p, k), l = 0; while (l < NEED.length && n >= NEED[l]) l++; return l; }
    static void add(Player p, Kind k, int n) {
        if (p == null || p.level().isClientSide) return;
        int was = level(p, k); tag(p, "fh_bond").putInt(key(k), Mth.clamp(points(p, k) + n, 0, 9999)); int now = level(p, k);
        if (now > was) p.displayClientMessage(Component.translatable("bond." + FriendlyHorror.ID + ".up", k.title(), rank(now)).withStyle(ChatFormatting.DARK_RED), false);
    }
    static Component rank(int level) { return Component.translatable("bond." + FriendlyHorror.ID + "." + level); }
    static void show(Player p, HorrorAlly a) {
        int l = level(p, a.kind); Component c = Component.translatable("bond." + FriendlyHorror.ID + ".show", a.getDisplayName(), rank(l), points(p, a.kind) + (l < NEED.length ? "/" + NEED[l] : ""));
        p.displayClientMessage(c.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
    }

    /** 再び来るまでの待ち。1段階ごとに15%短い。 */
    static long wait(Player p, Kind k, int seconds) { return seconds * 20L * (100 - 15 * level(p, k)) / 100; }
    /** 立ち去るまでの長さ。1段階ごとに25%長い。 */
    static int linger(Player p, Kind k) { return FriendlyHorror.LEAVE_AFTER.get() * 5 * (4 + level(p, k)); }
    /** 攻撃力。1段階ごとに5%。 */
    static double power(HorrorAlly s) { return 1 + .05 * level(s.ward(), s.kind); }

    /** 立ち去る時、背後に贈り物を置いていく。中身はその怪物の鏡の材料。 */
    static void gift(HorrorAlly s) {
        if (!(s.ward() instanceof ServerPlayer p) || level(p, s.kind) < GIFTS) return;
        ServerLevel l = p.serverLevel(); Vec3 v = Moves.stand(l, Moves.behind(p, 1.5), s.getType()); if (v == null) v = p.position();
        var table = l.getServer().getLootData().getLootTable(FriendlyHorror.rl("gifts/" + s.kind.id));
        for (ItemStack i : table.getRandomItems(new LootParams.Builder(l).withParameter(LootContextParams.ORIGIN, v).withParameter(LootContextParams.THIS_ENTITY, s).create(LootContextParamSets.GIFT))) {
            ItemEntity e = new ItemEntity(l, v.x, v.y + .2, v.z, i, 0, 0, 0); e.setPickUpDelay(20); l.addFreshEntity(e);
        }
        p.displayClientMessage(Component.translatable("bond." + FriendlyHorror.ID + ".gift").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
    }
}
