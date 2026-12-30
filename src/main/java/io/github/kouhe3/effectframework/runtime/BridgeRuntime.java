package io.github.kouhe3.effectframework.runtime;

import io.github.kouhe3.effectframework.api.BlockEntityTickRule;
import io.github.kouhe3.effectframework.api.BlockNeighborChangedRule;
import io.github.kouhe3.effectframework.api.BlockPlacedRule;
import io.github.kouhe3.effectframework.api.BlockRandomTickRule;
import io.github.kouhe3.effectframework.api.BlockRemovedRule;
import io.github.kouhe3.effectframework.api.BlockScheduledTickRule;
import io.github.kouhe3.effectframework.api.BlockTickRule;
import io.github.kouhe3.effectframework.api.BlockUseItemRule;
import io.github.kouhe3.effectframework.api.BlockUseRule;
import io.github.kouhe3.effectframework.api.BlockBreakRule;
import io.github.kouhe3.effectframework.api.ContainerChangedRule;
import io.github.kouhe3.effectframework.api.ConfigSnapshot;
import io.github.kouhe3.effectframework.api.EntityDamagedRule;
import io.github.kouhe3.effectframework.api.EntityDeathRule;
import io.github.kouhe3.effectframework.api.EntitySpawnRule;
import io.github.kouhe3.effectframework.api.EntityTickRule;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import module java.base;

/// Pure-JVM provider registry populated by the pre-launch verifier. It resolves provider classes
/// lazily when the bridge asks for the rules of a slot/target. Tests and embedding callers can
/// isolate descriptor sets for the duration of a lexical scope with [#runWithDescriptors].
public final class BridgeRuntime {
    public record RegisteredRule(ProviderDescriptor descriptor, Object rule) {
        public String providerId() {
            return descriptor.className();
        }

        public SlotMode mode() {
            return descriptor.mode();
        }

        public <T> T ruleAs(Class<T> type) {
            return type.cast(rule);
        }

        public BlockTickRule blockRule() {
            return (BlockTickRule) rule;
        }
    }

    private static volatile BridgeRuntime global = new BridgeRuntime(List.of());
    private static final ScopedValue<BridgeRuntime> SCOPED = ScopedValue.newInstance();

    private final List<ProviderDescriptor> descriptors;
    private final ConfigSnapshot config;
    private Map<String, List<RegisteredRule>> rulesByKey;

    public BridgeRuntime(Collection<ProviderDescriptor> descriptors) {
        this(descriptors, ConfigSnapshot.EMPTY);
    }

    public BridgeRuntime(Collection<ProviderDescriptor> descriptors, ConfigSnapshot config) {
        this.descriptors = List.copyOf(Objects.requireNonNull(descriptors, "descriptors"));
        this.config = Objects.requireNonNull(config, "config");
    }

    public static void setDescriptors(Collection<ProviderDescriptor> descriptors) {
        global = new BridgeRuntime(descriptors, ConfigSnapshot.EMPTY);
    }

    public static void setConfig(ConfigSnapshot config) {
        global = new BridgeRuntime(global.descriptors, Objects.requireNonNull(config, "config"));
    }

    public static ConfigSnapshot configSnapshot() {
        return current().config;
    }

    public static List<ProviderDescriptor> descriptors() {
        return current().registeredDescriptors();
    }

    /// Returns the registered rules for a slot/target, ordered by CHAIN order or class name.
    public static List<RegisteredRule> rulesFor(String slot, String target) {
        return current().lookup(slot, target);
    }

    /// Returns rules matching any exact/tag/class target selector for a slot.
    public static List<RegisteredRule> rulesForTargets(String slot, Collection<String> targets) {
        return current().lookupTargets(slot, targets);
    }

    /// Runs an action with an isolated descriptor set bound to the current lexical scope.
    public static void runWithDescriptors(Collection<ProviderDescriptor> descriptors, Runnable action) {
        Objects.requireNonNull(action, "action");
        runWithDescriptors(descriptors, ConfigSnapshot.EMPTY, action);
    }

    public static void runWithDescriptors(
            Collection<ProviderDescriptor> descriptors,
            ConfigSnapshot config,
            Runnable action
    ) {
        Objects.requireNonNull(action, "action");
        ScopedValue.where(SCOPED, new BridgeRuntime(descriptors, config)).run(action);
    }

