package io.github.kouhe3.effectframework.api;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Declares native content whose identifier is registered by the bridge at mod initialization. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface Declares {
    ContentType type();

    String id();

    /** Block light emission, 0..15. Ignored for items. */
    int lightLevel() default 0;

    /** Block destroy time in seconds. Ignored for items. */
    float destroyTime() default 1.0f;

    /** Block explosion resistance. Ignored for items. */
    float explosionResistance() default 0.0f;

    /** Whether breaking a block requires the correct tool. Ignored for items. */
    boolean requiresCorrectToolForDrops() default false;

    /** Registers a BlockItem for a declared block using the same id. */
    boolean registerBlockItem() default false;

    /** Block tags this block belongs to, each as namespace:path. Invalid for items. */
    String[] blockTags() default {};

    /** Item tags this item (or declared BlockItem) belongs to, each as namespace:path. */
    String[] itemTags() default {};

    /** Optional shapeless recipe id (namespace:path) producing this content. */
    String recipe() default "";

    /** Ingredient ids for {@link #recipe()}; strings may start with '#' for item tags. */
    String[] recipeIngredients() default {};

    /** Generates a standard self-drop block loot table at data/&lt;ns&gt;/loot_table/blocks/&lt;path&gt;.json. */
    boolean autoLootTable() default false;

    /** Item (or declared BlockItem) max stack size, 1..99. */
    int maxStackSize() default 64;

    /** Whether the item (or declared BlockItem) is fire resistant. */
    boolean fireResistant() default false;

    /// How generated resources handle an existing file at the same path. The default preserves
    /// existing standalone files and merges generated lang/tag entries into existing JSON.
    ResourcePolicy resourcePolicy() default ResourcePolicy.MERGE;
}
