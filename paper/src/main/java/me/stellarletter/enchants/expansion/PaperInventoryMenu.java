package me.stellarletter.enchants.expansion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Server-side inventory menu with the nine expansion slots appended. Built when a modded client
 * completes the handshake and swapped in for the player's vanilla menu; the client mod already
 * carries matching slots at the same indices.
 */
public final class PaperInventoryMenu extends InventoryMenu {
    public PaperInventoryMenu(Inventory inventory, boolean active, Player owner) {
        super(inventory, active, owner);
        if (owner instanceof ServerPlayer player) {
            ExpansionContainer container = new ExpansionContainer(player);
            for (int i = 0; i < ExpansionData.SIZE; i++) {
                addSlot(new ExpansionInventorySlot(container, i,
                        ExpansionInventory.slotX(i), ExpansionInventory.slotY(i),
                        () -> ExpansionStorage.capacity(player)));
            }
        }
    }

    public static boolean hasExpansionSlots(InventoryMenu menu) {
        return menu instanceof PaperInventoryMenu;
    }
}
