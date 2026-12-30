package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.ContainerChangedBridge;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BaseContainerBlockEntity.class)
public abstract class BaseContainerBlockEntityMixin {
    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        BaseContainerBlockEntity self = (BaseContainerBlockEntity) (Object) this;
        if (self.getLevel() == null || stack == null || slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getItem(slot);
        if (ContainerChangedBridge.handleBlockEntity(self, slot, before, stack)) {
            ci.cancel();
        }
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void effectframework$onRemoveItem(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
        BaseContainerBlockEntity self = (BaseContainerBlockEntity) (Object) this;
        if (self.getLevel() == null || slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getItem(slot);
        int removed = Math.min(Math.max(count, 0), before.getCount());
        ItemStack after = before.copy();
        after.shrink(removed);
        if (ContainerChangedBridge.handleBlockEntity(self, slot, before, after)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "clearContent()V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onClearContent(CallbackInfo ci) {
        BaseContainerBlockEntity self = (BaseContainerBlockEntity) (Object) this;
        if (self.getLevel() == null) {
            return;
        }
        boolean cancelled = false;
        for (int slot = 0; slot < self.getContainerSize(); slot++) {
            ItemStack before = self.getItem(slot);
            if (before.isEmpty()) {
                continue;
            }
            if (ContainerChangedBridge.handleBlockEntity(self, slot, before, ItemStack.EMPTY)) {
                cancelled = true;
                break;
            }
        }
        if (cancelled) {
            ci.cancel();
        }
    }
}
