package com.friendlyhorror;

import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 他のホラーMODが画面を奪うジャンプスケアを始めたら、プレイヤーの代わりに味方ホラーへ受けさせる。
 * 検知: カメラの乗っ取り・ジャンプスケア名の効果音/状態異常 (サーバー側)、ジャンプスケア名の画面/重ね絵・カメラの乗っ取り (クライアントから {@link Report})。
 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID)
public final class Scare {
    private Scare() {}
    static final Pattern NAME = Pattern.compile("jump_?scare", Pattern.CASE_INSENSITIVE);
    private static final Set<Object> PASS = ConcurrentHashMap.newKeySet(); // 調べ終えて、そのまま送ってよいカメラ指示

    record Report() {}
    static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(FriendlyHorror.rl("scare"), () -> "1", v -> true, v -> true);
    static void init() {
        NET.registerMessage(0, Report.class, (m, b) -> {}, b -> new Report(), (m, c) -> {
            ServerPlayer p = c.get().getSender(); if (p != null) c.get().enqueueWork(() -> divert(p)); c.get().setPacketHandled(true); });
    }

    // ---------------------------------------------------------------- 検知
    @SubscribeEvent
    static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !FriendlyHorror.TAKE_SCARES.get()) return;
        ServerGamePacketListenerImpl net = p.connection;
        net.connection.channel().pipeline().addLast("friendlyhorror_scare", new ChannelOutboundHandlerAdapter() {
            @Override public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise done) throws Exception {
                if (!(msg instanceof ClientboundSetCameraPacket c) || PASS.remove(c) || net.player.isSpectator()) { super.write(ctx, msg, done); return; }
                FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer(5)); c.write(b); int id = b.readVarInt(); b.release();
                if (id == net.player.getId()) { super.write(ctx, msg, done); return; }
                done.trySuccess(); // いったん止め、ホラーの仕業でなければ(監視カメラなど)送り直す
                net.player.server.execute(() -> { if (culprit(net.player) == null || !divert(net.player)) { PASS.add(c); net.send(c); } });
            }
        });
    }
    @SubscribeEvent static void sound(PlayLevelSoundEvent.AtEntity e) { heard(e.getLevel(), e.getEntity().position(), e); }
    @SubscribeEvent static void sound(PlayLevelSoundEvent.AtPosition e) { heard(e.getLevel(), e.getPosition(), e); }
    private static void heard(Level l, Vec3 at, PlayLevelSoundEvent e) {
        if (l.isClientSide || e.getSound() == null || !foreign(e.getSound().value().getLocation())) return;
        if (l.getNearestPlayer(at.x, at.y, at.z, 10, false) instanceof ServerPlayer p) p.server.execute(() -> divert(p));
    }
    @SubscribeEvent static void effect(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer p && foreign(BuiltInRegistries.MOB_EFFECT.getKey(e.getEffectInstance().getEffect())) && divert(p)) e.setResult(Event.Result.DENY);
    }
    static boolean foreign(ResourceLocation id) { return id != null && !id.getNamespace().equals(FriendlyHorror.ID) && NAME.matcher(id.getPath()).find(); }

    // ---------------------------------------------------------------- 身代わり
    private static Entity culprit(ServerPlayer p) {
        return p.level().getEntities(p, p.getBoundingBox().inflate(12), e -> !e.isRemoved() && Foes.horror(e)).stream().min((a, b) -> Double.compare(a.distanceToSqr(p), b.distanceToSqr(p))).orElse(null);
    }
    /** 味方を呼び、犯人をその目の前へ移す。身代わりが立てられなければ false。 */
    static boolean divert(ServerPlayer p) {
        CompoundTag d = p.getPersistentData(); long now = p.level().getGameTime();
        if (now < d.getLong("fh_shield") - 160) return true; // 同じジャンプスケアの続き
        if (!FriendlyHorror.TAKE_SCARES.get() || !p.isAlive() || p.isSpectator()) return false;
        HorrorAlly a = p.level().getEntitiesOfClass(HorrorAlly.class, new AABB(p.blockPosition()).inflate(48), x -> x.isAlive() && !x.occupied()).stream().min((x, y) -> Double.compare(x.distanceToSqr(p), y.distanceToSqr(p))).orElse(null);
        if (a == null) {
            List<Kind> l = new ArrayList<>(Kind.all()); l.remove(Kind.VERITY_DEMON); l.removeIf(k -> FriendlyHorror.DISABLED.get().contains(k.id)); Collections.shuffle(l);
            for (Kind k : l) if ((a = Events.enter(p, k, null)) != null) break;
        }
        if (a == null) return false;
        d.putLong("fh_shield", now + 200);
        Entity by = culprit(p), stand = by;
        EntityType<?> body = by == null ? null : body(by); var look = by == null || body != by.getType() ? null : by.getEntityData().getNonDefaultValues();
        endScene(p);
        if (by != null && by.isRemoved()) { // 演出の終了と一緒に消えたなら、同じ姿のものを味方の前に出し直す(保存データから戻すと元MODが自分で消してしまうので、見た目だけ写す)
            stand = body.create(p.level());
            if (stand != null) { if (look != null) stand.getEntityData().assignValues(look); stand.moveTo(a.position()); p.level().addFreshEntity(stand); }
        }
        Vec3 seat = stage(p, a); // プレイヤーの目の前で受ける。元MODの怪物は薄い板なので、真横から見えなくならないよう斜めに立つ
        if (seat != null) { a.stopRiding(); a.moveTo(seat.x, seat.y, seat.z, p.getYRot() + 45, 0); a.setYHeadRot(a.getYRot()); a.setYBodyRot(a.getYRot()); }
        a.takeScare(stand);
        p.displayClientMessage(Component.translatable("scare." + FriendlyHorror.ID, a.getDisplayName()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
        return true;
    }
    /** プレイヤーの視線の先で、見通しが利いて立てる場所。無ければ null (その場で受ける)。 */
    private static Vec3 stage(ServerPlayer p, HorrorAlly a) {
        for (double r = 4 + a.getBbHeight() * .6; r >= 2; r--) for (int deg : new int[]{0, 15, -15, 30, -30}) {
            Vec3 at = Moves.stand(p.level(), p.position().add(Vec3.directionFromRotation(0, p.getYRot() + deg).scale(r)), a.getType());
            if (at != null && p.level().clip(new ClipContext(p.getEyePosition(), at.add(0, 1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return at;
        }
        return null;
    }
    private static final String[] BODIES = {"evil", "goatevil", "quad_red", "goat", "spotted", "ansiedad", "smiler", "unknown", "run", "screamer", "hello", "redlight", "evil", "tortura", "vida", "jester", "goat_jester", "luz", "diversion", "solocorre"};
    /** The Parallel Stalker の画面専用の形(顔だけで、始めは大きさ0)は、同じ怪物の全身の種類に読み替える。 */
    private static EntityType<?> body(Entity by) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(by.getType()).toString().equals("twixxel:jumpscare")) return by.getType();
        try {
            int js = ((Number) by.getClass().getMethod("getProp", String.class).invoke(by, "js")).intValue();
            ResourceLocation id = new ResourceLocation("twixxel", "stalker_" + BODIES[js]);
            return BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? BuiltInRegistries.ENTITY_TYPE.get(id) : by.getType();
        } catch (ReflectiveOperationException | RuntimeException x) { return by.getType(); }
    }
    /** The Parallel Stalker の演出を、死亡させずに終わらせる(持ち物の表示・無敵・位置も元に戻る)。 */
    private static void endScene(ServerPlayer p) {
        if (!ModList.get().isLoaded("twixxel")) return;
        try {
            Class<?> c = Class.forName("com.twixxel.stalker.event.JumpScare"); Field f = c.getDeclaredField("ACTIVE"); f.setAccessible(true);
            Object scene = ((Map<?, ?>) f.get(null)).get(p.getUUID()); if (scene == null) return;
            Method m = c.getDeclaredMethod("finish", scene.getClass(), ServerPlayer.class, boolean.class); m.setAccessible(true); m.invoke(null, scene, p, false);
        } catch (ReflectiveOperationException | RuntimeException x) { LogUtils.getLogger().warn("Parallel Stalker の演出を止められません (版が違う可能性)。即死だけを防ぎます", x); }
    }

    /** 身代わりが立った直後の、ジャンプスケアによる即死だけを防ぐ。普通のダメージや落下はそのまま受ける。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void shield(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.level().getGameTime() < p.getPersistentData().getLong("fh_shield") && e.getAmount() >= p.getHealth() && byScare(e.getSource())) e.setCanceled(true);
    }
    private static boolean byScare(DamageSource s) {
        Entity by = s.getEntity(); if (by != null) return Foes.horror(by);
        return s.is(DamageTypes.GENERIC_KILL) || s.is(DamageTypes.GENERIC) || s.is(DamageTypes.MAGIC) || s.typeHolder().unwrapKey().map(k -> !k.location().getNamespace().equals("minecraft")).orElse(true);
    }
}
