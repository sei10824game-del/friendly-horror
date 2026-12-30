package com.friendlyhorror;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtils;

/** 描画。再配布できない原作素材は、元MODが入っている時だけその場で参照する。 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class Client {
    private Client() {}

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers e) { FriendlyHorror.TYPES.forEach((k, t) -> e.registerEntityRenderer(t.get(), c -> new Renderer(c, k))); }

    /** 種類ごとに使う素材一式。over=不透明の重ね貼り, glow=暗闇で光る部分。 */
    private record Look(ResourceLocation geo, ResourceLocation tex, ResourceLocation over, ResourceLocation glow, float scale, boolean original) {
        static Look of(Kind k, ResourceManager rm) {
            if (k.rift != null) return new Look(new ResourceLocation(k.rift.pack(), "geo/" + k.rift.geo() + ".geo.json"), new ResourceLocation(k.rift.pack(), "textures/entity/" + k.rift.tex() + ".png"), null, null, k.tall * 16 / k.rift.px(), true);
            if (k.donor() != null && ModList.get().isLoaded(k.donor())) {
                Look l = switch (k) {
                    case VERITY -> new Look(FriendlyHorror.rl("geo/lantern.geo.json"), new ResourceLocation("verity", "textures/entity/happy.png"), null, null, k.grow(), true);
                    case VERITY_DEMON -> new Look(new ResourceLocation("verity", "geo/entity/verity_demon.geo.json"), new ResourceLocation("verity", "textures/entity/verity_demon.png"), null, null, k.grow(), true);
                    default -> new Look(new ResourceLocation("twixxel", "geo/stalker_run.geo.json"), new ResourceLocation("twixxel", "textures/entity/stalker_run.png"), null, null, .5f * k.grow(), true);
                };
                if (rm.getResource(l.geo).isPresent() && rm.getResource(l.tex).isPresent() && (k != Kind.VERITY_DEMON || rm.getResource(MESH).isPresent())) return l;
            }
            String n = switch (k) { case VERITY -> "lantern"; case VERITY_DEMON -> "lantern_shadow"; case PARALLEL_STALKER -> "rift_stalker"; default -> k.id; };
            ResourceLocation tex = switch (k) {
                case HEROBRINE, STEVE_DWELLER, GREEN_STEVE -> new ResourceLocation("textures/entity/player/wide/steve.png");
                case GIANT_ALEX -> new ResourceLocation("textures/entity/player/slim/alex.png");
                default -> FriendlyHorror.rl("textures/entity/" + n + ".png");
            };
            ResourceLocation o = FriendlyHorror.rl("textures/entity/" + n + "_over.png"), g = FriendlyHorror.rl("textures/entity/" + n + "_glow.png");
            float s = switch (k) { case PARALLEL_STALKER -> .5f; case GIANT_ALEX -> 2.5f; case HEROBRINE, STEVE_DWELLER, GREEN_STEVE, ENTITY_303, NULL_ENTITY -> .9375f; default -> 1; };
            return new Look(FriendlyHorror.rl("geo/" + n + ".geo.json"), tex, rm.getResource(o).isPresent() ? o : null, rm.getResource(g).isPresent() ? g : null, s * k.grow(), false);
        }
    }

    private static class Model extends GeoModel<HorrorAlly> {
        final Look look; final ResourceLocation anim; final Kind kind;
        Model(Kind k, Look look) { this.look = look; kind = k; anim = FriendlyHorror.rl("animations/" + k.id + ".animation.json"); }
        /** 姿の変わる2種の、今の姿。nopah は傷つくほど崩れて6つ目まで進み、窓の怪物は襲いかかるまで窓辺の上半身だけ。変わらない種類と、変わった後の窓の怪物は 0。 */
        static int form(HorrorAlly a) { return a.kind == Kind.V_NOPAH ? 1 + Mth.clamp((int) ((1 - a.getHealth() / a.getMaxHealth()) * 6), 0, 5) : a.kind == Kind.V_WINDOW && !a.fought() ? 1 : 0; }
        private static ResourceLocation borrowed(HorrorAlly a, int f) { return new ResourceLocation(Addon.NS, (a.kind == Kind.V_NOPAH ? "geo/esc_nv" : "geo/esc_ws") + f + ".geo.json"); }
        @Override public ResourceLocation getModelResource(HorrorAlly a) { int f = form(a); return f == 0 ? look.geo : borrowed(a, f); }
        @Override public ResourceLocation getTextureResource(HorrorAlly a) { return kind == Kind.VERITY && look.original && a.isSprinting() ? new ResourceLocation("verity", "textures/entity/evil.png") : form(a) == 0 ? look.tex : new ResourceLocation(Addon.NS, "textures/entity/" + (kind == Kind.V_NOPAH ? "nv" : "ws") + form(a) + ".png"); }
        @Override public ResourceLocation getAnimationResource(HorrorAlly a) { return anim; }
        /** モーションの首の動きに、視線を足す。Z向き骨格(ケイブ・ドゥエラー等)はモーション側だけに任せる。 */
        @Override public void setCustomAnimations(HorrorAlly a, long id, AnimationState<HorrorAlly> s) {
            if (kind.rift != null && kind.rift.flat() || kind == Kind.CAVE_DWELLER || kind == Kind.GOATMAN || kind == Kind.FOG_MAN || kind == Kind.PALE_HOUND) return;
            float yaw = Mth.clamp(Mth.wrapDegrees(Mth.lerp(s.getPartialTick(), a.yHeadRotO, a.yHeadRot) - Mth.lerp(s.getPartialTick(), a.yBodyRotO, a.yBodyRot)), -60, 60), pitch = Mth.clamp(a.getXRot(), -40, 40);
            getBone("j_head").or(() -> getBone(kind == Kind.VERITY_DEMON ? "Head" : "head")).ifPresent(h -> { h.setRotY(h.getRotY() - yaw * Mth.DEG_TO_RAD); h.setRotX(h.getRotX() - pitch * Mth.DEG_TO_RAD); });
        }
    }

    /** 横向きに作られた骨格。顔の正面が X 方向。 */
    private static final java.util.Set<Kind> SIDEWAYS = java.util.EnumSet.of(Kind.CAVE_DWELLER, Kind.GOATMAN, Kind.PALE_HOUND);
    private static final ResourceLocation MESH = new ResourceLocation("verity", "meshes/entity/verity_demon.json");

    private static class Renderer extends GeoEntityRenderer<HorrorAlly> {
        final Kind kind; final Look look; final Map<String, float[]> mesh = new HashMap<>();
        Renderer(EntityRendererProvider.Context c, Kind k) { this(c, k, Look.of(k, c.getResourceManager())); }
        private Renderer(EntityRendererProvider.Context c, Kind k, Look l) {
            super(c, new Model(k, l)); kind = k; look = l; shadowRadius = Math.max(k.width * .7f, k.tall * .16f); withScale(l.scale);
            if (l.over != null) addRenderLayer(new Skin(this, l.over, false));
            if (l.glow != null) addRenderLayer(new Skin(this, l.glow, true));
            if (k == Kind.VERITY_DEMON && l.original) try (var in = c.getResourceManager().openAsReader(MESH)) { loadMesh(GsonHelper.parse(in), mesh); }
            catch (Exception e) { throw new IllegalStateException("Verity JE の形状を読めません: " + MESH, e); }
        }
        /** 元MODの怪物の代役。毎フレーム位置と動きだけ写して、元MOD自身の描画に任せる(素材は持ち出さない)。 */
        private final Map<HorrorAlly, LivingEntity> bodies = new WeakHashMap<>(); private boolean broken;
        @Override public void render(HorrorAlly a, float yaw, float pt, PoseStack ps, MultiBufferSource b, int light) {
            int now = Model.form(a); if (now != form) { form = now; sought = false; skull = null; waist = null; withScale(look.scale * (kind == Kind.V_WINDOW && now == 1 ? 1.9f / 2.17f : 1)); }
            if (kind.puppet() && bodies.containsKey(a) && a.tickCount - bodies.get(a).tickCount > 20) bodies.remove(a); // しばらく見えなかった体は、手足の位置が古い
            LivingEntity o = broken || kind.original() == null ? null : bodies.computeIfAbsent(a, x -> kind.original().create(a.level()) instanceof LivingEntity l ? l : null);
            if (o == null) { super.render(a, yaw, pt, ps, b, light); ghosts(a, pt, ps, b, light); return; }
            boolean puppet = kind.puppet();
            if (o.tickCount != a.tickCount) { o.walkAnimation.update(a.walkAnimation.speed(), 1); if (puppet) { copy(a, o); try { Puppet.calm(() -> Puppet.tick(o, a)); } catch (RuntimeException e) { lost(e); return; } } }
            copy(a, o);
            float k = puppet ? 0 : Mth.sin(a.getAttackAnim(pt) * Mth.PI); Vec3 f = Vec3.directionFromRotation(0, a.yBodyRot).scale(k * .5), at = o.getPosition(pt).subtract(a.getPosition(pt));
            PoseStack q = new PoseStack(); q.last().pose().set(ps.last().pose()); q.last().normal().set(ps.last().normal()); // 失敗しても元の積み重ねを壊さない
            Vector3f u = kind == Kind.TRUE_FORM ? new Vector3f() : carried(a, pt, true); q.translate(f.x + u.x + at.x, u.y + at.y, f.z + u.z + at.z); q.mulPose(Axis.YP.rotationDegrees(-a.yBodyRot)); q.mulPose(Axis.XP.rotationDegrees(k * 22)); q.mulPose(Axis.YP.rotationDegrees(a.yBodyRot)); // 攻撃のたびに覆いかぶさる
            Runnable draw = () -> Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(o).render(o, yaw, pt, q, b, light);
            try { if (puppet) Puppet.calm(draw); else draw.run(); } catch (RuntimeException e) { lost(e); }
        }
        private void lost(RuntimeException e) { broken = true; LogUtils.getLogger().warn("{} の描画を借りられないため、独自デザインに切り替えます", kind.original(), e); }
        /** 位置・向き・様子を、元の体へ写す。 */
        private static void copy(HorrorAlly a, LivingEntity o) {
            Vec3 p = a.position().add(Puppet.back(a, a.yBodyRot)), was = new Vec3(a.xo, a.yo, a.zo).add(Puppet.back(a, a.yBodyRotO)); o.setPos(p); o.xo = was.x; o.yo = was.y; o.zo = was.z; o.xOld = was.x; o.yOld = was.y; o.zOld = was.z; o.setDeltaMovement(a.kind.puppet() ? p.subtract(was) : a.getDeltaMovement());
            o.setOnGround(a.onGround()); o.tickCount = a.tickCount;
            o.setYRot(a.getYRot()); o.yRotO = a.yRotO; o.setXRot(a.getXRot()); o.xRotO = a.xRotO; o.yBodyRot = a.yBodyRot; o.yBodyRotO = a.yBodyRotO; o.yHeadRot = a.yHeadRot; o.yHeadRotO = a.yHeadRotO;
            o.hurtTime = a.hurtTime; o.hurtDuration = a.hurtDuration; o.deathTime = a.deathTime; o.attackAnim = a.attackAnim; o.oAttackAnim = a.oAttackAnim; o.setPose(a.getPose()); o.setInvisible(a.isInvisible()); o.setSprinting(a.isSprinting());
        }
        /** 描いている影の濃さ(0=本体)と、影の向き。 */
        private float ghost, turn;
        private static final float[] CLOSE = {5, 3.5f, 2.3f, 1.4f};
        /** 心の折れた敵を、同じ姿の影が輪になって囲む。まばたきのたびに輪が縮み、最後は鼻先で消える。 */
        private void ghosts(HorrorAlly a, float pt, PoseStack ps, MultiBufferSource b, int light) {
            float x = a.tickCount - a.hauntAt + pt, beat = x % 25; if (x >= HorrorAlly.HAUNT_TICKS || beat < 4 || !(a.haunted() instanceof LivingEntity t)) return;
            int n = (int) (x / 25); Vec3 c = t.getPosition(pt).subtract(a.getPosition(pt)); float r = CLOSE[n] + kind.width * .4f;
            for (int i = 0; i < 6; i++) {
                turn = i * 60 + n * 30; Vec3 o = c.add(Vec3.directionFromRotation(0, turn + 180).scale(r)); ghost = .62f * Math.min(1, (25 - beat) / 5);
                ps.pushPose(); ps.translate(o.x, o.y, o.z); super.render(a, turn, pt, ps, b, light); ps.popPose();
            }
            ghost = 0;
        }
        @Override public RenderType getRenderType(HorrorAlly a, ResourceLocation tex, MultiBufferSource b, float pt) { return ghost > 0 ? RenderType.entityTranslucent(tex) : super.getRenderType(a, tex, b, pt); }
        private boolean flat() { return look.original && "twixxel".equals(kind.donor()); }
        /** 今描いている姿({@link Model#form})。変わったら、頭と腰を探し直す。 */
        private int form = -1;
        // ---- ジャンプスケア: 頭は大きくせず、敵の鼻先まで本当に届かせる ----
        /** 頭の骨。c=頭の中心(骨の座標), r=奥行きの半分, uv=首に貼る絵(あごの下)。 */
        private record Skull(String bone, Vector3f c, float r, float[] uv) {}
        private Skull skull; private boolean sought;
        /** 敵の顔から見た行き先。at=頭の中心, eye=敵の目, up/side=首の通り道のふくらみ。いずれも自分の足元が原点。 */
        private record Reach(Face face, float w, float rise, float roll, float jaw, Vector3f at, Vector3f eye, Vector3f bend) {}
        private Skull skull() {
            if (sought) return skull; sought = true;
            for (String n : new String[]{"j_head", "h_head", "Head", "head", "face"}) { GeoBone b = getGeoModel().getBone(n).orElse(null); if (b == null) continue;
                GeoCube big = big(b, null); if (big == null) continue;
                Vector3f lo = new Vector3f(1e9f), hi = new Vector3f(-1e9f); float[] uv = null;
                for (GeoQuad q : big.quads()) if (q != null) { float[] t = {9, 9, -9, -9}; for (GeoVertex v : q.vertices()) { lo.min(v.position()); hi.max(v.position()); t[0] = Math.min(t[0], v.texU()); t[1] = Math.min(t[1], v.texV()); t[2] = Math.max(t[2], v.texU()); t[3] = Math.max(t[3], v.texV()); } if (uv == null || q.direction() == Direction.DOWN) uv = t; }
                float du = (uv[2] - uv[0]) / 4, dv = (uv[3] - uv[1]) / 4;
                return skull = new Skull(n, lo.add(hi, new Vector3f()).mul(.5f), Math.min(hi.z - lo.z, hi.x - lo.x) / 2, new float[]{uv[0] + du, uv[1] + dv, uv[2] - du, uv[3] - dv});
            }
            return null;
        }
        private static GeoCube big(GeoBone b, GeoCube best) {
            for (GeoCube c : b.getCubes()) if (best == null || size(c) > size(best)) best = c;
            for (GeoBone k : b.getChildBones()) best = big(k, best); return best;
        }
        private static double size(GeoCube c) { return (c.size().x + .1) * (c.size().y + .1) * (c.size().z + .1); }
        /** 頭だけを伸ばせない体は、体ごと迫る。 */
        private boolean headless() { return flat() || skull() == null; }
        /** 人の形をした体は、首を伸ばさない。腰を折って顔の高さを合わせ、体ごと詰め寄る。 */
        private boolean stiff() { return !headless() && !Face.NECKS.contains(kind); }
        private String waist;
        private boolean waist(GeoBone b) {
            if (waist == null) { waist = ""; for (GeoBone p = getGeoModel().getBone(skull.bone).orElseThrow().getParent(); p != null; p = p.getParent()) { String n = p.getName(); if (n.equals("j_chest") || n.equals("j_body") ? !waist.startsWith("j_") : waist.isEmpty() && java.util.Set.of("upperbody", "torso", "body", "bone").contains(n)) waist = n; } }
            return b.getName().equals(waist);
        }
        /** 顔が敵の目の高さへ来る、腰の角度。前のコマの頭と腰の位置から、その時に折っていた分を引いて求める。 */
        private static float lean(HorrorAlly a, Reach k) {
            if (k == null || k.face == Face.ABOVE || a.headAt == null || a.waistAt == null) return 0;
            Vector3f u = a.headAt.sub(a.waistAt, new Vector3f()); Vec3 f = Vec3.directionFromRotation(0, a.yBodyRot); double ahead = u.x * f.x + u.z * f.z, was = Math.IEEEremainder(Math.atan2(ahead, u.y) - a.bow, 2 * Math.PI), len = Math.hypot(ahead, u.y);
            double want = Math.acos(Mth.clamp((k.at.y - k.rise - a.waistAt.y) / len, -.7, 1)); return (float) (Mth.clamp(want - was, Math.min(0, -was), Math.max(0, 2.2 - was)) * Mth.clamp(k.w, 0, 1));
        }
        /** 上から逆さまに落ちてくる時の、頭を中心にした体の回転。 */
        private Quaternionf tumble(HorrorAlly a, Reach k) {
            if (k == null || k.face != Face.ABOVE || a.headAt == null || !stiff()) return null;
            Vec3 f = Vec3.directionFromRotation(0, a.yBodyRot); return new Quaternionf().rotationAxis(Mth.PI * Mth.clamp(k.w, 0, 1), (float) f.x, 0, (float) f.z);
        }
        private Reach reach(HorrorAlly a, float pt) {
            Face f = ghost > 0 ? null : a.face(); float x = a.tickCount - a.faceAt + pt; if (f == null || x > Face.TICKS + 2 || !(a.faced() instanceof LivingEntity t)) return null;
            float[] m = f.at(x); Vec3 o = a.getPosition(pt), e = t.getEyePosition(pt).subtract(o); if (e.lengthSqr() > 36) return null;
            Vec3 back = new Vec3(-e.x, 0, -e.z); back = back.lengthSqr() < .04 ? Vec3.directionFromRotation(0, a.yBodyRot).scale(-1) : back.normalize(); Vec3 side = new Vec3(-back.z, 0, back.x);
            float gap = t.getBbWidth() * .42f + .1f + (skull() == null ? .25f : skull.r * look.scale); Vec3 at = e.add(back.scale(gap)).add(side.scale(m[1])).add(0, m[2], 0);
            Vec3 bend = f == Face.ABOVE ? new Vec3(0, 1.1, 0) : f == Face.BELOW ? new Vec3(0, -1.3, 0) : f == Face.SIDE || f == Face.FEINT ? side.scale(Math.signum(m[1] == 0 ? 1 : m[1]) * .7) : new Vec3(0, .3, 0);
            return new Reach(f, m[0], m[2], m[3], m[4], at.toVector3f(), e.toVector3f(), bend.toVector3f());
        }
        /** 体ごと運ぶ分。高さの違いは首で補う。 */
        private Vector3f carried(HorrorAlly a, float pt, boolean whole) {
            Reach k = reach(a, pt); if (k == null || !(whole || k.face.body)) return new Vector3f();
            Vector3f d = k.at.sub(a.headAt == null ? new Vector3f(0, kind.tall * .88f, 0) : a.headAt, new Vector3f()).mul(k.w); float up = k.rise * k.w; d.y = flat() || k.face == Face.ABOVE && stiff() ? d.y : whole ? Mth.clamp(d.y - up, -.4f, stiff() ? 1 : .4f) + up : 0; return d; // 平たい体は、地面に沈んででも顔を目の高さへ
        }
        @Override public void renderRecursively(PoseStack ps, HorrorAlly a, GeoBone b, RenderType type, MultiBufferSource src, VertexConsumer v, boolean re, float pt, int light, int overlay, float r, float g, float bl, float al) {
            Reach k = reach(a, pt); boolean head = skull() != null && b.getName().equals(skull.bone), jaw = k != null && b.getName().endsWith("jaw");
            if (ghost == 0 && stiff() && waist(b)) {
                if (!re) { float q = lean(a, k); a.bow = q; Vector3f o = carried(a, pt, true); a.waistAt = RenderUtils.invertAndMultiplyMatrices(new Matrix4f(ps.last().pose()), new Matrix4f(entityRenderTranslations)).transformPosition(new Vector3f((b.getPivotX() - b.getPosX()) / 16, (b.getPivotY() + b.getPosY()) / 16, (b.getPivotZ() + b.getPosZ()) / 16)).sub(o); }
                float x = b.getRotX(), z = b.getRotZ(); if (SIDEWAYS.contains(kind)) b.setRotZ(z - a.bow); else b.setRotX(x - a.bow);
                super.renderRecursively(ps, a, b, type, src, v, re, pt, light, overlay, r, g, bl, al); b.setRotX(x); b.setRotZ(z); b.resetStateChanges(); return;
            }
            if (!head && !jaw) { super.renderRecursively(ps, a, b, type, src, v, re, pt, light, overlay, r, g, bl, al); return; }
            float px = b.getPosX(), py = b.getPosY(), pz = b.getPosZ(), rx = b.getRotX(), ry = b.getRotY(), rz = b.getRotZ();
            if (jaw) { if (SIDEWAYS.contains(kind)) b.setRotZ(rz - k.jaw * Mth.DEG_TO_RAD); else b.setRotX(rx - k.jaw * Mth.DEG_TO_RAD); }
            else {
                Matrix4f m = RenderUtils.invertAndMultiplyMatrices(new Matrix4f(ps.last().pose()), new Matrix4f(entityRenderTranslations)); // 骨の親の座標 → 足元が原点の座標
                Vector3f pivot = new Vector3f(b.getPivotX() / 16, b.getPivotY() / 16, b.getPivotZ() / 16), arm = skull.c.sub(pivot, new Vector3f()), base = pivot.add(-px / 16, py / 16, pz / 16, new Vector3f());
                Quaternionf turn = new Quaternionf().rotationZYX(rz, ry, rx), up = m.getNormalizedRotation(new Quaternionf());
                Vector3f now = m.transformPosition(base.add(turn.transform(arm, new Vector3f()), new Vector3f())), off = carried(a, pt, headless() || stiff()); if (!re && ghost == 0) { Vector3f h = now.sub(off, new Vector3f()); Quaternionf q = tumble(a, k); if (q != null) q.conjugate().transform(h.sub(a.headAt)).add(a.headAt); a.headAt = h; } // 回す前の位置を覚える
                if (k != null && !headless()) { boolean stiff = stiff();
                    Vector3f look = k.eye.sub(k.at, new Vector3f()).normalize(), face = SIDEWAYS.contains(kind) ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, -1);
                    Quaternionf w = up.mul(turn, new Quaternionf()), want = new Quaternionf().rotationTo(w.transform(face), look).mul(w).premul(new Quaternionf().rotationAxis(stiff && k.face == Face.ABOVE ? 0 : k.roll * Mth.DEG_TO_RAD, look));
                    Quaternionf to = turn.slerp(up.invert(new Quaternionf()).mul(want), Mth.clamp(k.w, 0, 1), new Quaternionf());
                    Vector3f goal = stiff ? new Vector3f() : m.invert(new Matrix4f()).transformPosition(new Vector3f(k.at)).sub(to.transform(arm, new Vector3f())).sub(base).mul(k.w), e = to.getEulerAnglesZYX(new Vector3f());
                    b.setPosX(px - goal.x * 16); b.setPosY(py + goal.y * 16); b.setPosZ(pz + goal.z * 16); b.setRotX(e.x); b.setRotY(e.y); b.setRotZ(e.z);
                    if (!re && !stiff && k.w > 0) neck(m.transformPosition(new Vector3f(base)), m.transformPosition(base.add(goal, new Vector3f()).add(to.transform(arm, new Vector3f()))), k, v, light, overlay, r, g, bl, al);
                }
            }
            super.renderRecursively(ps, a, b, type, src, v, re, pt, light, overlay, r, g, bl, al);
            b.setPosX(px); b.setPosY(py); b.setPosZ(pz); b.setRotX(rx); b.setRotY(ry); b.setRotZ(rz); b.resetStateChanges();
        }
        /** 肩から頭まで、伸びた首を曲線で描く。 */
        private void neck(Vector3f from, Vector3f to, Reach k, VertexConsumer v, int light, int overlay, float r, float g, float bl, float al) {
            final int N = 7; float len = from.distance(to), w = skull.r * look.scale * .42f; if (len < skull.r * look.scale * 1.7f) return;
            Vector3f mid = from.add(to, new Vector3f()).mul(.5f).add(k.bend.mul(Math.min(1, len) * k.w, new Vector3f())), dir = to.sub(from, new Vector3f()).normalize(), p = dir.cross(Math.abs(dir.y) > .9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0), new Vector3f()).normalize(), q = dir.cross(p, new Vector3f());
            Vector3f[] side = {p, q, p.negate(new Vector3f()), q.negate(new Vector3f())}; Matrix3f nm = new Matrix3f(entityRenderTranslations); Vector3f c0 = from;
            for (int i = 1; i <= N; i++) {
                float t = i / (float) N; Vector3f c1 = from.lerp(mid, t, new Vector3f()).lerp(mid.lerp(to, t, new Vector3f()), t);
                for (int j = 0; j < 4; j++) {
                    Vector3f x = side[j], y = side[(j + 1) % 4], n = x.add(y, new Vector3f()).normalize().mul(nm); Vector3f[] o = {c0, c0, c1, c1}, e = {x, y, y, x};
                    for (int c = 0; c < 4; c++) { Vector3f h = entityRenderTranslations.transformPosition(o[c].add(e[c].mul(w, new Vector3f()), new Vector3f())); v.vertex(h.x, h.y, h.z, r, g, bl, al, skull.uv[c == 1 || c == 2 ? 2 : 0], skull.uv[c > 1 ? 3 : 1], overlay, light, n.x, n.y, n.z); }
                }
                c0 = c1;
            }
        }
        /** 平たい板で出来た元MODの怪物は、元MODと同じく常に見る人の方を向かせる。 */
        @Override protected void applyRotations(HorrorAlly a, PoseStack ps, float age, float yaw, float pt) {
            boolean flat = flat(), stiff = stiff(); Vector3f u = carried(a, pt, headless() || stiff); float z = look.scale; ps.translate(u.x / z, u.y / z, u.z / z); // ここでは種ごとの拡大が済んでいる
            Quaternionf q = tumble(a, reach(a, pt)); if (q != null) ps.rotateAround(q, a.headAt.x / z, a.headAt.y / z, a.headAt.z / z);
            super.applyRotations(a, ps, age, ghost > 0 && !flat ? turn : flat ? Minecraft.getInstance().gameRenderer.getMainCamera().getYRot() + 180 + (kind.rift != null && kind.rift.side() ? 90 : 0) : yaw, pt);
            if (flat && !(kind.rift != null && kind.rift.side())) ps.scale(-1, 1, 1); // 元MODの描画は左右が逆
        }
        @Override protected float getDeathMaxRotation(HorrorAlly a) { return 0; } // 倒れ方は種類ごとの fall で見せる
        @Override public int getPackedOverlay(HorrorAlly a, float u, float pt) { return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(a.hurtTime > 0 && ghost == 0)); }
        @Override public Color getRenderColor(HorrorAlly a, float pt, int light) { return ghost > 0 ? Color.ofRGBA(.16f, .15f, .2f, ghost) : kind == Kind.GREEN_STEVE ? Color.ofOpaque(0x58e058) : kind == Kind.VERITY && look.original ? Color.ofOpaque(0xffe23c) : Color.WHITE; }
        @Override public void renderCubesOfBone(PoseStack ps, GeoBone b, VertexConsumer v, int light, int overlay, float r, float g, float bl, float al) {
            if (!look.original || kind.rift != null || kind.donor().equals("twixxel")) { super.renderCubesOfBone(ps, b, v, light, overlay, r, g, bl, al); return; }
            if (kind == Kind.VERITY) { if (b.getName().equals("body")) sphere(ps.last(), b, v, light, overlay, r, g, bl); return; }
            float[] m = mesh.get(b.getName()); if (m == null) return;
            var p = ps.last(); Vector3f n = new Vector3f();
            for (int i = 0; i < m.length; i += 8) {
                n.set(m[i + 5], m[i + 6], m[i + 7]).mul(p.normal());
                var q = p.pose().transformPosition(m[i], m[i + 1], m[i + 2], new Vector3f());
                v.vertex(q.x, q.y, q.z, r, g, bl, al, m[i + 3], m[i + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    /** 同じ形をもう一度、別テクスチャで重ねる。 */
    private static class Skin extends GeoRenderLayer<HorrorAlly> {
        final RenderType type; final boolean glow;
        Skin(Renderer r, ResourceLocation tex, boolean glow) { super(r); this.glow = glow; type = glow ? RenderType.eyes(tex) : RenderType.entityCutoutNoCull(tex); }
        @Override public void render(PoseStack ps, HorrorAlly a, BakedGeoModel m, RenderType t, MultiBufferSource b, VertexConsumer v, float pt, int light, int overlay) {
            if (a.isInvisible()) return;
            getRenderer().reRender(m, ps, b, a, type, b.getBuffer(type), pt, glow ? 0xF000F0 : light, glow ? OverlayTexture.NO_OVERLAY : overlay, 1, 1, 1, 1);
        }
    }

    /** ベリティ本体の球。顔が正面(-Z)に来るように貼る。 */
    private static void sphere(PoseStack.Pose p, GeoBone b, VertexConsumer v, int light, int overlay, float r, float g, float bl) {
        final int N = 24, M = 16; final float R = .3f; float cy = b.getPivotY() / 16;
        for (int j = 0; j < M; j++) for (int i = 0; i < N; i++) for (int k = 0; k < 4; k++) {
            float yaw = ((i + (k == 1 || k == 2 ? 1 : 0)) / (float) N - .5f) * Mth.TWO_PI, th = (j + (k > 1 ? 1 : 0)) * Mth.PI / M;
            float x = Mth.sin(th) * Mth.sin(yaw), y = Mth.cos(th), z = -Mth.sin(th) * Mth.cos(yaw); // 正面から見て右がu+
            var q = p.pose().transformPosition(-x * R, cy + y * R, z * R, new Vector3f()); var n = new Vector3f(-x, y, z).mul(p.normal());
            v.vertex(q.x, q.y, q.z, r, g, bl, 1, Mth.clamp(.5f + yaw / Mth.TWO_PI * .8f, 0, 1), Mth.clamp(.5f + (th / Mth.PI - .5f) * .7f, 0, 1), overlay, light, n.x, n.y, n.z);
        }
    }

    /** Bedrockのpoly_mesh形式を、1頂点8値(x,y,z,u,v,nx,ny,nz)の並びに展開する。 */
    static void loadMesh(JsonObject root, Map<String, float[]> out) {
        for (JsonElement be : root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject b = be.getAsJsonObject(); if (!b.has("poly_mesh")) continue;
            JsonObject m = b.getAsJsonObject("poly_mesh"); JsonArray P = m.getAsJsonArray("positions"), N = m.getAsJsonArray("normals"), U = m.getAsJsonArray("uvs"), Q = m.getAsJsonArray("polys");
            float[] f = new float[Q.size() * 32]; int o = 0;
            for (JsonElement qe : Q) {
                JsonArray q = qe.getAsJsonArray();
                for (int c = 3; c >= 0; c--) {
                    JsonArray ix = q.get(Math.min(c, q.size() - 1)).getAsJsonArray(), pos = P.get(ix.get(0).getAsInt()).getAsJsonArray(), nor = N.get(ix.get(1).getAsInt()).getAsJsonArray(), uv = U.get(ix.get(2).getAsInt()).getAsJsonArray();
                    f[o++] = -pos.get(0).getAsFloat() / 16; f[o++] = pos.get(1).getAsFloat() / 16; f[o++] = pos.get(2).getAsFloat() / 16;
                    f[o++] = uv.get(0).getAsFloat(); f[o++] = 1 - uv.get(1).getAsFloat();
                    f[o++] = -nor.get(0).getAsFloat(); f[o++] = nor.get(1).getAsFloat(); f[o++] = nor.get(2).getAsFloat();
                }
            }
            out.put(b.get("name").getAsString(), f);
        }
    }
}
