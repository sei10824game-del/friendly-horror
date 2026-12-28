package com.friendlyhorror;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.ForgeConfigSpec;

/** 見る人ごとの好み。描く側だけに効き、戦いの結果は変えない。画面は Settings。 */
final class Prefs {
    private Prefs() {}
    /** FULL=すべて, MILD=傷と血は残すが体はちぎれない, OFF=傷も血も描かない。 */
    enum Blood { FULL, MILD, OFF }
    static final ForgeConfigSpec.EnumValue<Blood> BLOOD;
    static final ForgeConfigSpec.IntValue SHAKE, VOLUME;
    static final ForgeConfigSpec SPEC;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BLOOD = b.comment("残酷な傷の描き方。FULL=すべて, MILD=体がちぎれない, OFF=傷も血も描かない").defineEnum("gore", Blood.FULL);
        SHAKE = b.comment("近くのジャンプスケアや巨体の一撃で画面が揺れる強さ (%)").defineInRange("screenShake", 50, 0, 100);
        VOLUME = b.comment("このMODの怪物が立てる音の大きさ (%)").defineInRange("volume", 100, 0, 100);
        SPEC = b.build();
    }
    /** 血の粒はサーバーが配るので、見たくない人は、その人のクライアントから知らせてもらう。 */
    record Bloodless(boolean on) {}
    static void init() {
        Scare.NET.registerMessage(1, Bloodless.class, (m, b) -> b.writeBoolean(m.on), b -> new Bloodless(b.readBoolean()), (m, c) -> {
            ServerPlayer p = c.get().getSender(); if (p != null) c.get().enqueueWork(() -> p.getPersistentData().putBoolean("fh_bloodless", m.on)); c.get().setPacketHandled(true); });
    }
    static boolean sees(ServerPlayer p) { return !p.getPersistentData().getBoolean("fh_bloodless"); }
}
