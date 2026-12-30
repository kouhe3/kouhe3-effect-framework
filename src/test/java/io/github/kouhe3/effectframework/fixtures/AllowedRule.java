package io.github.kouhe3.effectframework.fixtures;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import java.util.List;

public final class AllowedRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        if (!context.self().is(BlockKey.of(BlockTargets.GRASS_BLOCK))) {
            return RuleResult.empty();
        }
        return RuleResult.of(List.of(Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:dirt"))));
    }
}
