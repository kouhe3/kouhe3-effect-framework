package io.github.kouhe3.effectframework.fixtures;

import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import java.util.List;

public final class ForbiddenRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        try {
            Class.forName("java.lang.String");
        } catch (ClassNotFoundException ignored) {
        }
        return RuleResult.empty();
    }
}
