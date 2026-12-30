package io.github.kouhe3.effectframework.api;

import java.util.Objects;

/**
 * Deterministic per-provider random stream. The bridge constructs one stream per provider and
 * tick, so rule evaluation does not depend on provider execution order.
 */
public final class RuleRandom {
    private long state;

    public RuleRandom(long seed) {
        this.state = seed;
    }

    public static RuleRandom forBlockTick(TickInput input, BlockPos pos, String providerId) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(providerId, "providerId");
        long h = mix64(input.worldSeed() ^ 0x9E3779B97F4A7C15L);
        h = mix64(h ^ input.tick());
        h = mix64(h ^ input.gameTime());
        h = mix64(h ^ (((long) pos.x()) << 42) ^ (((long) pos.y()) << 21) ^ pos.z());
        h = mix64(h ^ providerId.hashCode());
        return new RuleRandom(h);
    }

    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive: " + bound);
        }
        return (int) ((nextLong() >>> 1) % bound);
    }

    public float nextFloat() {
        return (nextLong() >>> 40) * 0x1.0p-24f;
    }

    public long nextLong() {
        state += 0x9E3779B97F4A7C15L;
        return mix64(state);
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
