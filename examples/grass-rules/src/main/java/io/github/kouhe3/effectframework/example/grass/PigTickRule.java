package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.EntityTickContext;
import io.github.kouhe3.effectframework.api.EntityTickRule;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import java.util.List;

@Provides(slot = Slots.ENTITY_TICK, target = "minecraft:pig", mode = SlotMode.FOLD)
public final class PigTickRule implements EntityTickRule {
    @Override
    public RuleResult apply(EntityTickContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(6, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
