package io.github.kouhe3.effectframework.meta;

import io.github.kouhe3.effectframework.api.ContentType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContentDescriptorTest {
    @Test
    void roundTripsJsonLine() {
        ContentDescriptor descriptor = new ContentDescriptor(ContentType.BLOCK, "example:test_block", "example.TestBlock");
        assertEquals(descriptor, ContentDescriptor.parseJsonLine(descriptor.toJsonLine()));
    }

    @Test
    void rejectsMalformedContentMetadata() {
        assertThrows(IllegalArgumentException.class, () -> ContentDescriptor.parseJsonLine(
                "{\"type\":\"BLOCK\",\"id\":\"example:test\",\"class\":\"c\",\"extra\":\"x\"}"));
        assertThrows(IllegalArgumentException.class, () -> ContentDescriptor.parseJsonLine(
                "{\"type\":\"SOUND\",\"id\":\"example:test\",\"class\":\"c\"}"));
        assertThrows(IllegalArgumentException.class, () -> ContentDescriptor.parseJsonLine(
                "{\"type\":\"BLOCK\",\"id\":\"example:test\"}"));
        assertThrows(IllegalArgumentException.class, () -> new ContentDescriptor(ContentType.ITEM, " ", "c"));
        assertThrows(IllegalArgumentException.class, () -> new ContentDescriptor(ContentType.BLOCK, "example:bad", "c",
                16, 1.0f, 0.0f, false, false, List.of(), List.of(), "", List.of(), false));
        assertThrows(IllegalArgumentException.class, () -> new ContentDescriptor(ContentType.BLOCK, "example:bad", "c",
                0, -1.0f, 0.0f, false, false, List.of(), List.of(), "", List.of(), false));
        assertThrows(IllegalArgumentException.class, () -> ContentDescriptor.parseJsonLine(
                "{\"type\":\"BLOCK\",\"id\":\"example:test\",\"class\":\"c\",\"lightLevel\":\"x\"}"));
        assertThrows(IllegalArgumentException.class, () -> new ContentDescriptor(ContentType.ITEM, "example:bad", "c",
                0, 1.0f, 0.0f, false, false, List.of(), List.of(), "", List.of(), false, 100, false));
    }

    @Test
    void roundTripsAllOptionalFields() {
        ContentDescriptor original = new ContentDescriptor(
                ContentType.BLOCK,
                "example:test_block",
                "example.TestBlock",
                7,
                2.5f,
                4.0f,
                true,
                true,
                List.of("example:block_tag"),
                List.of("example:item_tag"),
                "example:test_recipe",
                List.of("minecraft:dirt", "#minecraft:planks"),
                true,
                16,
                true
        );
        assertEquals(original, ContentDescriptor.parseJsonLine(original.toJsonLine()));
    }
}
