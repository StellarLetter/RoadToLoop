package me.stellarletter.enchants.expansion;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.enchant.EnchantmentUtil;
import me.stellarletter.enchants.network.CrimsonNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;

/** Layout and shared helpers for the expansion backpack; Paper version of the slot wiring. */
public final class ExpansionInventory {
    public static final int SLOTS = ExpansionData.SIZE;
    public static final int INVENTORY_SLOT_START = InventoryMenu.SHIELD_SLOT + 1;
    public static final int INVENTORY_SLOT_END = INVENTORY_SLOT_START + SLOTS;

    public static final int COLUMNS = 3;
    public static final int CELL = 18;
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

    public static int panelHeight(int capacity) {
        return PANEL_PADDING * 2 + rows(capacity) * CELL;
    }

    /**
     * Appends the expansion slots to a modded client's own inventory menu by swapping the
     * server's InventoryMenu for one with nine extra slots and re-sending the content.
     * No-mod clients never go through here.
     */
    public static void attachServerSlots(ServerPlayer player) {
        if (!CrimsonNetworking.hasModClient(player)) {
            return;
        }
        InventoryMenu old = player.inventoryMenu;
        if (PaperInventoryMenu.hasExpansionSlots(old)) {
            return;
        }
        PaperInventoryMenu replacement = new PaperInventoryMenu(player.getInventory(), true, player);
        replaceInventoryMenu(player, replacement);
        if (player.containerMenu == old) {
            player.containerMenu = replacement;
        }
        // 新菜单必须重新挂上本人的 ContainerListener / ContainerSynchronizer，否则后续
        // /give、拾取等只改服务端背包，客户端收不到任何同步包（初始 sendAllDataToRemote 也会是空操作）。
        player.initInventoryMenu();
    }

    private static void replaceInventoryMenu(ServerPlayer player, InventoryMenu replacement) {
        try {
            Field field = Player.class.getDeclaredField("inventoryMenu");
            field.setAccessible(true);
            field.set(player, replacement);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to attach expansion inventory slots", e);
        }
    }

    /** Kept for source compatibility with shared classes; only meaningful on PaperInventoryMenu. */
    public static void addSlot(AbstractContainerMenu menu, net.minecraft.world.inventory.Slot slot) {
        if (menu instanceof PaperInventoryMenu) {
            // addSlot is protected; PaperInventoryMenu adds its own slots in its constructor.
            throw new UnsupportedOperationException("Slots are added by PaperInventoryMenu's constructor");
        }
    }
}
