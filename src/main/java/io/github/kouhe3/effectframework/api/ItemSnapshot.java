package io.github.kouhe3.effectframework.api;

import module java.base;

/// Snapshot of a stack relevant to an interaction or container change.
public record ItemSnapshot(String itemId, int count) {
    private static final Pattern PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final ItemSnapshot EMPTY = new ItemSnapshot("", 0);

    public ItemSnapshot {
        Objects.requireNonNull(itemId, "itemId");
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        if (count > 0 && !PATTERN.matcher(itemId).matches()) {
            throw new IllegalArgumentException("invalid item id: " + itemId);
        }
        if (count == 0 && !itemId.isEmpty()) {
            throw new IllegalArgumentException("empty item snapshot must have an empty id");
        }
    }

    public static ItemSnapshot empty() {
        return EMPTY;
    }

    public static ItemSnapshot of(String itemId, int count) {
        return count == 0 ? EMPTY : new ItemSnapshot(itemId, count);
    }

    public boolean isEmpty() {
        return count == 0;
    }
}
