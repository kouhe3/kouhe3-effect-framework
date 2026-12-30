package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.BlockCleanupBridge;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelMixin {
    @Unique
    private final Map<BlockPos, Deque<BlockState>> effectframework$previousStates = new HashMap<>();

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD")
    )
    private void effectframework$captureOldState(
            BlockPos pos,
            BlockState newState,
            int updateFlags,
            int updateLimit,
            CallbackInfoReturnable<Boolean> cir
    ) {
        Level level = (Level) (Object) this;
        if (!(level instanceof ServerLevel)) {
            return;
        }
        effectframework$previousStates
                .computeIfAbsent(pos, _ -> new ArrayDeque<>())
                .push(level.getBlockState(pos));
    }

    @Inject(
            method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("RETURN")
    )
    private void effectframework$clearStateOnBlockChange(
            BlockPos pos,
            BlockState newState,
            int updateFlags,
            int updateLimit,
            CallbackInfoReturnable<Boolean> cir
    ) {
        Level level = (Level) (Object) this;
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        Deque<BlockState> stack = effectframework$previousStates.get(pos);
        if (stack == null) {
            return;
        }
        BlockState oldState = stack.pollFirst();
        if (stack.isEmpty()) {
            effectframework$previousStates.remove(pos);
        }
        if (oldState == null || !cir.getReturnValueZ()) {
            return;
        }
        BlockState current = level.getBlockState(pos);
        if (oldState.getBlock() != current.getBlock()) {
            // Removal rules ran via affectNeighborsAfterRemoval before this RETURN; cleanup is last.
            BlockCleanupBridge.clearStateAt(serverLevel, pos);
        }
    }
}
