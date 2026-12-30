package io.github.kouhe3.effectframework.api;

/// Player block-break hook (context.event() carries tool and actor details).
@FunctionalInterface
public interface BlockBreakRule extends BlockTickRule {
}
