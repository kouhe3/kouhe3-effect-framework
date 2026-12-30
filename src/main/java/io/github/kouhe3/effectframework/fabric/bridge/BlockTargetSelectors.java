package io.github.kouhe3.effectframework.fabric.bridge;

import module java.base;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/// Resolves exact block ids plus block-tag and class selectors for provider target matching.
final class BlockTargetSelectors {
    private BlockTargetSelectors() {
    }

    static Set<String> tags(Block block) {
        return block.builtInRegistryHolder().tags()
                .map(tag -> tag.location().toString())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    static Set<String> classes(Block block) {
        Set<String> classes = new LinkedHashSet<>();
        for (Class<?> type = block.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            classes.add(type.getName());
            for (Class<?> iface : type.getInterfaces()) {
                addInterface(classes, iface);
            }
        }
        return Collections.unmodifiableSet(classes);
    }

    static List<String> selectorsForTarget(String target) {
        Identifier id = Identifier.tryParse(target);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
            return List.of(target);
        }
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        if (block == null) {
            return List.of(target);
        }
        Set<String> selectors = new LinkedHashSet<>();
        selectors.add(id.toString());
        for (String tag : tags(block)) {
            selectors.add("#" + tag);
        }
        for (String className : classes(block)) {
            selectors.add("class:" + className);
        }
        return List.copyOf(selectors);
    }

    private static void addInterface(Set<String> classes, Class<?> iface) {
        if (iface == null || !classes.add(iface.getName())) {
            return;
        }
        for (Class<?> parent : iface.getInterfaces()) {
            addInterface(classes, parent);
        }
    }
}
