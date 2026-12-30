package io.github.kouhe3.effectframework.api;

/** Common contract for pure block-tick behavior rules. */
@FunctionalInterface
public interface BlockTickRule {
    RuleResult apply(BlockTickContext context);
}
