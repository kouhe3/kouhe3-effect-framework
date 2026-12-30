package io.github.kouhe3.effectframework.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateApiTest {
    @Test
    void stateKeyValidatesAndComparesById() {
        StateKey<Integer> first = StateKey.of("example:counter", StateCodecs.INT);
        StateKey<Integer> second = StateKey.of("example:counter", StateCodecs.INT);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertEquals("example:counter", first.id());
        assertThrows(IllegalArgumentException.class, () -> StateKey.of("counter", StateCodecs.INT));
        assertThrows(NullPointerException.class, () -> StateKey.of("example:counter", null));
    }

    @Test
    void builtInCodecsRoundTrip() {
        assertEquals("42", StateCodecs.INT.encode(42));
        assertEquals(42, StateCodecs.INT.decode("42"));
        assertEquals(Long.MAX_VALUE, StateCodecs.LONG.decode(StateCodecs.LONG.encode(Long.MAX_VALUE)));
        assertEquals(Boolean.TRUE, StateCodecs.BOOLEAN.decode("true"));
        assertThrows(IllegalArgumentException.class, () -> StateCodecs.BOOLEAN.decode("yes"));
        assertEquals("hello", StateCodecs.STRING.decode(StateCodecs.STRING.encode("hello")));
    }

    @Test
    void stateViewReadsEncodedValuesAndReportsBadData() {
        StateKey<Integer> counter = StateKey.of("example:counter", StateCodecs.INT);
        StateView view = StateViews.fromEncoded(Map.of("example:counter", "7"));
        assertEquals(Optional.of(7), view.get(counter));
        assertEquals(7, view.getOrDefault(counter, 0));
        assertEquals(3, view.getOrDefault(StateKey.of("example:missing", StateCodecs.INT), 3));
        assertTrue(StateViews.empty().get(counter).isEmpty());

        StateView corrupt = StateViews.fromEncoded(Map.of("example:counter", "not-a-number"));
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> corrupt.get(counter));
        assertTrue(error.getMessage().contains("BRIDGE-E070"));
    }

    @Test
    void ruleResultIsImmutableAndRejectsDuplicateStateWrites() {
        StateKey<Integer> counter = StateKey.of("example:counter", StateCodecs.INT);
        Effect effect = Effect.setBlock(new BlockPos(0, 0, 0), BlockKey.of("minecraft:stone"));
        RuleResult first = RuleResult.of(List.of(effect));
        RuleResult second = first.withState(counter, 1);
        assertTrue(first.stateWrites().isEmpty());
        assertEquals(Map.of(counter, 1), second.stateWrites());
        assertEquals(List.of(effect), second.effects());
        assertThrows(IllegalArgumentException.class, () -> second.withState(counter, 2));
        assertThrows(NullPointerException.class, () -> second.withState(counter, null));
        assertThrows(UnsupportedOperationException.class, () -> second.stateWrites().clear());
        assertThrows(UnsupportedOperationException.class, () -> second.effects().clear());
        assertThrows(NullPointerException.class, () -> RuleResult.of(null));
        assertThrows(NullPointerException.class, () -> RuleResult.of(java.util.Arrays.asList((Effect) null)));
    }
}
