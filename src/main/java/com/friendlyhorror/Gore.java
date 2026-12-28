package com.friendlyhorror;

import com.google.common.collect.MapMaker;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 残酷な攻撃が敵に残す傷。どこを失い、体がどう歪むか。戦い方への影響は Moves.wound、描くのは ClientGore。 */
enum Gore {
    CUT, ARM_R(1), ARM_L(2), LEG_R(4), LEG_L(8), LEGS(12), HEAD(16), NECK, EYES, JAW, THROAT, FACE, FLAY, ROT,
    GUT(0, 14, .5f, (v, h, k, t) -> hinge(v, h, .55f * k)),
    IMPALE(0, 12, .2f, (v, h, k, t) -> hinge(v, h, -.8f * k)),
    BEND(0, 16, .45f, (v, h, k, t) -> hinge(v, h, -1.9f * k)),
    CRUSH(0, 14, .35f, (v, h, k, t) -> v.mul(1 + .45f * k, 1 - .68f * k, 1 + .45f * k)),
    STRETCH(0, 14, .25f, (v, h, k, t) -> v.mul(1 - .5f * k, 1 + .8f * k, 1 - .5f * k)),
    FOLD(0, 10, .3f, (v, h, k, t) -> v.mul(1 + .1f * k, 1, 1 - .94f * k)),
    THIN(0, 30, .85f, (v, h, k, t) -> v.mul(1 - .48f * k, 1 - .06f * k, 1 - .48f * k)),
    SWELL(0, 16, 0, (v, h, k, t) -> { float y = (v.y / h - .45f) / .3f, r = 1 + k * (float) Math.exp(-y * y) * (.95f + .07f * Mth.sin(t * 1.4f)); v.mul(r, 1, r); }),
    BURST(3, 14, .5f, (v, h, k, t) -> hinge(v, h, .5f * k)),
    WRING(0, 14, .2f, (v, h, k, t) -> { float y = Mth.clamp(v.y / h, 0, 1); v.rotateY(5.2f * k * y).mul(1 - .4f * k * Mth.sin(y * Mth.PI), 1, 1 - .4f * k * Mth.sin(y * Mth.PI)); });

    /** 体の座標での変形。x=左, y=足元からの高さ, z=前。h=背丈, k=強さ(0..1), t=受けてからの tick。 */
    interface Warp { void bend(Vector3f v, float h, float k, float t); }
    /** parts=失う部位(1右腕 2左腕 4右脚 8左脚 16頭), hold=歪みを見せる長さ, rest=その後も残る割合。 */
    final int parts; private final int hold; private final float rest; private final Warp warp;
    Gore() { this(0); }
    Gore(int parts) { this(parts, 0, 1, null); }
    Gore(int parts, int hold, float rest, Warp warp) { this.parts = parts; this.hold = hold; this.rest = rest; this.warp = warp; }
    /** とどめになった時、首まで落ちる傷か。 */
    boolean sharp() { return parts > 0 && this != BURST || this == NECK || this == THROAT || this == JAW; }

    /** 腰から折り曲げる。r が正で前かがみ、負でのけぞる。 */
    private static void hinge(Vector3f v, float h, float r) {
        float y = v.y - h * .42f; if (y > 0) { float a = r * Math.min(1, y / (h * .28f)), z = v.z; v.y = h * .42f + y * Mth.cos(a) - z * Mth.sin(a); v.z = z * Mth.cos(a) + y * Mth.sin(a); }
    }

    /** 血の色。データを消す者・裏側へ折る者・腐らせる者は血を流させない。骨の敵からは骨が散る。 */
    static int ink(Kind by, Entity e) {
        return switch (by) {
            case ENTITY_303, NULL_ENTITY, PARALLEL_STALKER -> 0x0e0b14;
            case WHITE_ENDERMAN -> 0x3a1052;
            case SCP_106 -> 0x1e160c;
            default -> bony(e) ? 0xd6cdb4 : e instanceof Slime ? 0x4f8a3a : e instanceof EnderMan ? 0x5a1a7a : 0x780808;
        };
    }
    static boolean bony(Entity e) { return e.getType().is(EntityTypeTags.SKELETONS); }

