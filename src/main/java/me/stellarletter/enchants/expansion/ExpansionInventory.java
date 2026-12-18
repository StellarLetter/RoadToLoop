package me.stellarletter.enchants.expansion;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.enchant.EnchantmentUtil;
import me.stellarletter.enchants.mixin.AbstractContainerMenuInvoker;
import me.stellarletter.enchants.network.CrimsonNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Layout and shared helpers for showing the expansion backpack inside the vanilla player
 * inventory screen. Only modded clients get the extra inventory-menu slots; no-mod clients keep
 * the vanilla 46-slot inventory menu and use the chest-shaped command fallback instead.
 */
public final class ExpansionInventory {
    public static final int SLOTS = ExpansionData.SIZE;
    /** First vanilla inventory-menu slot index after the 46 vanilla slots. */
    public static final int INVENTORY_SLOT_START = InventoryMenu.SHIELD_SLOT + 1;
    public static final int INVENTORY_SLOT_END = INVENTORY_SLOT_START + SLOTS;

    /** Expansion slots are laid out as a 3-column grid to the right of the inventory window. */
    public static final int COLUMNS = 3;
    public static final int CELL = 18;
    /** Panel origin relative to the top-left of the vanilla 176x166 inventory window. */
    public static final int PANEL_LEFT = 176;
    public static final int PANEL_TOP = 76;
    public static final int PANEL_WIDTH = 70;
    public static final int PANEL_PADDING = 8;

    private ExpansionInventory() {
    }

    /** Capacity is always derived from the chestplate; identical on both logical sides. */
    public static int capacity(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        int level = EnchantmentUtil.level(player.level(), chest, ModInfo.enchantment("expansion"));
        return Math.min(ExpansionData.SIZE, Math.max(0, level) * 3);
    }

    public static int slotX(int index) {
        return PANEL_LEFT + PANEL_PADDING + (index % COLUMNS) * CELL;
    }

    public static int slotY(int index) {
        return PANEL_TOP + PANEL_PADDING + (index / COLUMNS) * CELL;
    }

    public static int rows(int capacity) {
        return (capacity + COLUMNS - 1) / COLUMNS;
    }

    /** The visible expansion area only covers the slots that are currently usable. */
    public static int panelHeight(int capacity) {
        return PANEL_PADDING * 2 + rows(capacity) * CELL;
    }

    /**
     * Appends the expansion slots to a modded client's own inventory menu. Called when the client
     * joins or respawns; no-mod clients never receive these slots, so their vanilla menu stays
     * 46 slots and every slot packet sent to them stays within that range.
     */
    public static void attachServerSlots(ServerPlayer player) {
        if (!CrimsonNetworking.hasModClient(player)) {
            return;
        }
        AbstractContainerMenu menu = player.inventoryMenu;
        if (!(menu instanceof ExpansionInventoryHost host) || host.roadtoloop$hasExpansionSlots()) {
            return;
        }
        ExpansionContainer container = new ExpansionContainer(player);
        for (int i = 0; i < SLOTS; i++) {
            addSlot(menu, new ExpansionInventorySlot(container, i, slotX(i), slotY(i),
                    () -> ExpansionStorage.capacity(player)));
        }
        host.roadtoloop$markExpansionSlots();
    }

    public static void addSlot(AbstractContainerMenu menu, Slot slot) {
        ((AbstractContainerMenuInvoker) menu).roadtoloop$addSlot(slot);
    }
}
