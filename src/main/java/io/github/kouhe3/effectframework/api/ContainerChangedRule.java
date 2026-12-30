package io.github.kouhe3.effectframework.api;

/// Container or inventory slot change hook (context.event() carries slot and item snapshots).
/// For `minecraft:player_inventory`, `context.event().actorId()` is the player UUID and
/// provider state is scoped to that entity UUID rather than the player's current block position.
@FunctionalInterface
public interface ContainerChangedRule extends BlockTickRule {
}
