package me.stellarletter.enchants.cost;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/**
 * 物品上的代价标记：烙印（brand）与灼热（scorch）。
 *
 * <p>标记写在原版 {@code minecraft:custom_data} 里，不注册任何新的数据组件/物品，
 * 同时在原版 {@code minecraft:lore} 里追加对应的说明行，没装模组的客户端也能看到。</p>
 */
public final class ItemCosts {
    public static final String TAG_BRAND = "roadtoloop:brand";
    public static final String TAG_SCORCH = "roadtoloop:scorch";
    /** 烙印倍率的“半点半位”余数：保证长期平均正好是 0.5n+1 倍。 */
    public static final String TAG_BRAND_REMAINDER = "roadtoloop:brand_remainder";
    public static final String BRAND_LINE_KEY = "roadtoloop.cost.brand.line";
    public static final String SCORCH_LINE_KEY = "roadtoloop.cost.scorch.line";

    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_SYMBOLS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    private ItemCosts() {
    }

    public static int brandLevel(ItemStack stack) {
        return readLevel(stack, TAG_BRAND);
    }

    public static int scorchLevel(ItemStack stack) {
        return readLevel(stack, TAG_SCORCH);
    }

    private static int readLevel(ItemStack stack, String key) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return 0;
        }
        return data.copyTag().getInt(key).orElse(0);
    }

    /** 直接设置物品的烙印 / 灼热等级（0 表示移除），并同步更新 lore。 */
    public static void setCosts(ItemStack stack, int brandLevel, int scorchLevel) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        int brand = Math.max(0, brandLevel);
        int scorch = Math.max(0, scorchLevel);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (brand > 0) {
                tag.putInt(TAG_BRAND, brand);
            } else {
                tag.remove(TAG_BRAND);
            }
            if (scorch > 0) {
                tag.putInt(TAG_SCORCH, scorch);
            } else {
                tag.remove(TAG_SCORCH);
            }
            tag.remove(TAG_BRAND_REMAINDER);
        });
        updateLore(stack, brand, scorch);
    }

    /**
     * 烙印对一次耐久损耗的加成。倍率是 {@code 0.5n+1}，用“半点半位”余数累计，
     * 使长期平均正好为该倍率（例如烙印 I 每两次 1 点损耗合计 3 点，烙印 II 每次翻倍）。
     */
    public static int adjustDurabilityForBrand(ItemStack stack, int amount) {
        if (amount <= 0) {
            return amount;
        }
        int brand = brandLevel(stack);
        if (brand <= 0) {
            return amount;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        int remainder = data == null ? 0 : data.copyTag().getInt(TAG_BRAND_REMAINDER).orElse(0);
        long halfUnits = (long) amount * (brand + 2L) + remainder;
        long whole = halfUnits / 2L;
        int newRemainder = (int) (halfUnits % 2L);
        CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putInt(TAG_BRAND_REMAINDER, newRemainder));
        return (int) Math.min(whole, Integer.MAX_VALUE);
    }

    /**
     * 伊莱斯砧产出物品时调用：已有等级不会降低，新物品至少带上配置的等级。
     */
    public static void applyAnvilCosts(ItemStack result, int brandLevel, int scorchLevel) {
        if (result == null || result.isEmpty()) {
            return;
        }
        int brand = Math.max(brandLevel(result), Math.max(0, brandLevel));
        int scorch = Math.max(scorchLevel(result), Math.max(0, scorchLevel));
        setCosts(result, brand, scorch);
    }

    private static void updateLore(ItemStack stack, int brand, int scorch) {
        ItemLore existing = stack.get(DataComponents.LORE);
        List<Component> lines = new ArrayList<>();
        if (existing != null) {
            for (Component line : existing.lines()) {
                if (!isCostLine(line)) {
                    lines.add(line);
                }
            }
        }
        if (brand > 0) {
            lines.add(Component.translatableWithFallback(BRAND_LINE_KEY, "烙印 %s", roman(brand))
                    .withStyle(ChatFormatting.RED));
        }
        if (scorch > 0) {
            lines.add(Component.translatableWithFallback(SCORCH_LINE_KEY, "灼热 %s", roman(scorch))
                    .withStyle(ChatFormatting.RED));
        }
        if (lines.isEmpty()) {
            stack.remove(DataComponents.LORE);
        } else {
            stack.set(DataComponents.LORE, new ItemLore(lines));
        }
    }

    private static boolean isCostLine(Component line) {
        return line.getContents() instanceof TranslatableContents contents
                && (BRAND_LINE_KEY.equals(contents.getKey()) || SCORCH_LINE_KEY.equals(contents.getKey()));
    }

    public static String roman(int value) {
        if (value <= 0) {
            return "0";
        }
        if (value >= 4000) {
            return Integer.toString(value);
        }
        StringBuilder builder = new StringBuilder();
        int remaining = value;
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (remaining >= ROMAN_VALUES[i]) {
                builder.append(ROMAN_SYMBOLS[i]);
                remaining -= ROMAN_VALUES[i];
            }
        }
        return builder.toString();
    }
}
