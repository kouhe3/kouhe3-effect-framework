package io.github.kouhe3.effectframework.api;

/**
 * Pure block random-tick behavior. Implementations must only read the supplied snapshot and
 * state view, then return effects and state writes; the bridge performs all mutations.
 */
@FunctionalInterface
public interface BlockRandomTickRule extends BlockTickRule {
}
