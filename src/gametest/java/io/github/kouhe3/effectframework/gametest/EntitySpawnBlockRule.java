package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.EntityEventContext;
import io.github.kouhe3.effectframework.api.EntitySpawnRule;
import io.github.kouhe3.effectframework.api.RuleResult;
import module java.base;

public final class EntitySpawnBlockRule implements EntitySpawnRule {
    @Override
    public RuleResult apply(EntityEventContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
