package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import java.util.Objects;

public record ProviderEntry(String modId, ProviderDescriptor descriptor, byte[] classBytes) {
    public ProviderEntry {
        Objects.requireNonNull(modId, "modId");
        Objects.requireNonNull(descriptor, "descriptor");
        classBytes = classBytes == null ? null : classBytes.clone();
    }

    @Override
    public byte[] classBytes() {
        return classBytes == null ? null : classBytes.clone();
    }
}
