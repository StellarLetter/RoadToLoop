package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.expansion.ExpansionInventoryHost;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Common marker for the player inventory menu; the client/server slot injection lives elsewhere. */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin implements ExpansionInventoryHost {
    @Unique
    private boolean roadtoloop$expansionSlots;

    @Override
    public boolean roadtoloop$hasExpansionSlots() {
        return this.roadtoloop$expansionSlots;
    }

    @Override
    public void roadtoloop$markExpansionSlots() {
        this.roadtoloop$expansionSlots = true;
    }
}
