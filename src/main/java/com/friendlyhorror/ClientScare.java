package com.friendlyhorror;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;

/** クライアント側だけで画面を奪うジャンプスケア(専用画面・全画面の絵・カメラ乗っ取り)を見つけて消し、{@link Scare} に身代わりを頼む。 */
@Mod.EventBusSubscriber(modid = FriendlyHorror.ID, value = Dist.CLIENT)
public final class ClientScare {
    private ClientScare() {}
    private static int quiet; // 続けて何度も頼まない

    /** 消してよければ true。相手のサーバーにこのMODが無い時は何もしない。 */
    private static boolean take() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive() || !FriendlyHorror.TAKE_SCARES.get() || !Scare.NET.isRemotePresent(mc.player.connection.getConnection())) return false;
        if (mc.player.tickCount >= quiet || quiet > mc.player.tickCount + 100) { quiet = mc.player.tickCount + 100; Scare.NET.sendToServer(new Scare.Report()); }
        return true;
    }
    private static boolean other(Object o) { String n = o.getClass().getName(); return !n.startsWith("net.minecraft") && !n.startsWith("com.friendlyhorror") && Scare.NAME.matcher(n).find(); }

    @SubscribeEvent static void screen(ScreenEvent.Opening e) { if (e.getNewScreen() != null && other(e.getNewScreen()) && take()) e.setCanceled(true); }
    @SubscribeEvent static void overlay(RenderGuiOverlayEvent.Pre e) { if (Scare.foreign(e.getOverlay().id()) && take()) e.setCanceled(true); }
    @SubscribeEvent static void camera(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null || mc.player.isSpectator() || mc.getCameraEntity() == null || mc.getCameraEntity() == mc.player) return;
        if (!mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(12), Foes::horror).isEmpty() && take()) mc.setCameraEntity(mc.player);
    }

    /** 描かれたかどうかだけを見る、何も描かない画用紙。 */
    private static class Probe extends GuiGraphics {
        boolean drawn;
        Probe(Minecraft mc) { super(mc, mc.renderBuffers().bufferSource()); }
        @Override public void blit(ResourceLocation t, int x, int y, float u, float v, int w, int h, int tw, int th) { drawn = true; }
        @Override public void blit(ResourceLocation t, int x, int y, int w, int h, float u, float v, int uw, int vh, int tw, int th) { drawn = true; }
        @Override public void blit(ResourceLocation t, int x, int y, int u, int v, int w, int h) { drawn = true; }
        @Override public void blit(ResourceLocation t, int x, int y, int z, float u, float v, int w, int h, int tw, int th) { drawn = true; }
    }

    /** 重ね絵を「登録せずに」毎フレーム直接描くMOD(MCreator製に多い)は、その描画係を見張り付きの物に差し替える。 */
    @Mod.EventBusSubscriber(modid = FriendlyHorror.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Watch {
        @SubscribeEvent static void loaded(FMLLoadCompleteEvent e) { e.enqueueWork(() -> {
            Set<String> seen = new HashSet<>();
            ModList.get().getAllScanData().forEach(d -> d.getAnnotations().forEach(a -> {
                String n = a.clazz().getClassName();
                if (!a.annotationType().getClassName().equals(SubscribeEvent.class.getName()) || n.startsWith("com.friendlyhorror") || !Scare.NAME.matcher(n).find() || !seen.add(n)) return;
                try { guard(Class.forName(n)); } catch (Throwable x) { LogUtils.getLogger().warn("ジャンプスケア画面 {} を見張れません", n, x); }
            }));
        }); }
    }
    static void guard(Class<?> c) {
        MinecraftForge.EVENT_BUS.unregister(c);
        for (Method m : c.getDeclaredMethods()) {
            SubscribeEvent s = m.getAnnotation(SubscribeEvent.class);
            if (s == null || !Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 1) continue;
            m.setAccessible(true); listen(m, m.getParameterTypes()[0], s.priority());
        }
    }
    @SuppressWarnings("unchecked")
    private static <T extends net.minecraftforge.eventbus.api.Event> void listen(Method m, Class<?> type, EventPriority at) {
        MinecraftForge.EVENT_BUS.addListener(at, false, (Class<T>) type, ev -> {
            try {
                if (ev instanceof RenderGuiEvent g && Minecraft.getInstance().player != null) {
                    Probe p = new Probe(Minecraft.getInstance());
                    m.invoke(null, ev instanceof RenderGuiEvent.Pre ? new RenderGuiEvent.Pre(g.getWindow(), p, g.getPartialTick()) : new RenderGuiEvent.Post(g.getWindow(), p, g.getPartialTick()));
                    if (!p.drawn || take()) return;
                }
                m.invoke(null, ev);
            } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
        });
    }
}
