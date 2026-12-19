package me.stellarletter.enchants.invisibility;

import com.mojang.datafixers.util.Pair;
import me.stellarletter.enchants.ModInfo;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 只隐藏穿了隐身附魔的盔甲外观。
 *
 * <p>不施加 Invisibility，不隐藏玩家本体或其它盔甲；装备包过滤不依赖客户端 mod。</p>
 */
public final class InvisibleArmorVisibility {
    public static final ResourceKey<Enchantment> INVISIBILITY_ENCHANTMENT =
            ModInfo.enchantment("invisibility");

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };
    private static final int HEAD_BIT = 1;
    private static final int CHEST_BIT = 2;
    private static final int LEGS_BIT = 4;
    private static final int FEET_BIT = 8;
    private static final Map<UUID, Integer> LAST_ARMOR_MASKS = new HashMap<>();

    private InvisibleArmorVisibility() {
    }

    public static boolean hasInvisibilityEnchantment(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getEnchantments().keySet().stream()
                .anyMatch(holder -> holder.is(INVISIBILITY_ENCHANTMENT));
    }

    public static int armorMask(Player player) {
        int mask = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (hasInvisibilityEnchantment(player.getItemBySlot(slot))) {
                mask |= armorSlotBit(slot);
            }
        }
        return mask;
    }

    public static int armorSlotBit(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> HEAD_BIT;
            case CHEST -> CHEST_BIT;
            case LEGS -> LEGS_BIT;
            case FEET -> FEET_BIT;
            default -> 0;
        };
    }

    public static List<Pair<EquipmentSlot, ItemStack>> hideEnchantedArmor(
            List<Pair<EquipmentSlot, ItemStack>> slots
    ) {
        List<Pair<EquipmentSlot, ItemStack>> filtered = new ArrayList<>(slots.size());
        for (Pair<EquipmentSlot, ItemStack> pair : slots) {
            if (pair.getFirst().isArmor() && hasInvisibilityEnchantment(pair.getSecond())) {
                continue;
            }
            filtered.add(pair);
        }
        return filtered;
    }

    public static void tickServer(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            int mask = armorMask(player);
            Integer previous = LAST_ARMOR_MASKS.put(player.getUUID(), mask);
            if (previous == null) {
                previous = mask;
            }

            // 新变成隐藏的槽位补一个空装备包，清掉客户端上旧的可见盔甲；
            // 只是耐久变化时 mask 不变，不额外发包。
            int newlyHidden = mask & ~previous;
            if (newlyHidden != 0) {
                syncNewlyHiddenArmor(player, newlyHidden);
            }
        }
        prune(server);
    }

    private static void syncNewlyHiddenArmor(ServerPlayer player, int newlyHidden) {
        List<Pair<EquipmentSlot, ItemStack>> clear = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if ((newlyHidden & armorSlotBit(slot)) != 0) {
                clear.add(Pair.of(slot, ItemStack.EMPTY));
            }
        }
        if (clear.isEmpty()) {
            return;
        }

        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }

        ClientboundSetEquipmentPacket packet = new ClientboundSetEquipmentPacket(player.getId(), clear);
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (viewer.level() != player.level()) {
                continue;
            }
            // 包含穿戴者本人：本地玩家也是靠服务器下发的装备渲染的，这样第三视角也一致。
            viewer.connection.send(packet);
        }
    }

    private static void prune(MinecraftServer server) {
        if (LAST_ARMOR_MASKS.isEmpty()) {
            return;
        }
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
        }
        LAST_ARMOR_MASKS.keySet().removeIf(uuid -> !online.contains(uuid));
    }

    public static void forget(ServerPlayer player) {
        LAST_ARMOR_MASKS.remove(player.getUUID());
    }
}
