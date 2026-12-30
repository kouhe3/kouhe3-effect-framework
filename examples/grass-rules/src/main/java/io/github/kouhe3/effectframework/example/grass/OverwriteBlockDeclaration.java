package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.api.Declares;
import io.github.kouhe3.effectframework.api.ResourcePolicy;

@Declares(
        type = ContentType.BLOCK,
        id = "bridge_overwrite:overwrite_block",
        registerBlockItem = true,
        resourcePolicy = ResourcePolicy.OVERWRITE
)
public final class OverwriteBlockDeclaration {
}
