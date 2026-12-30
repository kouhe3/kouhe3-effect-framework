package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.WorldSnapshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

final class MinecraftWorldSnapshot implements WorldSnapshot {
    private final ServerLevel level;

    MinecraftWorldSnapshot(ServerLevel level) {
        this.level = level;
    }

    @Override
    public BlockSnapshot blockAt(BlockPos pos) {
        BlockState state = level.getBlockState(new net.minecraft.core.BlockPos(pos.x(), pos.y(), pos.z()));
        return BlockSnapshot.of(blockKey(state));
    }

    static BlockKey blockKey(BlockState state) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null) {
            throw new IllegalStateException("unregistered block: " + state.getBlock());
        }
        return BlockKey.of(id.toString());
    }
}
