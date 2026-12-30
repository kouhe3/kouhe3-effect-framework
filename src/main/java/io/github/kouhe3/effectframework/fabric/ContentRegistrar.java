package io.github.kouhe3.effectframework.fabric;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import io.github.kouhe3.effectframework.runtime.ContentRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ContentRegistrar {
    private ContentRegistrar() {
    }

    public static void registerAll() {
        for (ContentDescriptor descriptor : ContentRegistry.descriptors()) {
            Identifier identifier;
            try {
                identifier = Identifier.parse(descriptor.id());
            } catch (RuntimeException e) {
                throw new IllegalStateException("BRIDGE-E066: invalid content id " + descriptor.id(), e);
            }
            if (descriptor.type() == ContentType.BLOCK) {
                registerBlock(descriptor, identifier);
            } else {
                registerItem(descriptor, identifier);
            }
        }
    }

    private static void registerBlock(ContentDescriptor descriptor, Identifier identifier) {
        if (BuiltInRegistries.BLOCK.containsKey(identifier)) {
            throw new IllegalStateException("BRIDGE-E068: content block already registered: " + identifier);
        }
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, identifier);
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .setId(key)
                .destroyTime(descriptor.destroyTime())
                .explosionResistance(descriptor.explosionResistance());
        if (descriptor.lightLevel() > 0) {
            properties.lightLevel(state -> descriptor.lightLevel());
        }
        if (descriptor.requiresCorrectToolForDrops()) {
            properties.requiresCorrectToolForDrops();
        }
        Block block = new Block(properties);
        Registry.register(BuiltInRegistries.BLOCK, key, block);
        if (descriptor.registerBlockItem()) {
            if (BuiltInRegistries.ITEM.containsKey(identifier)) {
                throw new IllegalStateException(
                        "BRIDGE-E068: content block item already registered: " + identifier);
            }
            ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, identifier);
            Item.Properties itemProperties = new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()
                    .stacksTo(descriptor.maxStackSize());
            if (descriptor.fireResistant()) {
                itemProperties.fireResistant();
            }
            Item item = new BlockItem(block, itemProperties);
            Registry.register(BuiltInRegistries.ITEM, itemKey, item);
        }
    }

    private static void registerItem(ContentDescriptor descriptor, Identifier identifier) {
        if (BuiltInRegistries.ITEM.containsKey(identifier)) {
            throw new IllegalStateException("BRIDGE-E068: content item already registered: " + identifier);
        }
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, identifier);
        Item.Properties properties = new Item.Properties().setId(key).stacksTo(descriptor.maxStackSize());
        if (descriptor.fireResistant()) {
            properties.fireResistant();
        }
        Item item = new Item(properties);
        Registry.register(BuiltInRegistries.ITEM, key, item);
    }
}
