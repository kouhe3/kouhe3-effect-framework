package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.fabric.bridge.GrassRandomTickBridge;
import io.github.kouhe3.effectframework.fabric.bridge.EntityTickBridge;
import io.github.kouhe3.effectframework.fabric.ContentRegistrar;
import io.github.kouhe3.effectframework.fabric.bridge.LevelStateAccessor;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import io.github.kouhe3.effectframework.fabric.state.StateSavedData;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class GrassRandomTickGameTests {
    @GameTest
    public void foldRuleIsRegisteredByPreLaunch(GameTestHelper helper) {
        List<BridgeRuntime.RegisteredRule> rules = BridgeRuntime.rulesForBlockRandomTick(BlockTargets.GRASS_BLOCK);
        helper.assertTrue(rules.size() == 3,
                "pre-launch scanner should register all three FOLD test rules, got " + rules.size());
        helper.succeed();
    }

    @GameTest(maxTicks = 40)
    public void foldRulesApplySetBlocksOnGrassRandomTick(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos stonePos = new BlockPos(1, 1, 0);
        BlockPos diamondPos = new BlockPos(0, 1, 1);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(stonePos, Blocks.AIR);
        helper.setBlock(diamondPos, Blocks.AIR);

        helper.randomTick(grassPos);

        helper.assertBlock(
                stonePos,
                block -> block == Blocks.STONE,
                block -> Component.literal("expected stone after GrassTestRule FOLD random tick, got " + block)
        );
        helper.assertBlock(
                diamondPos,
                block -> block == Blocks.DIAMOND_BLOCK,
                block -> Component.literal("expected diamond block after GrassSecondaryTestRule FOLD random tick, got " + block)
        );
        helper.succeed();
    }

    @GameTest
    public void scheduledTickRuleAppliesOnGrassScheduledTick(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos scheduledPos = new BlockPos(2, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(scheduledPos, Blocks.AIR);

        BlockPos absolute = helper.absolutePos(grassPos);
        helper.getBlockState(grassPos).tick(helper.getLevel(), absolute, helper.getLevel().getRandom());

        helper.assertBlock(
                scheduledPos,
                block -> block == Blocks.EMERALD_BLOCK,
                block -> Component.literal("expected emerald block from scheduled tick rule, got " + block)
        );
        helper.succeed();
    }

    @GameTest
    public void neighborChangedRuleAppliesAndSeesChangedBlock(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(3, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(targetPos, Blocks.AIR);

        helper.getBlockState(grassPos).handleNeighborChanged(
                helper.getLevel(),
                helper.absolutePos(grassPos),
                Blocks.STONE,
                null,
                false
        );

        helper.assertBlock(
                targetPos,
                block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("expected gold block from neighbor-changed rule, got " + block)
        );
        helper.succeed();
    }

    @GameTest
    public void placedRuleAppliesAndSeesPreviousBlock(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(4, 1, 0);
        helper.setBlock(targetPos, Blocks.AIR);
        helper.setBlock(grassPos, Blocks.STONE);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);

        helper.assertBlock(
                targetPos,
                block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("expected gold block from placed rule, got " + block)
        );
        helper.succeed();
    }

    @GameTest
    public void entityTickRuleAppliesForPig(GameTestHelper helper) {
        BlockPos targetPos = new BlockPos(6, 1, 0);
        helper.setBlock(targetPos, Blocks.AIR);
        Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(0, 1, 0));
        pig.tick();
        helper.assertBlock(
                targetPos,
                block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("expected gold block from entity tick rule, got " + block)
        );
        helper.succeed();
    }

    @GameTest
    public void removedRuleAppliesWhenGrassBecomesAir(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(5, 1, 0);
        helper.setBlock(targetPos, Blocks.AIR);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(grassPos, Blocks.AIR);

        helper.assertBlock(
                targetPos,
                block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("expected gold block from removed rule, got " + block)
        );
        helper.succeed();
    }

    @GameTest
    public void declaredContentIsRegistered(GameTestHelper helper) {
        Identifier blockId = Identifier.parse("bridge_example:test_block");
        Identifier itemId = Identifier.parse("bridge_example:test_item");
        helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(blockId),
                "declared block should be registered in game");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(itemId),
                "declared item should be registered in game");
        helper.assertTrue(BuiltInRegistries.ITEM.getValue(blockId) instanceof BlockItem,
                "declared block with registerBlockItem=true should register a BlockItem");
        helper.assertTrue(new ItemStack(BuiltInRegistries.ITEM.getValue(itemId)).getMaxStackSize() == 16,
                "declared item maxStackSize should be applied");
        helper.assertTrue(BuiltInRegistries.BLOCK.getValue(blockId).defaultBlockState().getLightEmission() == 7,
                "declared block lightLevel should be applied");
        try {
            ContentRegistrar.registerAll();
            helper.fail(Component.literal("duplicate content registration should fail with BRIDGE-E068"));
        } catch (IllegalStateException expected) {
            helper.assertTrue(expected.getMessage() != null && expected.getMessage().contains("BRIDGE-E068"),
                    "unexpected duplicate registration error: " + expected);
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void randomTickScheduleEffectTriggersScheduledTickSlot(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos scheduledPos = new BlockPos(2, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(scheduledPos, Blocks.AIR);

        helper.randomTick(grassPos);
        helper.runAfterDelay(3, () -> {
            helper.assertBlock(
                    scheduledPos,
                    block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("scheduled tick slot should run after random tick ScheduleTick, got " + block)
            );
            helper.succeed();
        });
    }

    @GameTest
    public void exclusiveRuleAppliesAndRequestsVanillaCancellation(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.EXCLUSIVE,
                ExclusiveTestRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            BlockPos absolute = helper.absolutePos(grassPos);
            boolean cancelVanilla = GrassRandomTickBridge.handle(
                    helper.getBlockState(grassPos), helper.getLevel(), absolute);
            helper.assertTrue(cancelVanilla, "EXCLUSIVE rule must request vanilla cancellation");
            helper.assertBlock(
                    new BlockPos(1, 1, 0),
                    block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("expected emerald block from EXCLUSIVE rule, got " + block)
            );
            helper.succeed();
        });
    }

    @GameTest
    public void conflictingFoldSetBlocksAreRejectedAtRuntime(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.FOLD,
                        ConflictRuleA.class.getName()
                ),
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.FOLD,
                        ConflictRuleB.class.getName()
                )
        ), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            BlockPos absolute = helper.absolutePos(grassPos);
            try {
                GrassRandomTickBridge.handle(helper.getBlockState(grassPos), helper.getLevel(), absolute);
                helper.fail(Component.literal("expected BRIDGE-E051 conflict"));
            } catch (IllegalStateException expected) {
                helper.assertTrue(
                        expected.getMessage() != null && expected.getMessage().contains("BRIDGE-E051"),
                        "unexpected exception: " + expected
                );
            }
            helper.succeed();
        });
    }

    @GameTest
    public void chainRulesRunInDeclaredOrder(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.CHAIN,
                        ChainRuleSecond.class.getName(),
                        List.of(),
                        List.of(),
                        List.of(),
                        20
                ),
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.CHAIN,
                        ChainRuleFirst.class.getName(),
                        List.of(),
                        List.of(),
                        List.of(),
                        10
                )
        ), () -> {
            // Deliberately pass the higher order first; the runtime must sort by order ascending.
            BlockPos grassPos = new BlockPos(0, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.randomTick(grassPos);
            helper.assertBlock(
                    new BlockPos(1, 1, 0),
                    block -> block == Blocks.DIAMOND_BLOCK,
                    block -> Component.literal("expected later CHAIN provider to win, got " + block)
            );
            helper.succeed();
        });
    }

    @GameTest
    public void statePersistsAcrossTicksForSameProvider(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                StatefulCounterRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);

            helper.randomTick(grassPos);
            helper.assertBlock(
                    targetPos,
                    block -> block == Blocks.STONE,
                    block -> Component.literal("first tick should write stone, got " + block)
            );

            helper.randomTick(grassPos);
            helper.assertBlock(
                    targetPos,
                    block -> block == Blocks.DIAMOND_BLOCK,
                    block -> Component.literal("second tick should read state and write diamond, got " + block)
            );
            helper.succeed();
        });
    }

    @GameTest
    public void chainProvidersShareStateInOrder(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.CHAIN,
                        ChainStateWriterRule.class.getName(),
                        List.of(),
                        List.of(),
                        List.of(),
                        10
                ),
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.CHAIN,
                        ChainStateReaderRule.class.getName(),
                        List.of(),
                        List.of(),
                        List.of(),
                        20
                )
        ), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);

            helper.randomTick(grassPos);

            helper.assertBlock(
                    targetPos,
                    block -> block == Blocks.LAPIS_BLOCK,
                    block -> Component.literal("later CHAIN provider should see state written by earlier provider, got " + block)
            );
            helper.succeed();
        });
    }

    @GameTest
    public void clearStateEffectRemovesProviderState(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                StatefulClearRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);

            helper.randomTick(grassPos);
            helper.assertBlock(targetPos, block -> block == Blocks.STONE,
                    block -> Component.literal("first tick should write stone, got " + block));

            helper.randomTick(grassPos);
            helper.assertBlock(targetPos, block -> block == Blocks.DIAMOND_BLOCK,
                    block -> Component.literal("second tick should clear state and write diamond, got " + block));

            helper.randomTick(grassPos);
            helper.assertBlock(targetPos, block -> block == Blocks.STONE,
                    block -> Component.literal("third tick should see cleared state and write stone, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void stateSavedDataCodecRoundTrips(GameTestHelper helper) {
        StateKey<Integer> counter = StateKey.of("example:counter", StateCodecs.INT);
        io.github.kouhe3.effectframework.api.BlockPos pos =
                new io.github.kouhe3.effectframework.api.BlockPos(1, 2, 3);
        StateSavedData data = new StateSavedData();
        data.apply("minecraft:overworld", pos, "provider:test", Map.of(counter, 5));
        data.clearKey("minecraft:overworld", pos.offset(1, 0, 0), "provider:test", counter.id());

        Tag encoded = StateSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        StateSavedData decoded = StateSavedData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(
                decoded.snapshot("minecraft:overworld", pos, "provider:test")
                        .equals(Map.of("example:counter", "5")),
                "SavedData codec should preserve encoded state"
        );
        decoded.clearKey("minecraft:overworld", pos, "provider:test", counter.id());
        helper.assertTrue(
                decoded.snapshot("minecraft:overworld", pos, "provider:test").isEmpty(),
                "clearKey should remove the state entry"
        );
        helper.succeed();
    }

    @GameTest
    public void statePersistsToDiskAndCanBeReloaded(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                StatefulCounterRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(new BlockPos(1, 1, 0), Blocks.AIR);
            helper.randomTick(grassPos);

            MinecraftServer server = helper.getLevel().getServer();
            server.getDataStorage().saveAndJoin();
            Path dataFile = server.getWorldPath(LevelResource.DATA)
                    .resolve("kouhe3_effect_framework/block_state.dat");
            CompoundTag tag;
            try {
                tag = NbtIo.readCompressed(dataFile, NbtAccounter.unlimitedHeap());
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            StateSavedData reloaded = StateSavedData.CODEC
                    .parse(NbtOps.INSTANCE, tag.get("data"))
                    .getOrThrow();
            io.github.kouhe3.effectframework.api.BlockPos corePos = new io.github.kouhe3.effectframework.api.BlockPos(
                    helper.absolutePos(grassPos).getX(),
                    helper.absolutePos(grassPos).getY(),
                    helper.absolutePos(grassPos).getZ()
            );
            String dimension = helper.getLevel().dimension().identifier().toString();
            String scope = "provider:" + StatefulCounterRule.class.getName();
            helper.assertTrue(
                    reloaded.snapshot(dimension, corePos, scope).equals(Map.of("example:counter", "1")),
                    "saved data file should contain the committed provider state"
            );
            helper.succeed();
        });
    }

    @GameTest
    public void blockReplacementClearsPositionState(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                StatefulCounterRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);
            helper.randomTick(grassPos);
            helper.assertBlock(targetPos, block -> block == Blocks.STONE,
                    block -> Component.literal("first tick should write stone, got " + block));

            helper.setBlock(grassPos, Blocks.STONE);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);
            helper.randomTick(grassPos);
            helper.assertBlock(targetPos, block -> block == Blocks.STONE,
                    block -> Component.literal("replacing the block should clear provider state, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void blockUseRuleAppliesWithActorDetails(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(1, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(targetPos, Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        net.minecraft.core.BlockPos abs = helper.absolutePos(grassPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        helper.getBlockState(grassPos).useWithoutItem(helper.getLevel(), player, hit);
        helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("use slot should apply gold block, got " + block));
        helper.succeed();
    }

    @GameTest
    public void blockUseItemRuleAppliesWithItemDetails(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(2, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(targetPos, Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        net.minecraft.core.BlockPos abs = helper.absolutePos(grassPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        helper.getBlockState(grassPos).useItemOn(
                new ItemStack(Items.STICK), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        helper.assertBlock(targetPos, block -> block == Blocks.EMERALD_BLOCK,
                block -> Component.literal("use-item slot should apply emerald block, got " + block));
        helper.succeed();
    }

    @GameTest
    public void playerPresentationEffectsApplyInBlockUse(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_USE,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                PlayerEffectsUseRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
            player.getInventory().setItem(
                    player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5.0f);
            player.getFoodData().addExhaustion(4.0f);
            net.minecraft.core.BlockPos abs = helper.absolutePos(grassPos);
            player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
            helper.getBlockState(grassPos).useWithoutItem(helper.getLevel(), player, hit);

            helper.assertTrue(player.totalExperience >= 3,
                    "ChangeExperience should add experience points, got " + player.totalExperience);
            helper.assertEntityPresent(EntityTypes.EXPERIENCE_ORB);
            helper.assertTrue(player.getStats().getValue(Stats.BLOCK_MINED, Blocks.GRASS_BLOCK) >= 1,
                    "AwardStat should increment block_mined stat");
            helper.assertTrue(player.getStats().getValue(Stats.ITEM_USED, Items.DIAMOND_HOE) >= 1,
                    "AwardStat should increment item_used stat");
            player.getFoodData().tick(player);
            helper.assertTrue(player.getFoodData().getSaturationLevel() < 5.0f,
                    "CauseExhaustion should increase food exhaustion, saturation="
                            + player.getFoodData().getSaturationLevel());
            helper.succeed();
        });
    }

    @GameTest
    public void blockBreakRuleAppliesDropsAndEffects(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(3, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(targetPos, Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        net.minecraft.core.BlockPos abs = helper.absolutePos(grassPos);
        Blocks.GRASS_BLOCK.playerWillDestroy(
                helper.getLevel(), abs, helper.getBlockState(grassPos), player);
        helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("break slot should apply gold block, got " + block));
        helper.succeed();
    }

    @GameTest
    public void blockBreakRuleIntegratesWithFinalDropPipeline(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(3, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(targetPos, Blocks.AIR);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        boolean broken = player.gameMode.destroyBlock(helper.absolutePos(grassPos));
        helper.assertTrue(broken, "real player break should succeed");
        helper.assertBlock(grassPos, block -> block == Blocks.AIR,
                block -> Component.literal("grass block should be removed, got " + block));
        helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("break slot should apply gold block, got " + block));
        helper.assertItemEntityCountIs(Items.STICK, grassPos, 1.5, 1);
        helper.assertItemEntityCountIs(Items.DIRT, grassPos, 1.5, 1);
        helper.succeed();
    }

    @GameTest
    public void blockBreakRuleDropSurvivesCreativeVanillaDropSuppression(GameTestHelper helper) {
        BlockPos grassPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(3, 1, 0);
        helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
        helper.setBlock(targetPos, Blocks.AIR);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        boolean broken = player.gameMode.destroyBlock(helper.absolutePos(grassPos));
        helper.assertTrue(broken, "real creative player break should succeed");
        helper.assertBlock(grassPos, block -> block == Blocks.AIR,
                block -> Component.literal("grass block should be removed, got " + block));
        helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("break slot should apply gold block, got " + block));
        helper.assertItemEntityCountIs(Items.STICK, grassPos, 1.5, 1);
        helper.assertItemEntityNotPresent(Items.DIRT, grassPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void containerChangedRuleApplies(GameTestHelper helper) {
        BlockPos chestPos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(1, 1, 0);
        helper.setBlock(chestPos, Blocks.CHEST);
        helper.setBlock(targetPos, Blocks.AIR);
        BaseContainerBlockEntity chest = helper.getBlockEntity(chestPos, BaseContainerBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.STONE));
        helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                block -> Component.literal("container slot should apply gold block, got " + block));
        helper.succeed();
    }

    @GameTest
    public void playerInventoryChangedRuleApplies(GameTestHelper helper) {
        BlockPos playerPos = new BlockPos(0, 4, 0);
        BlockPos targetPos = new BlockPos(1, 4, 0);
        helper.setBlock(playerPos, Blocks.AIR);
        helper.setBlock(targetPos, Blocks.AIR);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        net.minecraft.core.BlockPos abs = helper.absolutePos(playerPos);
        player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
        helper.assertBlock(targetPos, block -> block == Blocks.DIAMOND_BLOCK,
                block -> Component.literal("player inventory slot should apply diamond block, got " + block));
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void blockEntityTickRuleApplies(GameTestHelper helper) {
        BlockPos furnacePos = new BlockPos(0, 1, 0);
        BlockPos targetPos = new BlockPos(1, 1, 0);
        helper.setBlock(furnacePos, Blocks.FURNACE);
        helper.setBlock(targetPos, Blocks.AIR);
        helper.runAfterDelay(5, () -> {
            helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("block entity tick slot should apply gold block, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void removedRuleSeesStateBeforeCleanup(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_REMOVED,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                RemovedReadsStateRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(5, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);
            net.minecraft.core.BlockPos abs = helper.absolutePos(grassPos);
            io.github.kouhe3.effectframework.api.BlockPos corePos =
                    new io.github.kouhe3.effectframework.api.BlockPos(abs.getX(), abs.getY(), abs.getZ());
            String dimension = helper.getLevel().dimension().identifier().toString();
            String scope = "provider:" + RemovedReadsStateRule.class.getName();
            FabricStateStore store = FabricStateStore.forServer(helper.getLevel().getServer());
            store.apply(dimension, corePos, scope, Map.of(RemovedReadsStateRule.COUNTER, 7));
            helper.setBlock(grassPos, Blocks.AIR);
            helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("removed rule should observe state before cleanup, got " + block));
            helper.assertTrue(store.snapshot(dimension, corePos, scope).isEmpty(),
                    "position state should be cleared after removal");

            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);
            store.apply(dimension, corePos, scope, Map.of(RemovedReadsStateRule.COUNTER, 3));
            boolean changed = helper.getLevel().setBlock(abs, Blocks.AIR.defaultBlockState(), 0);
            helper.assertTrue(changed, "setBlock with flags 0 should succeed");
            helper.assertTrue(store.snapshot(dimension, corePos, scope).isEmpty(),
                    "state cleanup must also cover setBlock paths that skip removal callbacks");
            helper.succeed();
        });
    }

    @GameTest
    public void throwingRemovedRuleCleansPreviousStateTracker(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_REMOVED,
                BlockTargets.GRASS_BLOCK,
                SlotMode.FOLD,
                ThrowingRemovedRule.class.getName()
        )), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            LevelStateAccessor accessor = (LevelStateAccessor) (Object) helper.getLevel();
            helper.assertTrue(accessor.effectframework$pendingPreviousStateCount() == 0,
                    "normal setBlock should leave no pending previous-state entries");
            boolean thrown = false;
            try {
                helper.setBlock(grassPos, Blocks.AIR);
            } catch (RuntimeException e) {
                thrown = e.getMessage() != null && e.getMessage().contains("throwing removed rule");
            }
            helper.assertTrue(thrown, "removed rule failure should propagate through setBlock");
            helper.assertTrue(accessor.effectframework$pendingPreviousStateCount() == 0,
                    "exception path must clean previous-state entries");
            helper.succeed();
        });
    }

    @GameTest
    public void entityTickStateIsIsolatedPerEntity(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.ENTITY_TICK,
                "minecraft:pig",
                SlotMode.FOLD,
                EntityTickCounterRule.class.getName()
        )), () -> {
            BlockPos p1 = new BlockPos(0, 1, 0);
            BlockPos p2 = new BlockPos(4, 1, 4);
            BlockPos target1 = new BlockPos(1, 1, 0);
            BlockPos target2 = new BlockPos(5, 1, 4);
            helper.setBlock(target1, Blocks.AIR);
            helper.setBlock(target2, Blocks.AIR);
            Pig pig1 = helper.spawn(EntityTypes.PIG, p1);
            Pig pig2 = helper.spawn(EntityTypes.PIG, p2);
            pig1.setNoAi(true);
            pig1.setNoGravity(true);
            pig2.setNoAi(true);
            pig2.setNoGravity(true);
            pig1.tick();
            helper.assertBlock(target1, block -> block == Blocks.STONE,
                    block -> Component.literal("first entity tick should write stone, got " + block));
            pig1.tick();
            helper.assertBlock(target1, block -> block == Blocks.DIAMOND_BLOCK,
                    block -> Component.literal("second tick for same entity should see its state, got " + block));
            pig2.tick();
            helper.assertBlock(target2, block -> block == Blocks.STONE,
                    block -> Component.literal("second entity must start with isolated empty state, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void entityExclusiveOnlyCancelsWhenRequested(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.ENTITY_TICK,
                "minecraft:pig",
                SlotMode.EXCLUSIVE,
                ExclusiveEntityRule.class.getName()
        )), () -> {
            BlockPos pigPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(targetPos, Blocks.AIR);
            Pig pig = helper.spawn(EntityTypes.PIG, pigPos);
            pig.setNoAi(true);
            boolean cancel = EntityTickBridge.handle(pig, helper.getLevel());
            helper.assertTrue(!cancel, "EXCLUSIVE entity tick must not cancel vanilla tick by itself");
            helper.assertBlock(targetPos, block -> block == Blocks.EMERALD_BLOCK,
                    block -> Component.literal("exclusive entity rule should still apply effects, got " + block));

            helper.setBlock(targetPos, Blocks.AIR);
            BridgeRuntime.runWithDescriptors(List.of(new ProviderDescriptor(
                    Slots.ENTITY_TICK,
                    "minecraft:pig",
                    SlotMode.EXCLUSIVE,
                    ExclusiveCancelEntityRule.class.getName()
            )), () -> {
                boolean cancelExplicit = EntityTickBridge.handle(pig, helper.getLevel());
                helper.assertTrue(cancelExplicit, "withCancel() should request vanilla tick cancellation");
            });
            helper.succeed();
        });
    }

    @GameTest
    public void entityTickDamageAndRemoveEffectsApply(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.ENTITY_TICK,
                "minecraft:pig",
                SlotMode.FOLD,
                EntityTickDamageRule.class.getName()
        )), () -> {
            Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(0, 1, 0));
            pig.setNoAi(true);
            pig.setNoGravity(true);
            float before = pig.getHealth();
            pig.tick();
            helper.assertTrue(pig.getHealth() < before,
                    "DamageEntity effect should reduce living entity health");

            BridgeRuntime.runWithDescriptors(List.of(new ProviderDescriptor(
                    Slots.ENTITY_TICK,
                    "minecraft:pig",
                    SlotMode.FOLD,
                    EntityTickRemoveRule.class.getName()
            )), () -> {
                Pig doomed = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 4));
                doomed.setNoAi(true);
                doomed.setNoGravity(true);
                doomed.tick();
                helper.assertTrue(doomed.isRemoved(), "RemoveEntity effect should discard the entity");
            });
            helper.succeed();
        });
    }

    @GameTest
    public void entityDamagedRuleAppliesAndCanCancel(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.ENTITY_DAMAGED,
                "minecraft:pig",
                SlotMode.FOLD,
                EntityDamagedBlockRule.class.getName()
        )), () -> {
            BlockPos pigPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(targetPos, Blocks.AIR);
            Pig pig = helper.spawn(EntityTypes.PIG, pigPos);
            pig.setNoAi(true);
            boolean hurt = pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0f);
            helper.assertTrue(hurt, "normal damage should succeed with FOLD rule");
            helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("damaged slot should apply gold block, got " + block));

            BridgeRuntime.runWithDescriptors(List.of(new ProviderDescriptor(
                    Slots.ENTITY_DAMAGED,
                    "minecraft:pig",
                    SlotMode.EXCLUSIVE,
                    EntityDamagedCancelRule.class.getName()
            )), () -> {
                Pig protectedPig = helper.spawn(EntityTypes.PIG, new BlockPos(4, 1, 4));
                protectedPig.setNoAi(true);
                float health = protectedPig.getHealth();
                boolean cancelled = protectedPig.hurtServer(
                        helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0f);
                helper.assertTrue(!cancelled, "cancelled damage event should return false");
                helper.assertTrue(protectedPig.getHealth() == health,
                        "cancelled damage must not reduce health");
            });
            helper.succeed();
        });
    }

    @GameTest
    public void entityDeathRuleApplies(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.ENTITY_DEATH,
                "minecraft:pig",
                SlotMode.FOLD,
                EntityDeathBlockRule.class.getName()
        )), () -> {
            BlockPos pigPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(targetPos, Blocks.AIR);
            Pig pig = helper.spawn(EntityTypes.PIG, pigPos);
            pig.die(helper.getLevel().damageSources().generic());
            helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("death slot should apply gold block, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void entitySpawnRuleApplies(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.ENTITY_SPAWN,
                "minecraft:pig",
                SlotMode.FOLD,
                EntitySpawnBlockRule.class.getName()
        )), () -> {
            BlockPos spawnPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(targetPos, Blocks.AIR);
            helper.spawn(EntityTypes.PIG, spawnPos);
            helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("spawn slot should apply gold block, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void stateSavedDataMigratesVersionOneAndDropsFutureVersion(GameTestHelper helper) {
        StateKey<Integer> counter = StateKey.of("example:counter", StateCodecs.INT);
        io.github.kouhe3.effectframework.api.BlockPos pos =
                new io.github.kouhe3.effectframework.api.BlockPos(1, 2, 3);
        StateSavedData current = new StateSavedData();
        current.apply("minecraft:overworld", pos, "provider:test", Map.of(counter, 5));
        current.applyEntity("minecraft:overworld", "uuid:1", "provider:test", Map.of(counter, 6));
        Tag encoded = StateSavedData.CODEC.encodeStart(NbtOps.INSTANCE, current).getOrThrow();
        CompoundTag root = ((CompoundTag) encoded).copy();
        root.remove("version");
        root.remove("entities");
        StateSavedData migrated = StateSavedData.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
        helper.assertTrue(migrated.loadedVersion() == 1
                        && migrated.dataVersion() == StateSavedData.CURRENT_DATA_VERSION,
                "v1 saved data should migrate to current data version");
        helper.assertTrue(migrated.snapshot("minecraft:overworld", pos, "provider:test")
                        .equals(Map.of("example:counter", "5")),
                "v1 entries should survive migration");

        CompoundTag future = root.copy();
        future.putInt("version", StateSavedData.CURRENT_DATA_VERSION + 1);
        StateSavedData recovered = StateSavedData.CODEC.parse(NbtOps.INSTANCE, future).getOrThrow();
        helper.assertTrue(recovered.recoveredFutureVersion(),
                "future version should be detected and discarded safely");
        helper.assertTrue(recovered.snapshot("minecraft:overworld", pos, "provider:test").isEmpty(),
                "future version data should not be loaded into live state");

        Tag fullEncoded = StateSavedData.CODEC.encodeStart(NbtOps.INSTANCE, current).getOrThrow();
        StateSavedData decoded = StateSavedData.CODEC.parse(NbtOps.INSTANCE, fullEncoded).getOrThrow();
        helper.assertTrue(decoded.snapshotEntity("minecraft:overworld", "uuid:1", "provider:test")
                        .equals(Map.of("example:counter", "6")),
                "entity state should round-trip through the codec");

        StateSavedData bounded = new StateSavedData(2);
        bounded.apply("d", new io.github.kouhe3.effectframework.api.BlockPos(0, 0, 0), "s", Map.of(counter, 1));
        bounded.apply("d", new io.github.kouhe3.effectframework.api.BlockPos(1, 0, 0), "s", Map.of(counter, 2));
        bounded.apply("d", new io.github.kouhe3.effectframework.api.BlockPos(2, 0, 0), "s", Map.of(counter, 3));
        helper.assertTrue(bounded.locationCount() == 2,
                "bounded state store should evict oldest locations");
        helper.assertTrue(bounded.snapshot("d", new io.github.kouhe3.effectframework.api.BlockPos(0, 0, 0), "s").isEmpty(),
                "oldest location should be evicted");
        helper.assertTrue(!bounded.snapshot("d", new io.github.kouhe3.effectframework.api.BlockPos(2, 0, 0), "s").isEmpty(),
                "newest location should remain");
        helper.succeed();
    }

    @GameTest
    public void corruptStateIsClearedAndRuleRetriedWithEmptyState(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.CHAIN,
                        CorruptStateWriterRule.class.getName(),
                        List.of(),
                        List.of(),
                        List.of(),
                        10
                ),
                new ProviderDescriptor(
                        Slots.BLOCK_RANDOM_TICK,
                        BlockTargets.GRASS_BLOCK,
                        SlotMode.CHAIN,
                        CorruptStateReaderRule.class.getName(),
                        List.of(),
                        List.of(),
                        List.of(),
                        20
                )
        ), () -> {
            BlockPos grassPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = new BlockPos(1, 1, 0);
            helper.setBlock(grassPos, Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, Blocks.AIR);
            helper.randomTick(grassPos);
            helper.assertBlock(targetPos, block -> block == Blocks.GOLD_BLOCK,
                    block -> Component.literal("corrupt state should recover and retry with empty state, got " + block));
            net.minecraft.core.BlockPos abs = helper.absolutePos(grassPos);
            io.github.kouhe3.effectframework.api.BlockPos corePos =
                    new io.github.kouhe3.effectframework.api.BlockPos(abs.getX(), abs.getY(), abs.getZ());
            String chainScope = "chain:" + Slots.BLOCK_RANDOM_TICK + ":" + BlockTargets.GRASS_BLOCK;
            helper.assertTrue(FabricStateStore.forServer(helper.getLevel().getServer())
                            .snapshot(helper.getLevel().dimension().identifier().toString(), corePos, chainScope)
                            .isEmpty(),
                    "corrupt chain scope should be cleared after recovery");
            helper.succeed();
        });
    }

}
