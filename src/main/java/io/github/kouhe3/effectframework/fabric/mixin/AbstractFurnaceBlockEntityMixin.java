package io.github.kouhe3.effectframework.fabric.mixin;

import io.github.kouhe3.effectframework.fabric.bridge.ContainerChangedBridge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    @Inject(method = "setItem(ILnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void effectframework$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        AbstractFurnaceBlockEntity self = (AbstractFurnaceBlockEntity) (Object) this;
        if (self.getLevel() == null || stack == null || slot < 0 || slot >= self.getContainerSize()) {
            return;
        }
        ItemStack before = self.getItem(slot);
        if (ContainerChangedBridge.handleBlockEntity(self, slot, before, stack)) {
            ci.cancel();
        }
    }
}
