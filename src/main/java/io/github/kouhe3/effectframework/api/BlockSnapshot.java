package io.github.kouhe3.effectframework.api;

import java.util.Map;
import java.util.Objects;

public record BlockSnapshot(BlockKey block, Map<String, String> properties) {
    public BlockSnapshot {
        Objects.requireNonNull(block, "block");
        properties = properties == null ? Map.of() : Map.copyOf(properties);
    }

    public static BlockSnapshot of(BlockKey block) {
        return new BlockSnapshot(block, Map.of());
    }

    public boolean is(BlockKey other) {
        return block.equals(other);
    }
}
