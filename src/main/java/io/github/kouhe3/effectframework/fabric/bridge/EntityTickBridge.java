package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.EntityEvent;
import io.github.kouhe3.effectframework.api.EntityEventContext;
import io.github.kouhe3.effectframework.api.EntityEventRule;
import io.github.kouhe3.effectframework.api.EntityTickContext;
import io.github.kouhe3.effectframework.api.EntityTickRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleRandom;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.api.StateView;
import io.github.kouhe3.effectframework.api.StateViews;
import io.github.kouhe3.effectframework.api.TickInput;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import io.github.kouhe3.effectframework.runtime.StateStore;
import module java.base;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/// Dispatches entity slots (tick, damaged, death, spawn) with per-entity UUID state scoping.
public final class EntityTickBridge {
    private static final ScopedValue<Boolean> APPLYING_ENTITY_EFFECTS = ScopedValue.newInstance();

    private EntityTickBridge() {
    }

    /// Returns true only when a rule explicitly requested cancelling the vanilla entity tick.
    public static boolean handle(Entity entity, ServerLevel level) {
        return dispatch(Slots.ENTITY_TICK, entity, level, EntityEvent.spawn(), false, true);
    }

    /// Returns true when the damage event should be cancelled.
    public static boolean handleDamage(
            Entity entity,
            ServerLevel level,
            DamageSource source,
            float amount
    ) {
        String sourceId = source == null ? "" : source.getMsgId();
        String actorId = source != null && source.getEntity() != null
                ? source.getEntity().getStringUUID()
                : "";
        return dispatch(Slots.ENTITY_DAMAGED, entity, level,
                EntityEvent.damaged(amount, sourceId, actorId), true, false);
    }

    /// Returns true when the death event should be cancelled.
    public static boolean handleDeath(Entity entity, ServerLevel level, DamageSource source) {
        String sourceId = source == null ? "" : source.getMsgId();
        String actorId = source != null && source.getEntity() != null
                ? source.getEntity().getStringUUID()
                : "";
        return dispatch(Slots.ENTITY_DEATH, entity, level,
                EntityEvent.death(sourceId, actorId), true, false);
    }

    /// Returns true when spawning the entity should be cancelled.
    public static boolean handleSpawn(Entity entity, ServerLevel level) {
        return dispatch(Slots.ENTITY_SPAWN, entity, level, EntityEvent.spawn(), true, false);
    }

    public static void clearState(Entity entity, ServerLevel level) {
        String target = targetId(entity);
        if (target == null) {
            return;
        }
        StateStore store = FabricStateStore.forServer(level.getServer());
        store.clearEntity(level.dimension().identifier().toString(), entity.getStringUUID());
    }

    private static boolean dispatch(
            String slot,
            Entity entity,
            ServerLevel level,
            EntityEvent event,
            boolean cancelOnExclusive,
            boolean tickSlot
    ) {
        String target = targetId(entity);
        if (target == null) {
            return false;
        }
        List<BridgeRuntime.RegisteredRule> rules = BridgeRuntime.rulesFor(slot, target);
        if (rules.isEmpty()) {
            return false;
        }
        StateStore stateStore = FabricStateStore.forServer(level.getServer());
        String dimension = level.dimension().identifier().toString();
        String entityId = entity.getStringUUID();
        BlockPos corePos = new BlockPos(
                entity.blockPosition().getX(),
                entity.blockPosition().getY(),
                entity.blockPosition().getZ()
        );
        BlockKey targetKey = BlockKey.of(target);
        boolean hasExclusive = rules.stream().anyMatch(rule -> rule.mode() == SlotMode.EXCLUSIVE);

        if (rules.getFirst().mode() == SlotMode.CHAIN) {
            boolean cancelled = dispatchChain(
                    slot, target, targetKey, entity, level, stateStore, dimension, entityId,
                    corePos, event, tickSlot, rules.getFirst());
            return cancelled;
        }

        EffectBuffer buffer = new EffectBuffer();
        MinecraftWorldSnapshot snapshot = new MinecraftWorldSnapshot(level);
        TickInput input = new TickInput(level.getGameTime(), level.getGameTime(), level.getSeed());
        for (BridgeRuntime.RegisteredRule registered : rules) {
            String scope = providerScope(registered);
            StateView state = StateViews.fromEncoded(stateStore.snapshotEntity(dimension, entityId, scope));
            RuleResult result = applyWithRecovery(
                    registered, state, emptyState -> buildContext(
                            tickSlot, targetKey, entityId, corePos, snapshot, input, registered, emptyState, event),
                    stateStore, dimension, entityId, scope
            );
            List<Effect> effects = requireEffects(registered, result);
            buffer.cancelled |= result.cancelled();
            for (Effect effect : effects) {
                buffer.collect(effect, registered.providerId(), scope);
            }
            if (!result.stateWrites().isEmpty()) {
                buffer.states.add(new PendingState(scope, result.stateWrites()));
            }
        }
        buffer.apply(level, stateStore, dimension, entityId, entity);
        return buffer.cancelled || (cancelOnExclusive && hasExclusive);
    }

