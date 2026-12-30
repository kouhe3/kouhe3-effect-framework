package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockBreakRule;
import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.ItemKey;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;

@Provides(slot = Slots.BLOCK_BREAK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
public final class GrassBreakRule implements BlockBreakRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(3, 0, 0), BlockKey.of("minecraft:gold_block")),
                Effect.dropItem(context.pos(), ItemKey.of("minecraft:stick"), 1)
        ));
    }
}
