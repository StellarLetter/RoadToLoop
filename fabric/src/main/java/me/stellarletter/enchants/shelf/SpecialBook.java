package me.stellarletter.enchants.shelf;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * The special book is a vanilla book carrying custom data. Keeping it a vanilla item is
 * deliberate: clients without the mod must still be able to join and use the shelf menu.
 */
public final class SpecialBook {
    public static final String TAG = "roadtoloop_special_book";

    private SpecialBook() {
    }

    public static ItemStack create() {
        ItemStack stack = new ItemStack(Items.BOOK);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("特殊书").withStyle(ChatFormatting.RED));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(TAG, true));
        return stack;
    }

    public static boolean isSpecialBook(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.BOOK)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(TAG).orElse(false);
    }
}