    public static void runWithConfig(ConfigSnapshot config, Runnable action) {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(action, "action");
        BridgeRuntime parent = current();
        ScopedValue.where(SCOPED, new BridgeRuntime(parent.descriptors, config)).run(action);
    }

    public List<ProviderDescriptor> registeredDescriptors() {
        return descriptors;
    }

    public ConfigSnapshot config() {
        return config;
    }

    public synchronized List<RegisteredRule> lookup(String slot, String target) {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(target, "target");
        if (descriptors.isEmpty()) {
            return List.of();
        }
        if (rulesByKey == null) {
            rulesByKey = instantiateAll();
        }
        return rulesByKey.getOrDefault(key(slot, target), List.of());
    }

    public synchronized List<RegisteredRule> lookupTargets(String slot, Collection<String> targets) {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(targets, "targets");
        if (descriptors.isEmpty()) {
            return List.of();
        }
        if (rulesByKey == null) {
            rulesByKey = instantiateAll();
        }
        Map<String, RegisteredRule> matched = new LinkedHashMap<>();
        Set<String> matchedGroups = new LinkedHashSet<>();
        for (String target : targets) {
            Objects.requireNonNull(target, "target");
            List<RegisteredRule> rules = rulesByKey.getOrDefault(key(slot, target), List.of());
            if (!rules.isEmpty()) {
                matchedGroups.add(target);
            }
            for (RegisteredRule rule : rules) {
                matched.putIfAbsent(rule.providerId(), rule);
            }
        }
        if (matched.isEmpty()) {
            return List.of();
        }
        if (matchedGroups.size() > 1
                && matched.values().stream().anyMatch(rule -> rule.mode() != SlotMode.FOLD)) {
            throw new IllegalStateException(
                    "BRIDGE-E058: overlapping selector targets " + matchedGroups
                            + " for " + slot + " contain non-FOLD providers");
        }
        return List.copyOf(matched.values());
    }

    private static BridgeRuntime current() {
        return SCOPED.isBound() ? SCOPED.get() : global;
    }

    public static List<RegisteredRule> rulesForBlockRandomTick(String target) {
        return rulesFor(Slots.BLOCK_RANDOM_TICK, target);
    }

    public static List<RegisteredRule> rulesForBlockScheduledTick(String target) {
        return rulesFor(Slots.BLOCK_SCHEDULED_TICK, target);
    }

    public static List<RegisteredRule> rulesForBlockNeighborChanged(String target) {
        return rulesFor(Slots.BLOCK_NEIGHBOR_CHANGED, target);
    }

    public static List<RegisteredRule> rulesForBlockPlaced(String target) {
        return rulesFor(Slots.BLOCK_PLACED, target);
    }

    public static List<RegisteredRule> rulesForBlockRemoved(String target) {
        return rulesFor(Slots.BLOCK_REMOVED, target);
    }

    public static List<RegisteredRule> rulesForBlockUse(String target) {
        return rulesFor(Slots.BLOCK_USE, target);
    }

    public static List<RegisteredRule> rulesForBlockUseItem(String target) {
        return rulesFor(Slots.BLOCK_USE_ITEM, target);
    }

    public static List<RegisteredRule> rulesForBlockBreak(String target) {
        return rulesFor(Slots.BLOCK_BREAK, target);
    }

    public static List<RegisteredRule> rulesForContainerChanged(String target) {
        return rulesFor(Slots.CONTAINER_CHANGED, target);
    }

    public static List<RegisteredRule> rulesForBlockEntityTick(String target) {
        return rulesFor(Slots.BLOCK_ENTITY_TICK, target);
    }

    public static List<RegisteredRule> rulesForEntityTick(String target) {
        return rulesFor(Slots.ENTITY_TICK, target);
    }

    public static List<RegisteredRule> rulesForEntityDamaged(String target) {
        return rulesFor(Slots.ENTITY_DAMAGED, target);
    }

    public static List<RegisteredRule> rulesForEntityDeath(String target) {
        return rulesFor(Slots.ENTITY_DEATH, target);
    }

    public static List<RegisteredRule> rulesForEntitySpawn(String target) {
        return rulesFor(Slots.ENTITY_SPAWN, target);
    }

    static void clearForTests() {
        global = new BridgeRuntime(List.of());
    }

