package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.EntityTickContext;
import io.github.kouhe3.effectframework.api.EntityTickRule;
import io.github.kouhe3.effectframework.api.RuleResult;
import module java.base;

public final class ExclusiveCancelEntityRule implements EntityTickRule {
    @Override
    public RuleResult apply(EntityTickContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:emerald_block"))
        )).withCancel();
    }
}
