package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.StateCodec;
import io.github.kouhe3.effectframework.api.StateKey;
import module java.base;

public final class CorruptStateReaderRule implements BlockRandomTickRule {
    private static final StateCodec<String> FAILING_CODEC = new StateCodec<>() {
        @Override
        public String encode(String value) {
            return value;
        }

        @Override
        public String decode(String encoded) {
            throw new IllegalArgumentException("corrupt state for test");
        }
    };
    private static final StateKey<String> MISMATCH = StateKey.of("example:codec_mismatch", FAILING_CODEC);

    @Override
    public RuleResult apply(BlockTickContext context) {
        context.state().get(MISMATCH);
        return RuleResult.of(List.of(
                Effect.setBlock(context.pos().offset(1, 0, 0), BlockKey.of("minecraft:gold_block"))
        ));
    }
}
