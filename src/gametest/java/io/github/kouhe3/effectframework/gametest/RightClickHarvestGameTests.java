package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.ConfigSnapshot;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Pose;
import module java.base;

public final class RightClickHarvestGameTests {
    @GameTest
    public void matureWheatEmptyHandHarvestsAndReplants(GameTestHelper helper) {
        BlockPos cropPos = new BlockPos(0, 1, 0);
        setMatureWheat(helper, cropPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        InteractionResult result = useBlock(helper, player, cropPos);
        helper.assertTrue(result.consumesAction(),
                "right-click harvest should consume interaction, got " + result);
        BlockState state = helper.getBlockState(cropPos);
        helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0,
                "wheat should be replanted at age 0, got " + state);
        helper.assertItemEntityPresent(Items.WHEAT, cropPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void immatureWheatAndSneakingPassThrough(GameTestHelper helper) {
        BlockPos immaturePos = new BlockPos(0, 1, 0);
        BlockPos sneakingPos = new BlockPos(2, 1, 0);
        helper.setBlock(immaturePos.offset(0, -1, 0), Blocks.FARMLAND);
        helper.setBlock(sneakingPos.offset(0, -1, 0), Blocks.FARMLAND);
        helper.setBlock(immaturePos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
        setMatureWheat(helper, sneakingPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);

        useBlock(helper, player, immaturePos);
        helper.assertTrue(helper.getBlockState(immaturePos).getValue(CropBlock.AGE) == 3,
                "immature wheat must not be harvested");

        player.setShiftKeyDown(true);
        player.setPose(Pose.CROUCHING);
        useBlock(helper, player, sneakingPos);
        helper.assertTrue(helper.getBlockState(sneakingPos).getValue(CropBlock.AGE) == 7,
                "sneaking right-click must not harvest");
        helper.assertItemEntityNotPresent(Items.WHEAT, sneakingPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void diamondHoeHarvestsRadiusAndDamagesTool(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 1, 2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                helper.setBlock(pos.offset(0, -1, 0), Blocks.FARMLAND);
                setMatureWheat(helper, pos);
            }
        }
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
        InteractionResult result = useBlock(helper, player, center);
        helper.assertTrue(result.consumesAction(),
                "hoe harvest should consume interaction, got " + result);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = helper.getBlockState(pos);
                helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0,
                        "diamond hoe should harvest the 3x3 area, got " + state + " at " + pos);
            }
        }
        helper.assertTrue(player.getMainHandItem().getDamageValue() > 0,
                "hoe should take durability damage, got " + player.getMainHandItem().getDamageValue());
        helper.succeed();
    }

    @GameTest
    public void sugarCaneHarvestLeavesBottomBlock(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(0, 1, 0);
        BlockPos upper = bottom.above();
        helper.setBlock(bottom.offset(0, -1, 0), Blocks.SAND);
        helper.setBlock(bottom.offset(1, 0, 0), Blocks.WATER);
        helper.setBlock(bottom, Blocks.SUGAR_CANE);
        helper.setBlock(upper, Blocks.SUGAR_CANE);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        InteractionResult result = useBlock(helper, player, upper);
        helper.assertTrue(result.consumesAction(),
                "sugar cane harvest should consume interaction, got " + result);
        helper.assertBlock(bottom, block -> block == Blocks.SUGAR_CANE,
                block -> Component.literal("bottom sugar cane should remain, got " + block));
        helper.assertBlock(upper, block -> block == Blocks.AIR,
                block -> Component.literal("upper sugar cane should be removed, got " + block));
        helper.assertItemEntityCountIs(Items.SUGAR_CANE, upper, 1.5, 1);
        helper.succeed();
    }

