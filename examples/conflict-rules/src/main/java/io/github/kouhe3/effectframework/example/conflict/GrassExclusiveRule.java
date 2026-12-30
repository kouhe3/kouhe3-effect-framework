package io.github.kouhe3.effectframework.example.conflict;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import java.util.List;

@Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.EXCLUSIVE)
public final class GrassExclusiveRule implements BlockRandomTickRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:stone"))));
    }
}
