package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.api.Declares;

@Declares(
        type = ContentType.ITEM,
        id = "bridge_example:test_item",
        itemTags = "bridge_example:test_items",
        recipe = "bridge_example:test_item_recipe",
        recipeIngredients = {"#minecraft:planks", "minecraft:stick"},
        maxStackSize = 16,
        fireResistant = true
)
public final class ExampleItemDeclaration {
}
