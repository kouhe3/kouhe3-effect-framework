package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;

public final class CorruptStateWriterRule implements BlockRandomTickRule {
    public static final StateKey<Integer> KEY = StateKey.of("example:codec_mismatch", StateCodecs.INT);

    @Override
    public RuleResult apply(BlockTickContext context) {
        return RuleResult.empty().withState(KEY, 5);
    }
}
