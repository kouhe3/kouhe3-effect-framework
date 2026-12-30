package io.github.kouhe3.effectframework.api;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class StateViews {
    private static final StateView EMPTY = new StateView() {
        @Override
        public <T> Optional<T> get(StateKey<T> key) {
            Objects.requireNonNull(key, "key");
            return Optional.empty();
        }
    };

    private StateViews() {
    }

    public static StateView empty() {
        return EMPTY;
    }

    public static StateView fromEncoded(Map<String, String> encoded) {
        Map<String, String> snapshot = Map.copyOf(Objects.requireNonNull(encoded, "encoded"));
        return new StateView() {
            @Override
            public <T> Optional<T> get(StateKey<T> key) {
                Objects.requireNonNull(key, "key");
                String raw = snapshot.get(key.id());
                if (raw == null) {
                    return Optional.empty();
                }
                try {
                    return Optional.of(Objects.requireNonNull(
                            key.codec().decode(raw), "decoded state for " + key.id()));
                } catch (RuntimeException e) {
                    throw new IllegalStateException("BRIDGE-E070: cannot decode state " + key.id(), e);
                }
            }
        };
    }
}
