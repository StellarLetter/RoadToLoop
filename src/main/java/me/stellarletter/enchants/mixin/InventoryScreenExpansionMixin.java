package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ExpansionInventoryClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the expansion area right of the vanilla inventory window, sized to the current capacity. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenExpansionMixin {
    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void roadtoloop$drawExpansionArea(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
        ExpansionInventoryClient.drawExpansionArea(graphics, screen.roadtoloop$leftPos(),
                screen.roadtoloop$topPos(), ExpansionInventoryClient.currentCapacity());
    }
}
