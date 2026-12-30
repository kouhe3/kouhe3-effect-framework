package io.github.kouhe3.effectframework.meta;

import module java.base;

/// Canonicalization of scoped and versioned contract references.
public final class ContractKeys {
    private static final Pattern BARE = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern QUALIFIED = Pattern.compile(
            "(?:([a-z0-9_.-]+)/)?([a-z0-9_.-]+:[a-z0-9_./-]+)(?:@([1-9][0-9]*))?");
    public static final String DEFAULT_SCOPE = "global";
    public static final int DEFAULT_VERSION = 1;

    private ContractKeys() {
    }

    public static String canonical(String raw) {
        return canonical(raw, DEFAULT_SCOPE, DEFAULT_VERSION);
    }

    public static String canonical(String raw, String defaultScope, int defaultVersion) {
        if (raw == null) {
            throw new IllegalArgumentException("contract key must not be null");
        }
        if (BARE.matcher(raw).matches()) {
            requireScope(defaultScope);
            requireVersion(defaultVersion);
            return defaultScope + "/" + raw + "@" + defaultVersion;
        }
        Matcher matcher = QUALIFIED.matcher(raw);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("invalid contract key: " + raw);
        }
        String scope = matcher.group(1) != null ? matcher.group(1) : defaultScope;
        String name = matcher.group(2);
        int version = matcher.group(3) != null ? Integer.parseInt(matcher.group(3)) : defaultVersion;
        requireScope(scope);
        requireVersion(version);
        return scope + "/" + name + "@" + version;
    }

    public static boolean isValid(String raw) {
        try {
            canonical(raw);
            return true;
        } catch (RuntimeException _) {
            return false;
        }
    }

    public static void requireScope(String scope) {
        if (scope == null || scope.isBlank() || !scope.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("invalid contract scope: " + scope);
        }
    }

    public static void requireVersion(int version) {
        if (version < 1) {
            throw new IllegalArgumentException("contract version must be >= 1: " + version);
        }
    }
}
