package com.roadtoloop.enchants.expansion;

import com.roadtoloop.enchants.ModInfo;
import com.roadtoloop.enchants.enchant.EnchantmentUtil;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;

public final class ExpansionStorage {
    public static final AttachmentType<ExpansionData> EXPANSION = AttachmentRegistry.<ExpansionData>builder()
            .initializer(() -> ExpansionData.EMPTY)
            .persistent(ExpansionData.CODEC)
            .copyOnDeath()
            .buildAndRegister(ModInfo.id("expansion_inventory"));

    private ExpansionStorage() {
    }

    public static void init() {
        // Forces class loading so the attachment type is registered before player data is read.
    }

    public static ExpansionData get(ServerPlayer player) {
        return player.getAttachedOrCreate(EXPANSION);
    }

    public static int capacity(ServerPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        int level = EnchantmentUtil.level(player.level(), chest, ModInfo.enchantment("expansion"));
        return Math.min(ExpansionData.SIZE, Math.max(0, level) * 3);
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
        ExpansionData data = get(player).withItem(slot, stack);
        player.setAttached(EXPANSION, data);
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
            player.setAttached(EXPANSION, result);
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
            player.setAttached(EXPANSION, data);
        }
    }

    public static void clear(ServerPlayer player) {
        player.setAttached(EXPANSION, ExpansionData.EMPTY);
    }

    public static void onDeath(ServerPlayer player) {
        if (!player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
            dropAll(player);
        }
    }
}
