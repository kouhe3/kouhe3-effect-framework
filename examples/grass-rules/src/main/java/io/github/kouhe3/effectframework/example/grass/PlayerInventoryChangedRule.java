package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.ContainerChangedRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;

@Provides(slot = Slots.CONTAINER_CHANGED, target = "minecraft:player_inventory", mode = SlotMode.FOLD)
public final class PlayerInventoryChangedRule implements ContainerChangedRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        if (context.event().slotIndex() != 0 || context.event().afterItem().isEmpty()) {
            return RuleResult.empty();
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:diamond_block"))
        ));
    }
}
