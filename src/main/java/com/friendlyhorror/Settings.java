package com.friendlyhorror;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 設定画面と、そこで決めた揺れ・音量の働き。鏡に映る姿もここで描く。 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID, value = Dist.CLIENT)
final class Settings {
    private Settings() {}
    static void init() { ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class, () -> new ConfigScreenHandler.ConfigScreenFactory((mc, last) -> new Main(last))); }

    // ---------------------------------------------------------------- 画面
    private static final String T = "options." + FriendlyHorror.ID + ".";
    private static <V> OptionInstance.TooltipSupplier<V> tip(String k) { return OptionInstance.cachedConstantTooltip(Component.translatable(T + k + ".tip")); }
    private static OptionInstance<Integer> number(ForgeConfigSpec.IntValue v, String k, int min, int max, String unit) {
        return new OptionInstance<>(T + k, tip(k), (c, n) -> Component.translatable("options.generic_value", c, Component.translatable(T + unit, n)), new OptionInstance.IntRange(min, max), Mth.clamp(v.get(), min, max), v::set);
    }
    private static OptionInstance<Boolean> flag(ForgeConfigSpec.BooleanValue v, String k) { return OptionInstance.createBoolean(T + k, tip(k), v.get(), v::set); }

    private abstract static class Page extends Screen {
        final Screen last; OptionsList list;
        Page(Screen last, String title) { super(Component.translatable(T + title)); this.last = last; }
        abstract void fill();
        /** よそのサーバーでは、そのサーバーの設定が使われる。手元のファイルを変えても効かない。 */
        boolean remote() { return minecraft.getConnection() != null && !minecraft.hasSingleplayerServer(); }
        @Override protected void init() {
            list = new OptionsList(minecraft, width, height, 32, height - 32, 25); addRenderableWidget(list); fill();
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 100, height - 27, 200, 20).build());
        }
        void lock(OptionInstance<?>... l) { if (remote()) for (OptionInstance<?> o : l) list.findOption(o).active = false; }
        @Override public void render(GuiGraphics g, int x, int y, float pt) { renderBackground(g); super.render(g, x, y, pt); g.drawCenteredString(font, title, width / 2, remote() ? 7 : 12, 0xffffff); if (remote()) g.drawCenteredString(font, Component.translatable(T + "remote"), width / 2, 19, 0xffaa55); }
        @Override public void onClose() { minecraft.setScreen(last); }
        @Override public void removed() { Prefs.SPEC.save(); FriendlyHorror.SPEC.save(); tell(); }
    }
    static class Main extends Page {
        Main(Screen last) { super(last, "title"); }
        @Override void fill() {
            list.addBig(new OptionInstance<>(T + "gore", tip("gore"), (c, v) -> Component.translatable(T + "gore." + v.name().toLowerCase(java.util.Locale.ROOT)), // 項目名は CycleButton が付ける
                    new OptionInstance.Enum<>(Arrays.asList(Prefs.Blood.values()), com.mojang.serialization.Codec.INT.xmap(i -> Prefs.Blood.values()[i], Enum::ordinal)), Prefs.BLOOD.get(), v -> { Prefs.BLOOD.set(v); Gore.SEEN.clear(); }));
            list.addSmall(number(Prefs.SHAKE, "shake", 0, 100, "percent"), number(Prefs.VOLUME, "volume", 0, 100, "percent"));
            OptionInstance<?>[] l = {number(FriendlyHorror.MAX_ALLIES, "max", 0, 16, "count"), number(FriendlyHorror.MAX_SUMMONED, "summoned", 0, 8, "count"),
                    number(FriendlyHorror.KIND_COOLDOWN, "kind", 0, 600, "seconds"), number(FriendlyHorror.SUMMON_COOLDOWN, "summon", 0, 1800, "seconds"),
                    number(FriendlyHorror.STALK_COOLDOWN, "stalk", -1, 600, "seconds"), number(FriendlyHorror.LEAVE_AFTER, "leave", 1, 300, "seconds"),
                    new OptionInstance<>(T + "damage", tip("damage"), (c, n) -> Component.translatable("options.generic_value", c, Component.translatable(T + "percent", n)), new OptionInstance.IntRange(0, 300), Mth.clamp((int) Math.round(FriendlyHorror.DAMAGE.get() * 100), 0, 300), n -> FriendlyHorror.DAMAGE.set(n / 100.)),
                    flag(FriendlyHorror.TAKE_SCARES, "scares")};
            list.addSmall(l); lock(l);
            addRenderableWidget(Button.builder(Component.translatable(T + "kinds"), b -> minecraft.setScreen(new Kinds(this))).bounds(width / 2 + 58, 6, 97, 20).build());
        }
    }
    /** 種類ごとに、自然に来るかどうか。 */
    static class Kinds extends Page {
        Kinds(Screen last) { super(last, "kinds"); }
        @Override void fill() {
            Set<String> off = new HashSet<>(FriendlyHorror.DISABLED.get()); List<OptionInstance<?>> l = new ArrayList<>();
            for (Kind k : Kind.all()) if (k != Kind.VERITY_DEMON) l.add(OptionInstance.createBoolean(k.titleKey(), OptionInstance.noTooltip(), !off.contains(k.id), on -> { if (on) off.remove(k.id); else off.add(k.id); FriendlyHorror.DISABLED.set(List.copyOf(off)); }));
            list.addSmall(l.toArray(OptionInstance[]::new)); lock(l.toArray(OptionInstance[]::new));
            if (!remote()) for (int i = 0; i < 2; i++) { boolean on = i == 0;
                addRenderableWidget(Button.builder(Component.translatable(T + (on ? "all" : "none")), b -> { FriendlyHorror.DISABLED.set(on ? List.of() : Kind.all().stream().map(k -> k.id).toList()); rebuildWidgets(); }).bounds(on ? width / 2 - 155 : width / 2 + 75, 6, 80, 20).build()); }
        }
    }

    // ---------------------------------------------------------------- 残酷表現
    private static void tell() { if (Minecraft.getInstance().getConnection() != null) Scare.NET.sendToServer(new Prefs.Bloodless(Prefs.BLOOD.get() == Prefs.Blood.OFF)); }
    @SubscribeEvent static void login(ClientPlayerNetworkEvent.LoggingIn e) { tell(); }

    // ---------------------------------------------------------------- 揺れ
    private static float shake;
    /** 近くのジャンプスケアと、巨体の一撃。遠いほど弱い。 */
    @SubscribeEvent static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance(); if (e.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) return;
        shake *= .82f; if (Prefs.SHAKE.get() == 0) return;
        for (HorrorAlly a : mc.level.getEntitiesOfClass(HorrorAlly.class, mc.player.getBoundingBox().inflate(20))) {
            float near = Math.max(0, 1 - a.distanceTo(mc.player) / 20); int at = a.tickCount - a.actAt; Attack act = a.act();
            if (a.face() != null && a.tickCount - a.faceAt == 1) shake = Math.max(shake, .7f * near);
            if (a.kind.tall > 5 && act != null && Arrays.stream(act.hits()).anyMatch(h -> h == at)) shake = Math.max(shake, near);
        }
    }
    @SubscribeEvent static void camera(ViewportEvent.ComputeCameraAngles e) {
        float k = shake * Prefs.SHAKE.get() / 100f * 3; if (k < .01f || Minecraft.getInstance().level == null) return; double t = Minecraft.getInstance().level.getGameTime() + e.getPartialTick();
        e.setRoll(e.getRoll() + k * (float) Math.sin(t * 2.3)); e.setPitch(e.getPitch() + k * .6f * (float) Math.sin(t * 2.9 + 1)); e.setYaw(e.getYaw() + k * .6f * (float) Math.sin(t * 2.6 + 2));
    }

    // ---------------------------------------------------------------- 音量
    /** 自分の音と、味方の体から出る音だけを小さくする。 */
    @SubscribeEvent static void sound(PlaySoundEvent e) {
        SoundInstance s = e.getSound(); if (s == null || Prefs.VOLUME.get() == 100 || !ours(s)) return;
        e.setSound(Prefs.VOLUME.get() == 0 ? null : new Quiet(s));
    }
    private static boolean ours(SoundInstance s) {
        if (s.getLocation().getNamespace().equals(FriendlyHorror.ID)) return true; var l = Minecraft.getInstance().level; if (l == null || s.isRelative()) return false;
        double r = s.getSource() == SoundSource.VOICE ? 48 : s.getLocation().getPath().startsWith("entity.lightning_bolt") ? 16 : 0; // 味方の音はすべて VOICE で鳴らしている / 味方が落とした雷
        return r > 0 && !l.getEntitiesOfClass(HorrorAlly.class, new AABB(s.getX(), s.getY(), s.getZ(), s.getX(), s.getY(), s.getZ()).inflate(r)).isEmpty();
    }
    private record Quiet(SoundInstance s) implements SoundInstance {
        @Override public float getVolume() { return s.getVolume() * Prefs.VOLUME.get() / 100f; }
        @Override public ResourceLocation getLocation() { return s.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager m) { return s.resolve(m); }
        @Override public Sound getSound() { return s.getSound(); }
        @Override public SoundSource getSource() { return s.getSource(); }
        @Override public boolean isLooping() { return s.isLooping(); }
        @Override public boolean isRelative() { return s.isRelative(); }
        @Override public int getDelay() { return s.getDelay(); }
        @Override public float getPitch() { return s.getPitch(); }
        @Override public double getX() { return s.getX(); }
        @Override public double getY() { return s.getY(); }
        @Override public double getZ() { return s.getZ(); }
        @Override public Attenuation getAttenuation() { return s.getAttenuation(); }
        @Override public CompletableFuture<AudioStream> getStream(SoundBufferLibrary b, Sound d, boolean loop) { return s.getStream(b, d, loop); }
    }

    // ---------------------------------------------------------------- 鏡
    /** 割れた鏡の絵の中に、その怪物の姿をそのまま映す。元MODの姿も、入っていれば元のまま映る。 */
    static void mirror(java.util.function.Consumer<IClientItemExtensions> c) {
        c.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer r;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { if (r == null) r = new Glass(); return r; }
        });
    }
    private static class Glass extends BlockEntityWithoutLevelRenderer {
        private static final ResourceLocation BACK = FriendlyHorror.rl("textures/item/cracked_mirror.png"), CRACK = FriendlyHorror.rl("textures/item/mirror_crack.png");
        private static final Map<Kind, HorrorAlly> SEEN = new java.util.EnumMap<>(Kind.class); private static final Set<Kind> BROKEN = new HashSet<>(); private static Object where;
        Glass() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }
        @Override public void renderByItem(ItemStack i, ItemDisplayContext c, PoseStack ps, MultiBufferSource b, int light, int over) {
            Minecraft mc = Minecraft.getInstance(); if (!(i.getItem() instanceof Summon.Mirror m)) return; quad(ps, b.getBuffer(RenderType.entityCutoutNoCull(BACK)), .5f, light, over);
            if (mc.level == null) return; if (where != mc.level) { where = mc.level; SEEN.clear(); }
            HorrorAlly a = BROKEN.contains(m.kind) ? null : SEEN.computeIfAbsent(m.kind, k -> FriendlyHorror.TYPES.get(k).get().create(mc.level));
            if (a != null) { a.tickCount = mc.player == null ? 0 : mc.player.tickCount; float s = .66f / Math.max(m.kind.tall, m.kind.width * 1.6f); Matrix4f in = new Matrix4f(ps.last().pose());
                ps.pushPose(); ps.translate(.5, .17, .53); ps.scale(s, s, s * .04f); ps.mulPose(Axis.YP.rotationDegrees(-22)); // 奥行きを潰して、鏡の面に貼り付ける
                try { mc.getEntityRenderDispatcher().getRenderer(a).render(a, 0, mc.getFrameTime(), ps, t -> new Rim(b.getBuffer(t), in, new Matrix4f(in).invert()), light); } catch (RuntimeException e) { BROKEN.add(m.kind); LogUtils.getLogger().warn("{} を鏡に映せません", m.kind.id, e); }
                ps.popPose(); }
            quad(ps, b.getBuffer(RenderType.entityTranslucent(CRACK)), .57f, light, over);
        }
        /** 長い腕や首は、鏡の縁で切り取る。はみ出した頂点を縁まで戻すだけなので、どの描き方でも効く。 */
        private record Rim(VertexConsumer v, Matrix4f in, Matrix4f out) implements VertexConsumer {
            @Override public VertexConsumer vertex(double x, double y, double z) {
                Vector3f p = out.transformPosition(new Vector3f((float) x, (float) y, (float) z)); p.y = Mth.clamp(p.y, .14f, .86f); float w = .3f * Mth.sqrt(1 - Mth.square((p.y - .5f) / .39f)); p.x = Mth.clamp(p.x, .5f - w, .5f + w);
                in.transformPosition(p); v.vertex(p.x, p.y, p.z); return this;
            }
            @Override public VertexConsumer color(int r, int g, int b, int a) { v.color(r, g, b, a); return this; }
            @Override public VertexConsumer uv(float a, float b) { v.uv(a, b); return this; }
            @Override public VertexConsumer overlayCoords(int a, int b) { v.overlayCoords(a, b); return this; }
            @Override public VertexConsumer uv2(int a, int b) { v.uv2(a, b); return this; }
            @Override public VertexConsumer normal(float x, float y, float z) { v.normal(x, y, z); return this; }
            @Override public void endVertex() { v.endVertex(); }
            @Override public void defaultColor(int r, int g, int b, int a) { v.defaultColor(r, g, b, a); }
            @Override public void unsetDefaultColor() { v.unsetDefaultColor(); }
        }
        private static void quad(PoseStack ps, VertexConsumer v, float z, int light, int over) {
            var p = ps.last(); float[][] q = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
            for (float[] c : q) v.vertex(p.pose(), c[0], c[1], z).color(255, 255, 255, 255).uv(c[0], 1 - c[1]).overlayCoords(over).uv2(light).normal(p.normal(), 0, 0, 1).endVertex();
        }
    }
}
