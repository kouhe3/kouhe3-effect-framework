package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.EntityTickContext;
import io.github.kouhe3.effectframework.api.EntityTickRule;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

public final class EntityTickCounterRule implements EntityTickRule {
    public static final StateKey<Integer> COUNTER = StateKey.of("example:entity_counter", StateCodecs.INT);

    @Override
    public RuleResult apply(EntityTickContext context) {
        int next = context.state().getOrDefault(COUNTER, 0) + 1;
        BlockKey block = next == 1 ? BlockKey.of("minecraft:stone") : BlockKey.of("minecraft:diamond_block");
        return RuleResult.of(List.of(Effect.setBlock(context.pos().offset(1, 0, 0), block)))
                .withState(COUNTER, next);
    }
}
