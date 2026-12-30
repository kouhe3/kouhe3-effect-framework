package io.github.kouhe3.effectframework.meta;

import io.github.kouhe3.effectframework.api.SlotMode;
import module java.base;

public record ProviderDescriptor(
        String slot,
        String target,
        SlotMode mode,
        String className,
        List<String> needs,
        List<String> provides,
        List<String> forbids,
        int order,
        String scope,
        int version
) {
    public static final int UNSPECIFIED_ORDER = Integer.MIN_VALUE;

    public ProviderDescriptor(String slot, String target, SlotMode mode, String className) {
        this(slot, target, mode, className, List.of(), List.of(), List.of(), UNSPECIFIED_ORDER,
                ContractKeys.DEFAULT_SCOPE, ContractKeys.DEFAULT_VERSION);
    }

    public ProviderDescriptor(
            String slot,
            String target,
            SlotMode mode,
            String className,
            List<String> needs,
            List<String> provides,
            List<String> forbids,
            int order
    ) {
        this(slot, target, mode, className, needs, provides, forbids, order,
                ContractKeys.DEFAULT_SCOPE, ContractKeys.DEFAULT_VERSION);
    }

    public ProviderDescriptor {
        requireNonBlank(slot, "slot");
        requireNonBlank(target, "target");
        Objects.requireNonNull(mode, "mode");
        requireNonBlank(className, "className");
        needs = List.copyOf(Objects.requireNonNull(needs, "needs"));
        provides = List.copyOf(Objects.requireNonNull(provides, "provides"));
        forbids = List.copyOf(Objects.requireNonNull(forbids, "forbids"));
        if (scope == null || scope.isBlank() || !scope.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("invalid contract scope: " + scope);
        }
        if (version < 1) {
            throw new IllegalArgumentException("contract version must be >= 1: " + version);
        }
    }

    public String toJsonLine() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("slot", slot);
        values.put("target", target);
        values.put("mode", mode.name());
        values.put("class", className);
        putList(values, "needs", needs);
        putList(values, "provides", provides);
        putList(values, "forbids", forbids);
        if (order != UNSPECIFIED_ORDER) {
            values.put("order", Integer.toString(order));
        }
        if (!ContractKeys.DEFAULT_SCOPE.equals(scope)) {
            values.put("scope", scope);
        }
        if (version != ContractKeys.DEFAULT_VERSION) {
            values.put("version", Integer.toString(version));
        }
        return FlatJson.toJsonObject(values);
    }

    public static ProviderDescriptor parseJsonLine(String line) {
        Map<String, String> values = FlatJson.parseObject(line);
        String slot = values.get("slot");
        String target = values.get("target");
        String modeName = values.get("mode");
        String className = values.get("class");
        if (slot == null || target == null || modeName == null || className == null) {
            throw new IllegalArgumentException("provider metadata is missing a required field");
        }
        for (String key : values.keySet()) {
            if (!key.equals("slot") && !key.equals("target") && !key.equals("mode") && !key.equals("class")
                    && !key.equals("needs") && !key.equals("provides") && !key.equals("forbids")
                    && !key.equals("order") && !key.equals("scope") && !key.equals("version")) {
                throw new IllegalArgumentException("provider metadata has unexpected field: " + key);
            }
        }
        SlotMode mode;
        try {
            mode = SlotMode.valueOf(modeName);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown slot mode: " + modeName, e);
        }
        List<String> needs = parseList(values.get("needs"), "needs");
        List<String> provides = parseList(values.get("provides"), "provides");
        List<String> forbids = parseList(values.get("forbids"), "forbids");
        int order = UNSPECIFIED_ORDER;
        if (values.containsKey("order")) {
            try {
                order = Integer.parseInt(values.get("order"));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("invalid order: " + values.get("order"), e);
            }
        }
        String scope = values.getOrDefault("scope", ContractKeys.DEFAULT_SCOPE);
        int version = ContractKeys.DEFAULT_VERSION;
        if (values.containsKey("version")) {
            try {
                version = Integer.parseInt(values.get("version"));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("invalid version: " + values.get("version"), e);
            }
        }
        return new ProviderDescriptor(slot, target, mode, className, needs, provides, forbids, order, scope, version);
    }

    private static void putList(Map<String, String> values, String key, List<String> entries) {
        if (!entries.isEmpty()) {
            values.put(key, String.join(",", entries));
        }
    }

    private static List<String> parseList(String raw, String field) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        String[] parts = raw.split(",", -1);
        java.util.ArrayList<String> result = new java.util.ArrayList<>(parts.length);
        for (String part : parts) {
            if (part.isEmpty()) {
                throw new IllegalArgumentException("empty entry in " + field);
            }
            result.add(part);
        }
        return List.copyOf(result);
    }

    private static void requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
