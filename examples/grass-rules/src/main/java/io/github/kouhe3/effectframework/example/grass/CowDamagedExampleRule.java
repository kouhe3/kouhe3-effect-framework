package io.github.kouhe3.effectframework.example.grass;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.EntityDamagedRule;
import io.github.kouhe3.effectframework.api.EntityEventContext;
import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import module java.base;

@Provides(slot = Slots.ENTITY_DAMAGED, target = "minecraft:cow", mode = SlotMode.FOLD)
public final class CowDamagedExampleRule implements EntityDamagedRule {
    @Override
    public RuleResult apply(EntityEventContext context) {
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
