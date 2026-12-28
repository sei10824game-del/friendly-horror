package com.friendlyhorror;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 割れた鏡とヘロブラインの祭壇。呼んだ者は、倒れるまで付いて来る。
 * 誰を呼んでいるかはプレイヤー側の記録が正で、世界には保存しない。離れたり世界を移ったりしたら、記録からそばへ出し直す。
 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID)
final class Summon {
    private Summon() {}
    private static final int OUT = 0, AWAY = 1, WAIT = 2; // 外に居る, 鏡の中, 体が大きすぎて、空の見える所へ出るのを待っている
    private static final Map<UUID, Map<String, HorrorAlly>> LIVE = new HashMap<>();

    static class Mirror extends Item {
        final Kind kind;
        Mirror(Kind k) { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); kind = k; }
        @Override public Component getName(ItemStack i) { return Component.translatable("item." + FriendlyHorror.ID + ".mirror", kind.title()); }
        @Override public void appendHoverText(ItemStack i, Level l, List<Component> t, TooltipFlag f) { for (int n = 0; n < 3; n++) t.add(Component.translatable("item." + FriendlyHorror.ID + ".mirror." + n).withStyle(ChatFormatting.GRAY)); }
        @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
            if (p instanceof ServerPlayer s) Summon.use(s, kind); return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
        }
        @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> c) { Settings.mirror(c); }
    }

    static CompoundTag book(Player p) { return Bond.tag(p, "fh_bound"); }
    static HorrorAlly live(Player p, Kind k) { HorrorAlly a = LIVE.getOrDefault(p.getUUID(), Map.of()).get(Bond.key(k)); return a == null || a.isRemoved() || !a.isAlive() ? null : a; }
    private static long now(Player p) { return p.level().getGameTime(); }
    private static void say(Player p, String key, Object... a) { p.displayClientMessage(Component.translatable("summon." + FriendlyHorror.ID + "." + key, a).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true); }

    /** 居なければ呼ぶ。居れば、そばへ呼び寄せるか、しゃがんでいれば鏡へ戻す。 */
    static void use(ServerPlayer p, Kind k) {
        CompoundTag b = book(p), dead = Bond.tag(p, "fh_dead"); String key = Bond.key(k); HorrorAlly a = live(p, k); boolean known = b.contains(key);
        if (a != null) { if (p.isShiftKeyDown()) putAway(p, a); else { a.callTo(p); say(p, "here", a.getDisplayName()); } return; }
        if (known && b.getCompound(key).getInt("away") != AWAY && !huge(k)) return; // 出し直す途中
        long wait = dead.getLong(key) - now(p);
        if (!known && wait > 0 && !p.getAbilities().instabuild) { say(p, "wait", k.title(), (wait + 19) / 20); return; }
        if (b.getAllKeys().stream().filter(x -> !x.equals(key) && b.getCompound(x).getInt("away") != AWAY).count() >= FriendlyHorror.MAX_SUMMONED.get()) { say(p, "full"); return; }
        if (huge(k) && !Kind.roomy(p)) { say(p, "sky", k.title()); return; }
        a = bring(p, k, known ? b.getCompound(key) : null); if (a == null) { say(p, "room"); return; }
        a.playSound(FriendlyHorror.sound(a.kind, "omen"), 1.6f, 1); Moves.sound(p, SoundEvents.GLASS_BREAK, 1, .5f); say(p, "come", a.getDisplayName());
    }
    private static boolean huge(Kind k) { return k == Kind.TRUE_FORM || k == Kind.FALSE_HYDRA; }
    private static HorrorAlly bring(ServerPlayer p, Kind k, CompoundTag r) {
        if (r != null) k = Kind.all().stream().filter(x -> x.id.equals(r.getString("kind"))).findFirst().orElse(null);
        if (k == null || huge(k) && !Kind.roomy(p)) return null;
        var type = FriendlyHorror.TYPES.get(k).get(); Vec3 at = null; for (int i = 0; i < 16 && at == null; i++) at = Moves.stand(p.level(), Moves.around(p, 2.5 + i % 8 * .6, p.getRandom().nextInt(360)), type);
        HorrorAlly a = at == null ? null : type.create(p.level()); if (a == null) return null;
        a.moveTo(at.x, at.y, at.z, 0, 0); a.bind(p);
        if (r != null) { a.restore(r, now(p)); if (r.contains("name")) a.setCustomName(Component.Serializer.fromJson(r.getString("name"))); }
        p.level().addFreshEntity(a); keep(p, a); return a;
    }
    /** 生きている1体を、記録に結び付ける。 */
    static void keep(Player p, HorrorAlly a) { LIVE.computeIfAbsent(p.getUUID(), x -> new HashMap<>()).put(Bond.key(a.kind), a); note(p, a, OUT); }
    private static void note(Player p, HorrorAlly a, int away) {
        CompoundTag r = new CompoundTag(); r.putString("kind", a.kind.id); r.putFloat("hp", a.getHealth()); r.putBoolean("angry", a.transformed()); r.putInt("away", away); r.putLong("at", now(p));
        if (a.hasCustomName()) r.putString("name", Component.Serializer.toJson(a.getCustomName())); book(p).put(Bond.key(a.kind), r);
    }
    static void putAway(Player p, HorrorAlly a) { leave(p, a, AWAY); say(p, "away", a.getDisplayName()); }
    /** 山のような体は、空の見える所へ出るまで姿を消しておく。 */
    static void hide(Player p, HorrorAlly a) { leave(p, a, WAIT); }
    private static void leave(Player p, HorrorAlly a, int why) { note(p, a, why); LIVE.get(p.getUUID()).remove(Bond.key(a.kind)); a.depart(); }
    /** 倒れた。記録を消し、しばらく呼べなくする。 */
    static void died(HorrorAlly a) {
        ServerPlayer p = a.level().getServer().getPlayerList().getPlayer(a.ownerId()); if (p == null || LIVE.getOrDefault(p.getUUID(), Map.of()).get(Bond.key(a.kind)) != a) return;
        LIVE.get(p.getUUID()).remove(Bond.key(a.kind)); book(p).remove(Bond.key(a.kind)); Bond.tag(p, "fh_dead").putLong(Bond.key(a.kind), now(p) + Bond.wait(p, a.kind, FriendlyHorror.SUMMON_COOLDOWN.get()));
        Moves.sound(p, SoundEvents.GLASS_BREAK, 1, .8f); say(p, "dead", a.getDisplayName());
    }

    /** 1秒ごとに、記録と実物を合わせる。 */
    @SubscribeEvent static void tick(TickEvent.PlayerTickEvent e) { if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p && p.tickCount % 20 == 0) sync(p); }
    static void sync(ServerPlayer p) {
        CompoundTag b = book(p); if (b.isEmpty() || !p.isAlive() || p.isSpectator()) return;
        for (String key : List.copyOf(b.getAllKeys())) {
            CompoundTag r = b.getCompound(key); Kind k = Kind.all().stream().filter(x -> x.id.equals(key)).findFirst().orElse(null); if (k == null || r.getInt("away") == AWAY) continue;
            HorrorAlly a = live(p, k); if (a != null && a.level() == p.level() && a.distanceToSqr(p) < 64 * 64) { note(p, a, OUT); continue; }
            if (a != null) { note(p, a, OUT); a.discard(); } // 遠くへ置いて来たか、別の世界に居る
            bring(p, k, b.getCompound(key));
        }
    }
    @SubscribeEvent static void quit(PlayerEvent.PlayerLoggedOutEvent e) {
        Map<String, HorrorAlly> m = LIVE.remove(e.getEntity().getUUID()); if (m != null) for (HorrorAlly a : m.values()) if (a.isAlive() && !a.isRemoved()) { note(e.getEntity(), a, OUT); a.discard(); }
    }
    /** 割れた鏡の作り方は最初から、それぞれの鏡の作り方は、割れた鏡を作った時に本に載る。 */
    @SubscribeEvent static void login(PlayerEvent.PlayerLoggedInEvent e) { teach(e.getEntity(), s -> s.equals("cracked_mirror")); }
    @SubscribeEvent static void crafted(PlayerEvent.ItemCraftedEvent e) { if (e.getCrafting().is(FriendlyHorror.CRACKED_MIRROR.get())) teach(e.getEntity(), s -> true); }
    private static void teach(Player p, java.util.function.Predicate<String> f) { if (p.getServer() != null) p.awardRecipes(p.getServer().getRecipeManager().getRecipes().stream().filter(r -> r.getId().getNamespace().equals(FriendlyHorror.ID) && f.test(r.getId().getPath())).toList()); }

    /** ヘロブラインの祭壇: 金ブロック3×3の中央に苔むした丸石、その四方にレッドストーントーチ、上にネザーラック。火を付けると来る。 */
    static boolean shrine(Level l, BlockPos rack) {
        BlockPos moss = rack.below(), gold = moss.below(); if (!l.getBlockState(rack).is(Blocks.NETHERRACK) || !l.getBlockState(moss).is(Blocks.MOSSY_COBBLESTONE)) return false;
        return BlockPos.betweenClosedStream(gold.offset(-1, 0, -1), gold.offset(1, 0, 1)).allMatch(q -> l.getBlockState(q).is(Blocks.GOLD_BLOCK))
                && Stream.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST).map(d -> l.getBlockState(moss.relative(d))).allMatch(s -> s.is(Blocks.REDSTONE_TORCH) || s.is(Blocks.REDSTONE_WALL_TORCH));
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void light(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getFace() != Direction.UP || !(e.getItemStack().is(Items.FLINT_AND_STEEL) || e.getItemStack().is(Items.FIRE_CHARGE)) || !shrine(p.level(), e.getPos())) return;
        boolean before = live(p, Kind.HEROBRINE) != null; use(p, Kind.HEROBRINE); HorrorAlly a = live(p, Kind.HEROBRINE); if (a != null && !before) Moves.bolt(a);
    }
}
