package io.github.kouhe3.effectframework.api;

/// Controls how generated content resources interact with an existing file at the same path.
public enum ResourcePolicy {
    /// Merge generated entries into shared lang/tag files and preserve existing standalone
    /// resources (models, blockstates, item definitions, recipes, loot tables, textures).
    MERGE,
    /// Replace existing resources with generated content.
    OVERWRITE
}
