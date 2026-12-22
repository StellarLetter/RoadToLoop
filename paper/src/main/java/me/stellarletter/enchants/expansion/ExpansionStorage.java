package me.stellarletter.enchants.expansion;

import me.stellarletter.enchants.paper.PaperPlayerData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.NamespacedKey;

public final class ExpansionStorage {
    private static final NamespacedKey KEY = PaperPlayerData.key("expansion_inventory");

    private ExpansionStorage() {
    }

    public static void init() {
        // No registration needed on Paper; the PDC key is created lazily.
    }

    public static ExpansionData get(ServerPlayer player) {
        return PaperPlayerData.get(player, KEY, ExpansionData.CODEC, ExpansionData.EMPTY);
    }

    private static void store(ServerPlayer player, ExpansionData data) {
        PaperPlayerData.set(player, KEY, ExpansionData.CODEC, data);
    }

    public static int capacity(ServerPlayer player) {
        return ExpansionInventory.capacity(player);
    }

    public static ItemStack getItem(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= ExpansionData.SIZE) {
            return ItemStack.EMPTY;
        }
        return get(player).items().get(slot);
    }

    public static void setItem(ServerPlayer player, int slot, ItemStack stack) {
        if (slot < 0 || slot >= ExpansionData.SIZE) {
            return;
        }
        store(player, get(player).withItem(slot, stack));
    }

    /** Drops items that no longer fit after the chestplate or enchantment level changed. */
    public static void dropOverflow(ServerPlayer player) {
        int capacity = capacity(player);
        ExpansionData data = get(player);
        boolean changed = false;
        boolean dropped = false;
        ExpansionData result = data;
        for (int i = capacity; i < ExpansionData.SIZE; i++) {
            ItemStack stack = data.items().get(i);
            if (!stack.isEmpty()) {
                player.spawnAtLocation(player.level(), stack.copy());
                result = result.withItem(i, ItemStack.EMPTY);
                changed = true;
                dropped = true;
            }
        }
        if (changed) {
            store(player, result);
        }
        if (dropped) {
            player.sendOverlayMessage(Component.literal("扩容背包容量不足，超出容量的物品已掉落"));
        }
    }

    public static void dropAll(ServerPlayer player) {
        ExpansionData data = get(player);
        boolean changed = false;
        for (int i = 0; i < ExpansionData.SIZE; i++) {
            ItemStack stack = data.items().get(i);
            if (!stack.isEmpty()) {
                player.spawnAtLocation(player.level(), stack.copy());
                data = data.withItem(i, ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) {
            store(player, data);
        }
    }

    public static void clear(ServerPlayer player) {
        store(player, ExpansionData.EMPTY);
    }

    public static void onDeath(ServerPlayer player) {
        // Vanilla keepInventory gamerule decides whether the expansion items survive death.
        if (!player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY)) {
            dropAll(player);
        }
    }
}
