package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockEntityTickRule;
import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;

@Provides(slot = Slots.BLOCK_ENTITY_TICK, target = "minecraft:furnace", mode = SlotMode.FOLD)
public final class FurnaceTickRule implements BlockEntityTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
