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
        ItemSnapshot afterItem,
        boolean sneaking,
        PlayerSnapshot player
) {
    private static final BlockEvent NONE = new BlockEvent(
            ItemSnapshot.empty(), "", "", "", -1, ItemSnapshot.empty(), ItemSnapshot.empty(), false,
            PlayerSnapshot.NONE);

    public BlockEvent {
        item = Objects.requireNonNull(item, "item");
        actorId = Objects.requireNonNullElse(actorId, "");
        hand = Objects.requireNonNullElse(hand, "");
        hitFace = Objects.requireNonNullElse(hitFace, "");
        beforeItem = Objects.requireNonNull(beforeItem, "beforeItem");
        afterItem = Objects.requireNonNull(afterItem, "afterItem");
        player = player == null ? PlayerSnapshot.NONE : player;
        if (slotIndex < -1) {
            throw new IllegalArgumentException("slotIndex must be -1 or non-negative: " + slotIndex);
        }
    }

    public BlockEvent(
            ItemSnapshot item,
            String actorId,
            String hand,
            String hitFace,
            int slotIndex,
            ItemSnapshot beforeItem,
            ItemSnapshot afterItem,
            boolean sneaking
    ) {
        this(item, actorId, hand, hitFace, slotIndex, beforeItem, afterItem, sneaking, PlayerSnapshot.NONE);
    }

    public BlockEvent(
            ItemSnapshot item,
            String actorId,
            String hand,
            String hitFace,
            int slotIndex,
            ItemSnapshot beforeItem,
            ItemSnapshot afterItem
    ) {
        this(item, actorId, hand, hitFace, slotIndex, beforeItem, afterItem, false, PlayerSnapshot.NONE);
    }

    public static BlockEvent none() {
        return NONE;
    }

    public static BlockEvent use(ItemSnapshot item, String actorId, String hand, String hitFace) {
        return use(item, actorId, hand, hitFace, false);
    }

    public static BlockEvent use(
            ItemSnapshot item,
            String actorId,
            String hand,
            String hitFace,
            boolean sneaking
    ) {
        return use(item, actorId, hand, hitFace, sneaking, PlayerSnapshot.NONE);
    }

    public static BlockEvent use(
            ItemSnapshot item,
            String actorId,
            String hand,
            String hitFace,
            boolean sneaking,
            PlayerSnapshot player
    ) {
        return new BlockEvent(
                item, actorId, hand, hitFace, -1, ItemSnapshot.empty(), ItemSnapshot.empty(), sneaking, player);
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
        return new BlockEvent(ItemSnapshot.empty(), actorId, "", "", slotIndex, beforeItem, afterItem, false,
                PlayerSnapshot.NONE);
    }

    public static BlockEvent breakBlock(ItemSnapshot tool, String actorId) {
        return new BlockEvent(tool, actorId, "", "", -1, ItemSnapshot.empty(), ItemSnapshot.empty(), false,
                PlayerSnapshot.NONE);
    }

    public static BlockEvent blockEntityTick() {
        return NONE;
    }
}
