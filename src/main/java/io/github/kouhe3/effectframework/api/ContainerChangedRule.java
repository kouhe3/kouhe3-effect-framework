package io.github.kouhe3.effectframework.api;

/// Container or inventory slot change hook (context.event() carries slot and item snapshots).
@FunctionalInterface
public interface ContainerChangedRule extends BlockTickRule {
}
