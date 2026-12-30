package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import java.util.List;

public final class ExclusiveTestRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:emerald_block"))));
    }
}
