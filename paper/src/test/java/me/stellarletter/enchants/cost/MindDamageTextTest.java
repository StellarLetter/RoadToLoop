package me.stellarletter.enchants.cost;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MindDamageTextTest {
    @Test
    void garblePreservesPlainTextAndSetsObfuscatedStyle() {
        Component source = Component.literal("hello");
        Component garbled = MindDamageText.garble(source);
        assertEquals("hello", garbled.getString());
        assertTrue(garbled.getStyle().isObfuscated());
    }

    @Test
    void garbleStringUsesVanillaObfuscatedFormatting() {
        Component garbled = MindDamageText.garble("abc");
        assertEquals("abc", garbled.getString());
        assertTrue(garbled.getStyle().isObfuscated());
    }
}
