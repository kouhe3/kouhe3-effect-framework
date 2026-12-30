package io.github.kouhe3.effectframework.fabric.bridge;

import io.github.kouhe3.effectframework.api.BlockEvent;
import io.github.kouhe3.effectframework.api.BlockKey;
import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.BlockSnapshot;
import io.github.kouhe3.effectframework.api.BlockTickContext;
import io.github.kouhe3.effectframework.api.BlockTickRule;
import io.github.kouhe3.effectframework.api.Effect;
import io.github.kouhe3.effectframework.api.RuleRandom;
import io.github.kouhe3.effectframework.api.RuleResult;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.api.StateView;
import io.github.kouhe3.effectframework.api.StateViews;
import io.github.kouhe3.effectframework.api.TickInput;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import io.github.kouhe3.effectframework.runtime.StateStore;
import module java.base;
import net.minecraft.server.level.ServerLevel;

/// Shared runtime for block-family slots (ticks, placement/removal, interaction, break,
/// container change, block entity tick). All slots share FOLD / EXCLUSIVE / CHAIN and state
/// semantics; only the slot/target selection and event payload differ.
final class BlockTickDispatch {
    private BlockTickDispatch() {
    }

    static void clearStateForTests(ServerLevel level) {
        FabricStateStore.forServer(level.getServer()).clearAll();
    }

    static boolean handle(
            String slot,
            String target,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            BlockKey changedBlock
    ) {
        return handle(slot, target, level, pos, changedBlock, null, BlockEvent.none());
    }

    static boolean handle(
            String slot,
            String target,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            BlockKey changedBlock,
            BlockSnapshot selfOverride
    ) {
        return handle(slot, target, level, pos, changedBlock, selfOverride, BlockEvent.none());
    }

    static boolean handle(
            String slot,
            String target,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            BlockKey changedBlock,
            BlockSnapshot selfOverride,
            BlockEvent event
    ) {
        return handle(slot, target, level, pos, changedBlock, selfOverride, event, null);
    }

    static boolean handleEntityState(
            String slot,
            String target,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            String stateEntityId,
            BlockEvent event
    ) {
        if (stateEntityId == null || stateEntityId.isEmpty()) {
            throw new IllegalArgumentException("stateEntityId must not be empty");
        }
        return handle(slot, target, level, pos, null, null, event, stateEntityId);
    }

