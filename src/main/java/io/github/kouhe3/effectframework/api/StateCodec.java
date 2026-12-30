package io.github.kouhe3.effectframework.api;

/**
 * Pure-JVM codec for one state value type. Bridge persistence uses the encoded string; core
 * tests and handlers never need a Minecraft class.
 */
public interface StateCodec<T> {
    String encode(T value);

    T decode(String encoded);
}
