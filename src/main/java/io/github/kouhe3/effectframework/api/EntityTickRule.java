package io.github.kouhe3.effectframework.api;

/// Pure entity-tick behavior; target is the entity type id and state is scoped per entity UUID.
@FunctionalInterface
public interface EntityTickRule {
    RuleResult apply(EntityTickContext context);
}
