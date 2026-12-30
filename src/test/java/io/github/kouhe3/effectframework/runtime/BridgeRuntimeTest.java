package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.ConfigSnapshot;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.fixtures.AllowedRule;
import io.github.kouhe3.effectframework.fixtures.ForbiddenRule;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import module java.base;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BridgeRuntimeTest {
    @AfterEach
    void cleanup() {
        BridgeRuntime.clearForTests();
    }

    @Test
    void instantiatesAndReturnsRegisteredRules() {
        ProviderDescriptor descriptor = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, AllowedRule.class.getName());
        BridgeRuntime.setDescriptors(List.of(descriptor));
        List<BridgeRuntime.RegisteredRule> rules =
                BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK);
        assertEquals(1, rules.size());
        assertEquals(AllowedRule.class.getName(), rules.getFirst().providerId());
        assertTrue(rules.getFirst().rule() instanceof AllowedRule);
        assertTrue(BridgeRuntime.rulesForBlockRandomTick("minecraft:dirt").isEmpty());
    }

    @Test
    void rejectsDuplicateExclusiveAtRuntimeToo() {
        String name = AllowedRule.class.getName();
        BridgeRuntime.setDescriptors(List.of(
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.EXCLUSIVE, name),
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.EXCLUSIVE, name)
        ));
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK));
        assertTrue(error.getMessage().contains("BRIDGE-E040"));
    }

    @Test
    void chainProvidersAreOrderedByDeclaredOrder() {
        String name = AllowedRule.class.getName();
        BridgeRuntime.setDescriptors(List.of(
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.CHAIN, name,
                        List.of(), List.of(), List.of(), 20),
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.CHAIN, name,
                        List.of(), List.of(), List.of(), 10)
        ));
        List<BridgeRuntime.RegisteredRule> rules =
                BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK);
        assertEquals(2, rules.size());
        assertEquals(10, rules.get(0).descriptor().order());
        assertEquals(20, rules.get(1).descriptor().order());
    }

    @Test
    void rejectsMissingOrDuplicateChainOrderAtRuntime() {
        String name = AllowedRule.class.getName();
        BridgeRuntime.setDescriptors(List.of(
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.CHAIN, name)
        ));
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK));
        assertTrue(missing.getMessage().contains("BRIDGE-E043"));

        BridgeRuntime.setDescriptors(List.of(
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.CHAIN, name,
                        List.of(), List.of(), List.of(), 1),
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.CHAIN, name,
                        List.of(), List.of(), List.of(), 1)
        ));
        IllegalStateException duplicate = assertThrows(IllegalStateException.class,
                () -> BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK));
        assertTrue(duplicate.getMessage().contains("BRIDGE-E044"));
    }

    @Test
    void scopedDescriptorsOverrideGlobalOnlyInsideScope() {
        ProviderDescriptor globalDescriptor = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, AllowedRule.class.getName());
        ProviderDescriptor scopedDescriptor = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, "minecraft:dirt", SlotMode.FOLD, AllowedRule.class.getName());
        BridgeRuntime.setDescriptors(List.of(globalDescriptor));
        AtomicReference<List<ProviderDescriptor>> observed = new AtomicReference<>();
        AtomicReference<Integer> dirtRules = new AtomicReference<>();
        BridgeRuntime.runWithDescriptors(List.of(scopedDescriptor), () -> {
            observed.set(BridgeRuntime.descriptors());
            dirtRules.set(BridgeRuntime.rulesForBlockRandomTick("minecraft:dirt").size());
            BridgeRuntime.runWithDescriptors(List.of(globalDescriptor), () -> {
                assertEquals(List.of(globalDescriptor), BridgeRuntime.descriptors());
                assertEquals(1, BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK).size());
            });
        });
        assertEquals(List.of(scopedDescriptor), observed.get());
        assertEquals(1, dirtRules.get());
        assertTrue(BridgeRuntime.rulesForBlockRandomTick("minecraft:dirt").isEmpty());
        assertEquals(List.of(globalDescriptor), BridgeRuntime.descriptors());
    }

    @Test
    void scopedDescriptorsRestoreAfterException() {
        ProviderDescriptor globalDescriptor = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, AllowedRule.class.getName());
        ProviderDescriptor scopedDescriptor = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, "minecraft:dirt", SlotMode.FOLD, AllowedRule.class.getName());
        BridgeRuntime.setDescriptors(List.of(globalDescriptor));
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> BridgeRuntime.runWithDescriptors(List.of(scopedDescriptor), () -> {
                    throw new IllegalStateException("boom");
                }));
        assertEquals("boom", thrown.getMessage());
        assertEquals(List.of(globalDescriptor), BridgeRuntime.descriptors());
        assertTrue(BridgeRuntime.rulesForBlockRandomTick("minecraft:dirt").isEmpty());
    }

    @Test
    void rulesForTargetsCombinesFoldProvidersAcrossSelectors() {
        ProviderDescriptor exact = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, "minecraft:grass_block", SlotMode.FOLD, AllowedRule.class.getName());
        ProviderDescriptor tag = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, "#minecraft:crops", SlotMode.FOLD, ForbiddenRule.class.getName());
        BridgeRuntime runtime = new BridgeRuntime(List.of(exact, tag));
        List<BridgeRuntime.RegisteredRule> matched = runtime.lookupTargets(
                Slots.BLOCK_RANDOM_TICK, List.of("minecraft:grass_block", "#minecraft:crops"));
        assertEquals(2, matched.size());
        assertEquals(List.of(), runtime.lookupTargets(
                Slots.BLOCK_RANDOM_TICK, List.of("minecraft:dirt")));
    }

    @Test
    void rulesForTargetsRejectsNonFoldAcrossOverlappingSelectors() {
        ProviderDescriptor exact = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, "minecraft:grass_block", SlotMode.EXCLUSIVE, AllowedRule.class.getName());
        ProviderDescriptor tag = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, "#minecraft:crops", SlotMode.FOLD, AllowedRule.class.getName());
        BridgeRuntime runtime = new BridgeRuntime(List.of(exact, tag));
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> runtime.lookupTargets(
                        Slots.BLOCK_RANDOM_TICK, List.of("minecraft:grass_block", "#minecraft:crops")));
        assertTrue(thrown.getMessage().contains("BRIDGE-E058"));
    }

    @Test
    void scopedConfigOverridesGlobalOnlyInsideScope() {
        ConfigSnapshot globalConfig = ConfigSnapshot.of(Map.of("test.key", "global"));
        ConfigSnapshot scopedConfig = ConfigSnapshot.of(Map.of("test.key", "scoped"));
        BridgeRuntime.setConfig(globalConfig);
        assertEquals("global", BridgeRuntime.configSnapshot().get("test.key", ""));
        AtomicReference<String> observed = new AtomicReference<>();
        BridgeRuntime.runWithConfig(scopedConfig, () -> {
            observed.set(BridgeRuntime.configSnapshot().get("test.key", ""));
            BridgeRuntime.runWithDescriptors(List.of(), ConfigSnapshot.of(Map.of("test.key", "nested")), () ->
                    observed.set(BridgeRuntime.configSnapshot().get("test.key", "")));
        });
        assertEquals("nested", observed.get());
        assertEquals("global", BridgeRuntime.configSnapshot().get("test.key", ""));
    }
}
