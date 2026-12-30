package io.github.kouhe3.effectframework.api;

import module java.base;

/// Immutable key/value configuration supplied by the host/bridge to rules.
/// Rules read this snapshot and never load configuration files themselves.
public record ConfigSnapshot(Map<String, String> values) {
    public static final ConfigSnapshot EMPTY = new ConfigSnapshot(Map.of());

    public ConfigSnapshot {
        Objects.requireNonNull(values, "values");
        Map<String, String> copy = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = Objects.requireNonNull(entry.getKey(), "config key");
            if (key.isBlank()) {
                throw new IllegalArgumentException("config key must not be blank");
            }
            copy.put(key, Objects.requireNonNull(entry.getValue(), "config value for " + key));
        }
        values = Collections.unmodifiableMap(copy);
    }

    public static ConfigSnapshot of(Map<String, String> values) {
        return values == null || values.isEmpty() ? EMPTY : new ConfigSnapshot(values);
    }

    public String get(String key, String fallback) {
        Objects.requireNonNull(key, "key");
        return values.getOrDefault(key, fallback);
    }

    public boolean getBoolean(String key, boolean fallback) {
        String value = get(key, null);
        if (value == null) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        return fallback;
    }

    public int getInt(String key, int fallback) {
        String value = get(key, null);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