    @GameTest
    public void cocoaHarvestPreservesFacing(GameTestHelper helper) {
        BlockPos cocoaPos = new BlockPos(0, 1, 0);
        helper.setBlock(cocoaPos.offset(1, 0, 0), Blocks.JUNGLE_LOG);
        helper.setBlock(cocoaPos, Blocks.COCOA.defaultBlockState()
                .setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE)
                .setValue(CocoaBlock.FACING, Direction.EAST));
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        InteractionResult result = useBlock(helper, player, cocoaPos);
        helper.assertTrue(result.consumesAction(),
                "cocoa harvest should consume interaction, got " + result);
        BlockState state = helper.getBlockState(cocoaPos);
        helper.assertTrue(state.is(Blocks.COCOA)
                        && state.getValue(CocoaBlock.AGE) == 0
                        && state.getValue(CocoaBlock.FACING) == Direction.EAST,
                "cocoa should be replanted at age 0 with facing preserved, got " + state);
        helper.succeed();
    }

    @GameTest
    public void beetrootsMatchesCropBlockSuperclassSelector(GameTestHelper helper) {
        BlockPos beetrootPos = new BlockPos(0, 1, 0);
        helper.setBlock(beetrootPos.offset(0, -1, 0), Blocks.FARMLAND);
        helper.setBlock(beetrootPos, Blocks.BEETROOTS.defaultBlockState()
                .setValue(BeetrootBlock.AGE, BeetrootBlock.MAX_AGE));
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        InteractionResult result = useBlock(helper, player, beetrootPos);
        helper.assertTrue(result.consumesAction(),
                "beetroot harvest should match CropBlock superclass selector, got " + result);
        BlockState state = helper.getBlockState(beetrootPos);
        helper.assertTrue(state.is(Blocks.BEETROOTS) && state.getValue(BeetrootBlock.AGE) == 0,
                "beetroots should be replanted at age 0, got " + state);
        helper.assertItemEntityPresent(Items.BEETROOT, beetrootPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void ironHoeHarvestsCardinalRadiusOnly(GameTestHelper helper) {
        BlockPos center = new BlockPos(1, 1, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                setMatureWheat(helper, center.offset(dx, 0, dz));
            }
        }
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.IRON_HOE));
        InteractionResult result = useBlock(helper, player, center);
        helper.assertTrue(result.consumesAction(),
                "iron hoe harvest should consume interaction, got " + result);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                boolean harvested = (dx == 0 && dz == 0) || Math.abs(dx) + Math.abs(dz) == 1;
                int expectedAge = harvested ? 0 : CropBlock.MAX_AGE;
                BlockState state = helper.getBlockState(pos);
                helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == expectedAge,
                        "iron hoe expected age " + expectedAge + " at " + pos + ", got " + state);
            }
        }
        helper.assertTrue(player.getMainHandItem().getDamageValue() > 0,
                "iron hoe should take durability damage");
        helper.succeed();
    }

    @GameTest
    public void netheriteHoeHarvestsDiamondRadius(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 1, 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                setMatureWheat(helper, center.offset(dx, 0, dz));
            }
        }
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.NETHERITE_HOE));
        InteractionResult result = useBlock(helper, player, center);
        helper.assertTrue(result.consumesAction(),
                "netherite hoe harvest should consume interaction, got " + result);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                boolean harvested = Math.abs(dx) + Math.abs(dz) <= 2;
                int expectedAge = harvested ? 0 : CropBlock.MAX_AGE;
                BlockState state = helper.getBlockState(pos);
                helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == expectedAge,
                        "netherite hoe expected age " + expectedAge + " at " + pos + ", got " + state);
            }
        }
        helper.assertTrue(player.getMainHandItem().getDamageValue() > 0,
                "netherite hoe should take durability damage");
        helper.succeed();
    }

    @GameTest
    public void diamondHoeDoesNotRadiusHarvestCocoa(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 1, 0);
        BlockPos neighbor = center.offset(0, 0, 1);
        for (BlockPos cocoa : List.of(center, neighbor)) {
            helper.setBlock(cocoa.offset(1, 0, 0), Blocks.JUNGLE_LOG);
            helper.setBlock(cocoa, Blocks.COCOA.defaultBlockState()
                    .setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE)
                    .setValue(CocoaBlock.FACING, Direction.EAST));
        }
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
        InteractionResult result = useBlock(helper, player, center);
        helper.assertTrue(result.consumesAction(),
                "clicked cocoa harvest should consume interaction, got " + result);
        BlockState centerState = helper.getBlockState(center);
        helper.assertTrue(centerState.is(Blocks.COCOA)
                        && centerState.getValue(CocoaBlock.AGE) == 0
                        && centerState.getValue(CocoaBlock.FACING) == Direction.EAST,
                "clicked cocoa should replant with facing preserved, got " + centerState);
        BlockState neighborState = helper.getBlockState(neighbor);
        helper.assertTrue(neighborState.is(Blocks.COCOA)
                        && neighborState.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE
                        && neighborState.getValue(CocoaBlock.FACING) == Direction.EAST,
                "radius_harvest_blacklist should protect adjacent cocoa, got " + neighborState);
        helper.succeed();
    }

    @GameTest
    public void cactusHarvestLeavesBottomBlock(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(0, 1, 0);
        BlockPos upper = bottom.above();
        helper.setBlock(bottom.offset(0, -1, 0), Blocks.SAND);
        helper.setBlock(bottom, Blocks.CACTUS);
        helper.setBlock(upper, Blocks.CACTUS);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        InteractionResult result = useBlock(helper, player, upper);
        helper.assertTrue(result.consumesAction(),
                "cactus harvest should consume interaction, got " + result);
        helper.assertBlock(bottom, block -> block == Blocks.CACTUS,
                block -> Component.literal("bottom cactus should remain, got " + block));
        helper.assertBlock(upper, block -> block == Blocks.AIR,
                block -> Component.literal("upper cactus should be removed, got " + block));
        helper.assertItemEntityCountIs(Items.CACTUS, upper, 1.5, 1);
        helper.succeed();
    }

    @GameTest
    public void sugarCaneTopFaceWithCanePassesToPlacement(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(0, 1, 0);
        BlockPos upper = bottom.above();
        helper.setBlock(bottom.offset(0, -1, 0), Blocks.SAND);
        helper.setBlock(bottom.offset(1, 0, 0), Blocks.WATER);
        helper.setBlock(bottom, Blocks.SUGAR_CANE);
        helper.setBlock(upper, Blocks.SUGAR_CANE);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(),
                new ItemStack(Items.SUGAR_CANE, 2));
        InteractionResult result = useBlock(helper, player, upper);
        helper.assertTrue(result.consumesAction(),
                "top-face sugar cane use should pass through to placement, got " + result);
        helper.assertBlock(upper, block -> block == Blocks.SUGAR_CANE,
                block -> Component.literal("sugar cane should not be harvested, got " + block));
        helper.assertBlock(upper.above(), block -> block == Blocks.SUGAR_CANE,
                block -> Component.literal("sugar cane should be placed above, got " + block));
        helper.assertTrue(player.getMainHandItem().getCount() == 1,
                "placing sugar cane should consume one item, got " + player.getMainHandItem().getCount());
        helper.assertItemEntityCountIs(Items.SUGAR_CANE, upper, 1.5, 0);
        helper.succeed();
    }

    @GameTest
    public void cactusTopFaceWithCactusPassesToPlacement(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(2, 1, 2);
        BlockPos upper = bottom.above();
        helper.setBlock(bottom.offset(0, -1, 0), Blocks.SAND);
        helper.setBlock(bottom, Blocks.CACTUS);
        helper.setBlock(upper, Blocks.CACTUS);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(),
                new ItemStack(Items.CACTUS, 2));
        InteractionResult result = useBlock(helper, player, upper);
        helper.assertTrue(result.consumesAction(),
                "top-face cactus use should pass through to placement, got " + result);
        helper.assertBlock(upper, block -> block == Blocks.CACTUS,
                block -> Component.literal("cactus should not be harvested, got " + block));
        helper.assertBlock(upper.above(), block -> block == Blocks.CACTUS,
                block -> Component.literal("cactus should be placed above, got " + block));
        helper.assertTrue(player.getMainHandItem().getCount() == 1,
                "placing cactus should consume one item, got " + player.getMainHandItem().getCount());
        helper.assertItemEntityCountIs(Items.CACTUS, upper, 1.5, 0);
        helper.succeed();
    }

    @GameTest
    public void offhandHoeDoesNotHarvest(GameTestHelper helper) {
        BlockPos cropPos = new BlockPos(0, 1, 0);
        setMatureWheat(helper, cropPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIAMOND_HOE));
        net.minecraft.core.BlockPos absolute = helper.absolutePos(cropPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(),
                InteractionHand.OFF_HAND, hit);
        BlockState state = helper.getBlockState(cropPos);
        helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                "offhand hoe must not harvest, got " + state);
        helper.assertItemEntityNotPresent(Items.WHEAT, cropPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void creativePlayerHarvestsWithoutToolDamage(GameTestHelper helper) {
        BlockPos cropPos = new BlockPos(0, 1, 0);
        setMatureWheat(helper, cropPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
        InteractionResult result = useBlock(helper, player, cropPos);
        helper.assertTrue(result.consumesAction(),
                "creative harvest should consume interaction, got " + result);
        BlockState state = helper.getBlockState(cropPos);
        helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0,
                "creative player should harvest and replant, got " + state);
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 0,
                "creative player tool should not be damaged, got " + player.getMainHandItem().getDamageValue());
        helper.succeed();
    }

    @GameTest
    public void spectatorDoesNotHarvest(GameTestHelper helper) {
        BlockPos cropPos = new BlockPos(0, 1, 0);
        setMatureWheat(helper, cropPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SPECTATOR);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
        useBlock(helper, player, cropPos);
        BlockState state = helper.getBlockState(cropPos);
        helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                "spectator must not harvest, got " + state);
        helper.assertItemEntityNotPresent(Items.WHEAT, cropPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void fortuneHoeDropsExtraSeeds(GameTestHelper helper) {
        BlockPos center = new BlockPos(1, 1, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                setMatureWheat(helper, center.offset(dx, 0, dz));
            }
        }
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        ItemStack hoe = new ItemStack(Items.DIAMOND_HOE);
        var fortune = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.FORTUNE);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(fortune, 3);
        EnchantmentHelper.setEnchantments(hoe, enchantments.toImmutable());
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), hoe);
        InteractionResult result = useBlock(helper, player, center);
        helper.assertTrue(result.consumesAction(),
                "fortune hoe harvest should consume interaction, got " + result);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = helper.getBlockState(pos);
                helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0,
                        "fortune harvest should replant every crop, got " + state + " at " + pos);
            }
        }
        helper.assertItemEntityPresent(Items.WHEAT_SEEDS, center, 4.0);
        helper.succeed();
    }

    @GameTest
    public void blacklistTagBlocksCarrotHarvest(GameTestHelper helper) {
        BlockPos carrotPos = new BlockPos(0, 1, 0);
        helper.setBlock(carrotPos.offset(0, -1, 0), Blocks.FARMLAND);
        helper.setBlock(carrotPos, Blocks.CARROTS.defaultBlockState()
                .setValue(CropBlock.AGE, CropBlock.MAX_AGE));
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        useBlock(helper, player, carrotPos);
        BlockState state = helper.getBlockState(carrotPos);
        helper.assertTrue(state.is(Blocks.CARROTS) && state.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                "blacklist tag should prevent carrot harvest, got " + state);
        helper.assertItemEntityNotPresent(Items.CARROT, carrotPos, 1.5);
        helper.succeed();
    }

    @GameTest
    public void requireHoeConfigBlocksWheatButAllowsCocoa(GameTestHelper helper) {
        BlockPos wheatPos = new BlockPos(0, 1, 0);
        BlockPos cocoaPos = new BlockPos(2, 1, 0);
        setMatureWheat(helper, wheatPos);
        helper.setBlock(cocoaPos.offset(1, 0, 0), Blocks.JUNGLE_LOG);
        helper.setBlock(cocoaPos, Blocks.COCOA.defaultBlockState()
                .setValue(CocoaBlock.AGE, CocoaBlock.MAX_AGE)
                .setValue(CocoaBlock.FACING, Direction.EAST));
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        withConfig(Map.of("rightclickharvest.requireHoe", "true"), () -> {
            useBlock(helper, player, wheatPos);
            BlockState wheat = helper.getBlockState(wheatPos);
            helper.assertTrue(wheat.is(Blocks.WHEAT)
                            && wheat.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                    "requireHoe should block empty-hand wheat harvest, got " + wheat);
            helper.assertItemEntityNotPresent(Items.WHEAT, wheatPos, 1.5);

            useBlock(helper, player, cocoaPos);
            BlockState cocoa = helper.getBlockState(cocoaPos);
            helper.assertTrue(cocoa.is(Blocks.COCOA)
                            && cocoa.getValue(CocoaBlock.AGE) == 0
                            && cocoa.getValue(CocoaBlock.FACING) == Direction.EAST,
                    "hoe_never_required tag should allow empty-hand cocoa, got " + cocoa);
        });
        helper.succeed();
    }

    @GameTest
    public void harvestInRadiusConfigDisablesHoeRadius(GameTestHelper helper) {
        BlockPos center = new BlockPos(1, 1, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                setMatureWheat(helper, center.offset(dx, 0, dz));
            }
        }
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
        withConfig(Map.of("rightclickharvest.harvestInRadius", "false"), () -> {
            useBlock(helper, player, center);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = center.offset(dx, 0, dz);
                    boolean centerBlock = dx == 0 && dz == 0;
                    int expectedAge = centerBlock ? 0 : CropBlock.MAX_AGE;
                    BlockState state = helper.getBlockState(pos);
                    helper.assertTrue(state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == expectedAge,
                            "harvestInRadius=false expected age " + expectedAge + " at " + pos + ", got " + state);
                }
            }
        });
        helper.assertTrue(player.getMainHandItem().getDamageValue() > 0,
                "center-only harvest should still damage hoe");
        helper.succeed();
    }

    @GameTest
    public void hungerConfigGateRespectsSurvivalAndCreative(GameTestHelper helper) {
        BlockPos blockedPos = new BlockPos(0, 1, 0);
        BlockPos allowedPos = new BlockPos(2, 1, 0);
        BlockPos creativePos = new BlockPos(4, 1, 0);
        setMatureWheat(helper, blockedPos);
        setMatureWheat(helper, allowedPos);
        setMatureWheat(helper, creativePos);
        ServerPlayer survival = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        ServerPlayer creative = (ServerPlayer) helper.makeMockServerPlayer(GameType.CREATIVE);
        creative.getFoodData().setFoodLevel(0);
        withConfig(Map.of("rightclickharvest.hungerLevel", "NORMAL"), () -> {
            survival.getFoodData().setFoodLevel(0);
            useBlock(helper, survival, blockedPos);
            BlockState blocked = helper.getBlockState(blockedPos);
            helper.assertTrue(blocked.is(Blocks.WHEAT)
                            && blocked.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                    "hunger gate should block foodless survival player, got " + blocked);

            survival.getFoodData().setFoodLevel(1);
            useBlock(helper, survival, allowedPos);
            BlockState allowed = helper.getBlockState(allowedPos);
            helper.assertTrue(allowed.is(Blocks.WHEAT) && allowed.getValue(CropBlock.AGE) == 0,
                    "player with food should harvest, got " + allowed);

            useBlock(helper, creative, creativePos);
            BlockState creativeState = helper.getBlockState(creativePos);
            helper.assertTrue(creativeState.is(Blocks.WHEAT)
                            && creativeState.getValue(CropBlock.AGE) == 0,
                    "creative player should bypass hunger gate, got " + creativeState);
        });
        helper.succeed();
    }

    @GameTest
    public void experienceCostConfigGateChecksLevel(GameTestHelper helper) {
        BlockPos blockedPos = new BlockPos(0, 1, 0);
        BlockPos allowedPos = new BlockPos(2, 1, 0);
        setMatureWheat(helper, blockedPos);
        setMatureWheat(helper, allowedPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.experienceLevel = 1;
        withConfig(Map.of("rightclickharvest.experienceType", "COST"), () -> {
            useBlock(helper, player, blockedPos);
            BlockState blocked = helper.getBlockState(blockedPos);
            helper.assertTrue(blocked.is(Blocks.WHEAT)
                            && blocked.getValue(CropBlock.AGE) == CropBlock.MAX_AGE,
                    "experience COST gate should block low-level player, got " + blocked);

            player.experienceLevel = 2;
            useBlock(helper, player, allowedPos);
            BlockState allowed = helper.getBlockState(allowedPos);
            helper.assertTrue(allowed.is(Blocks.WHEAT) && allowed.getValue(CropBlock.AGE) == 0,
                    "player with required experience should harvest, got " + allowed);
        });
        helper.succeed();
    }

    @GameTest
    public void harvestAppliesStatsAndExhaustionEffects(GameTestHelper helper) {
        BlockPos cropPos = new BlockPos(0, 1, 0);
        setMatureWheat(helper, cropPos);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(
                player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_HOE));
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5.0f);
        player.getFoodData().addExhaustion(3.99f);
        withConfig(Map.of("rightclickharvest.hungerLevel", "HIGH"), () ->
                useBlock(helper, player, cropPos));
        player.getFoodData().tick(player);
        helper.assertTrue(player.getFoodData().getSaturationLevel() < 5.0f,
                "HIGH hunger config should emit exhaustion effect, saturation="
                        + player.getFoodData().getSaturationLevel());
        helper.assertTrue(player.getStats().getValue(Stats.BLOCK_MINED, Blocks.WHEAT) >= 1,
                "harvest should increment block_mined wheat stat");
        helper.assertTrue(player.getStats().getValue(Stats.ITEM_USED, Items.DIAMOND_HOE) >= 1,
                "harvest should increment item_used diamond hoe stat");
        helper.succeed();
    }

    private static void withConfig(Map<String, String> values, Runnable action) {
        BridgeRuntime.runWithConfig(ConfigSnapshot.of(values), action);
    }

    private static void setMatureWheat(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.offset(0, -1, 0), Blocks.FARMLAND);
        helper.setBlock(pos, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
    }

    private static InteractionResult useBlock(GameTestHelper helper, ServerPlayer player, BlockPos relativePos) {
        net.minecraft.core.BlockPos absolute = helper.absolutePos(relativePos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        return player.gameMode.useItemOn(
                player,
                helper.getLevel(),
                player.getMainHandItem(),
                InteractionHand.MAIN_HAND,
                hit
        );
    }
}
