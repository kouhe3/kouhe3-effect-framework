package io.github.kouhe3.effectframework.api;

/// Immutable player metadata needed by pure rules for permission/resource gates.
public record PlayerSnapshot(boolean infiniteMaterials, int foodLevel, int experienceLevel) {
    public static final PlayerSnapshot NONE = new PlayerSnapshot(false, 20, 0);

    public PlayerSnapshot {
        if (foodLevel < 0) {
            throw new IllegalArgumentException("foodLevel must not be negative: " + foodLevel);
        }
        if (experienceLevel < 0) {
            throw new IllegalArgumentException(
                    "experienceLevel must not be negative: " + experienceLevel);
        }
    }
}
