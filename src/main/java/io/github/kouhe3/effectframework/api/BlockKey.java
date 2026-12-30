package io.github.kouhe3.effectframework.api;

import java.util.Objects;
import java.util.regex.Pattern;

public record BlockKey(String id) {
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public BlockKey {
        Objects.requireNonNull(id, "id");
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("invalid block id: " + id);
        }
    }

    public static BlockKey of(String id) {
        return new BlockKey(id);
    }

    @Override
    public String toString() {
        return id;
    }
}
