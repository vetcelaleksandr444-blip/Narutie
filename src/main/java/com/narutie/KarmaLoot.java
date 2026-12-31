package com.narutie;

import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/** Редкая печать кармы в сундуках структур. */
@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class KarmaLoot {
    private KarmaLoot() {}

    /** Шанс в процентах на один сундук. */
    private static final Map<String, Integer> CHANCE = Map.of(
            "chests/simple_dungeon", 3,
            "chests/abandoned_mineshaft", 3,
            "chests/desert_pyramid", 4,
            "chests/stronghold_library", 6,
            "chests/woodland_mansion", 6,
            "chests/bastion_treasure", 8,
            "chests/ancient_city", 8,
            "chests/end_city_treasure", 10);

    @SubscribeEvent
    public static void loot(LootTableLoadEvent event) {
        if (!event.getName().getNamespace().equals("minecraft")) return;
        Integer chance = CHANCE.get(event.getName().getPath());
        if (chance == null) return;
        event.getTable().addPool(LootPool.lootPool()
                .name("narutie_karma")
                .setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(Narutie.KARMA_SEAL.get()).setWeight(chance))
                .add(EmptyLootItem.emptyItem().setWeight(100 - chance))
                .build());
    }
}