    private static boolean handle(
            String slot,
            String target,
            ServerLevel level,
            net.minecraft.core.BlockPos pos,
            BlockKey changedBlock,
            BlockSnapshot selfOverride,
            BlockEvent event,
            String stateEntityId
    ) {
        List<BridgeRuntime.RegisteredRule> rules = BridgeRuntime.rulesFor(slot, target);
        if (rules.isEmpty()) {
            return false;
        }
        StateStore stateStore = FabricStateStore.forServer(level.getServer());
        if (rules.getFirst().mode() == SlotMode.CHAIN) {
            return handleChain(
                    level,
                    stateStore,
                    rules,
                    target,
                    new BlockPos(pos.getX(), pos.getY(), pos.getZ()),
                    changedBlock,
                    selfOverride,
                    event,
                    stateEntityId
            );
        }
        boolean hasExclusive = rules.stream().anyMatch(r -> r.mode() == SlotMode.EXCLUSIVE);
        BlockPos corePos = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
        TickInput input = new TickInput(level.getGameTime(), level.getGameTime(), level.getSeed());
        MinecraftWorldSnapshot snapshot = new MinecraftWorldSnapshot(level);
        BlockSnapshot self = selfOverride != null ? selfOverride : snapshot.blockAt(corePos);
        BlockKey targetKey = BlockKey.of(target);
        String dimension = level.dimension().identifier().toString();

        Map<BlockPos, BlockKey> setBlocks = new LinkedHashMap<>();
        Map<BlockPos, String> setBlockOwners = new HashMap<>();
        List<Effect.ScheduleTick> pendingTicks = new ArrayList<>();
        List<Effect.DropItem> pendingDrops = new ArrayList<>();
        List<Effect.SpawnEntity> pendingSpawns = new ArrayList<>();
        List<PendingState> pendingStates = new ArrayList<>();
        List<PendingClear> pendingClears = new ArrayList<>();
        boolean cancelled = false;

        for (BridgeRuntime.RegisteredRule registered : rules) {
            BlockTickRule rule = registered.blockRule();
            String scope = providerScope(registered);
            StateView stateView = stateView(stateStore, dimension, corePos, stateEntityId, scope);
            BlockTickContext context = new BlockTickContext(
                    targetKey,
                    corePos,
                    self,
                    snapshot,
                    input,
                    RuleRandom.forBlockTick(input, corePos, registered.providerId()),
                    stateView,
                    changedBlock,
                    event
            );
            RuleResult result = applyWithRecovery(
                    rule, context, stateStore, dimension, corePos, stateEntityId, scope);
            cancelled |= result.cancelled();
            List<Effect> effects = requireEffects(registered, result);
            for (Effect effect : effects) {
                if (effect == null) {
                    throw nullEffect(registered);
                }
                switch (effect) {
                    case Effect.SetBlock setBlock -> {
                        BlockKey previous = setBlocks.putIfAbsent(setBlock.pos(), setBlock.block());
                        if (previous != null && !previous.equals(setBlock.block())) {
                            throw new IllegalStateException(
                                    "BRIDGE-E051: conflicting SetBlock at " + setBlock.pos()
                                            + " between providers " + setBlockOwners.get(setBlock.pos())
                                            + " and " + registered.providerId());
                        }
                        setBlockOwners.putIfAbsent(setBlock.pos(), registered.providerId());
                    }
                    case Effect.ScheduleTick scheduleTick -> pendingTicks.add(scheduleTick);
                    case Effect.ClearState clearState ->
                            pendingClears.add(new PendingClear(scope, clearState.key().id()));
                    case Effect.DropItem dropItem -> pendingDrops.add(dropItem);
                    case Effect.SpawnEntity spawnEntity -> pendingSpawns.add(spawnEntity);
                    case Effect.DamageEntity _ -> throw new IllegalStateException(
                            "BRIDGE-E054: DamageEntity is only valid in entity slots (provider "
                                    + registered.providerId() + ")");
                    case Effect.RemoveEntity _ -> throw new IllegalStateException(
                            "BRIDGE-E054: RemoveEntity is only valid in entity slots (provider "
                                    + registered.providerId() + ")");
                }
            }
            if (!result.stateWrites().isEmpty()) {
                pendingStates.add(new PendingState(scope, result.stateWrites()));
            }
        }

        for (Map.Entry<BlockPos, BlockKey> write : setBlocks.entrySet()) {
            var block = EffectRuntime.resolveBlock(write.getValue(), write.getKey());
            level.setBlockAndUpdate(EffectRuntime.toMcPos(write.getKey()), block.defaultBlockState());
        }
        for (Effect.ScheduleTick pending : pendingTicks) {
            EffectRuntime.scheduleTick(level, pending.pos(), pending.delayTicks());
        }
        for (PendingState pending : pendingStates) {
            applyState(stateStore, dimension, corePos, stateEntityId, pending.scope(), pending.writes());
        }
        for (PendingClear pending : pendingClears) {
            clearStateKey(stateStore, dimension, corePos, stateEntityId, pending.scope(), pending.keyId());
        }
        for (Effect.DropItem drop : pendingDrops) {
            EffectRuntime.spawnDrop(level, drop.pos(), drop.item(), drop.count());
        }
        for (Effect.SpawnEntity spawn : pendingSpawns) {
            EffectRuntime.spawnEntity(level, spawn.entityTypeId(), spawn.pos());
        }
        return hasExclusive || cancelled;
    }

    private static boolean handleChain(
            ServerLevel level,
            StateStore stateStore,
            List<BridgeRuntime.RegisteredRule> rules,
            String target,
            BlockPos corePos,
            BlockKey changedBlock,
            BlockSnapshot selfOverride,
            BlockEvent event,
            String stateEntityId
    ) {
        BlockKey targetKey = BlockKey.of(target);
        String dimension = level.dimension().identifier().toString();
        String chainScope = chainScope(rules.getFirst());
        boolean cancelled = false;
        for (BridgeRuntime.RegisteredRule registered : rules) {
            TickInput input = new TickInput(level.getGameTime(), level.getGameTime(), level.getSeed());
            MinecraftWorldSnapshot snapshot = new MinecraftWorldSnapshot(level);
            BlockSnapshot self = selfOverride != null ? selfOverride : snapshot.blockAt(corePos);
            StateView stateView = stateView(stateStore, dimension, corePos, stateEntityId, chainScope);
            BlockTickContext context = new BlockTickContext(
                    targetKey,
                    corePos,
                    self,
                    snapshot,
                    input,
                    RuleRandom.forBlockTick(input, corePos, registered.providerId()),
                    stateView,
                    changedBlock,
                    event
            );
            BlockTickRule rule = registered.blockRule();
            RuleResult result = applyWithRecoveryChain(
                    rule, context, stateStore, dimension, corePos, stateEntityId, chainScope);
            cancelled |= result.cancelled();
            List<Effect> effects = requireEffects(registered, result);
            List<StateKey<?>> clears = new ArrayList<>();
            for (Effect effect : effects) {
                if (effect == null) {
                    throw nullEffect(registered);
                }
                switch (effect) {
                    case Effect.SetBlock setBlock -> {
                        var block = EffectRuntime.resolveBlock(setBlock.block(), setBlock.pos());
                        level.setBlockAndUpdate(EffectRuntime.toMcPos(setBlock.pos()), block.defaultBlockState());
                    }
                    case Effect.ScheduleTick scheduleTick ->
                            EffectRuntime.scheduleTick(level, scheduleTick.pos(), scheduleTick.delayTicks());
                    case Effect.ClearState clearState -> clears.add(clearState.key());
                    case Effect.DropItem dropItem ->
                            EffectRuntime.spawnDrop(level, dropItem.pos(), dropItem.item(), dropItem.count());
                    case Effect.SpawnEntity spawnEntity ->
                            EffectRuntime.spawnEntity(level, spawnEntity.entityTypeId(), spawnEntity.pos());
                    case Effect.DamageEntity _ -> throw new IllegalStateException(
                            "BRIDGE-E054: DamageEntity is only valid in entity slots (provider "
                                    + registered.providerId() + ")");
                    case Effect.RemoveEntity _ -> throw new IllegalStateException(
                            "BRIDGE-E054: RemoveEntity is only valid in entity slots (provider "
                                    + registered.providerId() + ")");
                }
            }
            if (!result.stateWrites().isEmpty()) {
                applyState(stateStore, dimension, corePos, stateEntityId, chainScope, result.stateWrites());
            }
            for (StateKey<?> key : clears) {
                clearStateKey(stateStore, dimension, corePos, stateEntityId, chainScope, key.id());
            }
        }
        return cancelled;
    }

