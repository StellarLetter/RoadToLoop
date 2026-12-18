package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ExpansionInventoryClient;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Treats clicks on the expansion area as inside the inventory screen instead of outside clicks. */
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
public abstract class AbstractContainerScreenExpansionMixin {
    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$includeExpansionArea(double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof InventoryScreen) {
            AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
            int capacity = ExpansionInventoryClient.currentCapacity();
            if (ExpansionInventoryClient.isInsideExpansionArea(screen.roadtoloop$leftPos(),
                    screen.roadtoloop$topPos(), mouseX, mouseY, capacity)) {
                cir.setReturnValue(false);
            }
        }
    }
}
