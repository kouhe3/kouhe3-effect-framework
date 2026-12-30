package io.github.kouhe3.effectframework.api;

import module java.base;

/// Immutable handler result: effects to apply plus state keys to store for the handler's state
/// scope. cancelled requests cancelling the vanilla action for the current slot where the bridge
/// supports explicit cancellation.
public final class RuleResult {
    private static final RuleResult EMPTY = new RuleResult(List.of(), Map.of(), false);

    private final List<Effect> effects;
    private final Map<StateKey<?>, Object> stateWrites;
    private final boolean cancelled;

    private RuleResult(List<Effect> effects, Map<StateKey<?>, Object> stateWrites, boolean cancelled) {
        this.effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
        LinkedHashMap<StateKey<?>, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<StateKey<?>, Object> entry : Objects.requireNonNull(stateWrites, "stateWrites").entrySet()) {
            copy.put(Objects.requireNonNull(entry.getKey(), "state key"),
                    Objects.requireNonNull(entry.getValue(), "state value"));
        }
        this.stateWrites = Map.copyOf(copy);
        this.cancelled = cancelled;
    }

    public static RuleResult of(List<Effect> effects) {
        return new RuleResult(effects, Map.of(), false);
    }

    public static RuleResult empty() {
        return EMPTY;
    }

    public List<Effect> effects() {
        return effects;
    }

    public Map<StateKey<?>, Object> stateWrites() {
        return stateWrites;
    }

    public boolean cancelled() {
        return cancelled;
    }

    public RuleResult withCancel() {
        return cancelled ? this : new RuleResult(effects, stateWrites, true);
    }

    public RuleResult withCancel(boolean cancel) {
        return cancel == cancelled ? this : new RuleResult(effects, stateWrites, cancel);
    }

    public <T> RuleResult withState(StateKey<T> key, T value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (stateWrites.containsKey(key)) {
            throw new IllegalArgumentException("duplicate state write for " + key.id());
        }
        LinkedHashMap<StateKey<?>, Object> copy = new LinkedHashMap<>(stateWrites);
        copy.put(key, value);
        return new RuleResult(effects, copy, cancelled);
    }
}
