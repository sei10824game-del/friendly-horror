package com.friendlyhorror;

import com.friendlyhorror.Gore.Wound;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.event.GeoRenderEvent;

/** 残酷な攻撃の傷を敵の体に描く。元の描画をそのまま使い、頂点を曲げ、失った部位を縮め、血と肉を重ねる。 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID, value = Dist.CLIENT)
public final class ClientGore {
    private ClientGore() {}
    private static final ResourceLocation FLESH = FriendlyHorror.rl("textures/gore/flesh.png"), PALE = FriendlyHorror.rl("textures/gore/pale.png");
    private static final ResourceLocation[] BLOOD = {FriendlyHorror.rl("textures/gore/blood_0.png"), FriendlyHorror.rl("textures/gore/blood_1.png"), FriendlyHorror.rl("textures/gore/blood_2.png")};
    private static boolean busy;

    // ---------------------------------------------------------------- 体を曲げる・失った部位を縮める
    @SubscribeEvent(priority = EventPriority.LOWEST) @SuppressWarnings({"unchecked", "rawtypes"})
    static void before(RenderLivingEvent.Pre<?, ?> e) {
        LivingEntity t = e.getEntity(); float now = t.tickCount + e.getPartialTick(); Wound w = cower(t, now);
        if (w != null && !busy && w.warped(now)) { // 同じ描画を、曲がった頂点で描き直す
            e.setCanceled(true); busy = true;
            try { ((LivingEntityRenderer) e.getRenderer()).render(t, t.getYRot(), e.getPartialTick(), e.getPoseStack(), warp(w, t, e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource()), e.getPackedLight()); } finally { busy = false; }
            return;
        }
        boolean bug = t instanceof net.minecraft.world.entity.monster.Spider || t instanceof net.minecraft.world.entity.monster.Silverfish || t instanceof net.minecraft.world.entity.monster.Endermite;
        PoseStack ps = e.getPoseStack(); lifted = t.deathTime > 20 || bug && t.deathTime > 0 && !t.level().getEntitiesOfClass(HorrorAlly.class, t.getBoundingBox().inflate(16)).isEmpty(); if (lifted) ps.pushPose();
        if (lifted && bug) ps.translate(0, t.getBbHeight() * .575 * (1 - Mth.cos(Mth.PI * Math.min(1, Mth.sqrt((t.deathTime + e.getPartialTick() - 1) * .08f)))), 0); // 裏返る虫は地面に潜ってしまうので、背中を地面に付ける
        if (t.deathTime > 20) { // 長く残る遺体が、赤いままにならないように。倒れた向きは自分で付ける
            lying = t.deathTime; t.deathTime = 0; float y = 180 - Mth.rotLerp(e.getPartialTick(), t.yBodyRotO, t.yBodyRot);
            ps.mulPose(Axis.YP.rotationDegrees(y)); ps.mulPose(Axis.ZP.rotationDegrees(bug ? 180 : 90)); ps.mulPose(Axis.YP.rotationDegrees(-y));
        }
        if (w == null) return;
        hurt = t.hurtTime; if (w.total > 0) t.hurtTime = 0; // 被弾の赤い点滅は、傷を塗りつぶしてしまう
        ModelPart[] p = limbs(e.getRenderer().getModel());
        for (int i = 0; i < 5; i++) if (p[i] != null && (w.parts >> i & 1) != 0) { kept[i] = new float[]{p[i].xScale, p[i].yScale, p[i].zScale}; p[i].xScale = p[i].zScale = i == 4 ? .5f : .9f; p[i].yScale = i == 4 ? .16f : .24f; }
        float turn = w.neck(now); if (turn != 0) { neck = new float[]{t.yHeadRot, t.yHeadRotO, t.getXRot(), t.xRotO}; t.yHeadRot += turn; t.yHeadRotO += turn; t.setXRot(18); t.xRotO = 18; }
    }
    private static final float[][] kept = new float[5][]; private static float[] neck; private static int hurt, lying; private static boolean lifted;
    /** 心の折れた敵は、少しずつうずくまり、少しずつ立ち直る。 */
    private static Wound cower(LivingEntity t, float now) {
        Wound w = Gore.SEEN.get(t); boolean down = t.getTicksFrozen() > 900 && t.isAlive(); if (w == null && down) Gore.SEEN.put(t, w = new Wound()); if (w == null) return null;
        float dt = Mth.clamp(now - w.cowerAt, 0, 20); w.cowerAt = now; w.cower += ((down ? 1 : 0) - w.cower) * (1 - (float) Math.exp(-dt / 5)); return w;
    }
    @SubscribeEvent static void after(RenderLivingEvent.Post<?, ?> e) {
        if (lying > 0) { e.getEntity().deathTime = lying; lying = 0; }
        if (lifted) { lifted = false; e.getPoseStack().popPose(); }
        if (Gore.SEEN.get(e.getEntity()) == null) return; ModelPart[] p = limbs(e.getRenderer().getModel()); e.getEntity().hurtTime = hurt;
        for (int i = 0; i < 5; i++) if (kept[i] != null) { p[i].xScale = kept[i][0]; p[i].yScale = kept[i][1]; p[i].zScale = kept[i][2]; kept[i] = null; }
        if (neck != null) { LivingEntity t = e.getEntity(); t.yHeadRot = neck[0]; t.yHeadRotO = neck[1]; t.setXRot(neck[2]); t.xRotO = neck[3]; neck = null; }
    }
    /** GeckoLib 製のホラーMODの怪物。部位の名前がまちまちなので、体の歪みだけを写す。 */
    @SubscribeEvent static void geo(GeoRenderEvent.Entity.Pre e) {
        if (busy || !(e.getEntity() instanceof LivingEntity t) || t instanceof HorrorAlly) return; Wound w = cower(t, t.tickCount + e.getPartialTick()); if (w == null || !w.warped(t.tickCount + e.getPartialTick())) return;
        e.setCanceled(true); busy = true; int h = t.hurtTime; t.hurtTime = 0;
        try { redraw(e.getRenderer(), t, e, warp(w, t, e.getPartialTick(), e.getPoseStack(), e.getBufferSource())); } finally { busy = false; t.hurtTime = h; }
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void redraw(net.minecraft.client.renderer.entity.EntityRenderer r, LivingEntity t, GeoRenderEvent.Entity.Pre e, MultiBufferSource b) { r.render(t, t.getYRot(), e.getPartialTick(), e.getPoseStack(), b, e.getPackedLight()); }

    /** 右腕・左腕・右脚・左脚・頭。無い部位は null。 */
    private static ModelPart[] limbs(EntityModel<?> m) {
        if (m instanceof HumanoidModel<?> h) return new ModelPart[]{h.rightArm, h.leftArm, h.rightLeg, h.leftLeg, h.head};
        if (m instanceof HierarchicalModel<?> r) return new ModelPart[]{any(r, "right_arm", "right_front_leg"), any(r, "left_arm", "left_front_leg"), any(r, "right_leg", "right_hind_leg"), any(r, "left_leg", "left_hind_leg"), any(r, "head")};
        return new ModelPart[]{null, null, null, null, m instanceof HeadedModel h ? h.getHead() : null};
    }
    private static ModelPart any(HierarchicalModel<?> m, String... names) { for (String n : names) { var p = m.getAnyDescendantWithName(n); if (p.isPresent()) return p.get(); } return null; }

    private static MultiBufferSource warp(Wound w, LivingEntity t, float pt, PoseStack ps, MultiBufferSource b) {
        float yaw = Mth.rotLerp(pt, t.yBodyRotO, t.yBodyRot), r = Mth.DEG_TO_RAD; Matrix4f m = new Matrix4f(ps.last().pose()); // 寝かされた体・倒れた体でも、本人から見た上下で曲げる
        if (t.hasPose(Pose.SLEEPING)) m.rotateY(yaw * r).rotateZ(90 * r).rotateY(90 * r);
        else { m.rotateY((180 - yaw) * r); if (t.deathTime > 0) m.rotateZ(90 * r * Math.min(1, Mth.sqrt(Math.max(0, (t.deathTime + pt - 1) / 20 * 1.6f)))); m.rotateY(Mth.PI); }
        Matrix4f in = m.invert(new Matrix4f()); float h = t.getBbHeight(), now = t.tickCount + pt;
        return k -> new Bent(b.getBuffer(k), m, in, w, h, now, new Vector3f());
    }
    private record Bent(VertexConsumer v, Matrix4f out, Matrix4f in, Wound w, float h, float now, Vector3f p) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x, double y, double z) { in.transformPosition((float) x, (float) y, (float) z, p); w.bend(p, h, now); out.transformPosition(p); v.vertex(p.x, p.y, p.z); return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { v.color(r, g, b, a); return this; }
        @Override public VertexConsumer uv(float a, float b) { v.uv(a, b); return this; }
        @Override public VertexConsumer overlayCoords(int a, int b) { v.overlayCoords(a, b); return this; }
        @Override public VertexConsumer uv2(int a, int b) { v.uv2(a, b); return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { v.normal(x, y, z); return this; }
        @Override public void endVertex() { v.endVertex(); }
        @Override public void defaultColor(int r, int g, int b, int a) { v.defaultColor(r, g, b, a); }
        @Override public void unsetDefaultColor() { v.unsetDefaultColor(); }
    }

    // ---------------------------------------------------------------- 血・肉・骨
    @Mod.EventBusSubscriber(modid = FriendlyHorror.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    static final class Layers {
        @SubscribeEvent @SuppressWarnings({"unchecked", "rawtypes"})
        static void add(EntityRenderersEvent.AddLayers e) {
            for (EntityType t : ForgeRegistries.ENTITY_TYPES) if (t != EntityType.PLAYER && e.getEntityRenderer(t) instanceof LivingEntityRenderer r) r.addLayer(new Flesh(r));
        }
    }
    private static final class Flesh<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        Flesh(RenderLayerParent<T, M> r) { super(r); }
        @Override public void render(PoseStack ps, MultiBufferSource b, int light, T t, float a1, float a2, float pt, float a3, float a4, float a5) {
            Wound w = Gore.SEEN.get(t); if (w == null || w.total == 0 || t.isInvisible()) return;
            M m = getParentModel(); float now = t.tickCount + pt, r = (w.ink >> 16 & 255) / 255f, g = (w.ink >> 8 & 255) / 255f, u = (w.ink & 255) / 255f; int o = LivingEntityRenderer.getOverlayCoords(t, 0);
            boolean red = (w.ink >> 16 & 255) > 100 && !Gore.bony(t); float fr = red ? 1 : Math.min(1, r * 1.3f), fg = red ? 1 : Math.min(1, g * 1.3f), fu = red ? 1 : Math.min(1, u * 1.3f); ResourceLocation meat = Gore.bony(t) ? PALE : FLESH;
            float thin = w.depth(Gore.THIN, now), flay = w.depth(Gore.FLAY, now), rot = w.depth(Gore.ROT, now);
            if (thin > 0) m.renderToBuffer(ps, b.getBuffer(RenderType.entityTranslucent(PALE)), light, o, .62f, .6f, .56f, thin * .6f);
            if (flay > 0) m.renderToBuffer(ps, b.getBuffer(RenderType.entityTranslucent(meat)), light, o, fr, fg, fu, flay);
            m.renderToBuffer(ps, b.getBuffer(RenderType.entityTranslucent(BLOOD[Math.min(2, w.total / 3)])), light, o, r, g, u, .95f);
            if (rot > 0) m.renderToBuffer(ps, b.getBuffer(RenderType.entityTranslucent(BLOOD[2])), light, o, .07f, .06f, .03f, rot);
            ModelPart[] p = limbs(m); VertexConsumer v = b.getBuffer(RenderType.entityCutoutNoCull(meat));
            for (int i = 0; i < 5; i++) if (p[i] != null && (w.parts >> i & 1) != 0) { // 切り口: 肉がむき出しになり、骨が突き出る
                p[i].xScale *= 1.06f; p[i].yScale *= 1.1f; p[i].zScale *= 1.06f; p[i].render(ps, v, light, o, fr, fg, fu, 1); p[i].xScale /= 1.06f; p[i].yScale /= 1.1f; p[i].zScale /= 1.06f;
                ps.pushPose(); p[i].translateAndRotate(ps); float x = i == 0 ? -1 : i == 1 ? 1 : 0; box(ps, b.getBuffer(RenderType.entityCutoutNoCull(PALE)), light, o, x - .6f, i == 4 ? -12 : 9, -.6f, x + .6f, i == 4 ? -6 : 15, .6f, red ? 0xd6c49a : w.ink); ps.popPose();
            }
            v = b.getBuffer(RenderType.entityCutoutNoCull(meat)); int c = red || Gore.bony(t) ? 0xffffff : w.ink, dark = red ? 0x5a1414 : Gore.bony(t) ? 0x55503f : w.ink;
            if (p[4] != null && (w.parts & 16) == 0) {
                ps.pushPose(); p[4].translateAndRotate(ps); float k;
                if ((k = w.depth(Gore.FACE, now)) > 0) box(ps, b.getBuffer(RenderType.entityCutoutNoCull(PALE)), light, o, -4.15f, -8.15f, -4.3f, 4.15f, -8.15f + 8.3f * k, -3.9f, 0xcbb39c); // 上から拭うように消えていく
                if ((k = w.depth(Gore.EYES, now)) > 0) for (int q = -1; q < 2; q += 2) { box(ps, v, light, o, q * 2 - 1.15f, -4.3f, -4.25f, q * 2 + 1.15f, -2.8f, -3.9f, 0x240808); box(ps, v, light, o, q * 2 - .6f, -2.8f, -4.22f, q * 2 + .4f, -2.8f + 3 * k, -3.95f, dark); }
                if ((k = w.depth(Gore.JAW, now)) > 0) { box(ps, v, light, o, -4.15f * k, -2.2f, -4.28f, 4.15f * k, -.9f, -3.9f, dark); for (int q = -1; q < 2; q += 2) { box(ps, v, light, o, q * 4.22f - .12f, -3.4f * k, -4.2f, q * 4.22f + .12f, -1.6f, -1.5f + k, dark); box(ps, v, light, o, q * 3.4f - .75f, -2.2f - 1.5f * k, -4.26f, q * 3.4f + .75f, -2, -3.9f, dark); } for (int q = -3; q < 4; q++) box(ps, b.getBuffer(RenderType.entityCutoutNoCull(PALE)), light, o, q - .35f, -2.1f, -4.4f, q + .35f, -1.4f, -4.1f, 0xf0e8d4); }
                ps.popPose();
            }
            if (!(m instanceof HumanoidModel<?> h)) return;
            ps.pushPose(); h.body.translateAndRotate(ps); float k;
            if ((k = w.depth(Gore.THROAT, now)) > 0) { box(ps, v, light, o, -2.4f, -.6f, -2.5f, 2.4f, 1.6f, -1.5f, dark); box(ps, v, light, o, -1.3f, 1.4f, -2.25f, 1.1f, 1.4f + 6 * k, -1.9f, dark); }
            if ((k = w.depth(Gore.IMPALE, now)) > 0) for (int q = -1; q < 2; q += 2) { box(ps, v, light, o, q * 1.9f - 1, 3, -2.4f, q * 1.9f + 1, 5.2f, 2.4f, dark); box(ps, v, light, o, q * 1.9f - .5f, 5, -2.25f, q * 1.9f + .4f, 5 + 5 * k, -1.9f, dark); }
            k = Math.max(w.depth(Gore.GUT, now), w.count(Gore.BURST) > 0 ? 1 : 0);
            if (k > 0) { // 開いた腹とあばら、垂れ下がるはらわた
                box(ps, v, light, o, -3, 4, -2.4f, 3, 10.4f, -1.7f, dark);
                if (red || Gore.bony(t)) for (int q = 0; q < 3; q++) for (int d = -1; d < 2; d += 2) box(ps, b.getBuffer(RenderType.entityCutoutNoCull(PALE)), light, o, d * 2.6f - .9f, 4.4f + q * 1.6f, -2.9f - .3f * q, d * 2.6f + .9f, 5 + q * 1.6f, -2.2f, 0xe6dcc0);
                if (!Gore.bony(t)) for (int q = 0; q < 3; q++) for (int d = 0; d < 7 * k; d++) { float x = q * 1.5f - 1.5f + Mth.sin(d * 1.1f + q * 2 + now * .08f) * .55f, z = -2.8f - Mth.sin(Math.min(d, 3) * .7f) * 1.1f, y = 7.2f + d * 1.15f + q * .3f; box(ps, v, light, o, x - .7f, y, z - .7f, x + .7f, y + 1.3f, z + .7f, c); }
            }
            ps.popPose();
        }
    }
    /** 1/16 ブロック単位の箱。 */
    private static void box(PoseStack ps, VertexConsumer v, int light, int o, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        float[] X = {x0 / 16, x1 / 16}, Y = {y0 / 16, y1 / 16}, Z = {z0 / 16, z1 / 16}; Matrix4f m = ps.last().pose(); int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        for (int f = 0; f < 6; f++) { int ax = f / 2, s = f % 2;
            for (int i = 0; i < 4; i++) { int a = i == 1 || i == 2 ? 1 : 0, d = i > 1 ? 1 : 0, ix = ax == 0 ? s : a, iy = ax == 1 ? s : ax == 0 ? a : d, iz = ax == 2 ? s : d; float w = 6 / 32f;
                v.vertex(m, X[ix], Y[iy], Z[iz]).color(r, g, b, 255).uv(.1f + a * w + f * .06f, .2f + d * w + f * .05f).overlayCoords(o).uv2(light).normal(ps.last().normal(), ax == 0 ? s * 2 - 1 : 0, ax == 1 ? s * 2 - 1 : 0, ax == 2 ? s * 2 - 1 : 0).endVertex(); } }
    }

    // ---------------------------------------------------------------- ちぎれて飛ぶ部位
    /** part=null は肉片。地面に落ちて10秒ほど残る。 */
    private static final class Gib {
        Vec3 at, was, v; final ModelPart part; final ResourceLocation tex; final int ink; final float size, yaw, spin; float turn, turned; int age;
        Gib(Vec3 at, Vec3 v, ModelPart part, ResourceLocation tex, int ink, float size) { this.at = was = at; this.v = v; this.part = part; this.tex = tex; this.ink = ink; this.size = size; yaw = rnd() * 180; spin = 14 + rnd() * 14; }
    }
    private static final List<Gib> GIBS = new ArrayList<>(); private static ClientLevel where;
    private static float rnd() { return Minecraft.getInstance().level.random.nextFloat() * 2 - 1; }
    @SubscribeEvent static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance(); if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        if (mc.level != where) { where = mc.level; GIBS.clear(); Gore.FRESH.clear(); } if (where == null) return;
        for (Gore.Torn t; (t = Gore.FRESH.poll()) != null; ) tear(mc, t);
        for (Gib g : GIBS) { g.was = g.at; g.turned = g.turn; if (g.age++ > 0 && g.v == Vec3.ZERO) continue;
            Vec3 n = g.at.add(g.v); BlockPos p = BlockPos.containing(n); var s = where.getBlockState(p).getCollisionShape(where, p);
            if (!s.isEmpty() && n.y < p.getY() + s.max(net.minecraft.core.Direction.Axis.Y)) { boolean wall = g.at.y > p.getY() + s.max(net.minecraft.core.Direction.Axis.Y) + .3; if (g.v.y > -.05 && !wall) g.v = new Vec3(0, g.v.y, 0); else { g.at = new Vec3(g.at.x, Math.max(n.y, p.getY() + s.max(net.minecraft.core.Direction.Axis.Y) + .03), g.at.z); g.v = Vec3.ZERO; g.turn = Math.round(g.turn / 180) * 180 + 90; } continue; }
            g.at = n; g.v = new Vec3(g.v.x * .97, g.v.y - .045, g.v.z * .97); g.turn += g.spin; }
        GIBS.removeIf(g -> g.age > 200); while (GIBS.size() > 160) GIBS.remove(0);
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void tear(Minecraft mc, Gore.Torn t) {
        Entity e = t.from(); float h = e.getBbHeight(), yaw = e instanceof LivingEntity l ? l.yBodyRot : e.getYRot(); Vec3 to = t.by().subtract(e.getEyePosition()).multiply(1, 0, 1), left = Vec3.directionFromRotation(0, yaw - 90); to = to.lengthSqr() < .01 ? Vec3.ZERO : to.normalize();
        if (mc.getEntityRenderDispatcher().getRenderer(e) instanceof LivingEntityRenderer r) { ModelPart[] p = limbs(r.getModel()); ResourceLocation tex = r.getTextureLocation(e);
            for (int i = 0; i < 5; i++) if (p[i] != null && (t.parts() >> i & 1) != 0) { double side = i == 0 || i == 2 ? -1 : i == 4 ? 0 : 1; // 引きちぎった者の側へ飛ぶ
                GIBS.add(new Gib(e.position().add(left.scale(side * .35)).add(0, h * (i < 2 ? .7 : i == 4 ? .9 : .35), 0), to.scale(.07).add(left.scale(side * .08 + rnd() * .04)).add(0, i == 4 ? .34 : .24, 0), p[i], tex, t.ink(), 1)); } }
        int bits = t.gore() == Gore.CUT ? 1 : t.gore() == Gore.BURST ? 12 : t.gore() == Gore.GUT ? 5 : 3; boolean deleted = t.ink() == 0x0e0b14;
        if (!deleted) for (int i = 0; i < bits; i++) GIBS.add(new Gib(e.position().add(0, h * .55, 0), new Vec3(rnd() * .14, .12 + Math.abs(rnd()) * .2, rnd() * .14), null, Gore.bony(e) ? PALE : FLESH, t.ink(), .5f + Math.abs(rnd()) * .7f));
    }
    @SubscribeEvent static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || GIBS.isEmpty()) return;
        PoseStack ps = e.getPoseStack(); Vec3 c = e.getCamera().getPosition(); var b = Minecraft.getInstance().renderBuffers().bufferSource(); float pt = e.getPartialTick();
        for (Gib g : GIBS) { Vec3 at = g.was.lerp(g.at, pt); if (at.distanceToSqr(c) > 4096) continue;
            int light = LevelRenderer.getLightColor(where, BlockPos.containing(at.x, at.y + .2, at.z)), o = OverlayTexture.NO_OVERLAY; float k = Math.min(1, (201 - g.age) / 15f);
            ps.pushPose(); ps.translate(at.x - c.x, at.y - c.y + .1, at.z - c.z); ps.mulPose(Axis.YP.rotationDegrees(g.yaw)); ps.mulPose(Axis.XP.rotationDegrees(Mth.lerp(pt, g.turned, g.turn))); ps.scale(k, k, k);
            VertexConsumer v = b.getBuffer(RenderType.entityCutoutNoCull(g.tex));
            if (g.part == null) { float s = g.size; box(ps, v, light, o, -s, -s, -s, s, s, s, g.tex == PALE || (g.ink >> 16 & 255) < 100 ? g.ink : 0xffffff); }
            else { ModelPart p = g.part; float[] q = {p.x, p.y, p.z, p.xRot, p.yRot, p.zRot, p.xScale, p.yScale, p.zScale}; boolean vis = p.visible;
                p.setPos(0, -5, 0); p.setRotation(0, 0, 0); p.xScale = p.yScale = p.zScale = 1; p.visible = true; p.render(ps, v, light, o);
                box(ps, b.getBuffer(RenderType.entityCutoutNoCull(FLESH)), light, o, -1.9f, -7.4f, -1.9f, 1.9f, -6.8f, 1.9f, (g.ink >> 16 & 255) < 100 ? g.ink : 0xffffff); // 切り口
                p.setPos(q[0], q[1], q[2]); p.setRotation(q[3], q[4], q[5]); p.xScale = q[6]; p.yScale = q[7]; p.zScale = q[8]; p.visible = vis; }
            ps.popPose(); }
        b.endBatch();
    }
}
