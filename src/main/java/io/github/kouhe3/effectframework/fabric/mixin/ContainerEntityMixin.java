package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.ContainerChangedBridge;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ContainerEntity.class)
public interface ContainerEntityMixin {
    @Inject(method = "setChestVehicleItem", at = @At("HEAD"), cancellable = true)
    private void effectframework$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        ContainerEntity self = (ContainerEntity) (Object) this;
        if (!(self instanceof Entity entity) || stack == null || slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getChestVehicleItem(slot);
        if (ContainerChangedBridge.handleEntityContainer(entity, slot, before, stack)) {
            ci.cancel();
        }
    }

    @Inject(method = "removeChestVehicleItem", at = @At("HEAD"), cancellable = true)
    private void effectframework$onRemoveItem(
            int slot,
            int count,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        ContainerEntity self = (ContainerEntity) (Object) this;
        if (!(self instanceof Entity entity) || slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getChestVehicleItem(slot);
        int removed = Math.min(Math.max(count, 0), before.getCount());
        ItemStack after = before.copy();
        after.shrink(removed);
        if (ContainerChangedBridge.handleEntityContainer(entity, slot, before, after)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "clearChestVehicleContent", at = @At("HEAD"), cancellable = true)
    private void effectframework$onClearContent(CallbackInfo ci) {
        ContainerEntity self = (ContainerEntity) (Object) this;
        if (!(self instanceof Entity entity)) {
            return;
        }
        boolean cancelled = false;
        for (int slot = 0; slot < self.getContainerSize(); slot++) {
            ItemStack before = self.getChestVehicleItem(slot);
            if (before.isEmpty()) {
                continue;
            }
            if (ContainerChangedBridge.handleEntityContainer(entity, slot, before, ItemStack.EMPTY)) {
                cancelled = true;
                break;
            }
        }
        if (cancelled) {
            ci.cancel();
        }
    }
}
