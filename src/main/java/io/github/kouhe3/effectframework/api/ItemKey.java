package io.github.kouhe3.effectframework.api;

import module java.base;

/// A namespaced item identifier without registry access.
public record ItemKey(String id) {
    private static final Pattern PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public ItemKey {
        Objects.requireNonNull(id, "id");
        if (!PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("invalid item id: " + id);
        }
    }

    public static ItemKey of(String id) {
        return new ItemKey(id);
    }
}
