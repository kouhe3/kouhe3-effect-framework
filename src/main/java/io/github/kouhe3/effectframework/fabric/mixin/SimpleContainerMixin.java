package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.ContainerChangedBridge;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleContainer.class)
public abstract class SimpleContainerMixin {
    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        SimpleContainer self = (SimpleContainer) (Object) this;
        if (stack == null || slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getItem(slot);
        if (ContainerChangedBridge.handleSimpleContainer(self, slot, before, stack)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effectframework$onRemoveItem(
            int slot,
            int count,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        SimpleContainer self = (SimpleContainer) (Object) this;
        if (slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getItem(slot);
        int removed = Math.min(Math.max(count, 0), before.getCount());
        ItemStack after = before.copy();
        after.shrink(removed);
        if (ContainerChangedBridge.handleSimpleContainer(self, slot, before, after)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "clearContent()V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onClearContent(CallbackInfo ci) {
        SimpleContainer self = (SimpleContainer) (Object) this;
        boolean cancelled = false;
        for (int slot = 0; slot < self.getContainerSize(); slot++) {
            ItemStack before = self.getItem(slot);
            if (before.isEmpty()) {
                continue;
            }
            if (ContainerChangedBridge.handleSimpleContainer(self, slot, before, ItemStack.EMPTY)) {
                cancelled = true;
                break;
            }
        }
        if (cancelled) {
            ci.cancel();
        }
    }
}
