package io.github.kouhe3.effectframework.meta;

import io.github.kouhe3.effectframework.api.SlotMode;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProviderDescriptorTest {
    @Test
    void roundTripsJsonLine() {
        ProviderDescriptor original = new ProviderDescriptor(
                "kouhe3_effect_framework:world/block_random_tick",
                "minecraft:grass_block",
                SlotMode.FOLD,
                "testmod.GrassRule"
        );
        String line = original.toJsonLine();
        assertEquals(original, ProviderDescriptor.parseJsonLine(line));
    }

    @Test
    void escapesSpecialCharacters() {
        ProviderDescriptor original = new ProviderDescriptor("slot", "target", SlotMode.EXCLUSIVE, "weird\"name\n\\x");
        assertEquals(original, ProviderDescriptor.parseJsonLine(original.toJsonLine()));
    }

    @Test
    void roundTripsContractsAndOrder() {
        ProviderDescriptor original = new ProviderDescriptor(
                "slot", "target", SlotMode.CHAIN, "mod.Rule",
                List.of("ex:needed_a", "ex:needed_b"),
                List.of("ex:offered"),
                List.of("ex:forbidden"),
                42
        );
        assertEquals(original, ProviderDescriptor.parseJsonLine(original.toJsonLine()));
    }

    @Test
    void roundTripsScopeAndVersion() {
        ProviderDescriptor original = new ProviderDescriptor(
                "slot", "target", SlotMode.FOLD, "mod.Rule",
                List.of("world/ex:needed@2"),
                List.of("world/ex:offered@2"),
                List.of("world/ex:forbidden@2"),
                ProviderDescriptor.UNSPECIFIED_ORDER,
                "world",
                2
        );
        ProviderDescriptor decoded = ProviderDescriptor.parseJsonLine(original.toJsonLine());
        assertEquals(original, decoded);
        assertEquals("world", decoded.scope());
        assertEquals(2, decoded.version());
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"FOLD\",\"class\":\"c\",\"scope\":\"Bad Scope\"}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"FOLD\",\"class\":\"c\",\"version\":0}"));
    }

    @Test
    void rejectsMalformedLines() {
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine("{}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"NOPE\",\"class\":\"c\"}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"FOLD\",\"class\":\"c\",\"extra\":\"x\"}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"FOLD\",\"class\":123}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"CHAIN\",\"class\":\"c\",\"order\":\"nope\"}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"FOLD\",\"class\":\"c\",\"needs\":\"a:b,,c:d\"}"));
        assertThrows(IllegalArgumentException.class, () -> ProviderDescriptor.parseJsonLine(
                "{\"slot\":\"s\",\"target\":\"t\",\"mode\":\"FOLD\",\"class\":\"c\"} trailing"));
    }
}