    private static boolean dispatchChain(
            String slot,
            String target,
            BlockKey targetKey,
            Entity entity,
            ServerLevel level,
            StateStore stateStore,
            String dimension,
            String entityId,
            BlockPos corePos,
            EntityEvent event,
            boolean tickSlot,
            BridgeRuntime.RegisteredRule firstRule
    ) {
        String chainScope = chainScope(firstRule);
        boolean cancelled = false;
        for (BridgeRuntime.RegisteredRule registered : BridgeRuntime.rulesFor(slot, target)) {
            MinecraftWorldSnapshot snapshot = new MinecraftWorldSnapshot(level);
            TickInput input = new TickInput(level.getGameTime(), level.getGameTime(), level.getSeed());
            StateView state = StateViews.fromEncoded(
                    stateStore.snapshotEntity(dimension, entityId, chainScope));
            RuleResult result = applyWithRecovery(
                    registered, state, emptyState -> buildContext(
                            tickSlot, targetKey, entityId, corePos, snapshot, input, registered, emptyState, event),
                    stateStore, dimension, entityId, chainScope
            );
            List<Effect> effects = requireEffects(registered, result);
            cancelled |= result.cancelled();
            EffectBuffer buffer = new EffectBuffer();
            buffer.cancelled = result.cancelled();
            for (Effect effect : effects) {
                buffer.collect(effect, registered.providerId(), chainScope);
            }
            if (!result.stateWrites().isEmpty()) {
                buffer.states.add(new PendingState(chainScope, result.stateWrites()));
            }
            buffer.apply(level, stateStore, dimension, entityId, entity);
        }
        return cancelled;
    }

    private static RuleResult applyWithRecovery(
            BridgeRuntime.RegisteredRule registered,
            StateView state,
            java.util.function.Function<StateView, Object> contextFactory,
            StateStore store,
            String dimension,
            String entityId,
            String scope
    ) {
        Object context = contextFactory.apply(state);
        try {
            return applyRule(registered, context);
        } catch (IllegalStateException error) {
            if (!EffectRuntime.isDecodeFailure(error)) {
                throw error;
            }
            store.clearEntityScope(dimension, entityId, scope);
            Object recovered = contextFactory.apply(StateViews.empty());
            return applyRule(registered, recovered);
        }
    }

    private static RuleResult applyRule(BridgeRuntime.RegisteredRule registered, Object context) {
        if (context instanceof EntityTickContext entityContext) {
            return registered.ruleAs(EntityTickRule.class).apply(entityContext);
        }
        return registered.ruleAs(EntityEventRule.class).apply((EntityEventContext) context);
    }

    private static Object buildContext(
            boolean tickSlot,
            BlockKey targetKey,
            String entityId,
            BlockPos pos,
            MinecraftWorldSnapshot snapshot,
            TickInput input,
            BridgeRuntime.RegisteredRule registered,
            StateView state,
            EntityEvent event
    ) {
        if (tickSlot) {
            return new EntityTickContext(
                    targetKey, entityId, pos, snapshot, input,
                    RuleRandom.forBlockTick(input, pos, registered.providerId()), state);
        }
        return new EntityEventContext(
                targetKey, entityId, pos, snapshot, input,
                RuleRandom.forBlockTick(input, pos, registered.providerId()), state, event);
    }

    private static List<Effect> requireEffects(BridgeRuntime.RegisteredRule registered, RuleResult result) {
        if (result == null) {
            throw new IllegalStateException(
                    "BRIDGE-E050: provider " + registered.providerId() + " returned null result");
        }
        if (result.effects() == null) {
            throw new IllegalStateException(
                    "BRIDGE-E050: provider " + registered.providerId() + " returned null effects");
        }
        return result.effects();
    }

