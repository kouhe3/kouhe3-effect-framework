package io.github.kouhe3.effectframework.api;

import module java.base;

/// Slot-specific event details carried by [BlockTickContext]. Tick slots use [none()].
public record BlockEvent(
        ItemSnapshot item,
        String actorId,
        String hand,
        String hitFace,
        int slotIndex,
        ItemSnapshot beforeItem,
        ItemSnapshot afterItem
) {
    private static final BlockEvent NONE = new BlockEvent(
            ItemSnapshot.empty(), "", "", "", -1, ItemSnapshot.empty(), ItemSnapshot.empty());

    public BlockEvent {
        item = Objects.requireNonNull(item, "item");
        actorId = Objects.requireNonNullElse(actorId, "");
        hand = Objects.requireNonNullElse(hand, "");
        hitFace = Objects.requireNonNullElse(hitFace, "");
        beforeItem = Objects.requireNonNull(beforeItem, "beforeItem");
        afterItem = Objects.requireNonNull(afterItem, "afterItem");
        if (slotIndex < -1) {
            throw new IllegalArgumentException("slotIndex must be -1 or non-negative: " + slotIndex);
        }
    }

    public static BlockEvent none() {
        return NONE;
    }

    public static BlockEvent use(ItemSnapshot item, String actorId, String hand, String hitFace) {
        return new BlockEvent(item, actorId, hand, hitFace, -1, ItemSnapshot.empty(), ItemSnapshot.empty());
    }

    public static BlockEvent container(int slotIndex, ItemSnapshot beforeItem, ItemSnapshot afterItem) {
        return container(slotIndex, beforeItem, afterItem, "");
    }

    public static BlockEvent container(
            int slotIndex,
            ItemSnapshot beforeItem,
            ItemSnapshot afterItem,
            String actorId
    ) {
        if (slotIndex < 0) {
            throw new IllegalArgumentException("slotIndex must be non-negative");
        }
        return new BlockEvent(ItemSnapshot.empty(), actorId, "", "", slotIndex, beforeItem, afterItem);
    }

    public static BlockEvent breakBlock(ItemSnapshot tool, String actorId) {
        return new BlockEvent(tool, actorId, "", "", -1, ItemSnapshot.empty(), ItemSnapshot.empty());
    }

    public static BlockEvent blockEntityTick() {
        return NONE;
    }
}
