package io.github.kouhe3.effectframework.api;

import module java.base;

/// Event payload for entity damage, death, and spawn slots.
public record EntityEvent(
        Kind kind,
        float amount,
        String sourceId,
        String actorId
) {
    public enum Kind {
        DAMAGED,
        DEATH,
        SPAWN
    }

    public EntityEvent {
        Objects.requireNonNull(kind, "kind");
        if (!Float.isFinite(amount) || amount < 0.0f) {
            throw new IllegalArgumentException("amount must be finite and non-negative: " + amount);
        }
        sourceId = Objects.requireNonNullElse(sourceId, "");
        actorId = Objects.requireNonNullElse(actorId, "");
    }

    public static EntityEvent damaged(float amount, String sourceId, String actorId) {
        return new EntityEvent(Kind.DAMAGED, amount, sourceId, actorId);
    }

    public static EntityEvent death(String sourceId, String actorId) {
        return new EntityEvent(Kind.DEATH, 0.0f, sourceId, actorId);
    }

    public static EntityEvent spawn() {
        return new EntityEvent(Kind.SPAWN, 0.0f, "", "");
    }
}
