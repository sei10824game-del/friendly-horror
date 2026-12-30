package com.friendlyhorror;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * 統合版アドオン「Stalker Virus Nopah」(作者 user_y7, All Rights Reserved) の姿と声を、プレイヤーが置いた .mcaddon から直接読む。
 * 再配布できないので、この mod には形も絵も音も入っていない。ファイルが無ければ、このアドオンの怪物は存在しない。
 */
final class Addon {
    private Addon() {}
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    static final String NS = "nopah";
    private static final String MARK = "models/entity/esc_nv1.geo.json";
    private static final Path FILE = find();
    static boolean present() { return FILE != null; }

    private static Path find() {
        Path game = FMLPaths.GAMEDIR.get();
        for (Path dir : new Path[]{game.resolve("mods"), game.resolve("resourcepacks"), game.resolve("config/" + FriendlyHorror.ID), game}) {
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> l = Files.list(dir)) {
                for (Path p : (Iterable<Path>) l.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(mcaddon|mcpack|zip)")).sorted()::iterator)
                    try (ZipFile z = new ZipFile(p.toFile())) { if (z.stream().anyMatch(e -> e.getName().endsWith(MARK))) return p; } catch (IOException broken) { LOG.warn("{} を開けません: {}", p, broken.toString()); }
            } catch (IOException unreadable) { LOG.warn("{} を調べられません: {}", dir, unreadable.toString()); }
        }
        return null;
    }
    /** アドオンの音。名前は sounds/ の下の道筋の / を . にしたもの。 */
    static SoundEvent sound(String id) { return SoundEvent.createVariableRangeEvent(new ResourceLocation(NS, id)); }

    /** クライアント専用。設定画面に出さず、いつも読み込む。 */
    static void packs(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.CLIENT_RESOURCES || !present()) return;
        Component name = Component.literal("Stalker Virus Nopah");
        e.addRepositorySource(c -> c.accept(Pack.create(NS, name, true, id -> new Res(), new Pack.Info(name, 15, 15, FeatureFlagSet.of(), true), PackType.CLIENT_RESOURCES, Pack.Position.BOTTOM, true, PackSource.BUILT_IN)));
    }

    private static final class Res extends AbstractPackResources {
        private final ZipFile zip; private final Map<String, IoSupplier<InputStream>> files = new TreeMap<>();
        Res() {
            super(NS, true);
            try { zip = new ZipFile(FILE.toFile()); } catch (IOException x) { throw new java.io.UncheckedIOException(x); }
            String root = zip.stream().map(ZipEntry::getName).filter(n -> n.endsWith(MARK)).findFirst().orElseThrow(); root = root.substring(0, root.length() - MARK.length()); JsonObject sounds = new JsonObject();
            for (ZipEntry e : java.util.Collections.list(zip.entries())) {
                if (e.isDirectory() || !e.getName().startsWith(root)) continue;
                String n = e.getName().substring(root.length()); if (!ResourceLocation.isValidPath(n)) continue;
                if (n.startsWith("models/entity/") && n.endsWith(".geo.json")) { if (Kind.borrows(n.substring(14, n.length() - 9))) files.put("geo/" + n.substring(14), () -> zip.getInputStream(e)); }
                else if (n.startsWith("textures/entity/") && n.endsWith(".png")) files.put(n, () -> zip.getInputStream(e));
                else if (n.startsWith("sounds/") && n.endsWith(".ogg")) {
                    files.put(n, () -> zip.getInputStream(e)); String id = n.substring(7, n.length() - 4);
                    JsonObject o = new JsonObject(), s = new JsonObject(); JsonArray a = new JsonArray(); s.addProperty("name", NS + ":" + id); s.addProperty("stream", e.getSize() > 200_000); a.add(s); o.add("sounds", a); sounds.add(id.replace('/', '.'), o);
                }
            }
            byte[] b = sounds.toString().getBytes(StandardCharsets.UTF_8); files.put("sounds.json", () -> new ByteArrayInputStream(b));
        }
        @Override public IoSupplier<InputStream> getRootResource(String... path) { return null; }
        @Override public IoSupplier<InputStream> getResource(PackType t, ResourceLocation r) { return t == PackType.CLIENT_RESOURCES && r.getNamespace().equals(NS) ? files.get(r.getPath()) : null; }
        @Override public void listResources(PackType t, String ns, String dir, ResourceOutput out) { if (t == PackType.CLIENT_RESOURCES && ns.equals(NS)) files.forEach((n, f) -> { if (n.startsWith(dir + "/")) out.accept(new ResourceLocation(NS, n), f); }); }
        @Override public Set<String> getNamespaces(PackType t) { return t == PackType.CLIENT_RESOURCES ? Set.of(NS) : Set.of(); }
        @Override public void close() { try { zip.close(); } catch (IOException ignored) { } }
    }
}
