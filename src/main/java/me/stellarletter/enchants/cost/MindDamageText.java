package me.stellarletter.enchants.cost;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * 心灵损伤的文字乱码：使用原版「§k / 乱码」样式（Style#withObfuscated）。
 * 服务端把要发给该玩家的文字统一改成乱码，并把他输入/编辑的文字先变成乱码再保存。
 */
public final class MindDamageText {
    private MindDamageText() {
    }

    /** 只保留纯文本内容，再套上原版的乱码样式（所有字符都会被客户端随机化成乱码字形）。 */
    public static Component garble(Component component) {
        Style style = component.getStyle().withObfuscated(true);
        return Component.literal(component.getString()).setStyle(style);
    }

    /** 用于告示牌等只有字符串的位置。 */
    public static Component garble(String text) {
        return Component.literal(text).withStyle(ChatFormatting.OBFUSCATED);
    }
}
