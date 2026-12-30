package io.github.kouhe3.effectframework.api;

import module java.base;

public record BlockSnapshot(
        BlockKey block,
        Map<String, String> properties,
        Map<String, List<String>> propertyOptions,
        Set<String> tags,
        Set<String> classes
) {
    public BlockSnapshot {
        Objects.requireNonNull(block, "block");
        properties = properties == null ? Map.of() : Map.copyOf(properties);
        Map<String, List<String>> copiedOptions = new LinkedHashMap<>();
        if (propertyOptions != null) {
            for (Map.Entry<String, List<String>> entry : propertyOptions.entrySet()) {
                copiedOptions.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
        }
        propertyOptions = Map.copyOf(copiedOptions);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        classes = classes == null ? Set.of() : Set.copyOf(classes);
    }

    public BlockSnapshot(BlockKey block, Map<String, String> properties) {
        this(block, properties, Map.of(), Set.of(), Set.of());
    }

    public BlockSnapshot(BlockKey block, Map<String, String> properties, Map<String, List<String>> propertyOptions) {
        this(block, properties, propertyOptions, Set.of(), Set.of());
    }

    public static BlockSnapshot of(BlockKey block) {
        return new BlockSnapshot(block, Map.of());
    }

    public boolean is(BlockKey other) {
        return block.equals(other);
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    public boolean isClass(String className) {
        return classes.contains(className);
    }
}
