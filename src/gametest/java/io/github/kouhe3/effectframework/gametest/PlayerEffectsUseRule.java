package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.BlockUseRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import module java.base;

public final class PlayerEffectsUseRule implements BlockUseRule {
    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.of(List.of(
                Effect.causeExhaustion(0.5f),
                Effect.changeExperience(3),
                Effect.awardExperience(5),
                Effect.playSound("minecraft:item.crop.plant", "PLAYERS", 1.0f, 1.0f),
                Effect.awardStat("minecraft:block_mined", "minecraft:grass_block"),
                Effect.awardStat("minecraft:item_used", "minecraft:diamond_hoe")
        )).withCancel();
    }
}
