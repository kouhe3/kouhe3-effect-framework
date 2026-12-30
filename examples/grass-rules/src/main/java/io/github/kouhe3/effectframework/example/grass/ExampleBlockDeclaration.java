package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.api.Declares;

@Declares(
        type = ContentType.BLOCK,
        id = "bridge_example:test_block",
        lightLevel = 7,
        destroyTime = 2.0f,
        explosionResistance = 3.0f,
        requiresCorrectToolForDrops = true,
        registerBlockItem = true,
        blockTags = "bridge_example:test_blocks",
        itemTags = "bridge_example:test_items",
        recipe = "bridge_example:test_block_recipe",
        recipeIngredients = {"minecraft:dirt", "minecraft:stone"},
        autoLootTable = true
)
public final class ExampleBlockDeclaration {
}
