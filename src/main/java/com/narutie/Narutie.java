package com.narutie;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;

@Mod(Narutie.ID)
public class Narutie {
    public static final String ID = "narutie";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new HashMap<>();

    public static final RegistryObject<Item> HAMURA_CRYSTAL =
            ITEMS.register("hamura_crystal", () -> new AwakenItem(Eye.TENSEIGAN));
    public static final RegistryObject<Item> BLOOD_SCROLL =
            ITEMS.register("blood_scroll", () -> new AwakenItem(Eye.KETSURYUGAN));

    public static final RegistryObject<Item> KARMA_SEAL =
            ITEMS.register("karma_seal", () -> new AwakenItem(Eye.KOKUGAN));

    public static final RegistryObject<Item> DESTRUCTION_SHARD =
            ITEMS.register("destruction_shard", () -> new AwakenItem(Eye.DESTRUCTION));

    public static final RegistryObject<Item> HAWK_MONOCLE =
            ITEMS.register("hawk_monocle", () -> new AwakenItem(Eye.HAWK));

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final RegistryObject<EntityType<CubeEntity>> CUBE = ENTITIES.register("daikoku_cube",
            () -> EntityType.Builder.<CubeEntity>of(CubeEntity::new, MobCategory.MISC)
                    .sized(1F, 1F).clientTrackingRange(10).updateInterval(1).noSave().build("daikoku_cube"));

    public static final RegistryObject<EntityType<MoonEntity>> MOON = ENTITIES.register("moon",
            () -> EntityType.Builder.<MoonEntity>of(MoonEntity::new, MobCategory.MISC)
                    .sized(MoonEntity.SIZE, MoonEntity.SIZE).clientTrackingRange(16).updateInterval(1)
                    .noSave().build("moon"));

    static {
        for (String name : new String[]{"tensei_activate", "ketsu_activate", "awaken", "pull", "push", "meteor",
                "impact", "chakra", "orbs", "sword", "ring", "cage", "sense", "restore", "puppet", "bullet",
                "genjutsu", "dragon", "blood_mode", "boil", "spikes", "lake", "control", "blood_sense",
                "koku_activate", "wheel_click", "compress", "micro_in", "micro_out", "rods", "cube_summon", "cube_fall", "release",
                "dest_activate", "dest_gaze", "dest_sleep", "dest_nullify", "dest_field", "dest_matter", "dest_form",
                "dest_break", "dest_erase", "dest_apocalypse", "blood_storm",
                "hawk_activate", "hawk_dodge", "hawk_mark", "hawk_shot", "hawk_dash", "hawk_ult", "hawk_reset"}) {
            SOUND_MAP.put(name, SOUNDS.register(name,
                    () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name))));
        }
    }

    public static SoundEvent sound(String name) {
        return SOUND_MAP.get(name).get();
    }

    public Narutie() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        SOUNDS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::addToTab);
        Net.register();
    }

    private void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(HAMURA_CRYSTAL.get());
            event.accept(BLOOD_SCROLL.get());
            event.accept(KARMA_SEAL.get());
            event.accept(DESTRUCTION_SHARD.get());
            event.accept(HAWK_MONOCLE.get());
        }
    }
}
