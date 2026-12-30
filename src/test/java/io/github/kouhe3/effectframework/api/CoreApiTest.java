package io.github.kouhe3.effectframework.api;

import io.github.kouhe3.effectframework.fixtures.AllowedRule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreApiTest {
    @Test
    void blockKeyValidatesResourceIds() {
        assertEquals("minecraft:grass_block", BlockKey.of("minecraft:grass_block").id());
        assertThrows(IllegalArgumentException.class, () -> BlockKey.of("GrassBlock"));
        assertThrows(IllegalArgumentException.class, () -> BlockKey.of("minecraft:"));
        assertThrows(NullPointerException.class, () -> new BlockKey(null));
    }

    @Test
    void blockPosOffsetsWithoutMutation() {
        BlockPos origin = new BlockPos(1, 2, 3);
        assertEquals(new BlockPos(2, 3, 4), origin.offset(1, 1, 1));
        assertEquals(new BlockPos(1, 3, 3), origin.above());
        assertEquals(new BlockPos(1, 2, 3), origin);
    }

    @Test
    void blockSnapshotCopiesProperties() {
        Map<String, String> mutable = new HashMap<>();
        mutable.put("snowy", "false");
        BlockSnapshot snapshot = new BlockSnapshot(BlockKey.of("minecraft:grass_block"), mutable);
        mutable.put("snowy", "true");
        assertEquals("false", snapshot.properties().get("snowy"));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.properties().put("a", "b"));
        assertTrue(snapshot.is(BlockKey.of("minecraft:grass_block")));
    }

    @Test
    void effectsValidateArguments() {
        BlockPos pos = new BlockPos(0, 64, 0);
        assertThrows(IllegalArgumentException.class, () -> Effect.scheduleTick(pos, 0));
        assertThrows(NullPointerException.class, () -> Effect.setBlock(pos, null));
        assertThrows(IllegalArgumentException.class, () -> Effect.causeExhaustion(0.0f));
        assertThrows(IllegalArgumentException.class, () -> Effect.changeExperience(0));
        assertThrows(IllegalArgumentException.class, () -> Effect.awardExperience(0));
        assertThrows(IllegalArgumentException.class,
                () -> Effect.playSound("bad", "PLAYERS", 1.0f, 1.0f));
        assertThrows(IllegalArgumentException.class,
                () -> Effect.awardStat("bad", "minecraft:stone"));
        assertEquals(new Effect.SetBlock(pos, BlockKey.of("minecraft:dirt")),
                new Effect.SetBlock(pos, BlockKey.of("minecraft:dirt")));
    }

    @Test
    void ruleRandomIsDeterministicPerProvider() {
        TickInput input = new TickInput(12, 34, 56);
        BlockPos pos = new BlockPos(1, 2, 3);
        RuleRandom a = RuleRandom.forBlockTick(input, pos, "mod:a");
        RuleRandom b = RuleRandom.forBlockTick(input, pos, "mod:a");
        RuleRandom c = RuleRandom.forBlockTick(input, pos, "mod:b");
        assertEquals(a.nextInt(100), b.nextInt(100));
        assertEquals(a.nextFloat(), b.nextFloat());
        assertNotEquals(a.nextLong(), c.nextLong());
        RuleRandom bounds = new RuleRandom(1234);
        for (int i = 0; i < 1000; i++) {
            int value = bounds.nextInt(7);
            assertTrue(value >= 0 && value < 7);
            float f = bounds.nextFloat();
            assertTrue(f >= 0.0f && f < 1.0f);
        }
        assertThrows(IllegalArgumentException.class, () -> bounds.nextInt(0));
    }

    @Test
    void ruleReadsOnlySnapshotAndReturnsEffects() {
        BlockPos selfPos = new BlockPos(10, 64, 10);
        BlockSnapshot self = BlockSnapshot.of(BlockKey.of(BlockTargets.GRASS_BLOCK));
        Map<BlockPos, BlockSnapshot> world = new HashMap<>();
        world.put(selfPos, self);
        WorldSnapshot snapshot = pos -> world.getOrDefault(pos, BlockSnapshot.of(BlockKey.of("minecraft:air")));
        TickInput input = new TickInput(1, 2, 3);
        BlockTickContext context = new BlockTickContext(
                BlockKey.of(BlockTargets.GRASS_BLOCK),
                selfPos,
                self,
                snapshot,
                input,
                RuleRandom.forBlockTick(input, selfPos, "fixture"),
                StateViews.empty()
        );
        List<Effect> effects = new AllowedRule().apply(context).effects();
        assertEquals(List.of(Effect.setBlock(selfPos.offset(1, 0, 0), BlockKey.of("minecraft:dirt"))), effects);
        assertTrue(world.containsKey(selfPos));
        assertEquals(1, world.size());
    }

    @Test
    void effectsAreImmutableValueObjects() {
        List<Effect> effects = new ArrayList<>();
        effects.add(Effect.setBlock(new BlockPos(0, 0, 0), BlockKey.of("minecraft:dirt")));
        List<Effect> copy = List.copyOf(effects);
        effects.clear();
        assertEquals(1, copy.size());
    }

    @Test
    void configSnapshotCopiesValuesAndParsesPrimitives() {
        Map<String, String> mutable = new LinkedHashMap<>();
        mutable.put("rightclickharvest.requireHoe", "true");
        mutable.put("rightclickharvest.harvestInRadius", "false");
        mutable.put("rightclickharvest.cooldown", " 12 ");
        ConfigSnapshot config = ConfigSnapshot.of(mutable);
        mutable.put("rightclickharvest.requireHoe", "false");

        assertTrue(config.getBoolean("rightclickharvest.requireHoe", false));
        assertEquals(false, config.getBoolean("rightclickharvest.harvestInRadius", true));
        assertEquals(12, config.getInt("rightclickharvest.cooldown", 0));
        assertEquals("fallback", config.get("missing", "fallback"));
        assertEquals(7, config.getInt("missing.int", 7));
        assertEquals(false, config.getBoolean("missing.bool", false));
        assertEquals(true, config.getBoolean("missing.bool", true));
        assertThrows(UnsupportedOperationException.class,
                () -> config.values().put("new", "value"));
        assertThrows(IllegalArgumentException.class,
                () -> new ConfigSnapshot(Map.of(" ", "value")));
        assertEquals(ConfigSnapshot.EMPTY, ConfigSnapshot.of(Map.of()));
    }

    @Test
    void playerSnapshotValidatesResourceCounters() {
        assertEquals(false, PlayerSnapshot.NONE.infiniteMaterials());
        assertEquals(20, PlayerSnapshot.NONE.foodLevel());
        assertThrows(IllegalArgumentException.class, () -> new PlayerSnapshot(false, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new PlayerSnapshot(true, 20, -1));
    }
}
