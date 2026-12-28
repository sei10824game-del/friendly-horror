package com.friendlyhorror;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Crawling Dread の4体を、元MOD自身の骨組みで動かす(描画側だけで使う)。
 * 元MODの体に「歩いている・狙っている・つかんでいる」という状態だけを渡し、動きは元MODに任せる。
 * 名前で触るので、元MODの更新で合わなくなったら例外になり、独自デザインの姿へ切り替わる。
 */
final class Puppet {
    private Puppet() {}
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static Field field(Class<?> c, String n) throws ReflectiveOperationException {
        Field f = FIELDS.get(c.getName() + n); if (f != null) return f;
        for (Class<?> k = c; k != null; k = k.getSuperclass()) try { f = k.getDeclaredField(n); f.setAccessible(true); FIELDS.put(c.getName() + n, f); return f; } catch (NoSuchFieldException e) { /* 親を見る */ }
        throw new NoSuchFieldException(n);
    }
    private static Object get(Object o, String n) throws ReflectiveOperationException { return field(o.getClass(), n).get(o); }
    private static void set(Object o, String n, Object v) throws ReflectiveOperationException { field(o.getClass(), n).set(o, v); }
    @SuppressWarnings("unchecked") private static void data(LivingEntity o, String n, Object v) throws ReflectiveOperationException { o.getEntityData().set((EntityDataAccessor<Object>) get(o, n), v); }
    @SuppressWarnings("unchecked") private static int data(LivingEntity o, String n) throws ReflectiveOperationException { return o.getEntityData().get((EntityDataAccessor<Integer>) get(o, n)); }

    /** 元の体の中心。山のような体は後ろへ下げ、当たり判定が両手の間に来るようにする。 */
    static Vec3 back(HorrorAlly a, float yaw) { return a.kind == Kind.TRUE_FORM ? Vec3.directionFromRotation(0, yaw).scale(-6) : Vec3.ZERO; }

