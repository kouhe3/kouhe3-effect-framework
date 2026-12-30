package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.BlockUseItemRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import module java.base;

public final class ItemMetadataUseRule implements BlockUseItemRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        var item = context.event().item();
        if (!item.hasTag("minecraft:hoes") || !"minecraft:hoe".equals(item.component("minecraft:block_transformer"))) {
            return RuleResult.empty();
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
