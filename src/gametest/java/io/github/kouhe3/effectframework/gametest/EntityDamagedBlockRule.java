package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.EntityDamagedRule;
import io.github.kouhe3.effectframework.api.EntityEventContext;
import io.github.kouhe3.effectframework.api.RuleResult;
import module java.base;

public final class EntityDamagedBlockRule implements EntityDamagedRule {
    @Override
    public RuleResult apply(EntityEventContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
