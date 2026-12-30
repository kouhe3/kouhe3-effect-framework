package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.EntityDamagedRule;
import io.github.kouhe3.effectframework.api.EntityEventContext;
import io.github.kouhe3.effectframework.api.RuleResult;
import module java.base;

public final class EntityDamagedCancelRule implements EntityDamagedRule {
    @Override
    public RuleResult apply(EntityEventContext context) {
        return RuleResult.empty().withCancel();
    }
}
