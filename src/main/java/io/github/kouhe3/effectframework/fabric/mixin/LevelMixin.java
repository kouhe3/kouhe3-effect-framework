package io.github.kouhe3.effectframework.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.kouhe3.effectframework.fabric.bridge.BlockCleanupBridge;
import io.github.kouhe3.effectframework.fabric.bridge.LevelStateAccessor;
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

@Mixin(Level.class)
public abstract class LevelMixin implements LevelStateAccessor {
    @Unique
    private final Map<BlockPos, Deque<BlockState>> effectframework$previousStates = new HashMap<>();

    @Override
    public int effectframework$pendingPreviousStateCount() {
        int count = 0;
        for (Deque<BlockState> stack : effectframework$previousStates.values()) {
            count += stack.size();
        }
        return count;
    }

    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean effectframework$setBlockWithStateCleanup(
            BlockPos pos,
            BlockState newState,
            int updateFlags,
            int updateLimit,
            Operation<Boolean> original
    ) {
        if (!((Object) this instanceof ServerLevel serverLevel)) {
            return original.call(pos, newState, updateFlags, updateLimit);
        }
        BlockState oldState = serverLevel.getBlockState(pos);
        Deque<BlockState> stack = effectframework$previousStates
                .computeIfAbsent(pos, _ -> new ArrayDeque<>());
        stack.push(oldState);
        boolean result = false;
        try {
            result = original.call(pos, newState, updateFlags, updateLimit);
            return result;
        } finally {
            stack.pollFirst();
            if (stack.isEmpty()) {
                effectframework$previousStates.remove(pos);
            }
            if (result) {
                BlockState current = serverLevel.getBlockState(pos);
                if (oldState.getBlock() != current.getBlock()) {
                    // Removal rules ran via affectNeighborsAfterRemoval before this RETURN; cleanup is last.
                    BlockCleanupBridge.clearStateAt(serverLevel, pos);
                }
            }
        }
    }
}
