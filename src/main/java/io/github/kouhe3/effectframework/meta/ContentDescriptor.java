package io.github.kouhe3.effectframework.meta;

import io.github.kouhe3.effectframework.api.ContentType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record ContentDescriptor(
        ContentType type,
        String id,
        String className,
        int lightLevel,
        float destroyTime,
        float explosionResistance,
        boolean requiresCorrectToolForDrops,
        boolean registerBlockItem,
        List<String> blockTags,
        List<String> itemTags,
        String recipe,
        List<String> recipeIngredients,
        boolean autoLootTable,
        int maxStackSize,
        boolean fireResistant
) {
    public ContentDescriptor(ContentType type, String id, String className) {
        this(type, id, className, 0, 1.0f, 0.0f, false, false,
                List.of(), List.of(), "", List.of(), false, 64, false);
    }

    public ContentDescriptor(
            ContentType type,
            String id,
            String className,
            int lightLevel,
            float destroyTime,
            float explosionResistance,
            boolean requiresCorrectToolForDrops,
            boolean registerBlockItem,
            List<String> blockTags,
            List<String> itemTags,
            String recipe,
            List<String> recipeIngredients,
            boolean autoLootTable
    ) {
        this(type, id, className, lightLevel, destroyTime, explosionResistance,
                requiresCorrectToolForDrops, registerBlockItem, blockTags, itemTags,
                recipe, recipeIngredients, autoLootTable, 64, false);
    }

    public ContentDescriptor {
        Objects.requireNonNull(type, "type");
        requireNonBlank(id, "id");
        requireNonBlank(className, "className");
        if (lightLevel < 0 || lightLevel > 15) {
            throw new IllegalArgumentException("lightLevel must be in 0..15: " + lightLevel);
        }
        if (!Float.isFinite(destroyTime) || destroyTime < 0.0f) {
            throw new IllegalArgumentException("destroyTime must be a finite non-negative value: " + destroyTime);
        }
        if (!Float.isFinite(explosionResistance) || explosionResistance < 0.0f) {
            throw new IllegalArgumentException("explosionResistance must be a finite non-negative value: " + explosionResistance);
        }
        blockTags = List.copyOf(Objects.requireNonNull(blockTags, "blockTags"));
        itemTags = List.copyOf(Objects.requireNonNull(itemTags, "itemTags"));
        recipeIngredients = List.copyOf(Objects.requireNonNull(recipeIngredients, "recipeIngredients"));
        recipe = Objects.requireNonNull(recipe, "recipe");
        if (maxStackSize < 1 || maxStackSize > 99) {
            throw new IllegalArgumentException("maxStackSize must be in 1..99: " + maxStackSize);
        }
    }

    public String toJsonLine() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("type", type.name());
        values.put("id", id);
        values.put("class", className);
        if (lightLevel != 0) {
            values.put("lightLevel", Integer.toString(lightLevel));
        }
        if (Float.compare(destroyTime, 1.0f) != 0) {
            values.put("destroyTime", Float.toString(destroyTime));
        }
        if (Float.compare(explosionResistance, 0.0f) != 0) {
            values.put("explosionResistance", Float.toString(explosionResistance));
        }
        if (requiresCorrectToolForDrops) {
            values.put("requiresCorrectToolForDrops", "true");
        }
        if (registerBlockItem) {
            values.put("registerBlockItem", "true");
        }
        if (!blockTags.isEmpty()) {
            values.put("blockTags", String.join(",", blockTags));
        }
        if (!itemTags.isEmpty()) {
            values.put("itemTags", String.join(",", itemTags));
        }
        if (!recipe.isEmpty()) {
            values.put("recipe", recipe);
        }
        if (!recipeIngredients.isEmpty()) {
            values.put("recipeIngredients", String.join(",", recipeIngredients));
        }
        if (autoLootTable) {
            values.put("autoLootTable", "true");
        }
        if (maxStackSize != 64) {
            values.put("maxStackSize", Integer.toString(maxStackSize));
        }
        if (fireResistant) {
            values.put("fireResistant", "true");
        }
        return FlatJson.toJsonObject(values);
    }

    public static ContentDescriptor parseJsonLine(String line) {
        Map<String, String> values = FlatJson.parseObject(line);
        if (!values.containsKey("type") || !values.containsKey("id") || !values.containsKey("class")) {
            throw new IllegalArgumentException("content metadata must contain type, id, and class");
        }
        for (String key : values.keySet()) {
            if (!isKnownField(key)) {
                throw new IllegalArgumentException("content metadata has unexpected field: " + key);
            }
        }
        ContentType type;
        try {
            type = ContentType.valueOf(values.get("type"));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("unknown content type: " + values.get("type"), e);
        }
        return new ContentDescriptor(
                type,
                values.get("id"),
                values.get("class"),
                parseInt(values, "lightLevel", 0),
                parseFloat(values, "destroyTime", 1.0f),
                parseFloat(values, "explosionResistance", 0.0f),
                parseBoolean(values, "requiresCorrectToolForDrops", false),
                parseBoolean(values, "registerBlockItem", false),
                parseList(values, "blockTags"),
                parseList(values, "itemTags"),
                values.getOrDefault("recipe", ""),
                parseList(values, "recipeIngredients"),
                parseBoolean(values, "autoLootTable", false),
                parseInt(values, "maxStackSize", 64),
                parseBoolean(values, "fireResistant", false)
        );
    }

    private static boolean isKnownField(String key) {
        return switch (key) {
            case "type", "id", "class", "lightLevel", "destroyTime", "explosionResistance",
                    "requiresCorrectToolForDrops", "registerBlockItem", "blockTags", "itemTags",
                    "recipe", "recipeIngredients", "autoLootTable", "maxStackSize", "fireResistant" -> true;
            default -> false;
        };
    }

    private static int parseInt(Map<String, String> values, String key, int fallback) {
        String raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("invalid integer field " + key + ": " + raw, e);
        }
    }

    private static float parseFloat(Map<String, String> values, String key, float fallback) {
        String raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("invalid float field " + key + ": " + raw, e);
        }
    }

    private static boolean parseBoolean(Map<String, String> values, String key, boolean fallback) {
        String raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if (!raw.equals("true") && !raw.equals("false")) {
            throw new IllegalArgumentException("invalid boolean field " + key + ": " + raw);
        }
        return Boolean.parseBoolean(raw);
    }

    private static List<String> parseList(Map<String, String> values, String key) {
        String raw = values.get(key);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        String[] parts = raw.split(",", -1);
        java.util.ArrayList<String> result = new java.util.ArrayList<>(parts.length);
        for (String part : parts) {
            if (part.isBlank()) {
                throw new IllegalArgumentException("empty entry in " + key);
            }
            result.add(part);
        }
        return List.copyOf(result);
    }

    private static void requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
