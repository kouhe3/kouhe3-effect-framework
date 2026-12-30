package io.github.kouhe3.effectframework.api;

/**
 * Pure block-removed behavior. context.self is the old removed block snapshot and
 * context.changedBlock is the replacement block.
 */
@FunctionalInterface
public interface BlockRemovedRule extends BlockTickRule {
}
