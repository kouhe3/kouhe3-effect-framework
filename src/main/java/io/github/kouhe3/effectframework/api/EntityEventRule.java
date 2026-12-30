package io.github.kouhe3.effectframework.api;

/// Common entity event rule contract.
@FunctionalInterface
public interface EntityEventRule {
    RuleResult apply(EntityEventContext context);
}
