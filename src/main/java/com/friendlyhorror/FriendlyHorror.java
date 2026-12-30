package com.friendlyhorror;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(FriendlyHorror.ID)
public class FriendlyHorror {
    public static final String ID = "friendlyhorror";
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final Map<Kind, RegistryObject<EntityType<HorrorAlly>>> TYPES = new EnumMap<>(Kind.class);
    private static final Map<String, RegistryObject<SoundEvent>> SOUND = new HashMap<>();
    public static final RegistryObject<MobEffect> TERROR = EFFECTS.register("terror", () -> new Effect(0x2a1238));
    public static final RegistryObject<MobEffect> MADNESS = EFFECTS.register("madness", () -> new Effect(0xe6e8ee));
    public static final RegistryObject<MobEffect> BLEEDING = EFFECTS.register("bleeding", () -> new Effect(0x780808));

    /** 効果の中身は {@link Events} 側で処理する。 */
    static class Effect extends MobEffect { Effect(int color) { super(MobEffectCategory.HARMFUL, color); } }

    /** 鏡の素。これに怪物ごとの品を合わせると、その怪物の鏡になる。 */
    static final RegistryObject<Item> CRACKED_MIRROR = ITEMS.register("cracked_mirror", () -> new Item(new Item.Properties()));

    static {
        for (Kind k : Kind.all()) {
            TYPES.put(k, ENTITIES.register(k.id, () -> EntityType.Builder.<HorrorAlly>of((t, l) -> new HorrorAlly(t, l, k), MobCategory.MISC)
                    .sized(k.width, k.height).clientTrackingRange(10).build(k.id)));
            ITEMS.register(k.id + "_spawn_egg", () -> new ForgeSpawnEggItem(TYPES.get(k), k.egg1, k.egg2, new Item.Properties()));
            ITEMS.register(k.id + "_mirror", () -> new Summon.Mirror(k));
            for (String e : List.of("ambient", "omen", "attack", "hurt", "death", "vanish"))
                SOUND.put(k.id + "." + e, SOUNDS.register(k.id + "." + e, () -> SoundEvent.createVariableRangeEvent(rl(k.id + "." + e))));
        }
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.friendlyhorror"))
                .icon(() -> ITEMS.getEntries().iterator().next().get().getDefaultInstance())
                .displayItems((p, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get()))).build());
    }

    static final ForgeConfigSpec.IntValue MAX_SUMMONED, SUMMON_COOLDOWN, MAX_ALLIES, KIND_COOLDOWN, ANY_COOLDOWN, STALK_COOLDOWN, LEAVE_AFTER;
    static final ForgeConfigSpec.DoubleValue DAMAGE;
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED, HORROR_IDS, HARMLESS_IDS;
    static final ForgeConfigSpec.BooleanValue TAKE_SCARES;
    static final ForgeConfigSpec SPEC;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_ALLIES = b.comment("プレイヤー1人の周囲に同時に出る味方ホラーの上限 (同じ種類は常に1体まで)").defineInRange("maxAllies", 4, 0, 32);
        KIND_COOLDOWN = b.comment("同じ種類が再び助けに来るまでの秒数").defineInRange("kindCooldownSeconds", 180, 0, 86400);
        ANY_COOLDOWN = b.comment("続けて別の種類が来るまでの最短秒数").defineInRange("anyCooldownSeconds", 8, 0, 3600);
        STALK_COOLDOWN = b.comment("離れた敵を付け回しに来てから、次が来るまでの最短秒数 (-1 で来なくなる)").defineInRange("stalkCooldownSeconds", 90, -1, 86400);
        LEAVE_AFTER = b.comment("敵がいなくなってから立ち去るまでの秒数 (名札を付けた個体は残る)").defineInRange("leaveAfterSeconds", 30, 1, 86400);
        MAX_SUMMONED = b.comment("鏡や祭壇で呼んで、同時に連れて歩ける数 (自然に来る数とは別)").defineInRange("maxSummoned", 3, 0, 32);
        SUMMON_COOLDOWN = b.comment("呼んだ者が倒れてから、同じ者をまた呼べるまでの秒数 (なじむほど短い)").defineInRange("summonCooldownSeconds", 600, 0, 86400);
        DAMAGE = b.comment("味方ホラーの攻撃力倍率").defineInRange("damageMultiplier", 1.0, 0.0, 10.0);
        DISABLED = b.comment("自然に助けに来させない種類。例: [\"goatman\", \"herobrine\"]").defineListAllowEmpty(List.of("disabledKinds"), List::of, o -> o instanceof String);
        TAKE_SCARES = b.comment("他MODの画面を奪うジャンプスケアを、味方ホラーが身代わりに受ける").define("takeJumpscares", true);
        HORROR_IDS = b.comment("敵対モブとして作られていなくても敵とみなす他MODのエンティティ。IDにこの文字を含むもの (\"MODのID:\" と書けばそのMOD全部)")
                .defineListAllowEmpty(List.of("horrorIds"), () -> List.of("twixxel:", "verity:verity_demon", "stalker", "dweller", "herobrine", "entity_303", "entity303", "horror", "creepypasta", "slender", "siren_head", "sirenhead", "jumpscare", "nightmare", "backrooms", "goatman", "from_the_fog", "scp_", "scp0", "scp1"), o -> o instanceof String);
        HARMLESS_IDS = b.comment("上に当てはまっても敵とみなさないもの (ペットや小道具)")
                .defineListAllowEmpty(List.of("harmlessIds"), () -> List.of("twixxel:mascota", "twixxel:verity", "twixxel:cassette", "twixxel:vhs", "twixxel:tele", "twixxel:marca_balazo", "twixxel:charco_sangre", "twixxel:armario", "twixxel:closet_puerta", "twixxel:tejado_grieta", "glass_crack", "glass_blood", "ice_crack", "_huevo", "spawn_egg", "seat", "block_entity"), o -> o instanceof String);
        SPEC = b.build();
    }

    public FriendlyHorror() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        for (DeferredRegister<?> r : List.of(ENTITIES, ITEMS, SOUNDS, EFFECTS, TABS)) r.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> TYPES.forEach((k, t) -> e.put(t.get(), k.attributes().build())));
        bus.addListener(Addon::packs);
        Scare.init(); Prefs.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC); ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Prefs.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) Settings.init();
    }

    public static ResourceLocation rl(String path) { return new ResourceLocation(ID, path); }
    public static SoundEvent sound(Kind k, String e) {
        String own = k.cry(e); if (own != null) return SoundEvent.createVariableRangeEvent(new ResourceLocation("animhorror", own));
        return k.rift != null && (e.equals("attack") || e.equals("omen")) ? SoundEvent.createVariableRangeEvent(new ResourceLocation(k.rift.pack(), e.equals("attack") ? k.rift.voice() : k.rift.omen())) : SOUND.get(k.id + "." + e).get();
    }
}
