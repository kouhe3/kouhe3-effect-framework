package io.github.kouhe3.effectframework.persistencefixture;

import io.github.kouhe3.effectframework.api.BlockPos;
import io.github.kouhe3.effectframework.api.StateCodecs;
import io.github.kouhe3.effectframework.api.StateKey;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import io.github.kouhe3.effectframework.runtime.StateStore;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class PersistenceServerMixin {
    private static boolean effectframework$handled;

    @Inject(method = "tickServer(Ljava/util/function/BooleanSupplier;)V", at = @At("HEAD"))
    private void effectframework$persistenceTest(BooleanSupplier haveTime, CallbackInfo ci) {
        if (effectframework$handled) {
            return;
        }
        String phase = System.getProperty("bridge.persistence.phase", "");
        if (phase.isEmpty()) {
            return;
        }
        effectframework$handled = true;

        MinecraftServer server = (MinecraftServer) (Object) this;
        StateKey<Integer> key = StateKey.of("example:persisted", StateCodecs.INT);
        StateKey<Integer> deleteSentinel = StateKey.of("example:delete_sentinel", StateCodecs.INT);
        BlockPos pos = new BlockPos(7, 8, 9);
        String dimension = "minecraft:overworld";
        String scope = "provider:persistence-fixture";
        StateStore store = FabricStateStore.forServer(server);

        if ("write".equals(phase)) {
            store.apply(dimension, pos, scope, Map.of(key, 42, deleteSentinel, 99));
            System.out.println("PERSISTENCE_WRITE_OK");
            server.halt(false);
            return;
        }
        if ("read".equals(phase)) {
            Map<String, String> snapshot = store.snapshot(dimension, pos, scope);
            if (!"42".equals(snapshot.get("example:persisted"))
                    || !"99".equals(snapshot.get("example:delete_sentinel"))) {
                System.err.println("PERSISTENCE_READ_FAILED " + snapshot);
                Runtime.getRuntime().halt(2);
            }
            store.clearKey(dimension, pos, scope, key.id());
            System.out.println("PERSISTENCE_READ_OK");
            server.halt(false);
            return;
        }
        if ("verify-deleted".equals(phase)) {
            Map<String, String> snapshot = store.snapshot(dimension, pos, scope);
            if (!snapshot.isEmpty()) {
                System.err.println("PERSISTENCE_DELETED_FAILED " + snapshot);
                Runtime.getRuntime().halt(3);
            }
            System.out.println("PERSISTENCE_DELETED_OK");
            server.halt(false);
            return;
        }
        throw new IllegalArgumentException("unknown persistence phase: " + phase);
    }
}
