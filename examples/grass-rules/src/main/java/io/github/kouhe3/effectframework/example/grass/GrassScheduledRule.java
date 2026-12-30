package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockScheduledTickRule;
import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import java.util.List;

@Provides(slot = Slots.BLOCK_SCHEDULED_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
public final class GrassScheduledRule implements BlockScheduledTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(2, 0, 0), BlockKey.of("minecraft:emerald_block"))
        ));
    }
}
