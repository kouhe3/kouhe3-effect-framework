package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import module java.base;

public final class TargetSelectorGameTests {
    @GameTest
    public void blockTagTargetMatchesVanillaCropTag(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_USE,
                "#minecraft:crops",
                SlotMode.FOLD,
                BlockTagSelectorRule.class.getName()
        )), () -> {
            BlockPos cropPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = cropPos.offset(1, 0, 0);
            helper.setBlock(cropPos.offset(0, -1, 0), net.minecraft.world.level.block.Blocks.FARMLAND);
            helper.setBlock(cropPos, net.minecraft.world.level.block.Blocks.WHEAT);
            helper.setBlock(targetPos, net.minecraft.world.level.block.Blocks.AIR);
            ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.core.BlockPos absolute = helper.absolutePos(cropPos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
            helper.getBlockState(cropPos).useWithoutItem(helper.getLevel(), player, hit);
            helper.assertBlock(targetPos, block -> block == net.minecraft.world.level.block.Blocks.GOLD_BLOCK,
                    block -> Component.literal("tag selector rule should apply gold block, got " + block));
            helper.succeed();
        });
    }

    @GameTest
    public void itemSnapshotExposesTagsAndComponents(GameTestHelper helper) {
        GameTestSupport.withDescriptors(helper, List.of(new ProviderDescriptor(
                Slots.BLOCK_USE_ITEM,
                "minecraft:grass_block",
                SlotMode.FOLD,
                ItemMetadataUseRule.class.getName()
        )), () -> {
            BlockPos blockPos = new BlockPos(0, 1, 0);
            BlockPos targetPos = blockPos.offset(1, 0, 0);
            helper.setBlock(blockPos, net.minecraft.world.level.block.Blocks.GRASS_BLOCK);
            helper.setBlock(targetPos, net.minecraft.world.level.block.Blocks.AIR);
            ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.core.BlockPos absolute = helper.absolutePos(blockPos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
            helper.getBlockState(blockPos).useItemOn(
                    new ItemStack(Items.DIAMOND_HOE),
                    helper.getLevel(),
                    player,
                    InteractionHand.MAIN_HAND,
                    hit
            );
            helper.assertBlock(targetPos, block -> block == net.minecraft.world.level.block.Blocks.GOLD_BLOCK,
                    block -> Component.literal("item metadata rule should apply gold block, got " + block));
            helper.succeed();
        });
    }
}