    // --- 見る側に残る傷。敵ごとに積み重なり、治らない ---
    /** 描画側だけが使う。ponytail: 傷を受けた瞬間に見ていた人だけに見える。後から来た人にも見せるなら敵の保存データを同期する。 */
    static final Map<Entity, Wound> SEEN = new MapMaker().weakKeys().makeMap();
    record Torn(Entity from, Gore gore, int parts, Vec3 by, int ink) {}
    static final Queue<Torn> FRESH = new ArrayDeque<>();
    static void record(HorrorAlly by, Entity e, Gore g) {
        if (Prefs.BLOOD.get() == Prefs.Blood.OFF) return; Wound w = SEEN.computeIfAbsent(e, x -> new Wound()); w.ink = ink(by.kind, e);
        boolean whole = Prefs.BLOOD.get() == Prefs.Blood.MILD; if (!whole) FRESH.add(new Torn(e, g, g.parts & ~w.parts, by.getEyePosition(), w.ink)); w.add(g, e.tickCount); if (whole) w.parts = 0;
    }

    static final class Wound {
        /** うずくまっている度合い 0..1 と、それを測った時刻。描画側が少しずつ動かす。 */
        float cower, cowerAt;
        private final int[] n = new int[values().length]; private final float[] at = new float[n.length]; int parts, total, ink;
        void add(Gore g, float now) { n[g.ordinal()]++; at[g.ordinal()] = now; parts |= g.parts; total++; if (g == BURST) n[SWELL.ordinal()] = 0; }
        int count(Gore g) { return n[g.ordinal()]; }
        private static float full(int n) { return 1 - (float) Math.pow(.35, n); }
        /** 傷の深さ 0..1。重ねるほど深く、歪みは見せた後に rest の分だけ残って戻る。 */
        float depth(Gore g, float now) {
            int c = n[g.ordinal()]; if (c == 0) return 0;
            float x = now - at[g.ordinal()], up = Mth.clamp(x / 3, 0, 1), back = Mth.clamp((x - 3 - g.hold) / 12, 0, 1);
            return Mth.lerp(g.warp == null ? 0 : back, Mth.lerp(1 - (1 - up) * (1 - up), g.rest * full(c - 1), full(c)), g.rest * full(c));
        }
        /** 首がどれだけ回ったか(度)。1回で半回転。 */
        float neck(float now) { int c = count(NECK); return c == 0 ? 0 : 180 * (c - 1 + Mth.clamp((now - at[NECK.ordinal()]) / 4, 0, 1)); }
        private float stand(float now) { return Mth.clamp((now - Math.max(at[LEGS.ordinal()], Math.max(at[LEG_R.ordinal()], at[LEG_L.ordinal()]))) / 6, 0, 1); }
        boolean warped(float now) { if ((parts & 12) != 0 || cower > .01f) return true; for (Gore g : values()) if (g.warp != null && depth(g, now) > .01f) return true; return false; }
        void bend(Vector3f v, float h, float now) {
            for (Gore g : values()) if (g.warp != null && n[g.ordinal()] > 0) g.warp.bend(v, h, depth(g, now), now - at[g.ordinal()]);
            if (cower > 0) { hinge(v, h, .62f * cower); v.y *= 1 - .3f * cower; } // 膝をつき、頭を抱えるように丸まる
            int legs = parts & 12; if (legs == 12) v.y -= h * .28f * stand(now); // 両脚が無ければ胴が地面に付き、片脚なら傾く
            else if (legs != 0) v.rotateZ((legs == 4 ? .2f : -.2f) * stand(now));
        }
    }
}
