package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class ContentRegistry {
    private static final List<ContentDescriptor> DESCRIPTORS = new ArrayList<>();

    private ContentRegistry() {
    }

    public static synchronized void setDescriptors(Collection<ContentDescriptor> descriptors) {
        DESCRIPTORS.clear();
        DESCRIPTORS.addAll(List.copyOf(descriptors));
    }

    public static synchronized List<ContentDescriptor> descriptors() {
        return List.copyOf(DESCRIPTORS);
    }

    public static synchronized void clearForTests() {
        DESCRIPTORS.clear();
    }
}
