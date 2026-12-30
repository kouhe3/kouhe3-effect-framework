package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.BlockUseItemRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;

@Provides(slot = Slots.BLOCK_USE_ITEM, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
public final class GrassUseItemRule implements BlockUseItemRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        if (context.event().item().isEmpty()) {
            return RuleResult.empty();
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(2, 0, 0), BlockKey.of("minecraft:emerald_block"))
        ));
    }
}