    private static String targetId(Entity entity) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id == null ? null : id.toString();
    }

    private static String providerScope(BridgeRuntime.RegisteredRule registered) {
        return "provider:" + registered.providerId();
    }

    private static String chainScope(BridgeRuntime.RegisteredRule registered) {
        return "chain:" + registered.descriptor().slot() + ":" + registered.descriptor().target();
    }

    private record PendingState(String scope, Map<StateKey<?>, Object> writes) {
    }

    private record BlockWrite(BlockKey block, Map<String, String> properties) {
    }

    private static final class EffectBuffer {
        private final Map<BlockPos, BlockWrite> setBlocks = new LinkedHashMap<>();
        private final Map<BlockPos, String> owners = new HashMap<>();
        private final List<Effect.ScheduleTick> ticks = new ArrayList<>();
        private final List<Effect.DropItem> drops = new ArrayList<>();
        private final List<Effect.DropLoot> loot = new ArrayList<>();
        private final List<Effect.SpawnEntity> spawns = new ArrayList<>();
        private final List<PendingClear> clears = new ArrayList<>();
        private final List<PendingState> states = new ArrayList<>();
        private float damage;
        private boolean remove;
        private boolean cancelled;

        private void collect(Effect effect, String providerId, String scope) {
            if (effect == null) {
                throw new IllegalStateException(
                        "BRIDGE-E050: provider " + providerId + " returned a null effect");
            }
            switch (effect) {
                case Effect.SetBlock setBlock -> {
                    addBlockWrite(
                            setBlocks,
                            owners,
                            setBlock.pos(),
                            new BlockWrite(setBlock.block(), Map.of()),
                            providerId
                    );
                }
                case Effect.SetBlockState setBlockState -> {
                    addBlockWrite(
                            setBlocks,
                            owners,
                            setBlockState.pos(),
                            new BlockWrite(setBlockState.block(), setBlockState.properties()),
                            providerId
                    );
                }
                case Effect.ScheduleTick tick -> ticks.add(tick);
                case Effect.ClearState clear -> clears.add(new PendingClear(scope, clear.key().id()));
                case Effect.DropItem drop -> drops.add(drop);
                case Effect.DropLoot dropLoot -> loot.add(dropLoot);
                case Effect.DamageTool _ -> throw new IllegalStateException(
                        "BRIDGE-E054: DamageTool requires a player interaction context (provider "
                                + providerId + ")");
                case Effect.SpawnEntity spawn -> spawns.add(spawn);
                case Effect.DamageEntity damageEntity -> damage += damageEntity.amount();
                case Effect.RemoveEntity _ -> remove = true;
                case Effect.CauseExhaustion _, Effect.ChangeExperience _, Effect.AwardExperience _,
                     Effect.AwardStat _ -> throw new IllegalStateException(
                        "BRIDGE-E054: player presentation effect requires a block interaction context"
                                + " (provider " + providerId + ")");
                case Effect.PlaySound _ -> throw new IllegalStateException(
                        "BRIDGE-E054: PlaySound is not supported in entity slots (provider "
                                + providerId + ")");
            }
        }

        private void apply(ServerLevel level, StateStore store, String dimension, String entityId, Entity entity) {
            for (Effect.DropLoot dropLoot : loot) {
                EffectRuntime.dropLoot(
                        level, dropLoot.pos(), null, ItemStack.EMPTY, dropLoot.removeReplantItem());
            }
            for (Map.Entry<BlockPos, BlockWrite> write : setBlocks.entrySet()) {
                BlockState state = EffectRuntime.resolveBlockState(
                        write.getValue().block(), write.getKey(), write.getValue().properties());
                level.setBlockAndUpdate(EffectRuntime.toMcPos(write.getKey()), state);
            }
            for (Effect.ScheduleTick tick : ticks) {
                EffectRuntime.scheduleTick(level, tick.pos(), tick.delayTicks());
            }
            for (PendingState pending : states) {
                store.applyEntity(dimension, entityId, pending.scope(), pending.writes());
            }
            for (PendingClear clear : clears) {
                store.clearEntityKey(dimension, entityId, clear.scope(), clear.keyId());
            }
            for (Effect.DropItem drop : drops) {
                EffectRuntime.spawnDrop(level, drop.pos(), drop.item(), drop.count());
            }
            for (Effect.SpawnEntity spawn : spawns) {
                EffectRuntime.spawnEntity(level, spawn.entityTypeId(), spawn.pos());
            }
            if ((damage > 0.0f || remove) && !APPLYING_ENTITY_EFFECTS.isBound()) {
                float finalDamage = damage;
                boolean finalRemove = remove;
                ScopedValue.where(APPLYING_ENTITY_EFFECTS, true).run(() -> {
                    if (finalDamage > 0.0f) {
                        EffectRuntime.damageEntity(level, entity, finalDamage);
                    }
                    if (finalRemove) {
                        EffectRuntime.removeEntity(entity);
                    }
                });
            }
        }

        private static void addBlockWrite(
                Map<BlockPos, BlockWrite> setBlocks,
                Map<BlockPos, String> owners,
                BlockPos pos,
                BlockWrite write,
                String providerId
        ) {
            BlockWrite previous = setBlocks.putIfAbsent(pos, write);
            if (previous != null && !previous.equals(write)) {
                throw new IllegalStateException(
                        "BRIDGE-E051: conflicting SetBlock at " + pos
                                + " between providers " + owners.get(pos)
                                + " and " + providerId);
            }
            owners.putIfAbsent(pos, providerId);
        }
    }

    private record PendingClear(String scope, String keyId) {
    }
}
