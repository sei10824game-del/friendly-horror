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
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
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

    /** 効果の中身は {@link Events} 側で処理する。 */
    static class Effect extends MobEffect { Effect(int color) { super(MobEffectCategory.HARMFUL, color); } }

    static {
        for (Kind k : Kind.values()) {
            TYPES.put(k, ENTITIES.register(k.id, () -> EntityType.Builder.<HorrorAlly>of((t, l) -> new HorrorAlly(t, l, k), MobCategory.MISC)
                    .sized(k.width, k.height).clientTrackingRange(10).build(k.id)));
            ITEMS.register(k.id + "_spawn_egg", () -> new ForgeSpawnEggItem(TYPES.get(k), k.egg1, k.egg2, new Item.Properties()));
            for (String e : List.of("ambient", "omen", "attack", "hurt", "death", "vanish"))
                SOUND.put(k.id + "." + e, SOUNDS.register(k.id + "." + e, () -> SoundEvent.createVariableRangeEvent(rl(k.id + "." + e))));
        }
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.friendlyhorror"))
                .icon(() -> ITEMS.getEntries().iterator().next().get().getDefaultInstance())
                .displayItems((p, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get()))).build());
    }

    static final ForgeConfigSpec.IntValue MAX_ALLIES, KIND_COOLDOWN, ANY_COOLDOWN, LEAVE_AFTER;
    static final ForgeConfigSpec.DoubleValue DAMAGE;
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> DISABLED;
    private static final ForgeConfigSpec SPEC;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_ALLIES = b.comment("プレイヤー1人の周囲に同時に出る味方ホラーの上限 (同じ種類は常に1体まで)").defineInRange("maxAllies", 4, 0, 11);
        KIND_COOLDOWN = b.comment("同じ種類が再び助けに来るまでの秒数").defineInRange("kindCooldownSeconds", 180, 0, 86400);
        ANY_COOLDOWN = b.comment("続けて別の種類が来るまでの最短秒数").defineInRange("anyCooldownSeconds", 8, 0, 3600);
        LEAVE_AFTER = b.comment("敵がいなくなってから立ち去るまでの秒数 (名札を付けた個体は残る)").defineInRange("leaveAfterSeconds", 30, 1, 86400);
        DAMAGE = b.comment("味方ホラーの攻撃力倍率").defineInRange("damageMultiplier", 1.0, 0.0, 10.0);
        DISABLED = b.comment("自然に助けに来させない種類。例: [\"goatman\", \"herobrine\"]").defineListAllowEmpty(List.of("disabledKinds"), List::of, o -> o instanceof String);
        SPEC = b.build();
    }

    public FriendlyHorror() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        for (DeferredRegister<?> r : List.of(ENTITIES, ITEMS, SOUNDS, EFFECTS, TABS)) r.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> TYPES.forEach((k, t) -> e.put(t.get(), k.attributes().build())));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SPEC);
    }

    public static ResourceLocation rl(String path) { return new ResourceLocation(ID, path); }
    public static SoundEvent sound(Kind k, String e) { return SOUND.get(k.id + "." + e).get(); }
}
