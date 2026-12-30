package io.github.kouhe3.effectframework.api;

import java.util.Map;

public final class SlotCatalog {
    public static final String BLOCK_RANDOM_TICK_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockRandomTickRule";
    public static final String BLOCK_SCHEDULED_TICK_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockScheduledTickRule";
    public static final String BLOCK_NEIGHBOR_CHANGED_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockNeighborChangedRule";
    public static final String BLOCK_PLACED_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockPlacedRule";
    public static final String BLOCK_REMOVED_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockRemovedRule";
    public static final String BLOCK_USE_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockUseRule";
    public static final String BLOCK_USE_ITEM_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockUseItemRule";
    public static final String BLOCK_BREAK_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockBreakRule";
    public static final String CONTAINER_CHANGED_CONTRACT =
            "io.github.kouhe3.effectframework.api.ContainerChangedRule";
    public static final String BLOCK_ENTITY_TICK_CONTRACT =
            "io.github.kouhe3.effectframework.api.BlockEntityTickRule";
    public static final String ENTITY_TICK_CONTRACT =
            "io.github.kouhe3.effectframework.api.EntityTickRule";
    public static final String ENTITY_DAMAGED_CONTRACT =
            "io.github.kouhe3.effectframework.api.EntityDamagedRule";
    public static final String ENTITY_DEATH_CONTRACT =
            "io.github.kouhe3.effectframework.api.EntityDeathRule";
    public static final String ENTITY_SPAWN_CONTRACT =
            "io.github.kouhe3.effectframework.api.EntitySpawnRule";

    private static final Map<String, String> SLOT_INTERFACES = Map.ofEntries(
            Map.entry(Slots.BLOCK_RANDOM_TICK, BLOCK_RANDOM_TICK_CONTRACT),
            Map.entry(Slots.BLOCK_SCHEDULED_TICK, BLOCK_SCHEDULED_TICK_CONTRACT),
            Map.entry(Slots.BLOCK_NEIGHBOR_CHANGED, BLOCK_NEIGHBOR_CHANGED_CONTRACT),
            Map.entry(Slots.BLOCK_PLACED, BLOCK_PLACED_CONTRACT),
            Map.entry(Slots.BLOCK_REMOVED, BLOCK_REMOVED_CONTRACT),
            Map.entry(Slots.BLOCK_USE, BLOCK_USE_CONTRACT),
            Map.entry(Slots.BLOCK_USE_ITEM, BLOCK_USE_ITEM_CONTRACT),
            Map.entry(Slots.BLOCK_BREAK, BLOCK_BREAK_CONTRACT),
            Map.entry(Slots.CONTAINER_CHANGED, CONTAINER_CHANGED_CONTRACT),
            Map.entry(Slots.BLOCK_ENTITY_TICK, BLOCK_ENTITY_TICK_CONTRACT),
            Map.entry(Slots.ENTITY_TICK, ENTITY_TICK_CONTRACT),
            Map.entry(Slots.ENTITY_DAMAGED, ENTITY_DAMAGED_CONTRACT),
            Map.entry(Slots.ENTITY_DEATH, ENTITY_DEATH_CONTRACT),
            Map.entry(Slots.ENTITY_SPAWN, ENTITY_SPAWN_CONTRACT)
    );

    private SlotCatalog() {
    }

    public static Map<String, String> slotInterfaces() {
        return SLOT_INTERFACES;
    }
}
