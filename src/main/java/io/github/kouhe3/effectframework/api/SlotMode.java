package io.github.kouhe3.effectframework.api;

public enum SlotMode {
    /** Multiple providers may coexist; their effects are unioned. */
    FOLD,
    /** At most one provider may exist for the target, and it replaces vanilla behavior. */
    EXCLUSIVE,
    /**
     * Multiple providers may coexist, but the order is explicit and total: every provider must
     * declare a distinct {@code order}; smaller values run first.
     */
    CHAIN
}
