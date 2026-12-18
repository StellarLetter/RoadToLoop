package me.stellarletter.enchants.potion;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 危险药水：在自己刷怪半径内自然生成的敌对生物，装备更好（按概率补装备 / 武器）。
 */
public final class DangerEquipment {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private DangerEquipment() {
    }

    public static void upgrade(Mob mob) {
        RandomSource random = mob.getRandom();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!mob.getItemBySlot(slot).isEmpty() || random.nextFloat() >= 0.5F) {
                continue;
            }
            mob.setItemSlot(slot, new ItemStack(armorFor(slot, random)));
            mob.setDropChance(slot, 0.05F);
        }
        if (mob.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty() && random.nextFloat() < 0.35F) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weaponFor(random)));
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.05F);
        }
    }

    private static Item armorFor(EquipmentSlot slot, RandomSource random) {
        float roll = random.nextFloat();
        int tier = roll < 0.35F ? 0 : roll < 0.6F ? 1 : roll < 0.8F ? 2 : roll < 0.92F ? 3 : 4;
        return switch (tier) {
            case 0 -> switch (slot) {
                case HEAD -> Items.LEATHER_HELMET;
                case CHEST -> Items.LEATHER_CHESTPLATE;
                case LEGS -> Items.LEATHER_LEGGINGS;
                default -> Items.LEATHER_BOOTS;
            };
            case 1 -> switch (slot) {
                case HEAD -> Items.CHAINMAIL_HELMET;
                case CHEST -> Items.CHAINMAIL_CHESTPLATE;
                case LEGS -> Items.CHAINMAIL_LEGGINGS;
                default -> Items.CHAINMAIL_BOOTS;
            };
            case 2 -> switch (slot) {
                case HEAD -> Items.IRON_HELMET;
                case CHEST -> Items.IRON_CHESTPLATE;
                case LEGS -> Items.IRON_LEGGINGS;
                default -> Items.IRON_BOOTS;
            };
            case 3 -> switch (slot) {
                case HEAD -> Items.GOLDEN_HELMET;
                case CHEST -> Items.GOLDEN_CHESTPLATE;
                case LEGS -> Items.GOLDEN_LEGGINGS;
                default -> Items.GOLDEN_BOOTS;
            };
            default -> switch (slot) {
                case HEAD -> Items.DIAMOND_HELMET;
                case CHEST -> Items.DIAMOND_CHESTPLATE;
                case LEGS -> Items.DIAMOND_LEGGINGS;
                default -> Items.DIAMOND_BOOTS;
            };
        };
    }

    private static Item weaponFor(RandomSource random) {
        return switch (random.nextInt(10)) {
            case 0, 1, 2 -> Items.STONE_SWORD;
            case 3, 4, 5 -> Items.IRON_SWORD;
            case 6, 7 -> Items.BOW;
            case 8 -> Items.CROSSBOW;
            default -> Items.DIAMOND_SWORD;
        };
    }
}
