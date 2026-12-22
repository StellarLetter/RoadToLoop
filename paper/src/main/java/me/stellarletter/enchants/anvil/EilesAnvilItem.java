package me.stellarletter.enchants.anvil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/**
 * 「伊莱斯砧块」物品：不注册新物品，使用带 custom_data 的原版铁砧物品（无 mod 客户端也能正常显示）。
 * 放置时由 {@link EilesAnvilEvents} 拦截，世界实际放岩浆块并记为伊莱斯块；
 * 模组客户端通过同步的假方块状态看到新方块模型。
 */
public final class EilesAnvilItem {
    public static final String TAG = "roadtoloop_eiles_block";

    private EilesAnvilItem() {
    }

    public static ItemStack create() {
        ItemStack stack = new ItemStack(Items.ANVIL);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("伊莱斯砧").withStyle(ChatFormatting.RED));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(TAG, true));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatableWithFallback(
                        "roadtoloop.eiles_anvil.lore",
                        "放在四块铁砧上方，组成伊莱斯砧"
                ).withStyle(ChatFormatting.GRAY)
        )));
        return stack;
    }

    public static boolean isEilesBlock(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.ANVIL)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(TAG).orElse(false);
    }
}
