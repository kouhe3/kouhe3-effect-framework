package io.github.kouhe3.effectframework.example.rch;

import io.github.kouhe3.effectframework.api.ConfigSnapshot;
import module java.base;

/// Parsed view of the RightClickHarvest settings supplied by [ConfigSnapshot].
record RCHConfig(
        boolean requireHoe,
        boolean harvestInRadius,
        HungerLevel hungerLevel,
        ExperienceType experienceType
) {
    static final String KEY_PREFIX = "rightclickharvest.";
    static final String KEY_REQUIRE_HOE = KEY_PREFIX + "requireHoe";
    static final String KEY_HARVEST_IN_RADIUS = KEY_PREFIX + "harvestInRadius";
    static final String KEY_HUNGER_LEVEL = KEY_PREFIX + "hungerLevel";
    static final String KEY_EXPERIENCE_TYPE = KEY_PREFIX + "experienceType";
    static final RCHConfig DEFAULT =
            new RCHConfig(false, true, HungerLevel.NONE, ExperienceType.NONE);

    static RCHConfig from(ConfigSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        return new RCHConfig(
                snapshot.getBoolean(KEY_REQUIRE_HOE, DEFAULT.requireHoe),
                snapshot.getBoolean(KEY_HARVEST_IN_RADIUS, DEFAULT.harvestInRadius),
                parseEnum(snapshot, KEY_HUNGER_LEVEL, HungerLevel.class, DEFAULT.hungerLevel),
                parseEnum(snapshot, KEY_EXPERIENCE_TYPE, ExperienceType.class, DEFAULT.experienceType)
        );
    }

    private static <E extends Enum<E>> E parseEnum(
            ConfigSnapshot snapshot,
            String key,
            Class<E> type,
            E fallback
    ) {
        String raw = snapshot.get(key, fallback.name());
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("invalid config value " + key + "=" + raw, error);
        }
    }

    enum HungerLevel {
        NONE(0.0f),
        LOW(0.5f),
        NORMAL(1.0f),
        HIGH(2.0f);

        private final float modifier;

        HungerLevel(float modifier) {
            this.modifier = modifier;
        }

        float modifier() {
            return modifier;
        }
    }

    enum ExperienceType {
        NONE,
        COST,
        REWARD
    }
}