    private static RuleResult applyWithRecovery(
            BlockTickRule rule,
            BlockTickContext context,
            StateStore store,
            String dimension,
            BlockPos pos,
            String stateEntityId,
            String scope
    ) {
        try {
            return rule.apply(context);
        } catch (IllegalStateException error) {
            if (!EffectRuntime.isDecodeFailure(error)) {
                throw error;
            }
            clearStateScope(store, dimension, pos, stateEntityId, scope);
            BlockTickContext recovered = new BlockTickContext(
                    context.target(), context.pos(), context.self(), context.world(), context.input(),
                    context.random(), StateViews.empty(), context.changedBlock(), context.event());
            return rule.apply(recovered);
        }
    }

    private static RuleResult applyWithRecoveryChain(
            BlockTickRule rule,
            BlockTickContext context,
            StateStore store,
            String dimension,
            BlockPos pos,
            String stateEntityId,
            String chainScope
    ) {
        try {
            return rule.apply(context);
        } catch (IllegalStateException error) {
            if (!EffectRuntime.isDecodeFailure(error)) {
                throw error;
            }
            clearStateScope(store, dimension, pos, stateEntityId, chainScope);
            BlockTickContext recovered = new BlockTickContext(
                    context.target(), context.pos(), context.self(), context.world(), context.input(),
                    context.random(), StateViews.empty(), context.changedBlock(), context.event());
            return rule.apply(recovered);
        }
    }

    private static List<Effect> requireEffects(BridgeRuntime.RegisteredRule registered, RuleResult result) {
        if (result == null) {
            throw new IllegalStateException(
                    "BRIDGE-E050: provider " + registered.providerId() + " returned null result");
        }
        List<Effect> effects = result.effects();
        if (effects == null) {
            throw new IllegalStateException(
                    "BRIDGE-E050: provider " + registered.providerId() + " returned null effects");
        }
        return effects;
    }

    private static IllegalStateException nullEffect(BridgeRuntime.RegisteredRule registered) {
        return new IllegalStateException(
                "BRIDGE-E050: provider " + registered.providerId() + " returned a null effect");
    }

    private static String providerScope(BridgeRuntime.RegisteredRule registered) {
        return "provider:" + registered.providerId();
    }

    private static String chainScope(BridgeRuntime.RegisteredRule registered) {
        return "chain:" + registered.descriptor().slot() + ":" + registered.descriptor().target();
    }

    private static StateView stateView(
            StateStore store,
            String dimension,
            BlockPos pos,
            String stateEntityId,
            String scope
    ) {
        Map<String, String> encoded = stateEntityId == null
                ? store.snapshot(dimension, pos, scope)
                : store.snapshotEntity(dimension, stateEntityId, scope);
        return StateViews.fromEncoded(encoded);
    }

    private static void applyState(
            StateStore store,
            String dimension,
            BlockPos pos,
            String stateEntityId,
            String scope,
            Map<StateKey<?>, Object> writes
    ) {
        if (stateEntityId == null) {
            store.apply(dimension, pos, scope, writes);
        } else {
            store.applyEntity(dimension, stateEntityId, scope, writes);
        }
    }

    private static void clearStateKey(
            StateStore store,
            String dimension,
            BlockPos pos,
            String stateEntityId,
            String scope,
            String keyId
    ) {
        if (stateEntityId == null) {
            store.clearKey(dimension, pos, scope, keyId);
        } else {
            store.clearEntityKey(dimension, stateEntityId, scope, keyId);
        }
    }

    private static void clearStateScope(
            StateStore store,
            String dimension,
            BlockPos pos,
            String stateEntityId,
            String scope
    ) {
        if (stateEntityId == null) {
            store.clearScope(dimension, pos, scope);
        } else {
            store.clearEntityScope(dimension, stateEntityId, scope);
        }
    }

    private record PendingState(String scope, Map<StateKey<?>, Object> writes) {
    }

    private record PendingClear(String scope, String keyId) {
    }
}
