package io.github.kouhe3.effectframework.api;

import module java.base;

/// Snapshot of a stack relevant to an interaction or container change.
public record ItemSnapshot(String itemId, int count, Set<String> tags, Map<String, String> components) {
    private static final Pattern PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final ItemSnapshot EMPTY = new ItemSnapshot("", 0, Set.of(), Map.of());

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
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        components = components == null ? Map.of() : Map.copyOf(components);
        if (count == 0 && (!tags.isEmpty() || !components.isEmpty())) {
            throw new IllegalArgumentException("empty item snapshot must not carry tags or components");
        }
        for (String tag : tags) {
            if (tag == null || !PATTERN.matcher(tag).matches()) {
                throw new IllegalArgumentException("invalid item tag id: " + tag);
            }
        }
        for (Map.Entry<String, String> entry : components.entrySet()) {
            if (entry.getKey() == null || !PATTERN.matcher(entry.getKey()).matches()) {
                throw new IllegalArgumentException("invalid item component id: " + entry.getKey());
            }
            Objects.requireNonNull(entry.getValue(), "component value");
        }
    }

    public ItemSnapshot(String itemId, int count) {
        this(itemId, count, Set.of(), Map.of());
    }

    public static ItemSnapshot empty() {
        return EMPTY;
    }

    public static ItemSnapshot of(String itemId, int count) {
        return count == 0 ? EMPTY : new ItemSnapshot(itemId, count);
    }

    public static ItemSnapshot of(String itemId, int count, Set<String> tags, Map<String, String> components) {
        return count == 0 ? EMPTY : new ItemSnapshot(itemId, count, tags, components);
    }

    public boolean isEmpty() {
        return count == 0;
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    public String component(String componentId) {
        return components.get(componentId);
    }
}
