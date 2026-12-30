package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.WorldSnapshot;
import module java.base;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

final class MinecraftWorldSnapshot implements WorldSnapshot {
    private final ServerLevel level;

    MinecraftWorldSnapshot(ServerLevel level) {
        this.level = level;
    }

    @Override
    public BlockSnapshot blockAt(BlockPos pos) {
        BlockState state = level.getBlockState(new net.minecraft.core.BlockPos(pos.x(), pos.y(), pos.z()));
        return snapshot(state);
    }

    static BlockSnapshot snapshot(BlockState state) {
        Map<String, String> properties = new LinkedHashMap<>();
        Map<String, List<String>> propertyOptions = new LinkedHashMap<>();
        for (Property<?> property : state.getProperties()) {
            putProperty(state, property, properties, propertyOptions);
        }
        var block = state.getBlock();
        return new BlockSnapshot(
                blockKey(state),
                properties,
                propertyOptions,
                BlockTargetSelectors.tags(block),
                BlockTargetSelectors.classes(block)
        );
    }

    private static <T extends Comparable<T>> void putProperty(
            BlockState state,
            Property<T> property,
            Map<String, String> output,
            Map<String, List<String>> options
    ) {
        output.put(property.getName(), property.getName(state.getValue(property)));
        List<String> values = new ArrayList<>();
        for (T value : property.getPossibleValues()) {
            values.add(property.getName(value));
        }
        options.put(property.getName(), List.copyOf(values));
    }

    static BlockKey blockKey(BlockState state) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id == null) {
            throw new IllegalStateException("unregistered block: " + state.getBlock());
        }
        return BlockKey.of(id.toString());
    }
}
