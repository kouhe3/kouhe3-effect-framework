package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.BlockBreakBridge;
import io.github.kouhe3.effectframework.fabric.bridge.BlockUseBridge;
import io.github.kouhe3.effectframework.fabric.bridge.BlockPlaceBridge;
import io.github.kouhe3.effectframework.fabric.bridge.BlockRemovedBridge;
import io.github.kouhe3.effectframework.fabric.bridge.NeighborChangedBridge;
import io.github.kouhe3.effectframework.fabric.bridge.ScheduledTickBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.class)
public abstract class BlockBehaviourMixin {
    @Inject(
            method = "tick(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onScheduledTick(
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            RandomSource random,
            CallbackInfo ci
    ) {
        if (ScheduledTickBridge.handle(state, level, pos)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;Z)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onNeighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block changedBlock,
            Orientation orientation,
            boolean movedByPiston,
            CallbackInfo ci
    ) {
        if (NeighborChangedBridge.handle(state, level, pos, changedBlock)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "onPlace(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onPlace(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState oldState,
            boolean movedByPiston,
            CallbackInfo ci
    ) {
        if (BlockPlaceBridge.handle(state, level, pos, oldState)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "affectNeighborsAfterRemoval(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Z)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onRemoved(
            BlockState state,
            ServerLevel level,
            BlockPos pos,
            boolean movedByPiston,
            CallbackInfo ci
    ) {
        if (BlockRemovedBridge.handle(state, level, pos, movedByPiston)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "useWithoutItem(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onUseWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (level instanceof ServerLevel serverLevel
                && BlockUseBridge.handleUseWithoutItem(state, serverLevel, pos, player, hitResult)) {
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }

    @Inject(
            method = "useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onUseItem(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (level instanceof ServerLevel serverLevel
                && BlockUseBridge.handleUseItem(stack, state, serverLevel, pos, player, hand, hitResult)) {
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
