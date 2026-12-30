package io.github.kouhe3.effectframework.api;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Typed, namespaced state key. Storage is isolated per provider (or per CHAIN group), so two
 * FOLD providers using the same key id never share or overwrite each other's state.
 */
public final class StateKey<T> {
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private final String id;
    private final StateCodec<T> codec;

    private StateKey(String id, StateCodec<T> codec) {
        this.id = id;
        this.codec = codec;
    }

    public static <T> StateKey<T> of(String id, StateCodec<T> codec) {
        Objects.requireNonNull(id, "id");
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException("state key must look like namespace:path: " + id);
        }
        return new StateKey<>(id, Objects.requireNonNull(codec, "codec"));
    }

    public String id() {
        return id;
    }

    public StateCodec<T> codec() {
        return codec;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StateKey<?> key && id.equals(key.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id;
    }
}
