package me.stellarletter.enchants.table;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemAttributeModifiers.Display;

/**
 * 效率升格的数值补偿：物品仍显示并存储效率 VI / VII，但采矿速度按原版 VII / IX 计算。
 *
 * <p>原版效率的数值来自 {@code efficiency.json} 的 {@code levels_squared(+1)}，即等级² + 1：
 * VI = 37、VII = 50、VIII = 65、IX = 82。这里把差值（VI +13、VII +32）作为
 * {@code mining_efficiency} 的 {@code add_value} 修饰符写进物品的 {@code attribute_modifiers}
 * 组件，玩家装备该物品时由原版 {@code LivingEntity#collectEquipmentChanges} 应用到属性上，
 * 服务端与无 mod 客户端都按补偿后的速度挖掘。
 *
 * <p>该修饰符在物品组件里以 {@link ItemAttributeModifiers.Display#hidden()} 保存，提示框不显示这条
 * 额外属性行，因此无 mod 客户端也看不到它。
 */
public final class EfficiencyAscensionBonus {
    /** 效率附魔注册名（原版命名空间）。 */
    private static final Identifier EFFICIENCY_ID = Identifier.withDefaultNamespace("efficiency");
    /** 本模组补偿修饰符的固定 id，用于重算与清理。 */
    private static final Identifier MODIFIER_ID =
            Identifier.fromNamespaceAndPath(ModInfo.MOD_ID, "efficiency_ascension_bonus");

    private EfficiencyAscensionBonus() {
    }

    /**
     * @return 该效率等级对应的补偿值；等级 6 为 13，等级 7 为 32，其它等级为 0。
     */
    public static int bonusForLevel(int level) {
        return switch (level) {
            case 6 -> 13;
            case 7 -> 32;
            default -> 0;
        };
    }

    static Identifier modifierId() {
        return MODIFIER_ID;
    }

    /**
     * 按物品当前的效率等级重算补偿修饰符：等级为 6/7 时写入对应修饰符，否则移除。
     * 只操作 id 为 {@link #MODIFIER_ID} 的条目，不影响物品自带的其它属性修饰符。
     */
    public static void apply(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        int bonus = bonusForLevel(efficiencyLevel(stack));
        ItemAttributeModifiers current = stack.getOrDefault(
                DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        ItemAttributeModifiers updated = removeBonus(current);
        if (bonus != 0) {
            AttributeModifier modifier = new AttributeModifier(
                    MODIFIER_ID, bonus, AttributeModifier.Operation.ADD_VALUE);
            ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
            updated.modifiers().forEach(entry ->
                    builder.add(entry.attribute(), entry.modifier(), entry.slot(), entry.display()));
            builder.add(Attributes.MINING_EFFICIENCY, modifier, EquipmentSlotGroup.MAINHAND, Display.hidden());
            updated = builder.build();
        }
        if (!updated.equals(current)) {
            stack.set(DataComponents.ATTRIBUTE_MODIFIERS, updated);
        }
    }

    /**
     * 修正一个玩家背包里的所有物品（含快捷栏、护甲、副手、主手），返回被改动的物品数量。
     */
    public static int applyToInventory(Player player) {
        Inventory inventory = player.getInventory();
        int changed = 0;
        int size = inventory.getContainerSize();
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemAttributeModifiers before = stack.getOrDefault(
                    DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            apply(stack);
            ItemAttributeModifiers after = stack.getOrDefault(
                    DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            if (!before.equals(after)) {
                inventory.setItem(slot, stack);
                changed++;
            }
        }
        return changed;
    }

    private static ItemAttributeModifiers removeBonus(ItemAttributeModifiers modifiers) {
        if (modifiers.modifiers().stream().noneMatch(entry -> entry.modifier().is(MODIFIER_ID))) {
            return modifiers;
        }
        return new ItemAttributeModifiers(modifiers.modifiers().stream()
                .filter(entry -> !entry.modifier().is(MODIFIER_ID))
                .toList());
    }

    /**
     * 读取物品附魔组件里效率的等级；没有效率附魔时返回 0。
     */
    static int efficiencyLevel(ItemStack stack) {
        return stack.getEnchantments().entrySet().stream()
                .filter(entry -> entry.getKey().unwrapKey()
                        .map(key -> key.identifier().equals(EFFICIENCY_ID))
                        .orElse(false))
                .mapToInt(entry -> entry.getIntValue())
                .findFirst()
                .orElse(0);
    }
}
