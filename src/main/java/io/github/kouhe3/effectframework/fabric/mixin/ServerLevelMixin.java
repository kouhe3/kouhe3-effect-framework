package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.EntityTickBridge;
import io.github.kouhe3.effectframework.fabric.state.FabricStateStore;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void effectframework$onAddFreshEntity(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (EntityTickBridge.handleSpawn(entity, self)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "unload(Lnet/minecraft/world/level/chunk/LevelChunk;)V", at = @At("HEAD"))
    private void effectframework$onChunkUnload(LevelChunk chunk, CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        // During shutdown levels close after worlds are saved; clearing state here would
        // wipe persisted values from the final SavedData write.
        if (!self.getServer().isRunning()) {
            return;
        }
        FabricStateStore.forServer(self.getServer()).clearChunk(
                self.dimension().identifier().toString(),
                chunk.getPos().x(),
                chunk.getPos().z()
        );
    }
}
