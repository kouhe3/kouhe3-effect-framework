package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockRemovedRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.RuleResult;

public final class ThrowingRemovedRule implements BlockRemovedRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        throw new IllegalStateException("throwing removed rule");
    }
}
