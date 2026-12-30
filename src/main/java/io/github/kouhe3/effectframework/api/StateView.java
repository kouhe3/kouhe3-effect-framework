package io.github.kouhe3.effectframework.api;

import java.util.Optional;

/** Read-only state snapshot supplied to a rule. */
public interface StateView {
    <T> Optional<T> get(StateKey<T> key);

    default <T> T getOrDefault(StateKey<T> key, T defaultValue) {
        return get(key).orElse(defaultValue);
    }
}
