package io.github.kouhe3.effectframework.api;

import java.util.Objects;

/** Built-in codecs for common immutable state values. */
public final class StateCodecs {
    public static final StateCodec<Integer> INT = new StateCodec<>() {
        @Override
        public String encode(Integer value) {
            return Integer.toString(Objects.requireNonNull(value, "value"));
        }

        @Override
        public Integer decode(String encoded) {
            return Integer.parseInt(Objects.requireNonNull(encoded, "encoded"));
        }
    };

    public static final StateCodec<Long> LONG = new StateCodec<>() {
        @Override
        public String encode(Long value) {
            return Long.toString(Objects.requireNonNull(value, "value"));
        }

        @Override
        public Long decode(String encoded) {
            return Long.parseLong(Objects.requireNonNull(encoded, "encoded"));
        }
    };

    public static final StateCodec<Boolean> BOOLEAN = new StateCodec<>() {
        @Override
        public String encode(Boolean value) {
            return Boolean.toString(Objects.requireNonNull(value, "value"));
        }

        @Override
        public Boolean decode(String encoded) {
            String value = Objects.requireNonNull(encoded, "encoded");
            if (!value.equals("true") && !value.equals("false")) {
                throw new IllegalArgumentException("invalid boolean state: " + value);
            }
            return Boolean.parseBoolean(value);
        }
    };

    public static final StateCodec<String> STRING = new StateCodec<>() {
        @Override
        public String encode(String value) {
            return Objects.requireNonNull(value, "value");
        }

        @Override
        public String decode(String encoded) {
            return Objects.requireNonNull(encoded, "encoded");
        }
    };

    private StateCodecs() {
    }
}
