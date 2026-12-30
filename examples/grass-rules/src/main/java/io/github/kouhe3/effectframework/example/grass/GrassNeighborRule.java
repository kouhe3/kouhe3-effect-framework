package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockNeighborChangedRule;
import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import java.util.List;

@Provides(slot = Slots.BLOCK_NEIGHBOR_CHANGED, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
public final class GrassNeighborRule implements BlockNeighborChangedRule {
    private static final BlockKey STONE = BlockKey.of("minecraft:stone");

    @Override
    public RuleResult apply(BlockTickContext context) {
        if (!STONE.equals(context.changedBlock())) {
            return RuleResult.empty();
        }
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(3, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
