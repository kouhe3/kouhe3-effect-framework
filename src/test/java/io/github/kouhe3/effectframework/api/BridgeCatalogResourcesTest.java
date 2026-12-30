package io.github.kouhe3.effectframework.api;

import io.github.kouhe3.effectframework.fabric.audit.MiniJson;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BridgeCatalogResourcesTest {
    @Test
    void slotsJsonMatchesSlotCatalog() throws IOException {
        Map<?, ?> root = readJson("META-INF/bridge/slots.json");
        List<?> slots = (List<?>) root.get("slots");
        assertNotNull(slots);
        assertEquals(SlotCatalog.slotInterfaces().size(), slots.size());
        for (Object entry : slots) {
            Map<?, ?> slot = (Map<?, ?>) entry;
            String id = (String) slot.get("id");
            String contract = (String) slot.get("interface");
            assertEquals(SlotCatalog.slotInterfaces().get(id), contract, "slot interface mismatch for " + id);
            assertTrue(((List<?>) slot.get("modes")).containsAll(List.of("FOLD", "EXCLUSIVE", "CHAIN")));
            assertTrue(((List<?>) slot.get("effects")).containsAll(List.of("SetBlock", "ScheduleTick", "ClearState")));
        }
    }

    @Test
    void providerSchemaPropertiesMatchDescriptorFields() throws IOException {
        Map<?, ?> schema = readJson("META-INF/bridge/provider.schema.json");
        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        Set<String> schemaFields = new HashSet<>();
        for (Object key : properties.keySet()) {
            schemaFields.add((String) key);
        }
        ProviderDescriptor descriptor = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.CHAIN,
                "example.Rule",
                List.of("example:needed"),
                List.of("example:provided"),
                List.of("example:forbidden"),
                1,
                "world",
                2
        );
        Map<?, ?> encoded = (Map<?, ?>) MiniJson.parse(descriptor.toJsonLine());
        assertEquals(schemaFields, encoded.keySet());
        assertTrue(properties.containsKey("order"));
    }

    @Test
    void contentSchemaPropertiesMatchDescriptorFields() throws IOException {
        Map<?, ?> schema = readJson("META-INF/bridge/content.schema.json");
        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        Set<String> schemaFields = new HashSet<>();
        for (Object key : properties.keySet()) {
            schemaFields.add((String) key);
        }
        ContentDescriptor descriptor = new ContentDescriptor(
                ContentType.BLOCK,
                "example:test_block",
                "example.TestBlock",
                7,
                2.0f,
                3.0f,
                true,
                true,
                List.of("example:blocks"),
                List.of("example:items"),
                "example:test_recipe",
                List.of("minecraft:dirt"),
                true,
                16,
                true
        );
        Map<?, ?> encoded = (Map<?, ?>) MiniJson.parse(descriptor.toJsonLine());
        assertEquals(schemaFields, encoded.keySet());
    }

    private static Map<?, ?> readJson(String resource) throws IOException {
        try (InputStream in = BridgeCatalogResourcesTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(in, "missing resource " + resource);
            return (Map<?, ?>) MiniJson.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
