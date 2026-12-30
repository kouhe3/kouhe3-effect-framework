package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.ContainerChangedBridge;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow
    @Final
    public Player player;

    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        Inventory self = (Inventory) (Object) this;
        if (stack == null || slot < 0) {
            return;
        }
        ItemStack before = slot < self.getContainerSize() ? self.getItem(slot) : ItemStack.EMPTY;
        if (ContainerChangedBridge.handlePlayerInventory(player, slot, before, stack)) {
            ci.cancel();
        }
    }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void effectframework$onRemoveItem(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
        Inventory self = (Inventory) (Object) this;
        if (slot < 0) {
            return;
        }
        ItemStack before = slot < self.getContainerSize() ? self.getItem(slot) : ItemStack.EMPTY;
        int removed = Math.min(Math.max(count, 0), before.getCount());
        ItemStack after = before.copy();
        after.shrink(removed);
        if (ContainerChangedBridge.handlePlayerInventory(player, slot, before, after)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "removeItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onRemoveItem(ItemStack stack, CallbackInfo ci) {
        Inventory self = (Inventory) (Object) this;
        if (stack == null || stack.isEmpty()) {
            return;
        }
        for (int slot = 0; slot < self.getContainerSize(); slot++) {
            if (self.getItem(slot) == stack) {
                if (ContainerChangedBridge.handlePlayerInventory(player, slot, stack, ItemStack.EMPTY)) {
                    ci.cancel();
                }
                return;
            }
        }
    }

    @Inject(method = "clearContent()V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onClearContent(CallbackInfo ci) {
        Inventory self = (Inventory) (Object) this;
        boolean cancelled = false;
        for (int slot = 0; slot < self.getContainerSize(); slot++) {
            ItemStack before = self.getItem(slot);
            if (before.isEmpty()) {
                continue;
            }
            if (ContainerChangedBridge.handlePlayerInventory(player, slot, before, ItemStack.EMPTY)) {
                cancelled = true;
                break;
            }
        }
        if (cancelled) {
            ci.cancel();
        }
    }
}