    /** 1tick 進める。位置と向きは、呼ぶ前と後に写しておく。 */
    static void tick(LivingEntity o, HorrorAlly a) {
        try {
            Attack m = a.act(); LivingEntity v = a.prey(); boolean held = v != null && a.holding(), moving = a.getDeltaMovement().horizontalDistanceSqr() > 1e-4 || a.position().distanceToSqr(a.xo, a.yo, a.zo) > 1e-4;
            int x = a.tickCount - a.actAt + 1, next = -1, n = 0; // 次の打撃まで何tickか
            if (m != null && v != null) for (; n < m.hits().length; n++) if (m.hits()[n] >= x) { next = m.hits()[n] - x; break; }
            o.noPhysics = true; // 見えない体が、本物のプレイヤーを押さないように
            switch (a.kind) {
                case HAULER, PICKETT -> hauler(o, a, v, held, moving, x, next, n);
                case TANGLE -> { data(o, "DATA_STATE", held ? 2 : moving ? 1 : 0); data(o, "DATA_GRAB_PHASE", held ? 1 : 0); data(o, "DATA_LOW", a.low); }
                default -> { data(o, "DATA_STATE", held ? 2 : next >= 0 && next <= 22 ? 1 : 0); data(o, "DATA_PHASE", 0); data(o, "DATA_DIG", m != null && m.id().equals("dig_them_out")); if (v != null) data(o, "DATA_AIM", v.blockPosition()); if (held && get(o, "heldFrom") == null) set(o, "heldFrom", Vec3.ZERO); }
            }
            o.tick();
            if (a.kind == Kind.TRUE_FORM) giant(o, a, v, held, x, next); else if (a.kind == Kind.TANGLE) wires(o, v, held, next, n);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    /** 両腕で這う2体。払う・叩く・つかむを、元の番号で頼む。 */
    private static void hauler(LivingEntity o, HorrorAlly a, LivingEntity v, boolean held, boolean moving, int x, int next, int n) throws ReflectiveOperationException {
        data(o, "DATA_STATE", held ? 8 : a.isSprinting() ? 2 : moving ? 1 : 0); data(o, "DATA_GRAB", held ? v.getId() : -1); data(o, "DATA_FLAGS", (byte) (a.low ? 2 : 0)); /* 2=低い天井の下で縮こまる */ data(o, "DATA_GRAB_PHASE", held && n > 1 ? 1 : 0);
        if (held || next < 0) return;
        if (n % 2 == 0 && next == 5) data(o, "DATA_SWIPE", (data(o, "DATA_SWIPE") >> 2) + 1 << 2 | (n / 2 & 1) << 1 | 1);
        if (n % 2 == 1 && next == Math.min(7, a.act().hits()[n] - a.act().hits()[n - 1] - 1)) { data(o, "DATA_BANG_POS", BlockPos.containing(v.getX(), v.getY() + .5, v.getZ())); data(o, "DATA_BANG", data(o, "DATA_BANG") + 1); }
    }
    /** 線の塊。元MODはプレイヤーにしか巻き付かないので、線の先が向かう点を直接決める。 */
    private static void wires(LivingEntity o, LivingEntity v, boolean held, int next, int n) throws ReflectiveOperationException {
        Object rig = ((Map<?, ?>) field(Class.forName("com.animhorror.greeter.client.SilverbackRenderer", false, o.getClass().getClassLoader()), "RIGS").get(null)).get(o); if (rig == null || v == null) return;
        Vec3[][] at = (Vec3[][]) get(rig, "x"); Vec3[] hold = (Vec3[]) get(rig, "hold"), from = (Vec3[]) get(rig, "from"), nrm = (Vec3[]) get(rig, "nrm"); float[] step = (float[]) get(rig, "step"), old = (float[]) get(rig, "stepO");
        for (int i = 0; i < 7; i++) {
            if (i == 3 || at[i][13] == null) continue; // 3本目はシンバル
            double r = i * 1.05; Vec3 out = new Vec3(Math.cos(r), .2, Math.sin(r));
            if (held) { hold[i] = from[i] = v.position().add(out.x * v.getBbWidth() * .45, v.getBbHeight() * (.25 + i * .1), out.z * v.getBbWidth() * .45); nrm[i] = out; step[i] = old[i] = .8f; }
            else if (next == 5 && i % 3 == n % 3) { from[i] = at[i][13]; hold[i] = v.position().add(0, v.getBbHeight() * .6, 0); nrm[i] = null; step[i] = old[i] = .15f; }
        }
    }
    /** 山のような体。手が落ちる瞬間を打撃に合わせ、つかんだ相手の居る所へ指を運ぶ。 */
    private static void giant(LivingEntity o, HorrorAlly a, LivingEntity v, boolean held, int x, int next) throws ReflectiveOperationException {
        if (!held) { if (next >= 0 && next <= 22) set(o, "st", Math.max(0, 21 - next)); return; }
        int st = Mth.clamp((x - a.act().hits()[0]) / 2 + 12, 12, 24); set(o, "st", st);
        float t = Mth.clamp((st - 11.5f) / 22, 0, 1), k = t * t * (3 - 2 * t); Object rig = get(o, "rig");
        try {
            Vec3 want = (Vec3) rig.getClass().getMethod("toLocalFromWorld", Vec3.class, Vec3.class).invoke(rig, v.position(), o.position()), rest = ((Vec3) rig.getClass().getMethod("faceLocal").invoke(rig)).add(-.6, -2.2, 4.2);
            set(o, "heldFrom", want.subtract(rest.scale(k)).scale(1 / (1 - k)));
        } catch (java.lang.reflect.InvocationTargetException e) { throw new IllegalStateException(e); }
    }
    /** 元MODの足音や叩きつけは画面を揺らす。味方の動きで酔わないよう、揺れは4分の1に抑える。 */
    static void calm(Runnable r) {
        Field f; float was;
        try { f = field(Class.forName("com.animhorror.greeter.client.ClientHooks", false, Puppet.class.getClassLoader()), "shake"); was = f.getFloat(null); r.run(); f.setFloat(null, Math.max(was, was + (f.getFloat(null) - was) * .25f)); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