    private Map<String, List<RegisteredRule>> instantiateAll() {
        Map<String, List<ProviderDescriptor>> grouped = new LinkedHashMap<>();
        for (ProviderDescriptor descriptor : descriptors) {
            grouped.computeIfAbsent(key(descriptor.slot(), descriptor.target()), _ -> new ArrayList<>()).add(descriptor);
        }
        Map<String, List<RegisteredRule>> result = new LinkedHashMap<>();
        for (Map.Entry<String, List<ProviderDescriptor>> entry : grouped.entrySet()) {
            List<ProviderDescriptor> descriptors = new ArrayList<>(entry.getValue());
            long exclusiveCount = descriptors.stream().filter(d -> d.mode() == SlotMode.EXCLUSIVE).count();
            long foldCount = descriptors.stream().filter(d -> d.mode() == SlotMode.FOLD).count();
            long chainCount = descriptors.stream().filter(d -> d.mode() == SlotMode.CHAIN).count();
            if (exclusiveCount > 1) {
                throw new IllegalStateException("BRIDGE-E040: multiple EXCLUSIVE providers for " + entry.getKey());
            }
            if (exclusiveCount > 0 && foldCount > 0) {
                throw new IllegalStateException("BRIDGE-E041: EXCLUSIVE and FOLD providers cannot coexist for " + entry.getKey());
            }
            if (chainCount > 0 && (exclusiveCount > 0 || foldCount > 0 || chainCount != descriptors.size())) {
                throw new IllegalStateException("BRIDGE-E042: CHAIN providers cannot coexist with FOLD/EXCLUSIVE for " + entry.getKey());
            }
            if (chainCount > 0) {
                Set<Integer> orders = new HashSet<>();
                for (ProviderDescriptor descriptor : descriptors) {
                    int order = descriptor.order();
                    if (order == ProviderDescriptor.UNSPECIFIED_ORDER) {
                        throw new IllegalStateException("BRIDGE-E043: missing CHAIN order for " + descriptor.className());
                    }
                    if (!orders.add(order)) {
                        throw new IllegalStateException("BRIDGE-E044: duplicate CHAIN order " + order + " for " + entry.getKey());
                    }
                }
                descriptors.sort(Comparator.comparingInt(ProviderDescriptor::order)
                        .thenComparing(ProviderDescriptor::className));
            } else {
                descriptors.sort(Comparator.comparing(ProviderDescriptor::className));
            }
            List<RegisteredRule> rules = new ArrayList<>();
            for (ProviderDescriptor descriptor : descriptors) {
                Class<?> expected = expectedInterface(descriptor.slot());
                Object instance = instantiate(descriptor);
                if (!expected.isInstance(instance)) {
                    throw new IllegalStateException(
                            "provider " + descriptor.className() + " does not implement " + expected.getSimpleName());
                }
                rules.add(new RegisteredRule(descriptor, instance));
            }
            result.put(entry.getKey(), List.copyOf(rules));
        }
        return result;
    }

    private static Class<?> expectedInterface(String slot) {
        return switch (slot) {
            case Slots.BLOCK_RANDOM_TICK -> BlockRandomTickRule.class;
            case Slots.BLOCK_SCHEDULED_TICK -> BlockScheduledTickRule.class;
            case Slots.BLOCK_NEIGHBOR_CHANGED -> BlockNeighborChangedRule.class;
            case Slots.BLOCK_PLACED -> BlockPlacedRule.class;
            case Slots.BLOCK_REMOVED -> BlockRemovedRule.class;
            case Slots.BLOCK_USE -> BlockUseRule.class;
            case Slots.BLOCK_USE_ITEM -> BlockUseItemRule.class;
            case Slots.BLOCK_BREAK -> BlockBreakRule.class;
            case Slots.CONTAINER_CHANGED -> ContainerChangedRule.class;
            case Slots.BLOCK_ENTITY_TICK -> BlockEntityTickRule.class;
            case Slots.ENTITY_TICK -> EntityTickRule.class;
            case Slots.ENTITY_DAMAGED -> EntityDamagedRule.class;
            case Slots.ENTITY_DEATH -> EntityDeathRule.class;
            case Slots.ENTITY_SPAWN -> EntitySpawnRule.class;
            default -> throw new IllegalStateException("unsupported slot at runtime: " + slot);
        };
    }

    private static Object instantiate(ProviderDescriptor descriptor) {
        try {
            ClassLoader loader = BridgeRuntime.class.getClassLoader();
            Class<?> type = Class.forName(descriptor.className(), true, loader);
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IllegalStateException("cannot instantiate provider " + descriptor.className(), e);
        }
    }

    private static String key(String slot, String target) {
        return slot + "\u0000" + target;
    }
}
