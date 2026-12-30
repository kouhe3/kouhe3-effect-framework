package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.ConfigSnapshot;
import module java.base;

/// Host-side loader for the framework's UTF-8 properties config snapshot.
public final class ConfigFiles {
    private ConfigFiles() {
    }

    public static ConfigSnapshot loadProperties(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        if (!Files.isRegularFile(path)) {
            return ConfigSnapshot.EMPTY;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        Map<String, String> values = new LinkedHashMap<>();
        for (String key : properties.stringPropertyNames()) {
            values.put(key, properties.getProperty(key));
        }
        return ConfigSnapshot.of(values);
    }
}
