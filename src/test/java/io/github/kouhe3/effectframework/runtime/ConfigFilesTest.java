package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.ConfigSnapshot;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigFilesTest {
    @Test
    void missingFileLoadsEmptySnapshot(@TempDir Path tempDir) throws IOException {
        ConfigSnapshot config = ConfigFiles.loadProperties(tempDir.resolve("missing.properties"));
        assertTrue(config.values().isEmpty());
        assertEquals(ConfigSnapshot.EMPTY, config);
    }

    @Test
    void loadsUtf8PropertiesAsImmutableSnapshot(@TempDir Path tempDir) throws IOException {
        Path path = tempDir.resolve("framework.properties");
        Files.writeString(path, """
                rightclickharvest.requireHoe=true
                rightclickharvest.hungerLevel=NORMAL
                rightclickharvest.note=\u6536\u83b7
                """, StandardCharsets.UTF_8);
        ConfigSnapshot config = ConfigFiles.loadProperties(path);
        assertEquals("true", config.get("rightclickharvest.requireHoe", ""));
        assertEquals("NORMAL", config.get("rightclickharvest.hungerLevel", ""));
        assertEquals("\u6536\u83b7", config.get("rightclickharvest.note", ""));
    }
}
