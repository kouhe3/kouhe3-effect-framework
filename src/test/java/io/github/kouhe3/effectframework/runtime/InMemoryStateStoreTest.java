package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.api.StateCodec;
import io.github.kouhe3.effectframework.api.StateCodecs;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryStateStoreTest {
    private static final StateKey<Integer> COUNTER = StateKey.of("example:counter", StateCodecs.INT);

    @Test
    void storesValuesEncodedAndIsolatedByLocationAndScope() {
        InMemoryStateStore store = new InMemoryStateStore();
        BlockPos pos = new BlockPos(1, 2, 3);
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:a").isEmpty());

        store.apply("minecraft:overworld", pos, "provider:a", Map.of(COUNTER, 4));
        assertEquals(Map.of("example:counter", "4"), store.snapshot("minecraft:overworld", pos, "provider:a"));
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:b").isEmpty());
        assertTrue(store.snapshot("minecraft:overworld", pos.offset(1, 0, 0), "provider:a").isEmpty());
        assertTrue(store.snapshot("minecraft:the_nether", pos, "provider:a").isEmpty());

        store.apply("minecraft:overworld", pos, "provider:a", Map.of(COUNTER, 9));
        assertEquals(Map.of("example:counter", "9"), store.snapshot("minecraft:overworld", pos, "provider:a"));
        store.clearKey("minecraft:overworld", pos, "provider:a", "example:counter");
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:a").isEmpty());
        store.apply("minecraft:overworld", pos, "provider:a", Map.of(COUNTER, 11));
        store.apply("minecraft:overworld", pos, "provider:b", Map.of(COUNTER, 12));
        store.apply("minecraft:overworld", pos.offset(1, 0, 0), "provider:a", Map.of(COUNTER, 13));
        store.clearPosition("minecraft:overworld", pos);
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:a").isEmpty());
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:b").isEmpty());
        assertEquals(1, store.snapshot("minecraft:overworld", pos.offset(1, 0, 0), "provider:a").size());
        store.clearAll();
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:a").isEmpty());
    }

    @Test
    void failedEncodingDoesNotPartiallyWrite() {
        InMemoryStateStore store = new InMemoryStateStore();
        BlockPos pos = new BlockPos(0, 0, 0);
        StateCodec<Integer> failing = new StateCodec<>() {
            @Override
            public String encode(Integer value) {
                throw new IllegalArgumentException("boom");
            }

            @Override
            public Integer decode(String encoded) {
                return 0;
            }
        };
        StateKey<Integer> badKey = StateKey.of("example:bad", failing);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> store.apply("minecraft:overworld", pos, "provider:a", Map.of(COUNTER, 1, badKey, 2)));
        assertTrue(error.getMessage().contains("BRIDGE-E071"));
        assertTrue(store.snapshot("minecraft:overworld", pos, "provider:a").isEmpty());
    }

    @Test
    void entityStateIsIsolatedByEntityIdScopeAndDimension() {
        InMemoryStateStore store = new InMemoryStateStore();
        store.applyEntity("minecraft:overworld", "uuid-a", "provider:pig", Map.of(COUNTER, 1));
        store.applyEntity("minecraft:overworld", "uuid-b", "provider:pig", Map.of(COUNTER, 2));
        store.applyEntity("minecraft:overworld", "uuid-a", "provider:other", Map.of(COUNTER, 3));
        assertEquals(Map.of("example:counter", "1"),
                store.snapshotEntity("minecraft:overworld", "uuid-a", "provider:pig"));
        assertEquals(Map.of("example:counter", "2"),
                store.snapshotEntity("minecraft:overworld", "uuid-b", "provider:pig"));
        assertEquals(Map.of("example:counter", "3"),
                store.snapshotEntity("minecraft:overworld", "uuid-a", "provider:other"));
        assertTrue(store.snapshotEntity("minecraft:the_nether", "uuid-a", "provider:pig").isEmpty());
        store.clearEntityKey("minecraft:overworld", "uuid-a", "provider:pig", COUNTER.id());
        assertTrue(store.snapshotEntity("minecraft:overworld", "uuid-a", "provider:pig").isEmpty());
        store.clearEntity("minecraft:overworld", "uuid-a");
        assertTrue(store.snapshotEntity("minecraft:overworld", "uuid-a", "provider:other").isEmpty());
        assertEquals(Map.of("example:counter", "2"),
                store.snapshotEntity("minecraft:overworld", "uuid-b", "provider:pig"));
    }

    @Test
    void clearChunkAndDimensionManageLifecycle() {
        InMemoryStateStore store = new InMemoryStateStore();
        store.apply("overworld", new BlockPos(1, 10, 1), "s", Map.of(COUNTER, 1));
        store.apply("overworld", new BlockPos(17, 10, 33), "s", Map.of(COUNTER, 2));
        store.apply("overworld", new BlockPos(17, 20, 33), "other", Map.of(COUNTER, 3));
        store.apply("nether", new BlockPos(17, 10, 33), "s", Map.of(COUNTER, 4));
        store.applyEntity("overworld", "uuid", "s", Map.of(COUNTER, 5));
        store.clearChunk("overworld", 1, 2);
        assertTrue(store.snapshot("overworld", new BlockPos(17, 10, 33), "s").isEmpty());
        assertTrue(store.snapshot("overworld", new BlockPos(17, 20, 33), "other").isEmpty());
        assertEquals(1, store.snapshot("overworld", new BlockPos(1, 10, 1), "s").size());
        assertEquals(1, store.snapshot("nether", new BlockPos(17, 10, 33), "s").size());
        assertEquals(1, store.snapshotEntity("overworld", "uuid", "s").size());
        store.clearDimension("overworld");
        assertTrue(store.snapshot("overworld", new BlockPos(1, 10, 1), "s").isEmpty());
        assertTrue(store.snapshotEntity("overworld", "uuid", "s").isEmpty());
        assertEquals(1, store.snapshot("nether", new BlockPos(17, 10, 33), "s").size());
    }

    @Test
    void capacityEvictsOldestAndOversizedValuesAreRejected() {
        InMemoryStateStore bounded = new InMemoryStateStore(2);
        BlockPos p0 = new BlockPos(0, 0, 0);
        BlockPos p1 = new BlockPos(1, 0, 0);
        BlockPos p2 = new BlockPos(2, 0, 0);
        bounded.apply("d", p0, "s", Map.of(COUNTER, 1));
        bounded.apply("d", p1, "s", Map.of(COUNTER, 2));
        bounded.apply("d", p2, "s", Map.of(COUNTER, 3));
        assertEquals(2, bounded.locationCount());
        assertTrue(bounded.snapshot("d", p0, "s").isEmpty());
        assertTrue(bounded.snapshot("d", p1, "s").isEmpty() == false);
        assertTrue(bounded.snapshot("d", p2, "s").isEmpty() == false);

        String huge = "x".repeat(StateStore.MAX_VALUE_LENGTH + 1);
        StateKey<String> stringKey = StateKey.of("example:huge", StateCodecs.STRING);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> bounded.apply("d", p0, "s", Map.of(stringKey, huge)));
        assertTrue(error.getMessage().contains("BRIDGE-E072"));
    }

    @Test
    void concurrentReadsAndWritesAreSafe() throws Exception {
        InMemoryStateStore store = new InMemoryStateStore(64);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        try {
            for (int thread = 0; thread < 4; thread++) {
                int base = thread * 20;
                pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < 100; i++) {
                        BlockPos pos = new BlockPos(base + (i % 20), 0, 0);
                        store.apply("d", pos, "s", Map.of(COUNTER, i));
                        store.snapshot("d", pos, "s");
                    }
                    return null;
                });
            }
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
            assertTrue(store.locationCount() <= 64);
        } finally {
            pool.shutdownNow();
        }
    }
}
