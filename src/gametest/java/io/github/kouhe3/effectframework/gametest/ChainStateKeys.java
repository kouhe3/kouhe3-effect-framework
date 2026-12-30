package io.github.kouhe3.effectframework.gametest;

import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;

final class ChainStateKeys {
    static final StateKey<Integer> CHAIN_VALUE = StateKey.of("example:chain_value", StateCodecs.INT);

    private ChainStateKeys() {
    }
}
