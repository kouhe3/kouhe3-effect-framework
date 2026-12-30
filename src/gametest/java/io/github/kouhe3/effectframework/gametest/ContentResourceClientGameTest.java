package io.github.kouhe3.effectframework.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;

@SuppressWarnings({"UnstableApiUsage", "deprecation"})
public final class ContentResourceClientGameTest implements FabricClientGameTest {
    private static final String MERGED_NAMESPACE = "bridge_example";
    private static final String OVERWRITE_NAMESPACE = "bridge_overwrite";

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(ContentResourceClientGameTest::verifyMergedResources);
        context.runOnClient(ContentResourceClientGameTest::verifyOverwriteResources);
    }

    private static void verifyMergedResources(Minecraft client) {
        assertResources(
                client,
                MERGED_NAMESPACE,
                "test_block",
                "test_item",
                "blockstates/test_block.json",
                "models/block/test_block.json",
                "textures/block/test_block.png",
                "items/test_block.json",
                "items/test_item.json",
                "models/item/test_item.json",
                "textures/item/test_item.png"
        );
        assertBlockModel(client, MERGED_NAMESPACE, "test_block");
        assertItemModel(client, MERGED_NAMESPACE, "test_block");
        assertItemModel(client, MERGED_NAMESPACE, "test_item");
        assertSprite(client, MERGED_NAMESPACE, "block/test_block", AtlasIds.BLOCKS, TextureAtlas.LOCATION_BLOCKS);
        assertSprite(client, MERGED_NAMESPACE, "item/test_item", AtlasIds.ITEMS, TextureAtlas.LOCATION_ITEMS);
        assertTranslation("block.bridge_example.test_block", "Custom Test Block");
        assertTranslation("item.bridge_example.test_block", "Test Block");
        assertTranslation("item.bridge_example.test_item", "Test Item");
        assertTranslation("custom.keep", "Kept");
    }

    private static void verifyOverwriteResources(Minecraft client) {
        assertResources(
                client,
                OVERWRITE_NAMESPACE,
                "overwrite_block",
                "overwrite_item",
                "blockstates/overwrite_block.json",
                "models/block/overwrite_block.json",
                "textures/block/overwrite_block.png",
                "items/overwrite_block.json",
                "items/overwrite_item.json",
                "models/item/overwrite_item.json",
                "textures/item/overwrite_item.png"
        );
        assertBlockModel(client, OVERWRITE_NAMESPACE, "overwrite_block");
        assertItemModel(client, OVERWRITE_NAMESPACE, "overwrite_block");
        assertItemModel(client, OVERWRITE_NAMESPACE, "overwrite_item");
        assertSprite(client, OVERWRITE_NAMESPACE, "block/overwrite_block", AtlasIds.BLOCKS, TextureAtlas.LOCATION_BLOCKS);
        assertSprite(client, OVERWRITE_NAMESPACE, "item/overwrite_item", AtlasIds.ITEMS, TextureAtlas.LOCATION_ITEMS);
        assertTranslation("block.bridge_overwrite.overwrite_block", "Overwrite Block");
        assertTranslation("item.bridge_overwrite.overwrite_block", "Overwrite Block");
        assertTranslation("item.bridge_overwrite.overwrite_item", "Overwrite Item");
        assertTranslation("stale.only", "stale.only");
    }

    private static void assertResources(
            Minecraft client,
            String namespace,
            String blockPath,
            String itemPath,
            String... paths
    ) {
        ResourceManager resources = client.getResourceManager();
        for (String path : paths) {
            Identifier id = Identifier.fromNamespaceAndPath(namespace, path);
            if (resources.getResource(id).isEmpty()) {
                throw new AssertionError("expected generated client resource to load: " + id);
            }
        }
        Identifier blockId = Identifier.fromNamespaceAndPath(namespace, blockPath);
        if (!BuiltInRegistries.BLOCK.containsKey(blockId)) {
            throw new AssertionError("expected declared block to be registered: " + blockId);
        }
        Identifier itemId = Identifier.fromNamespaceAndPath(namespace, itemPath);
        if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
            throw new AssertionError("expected declared item to be registered: " + itemId);
        }
    }

    private static void assertBlockModel(Minecraft client, String namespace, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(namespace, path);
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        if (block == null) {
            throw new AssertionError("expected declared block to be registered: " + id);
        }
        BlockStateModelSet models = client.getModelManager().getBlockStateModelSet();
        if (models.get(block.defaultBlockState()) == models.missingModel()) {
            throw new AssertionError("expected generated blockstate and model to bake: " + id);
        }
    }

    private static void assertItemModel(Minecraft client, String namespace, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(namespace, path);
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            throw new AssertionError("expected declared item to be registered: " + id);
        }
        ItemModel model = client.getModelManager().getItemModel(id);
        if (model instanceof MissingItemModel) {
            throw new AssertionError("expected generated item definition and model to bake: " + id);
        }
    }

    private static void assertSprite(
            Minecraft client,
            String namespace,
            String spritePath,
            Identifier atlasId,
            Identifier atlasTexture
    ) {
        AtlasManager atlases = client.getAtlasManager();
        TextureAtlas atlas = atlases.getAtlasOrThrow(atlasId);
        TextureAtlasSprite sprite = atlases.get(new SpriteId(atlasTexture, Identifier.fromNamespaceAndPath(namespace, spritePath)));
        if (sprite == atlas.missingSprite()) {
            throw new AssertionError("expected generated texture sprite to load: " + namespace + ":" + spritePath);
        }
    }

    private static void assertTranslation(String key, String expected) {
        String actual = Component.translatable(key).getString();
        if (!expected.equals(actual)) {
            throw new AssertionError("expected translation " + key + " to be '" + expected + "', got '" + actual + "'");
        }
    }
}
