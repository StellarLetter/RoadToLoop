package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ExpansionInventoryClient;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client side of the inventory integration: the local player's inventory menu always carries nine
 * client slots at the same indices as the server's slots (the server only appends them for modded
 * clients). In an integrated server the client mixin is also loaded, hence the ServerPlayer guard.
 */
@Mixin(InventoryMenu.class)
public abstract class InventoryMenuClientMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void roadtoloop$attachClientSlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        if (owner instanceof ServerPlayer) {
            return;
        }
        ExpansionInventoryClient.attachInventorySlots((InventoryMenu) (Object) this, owner);
    }
}
