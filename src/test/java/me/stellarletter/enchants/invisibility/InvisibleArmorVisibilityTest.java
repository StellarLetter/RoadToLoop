package me.stellarletter.enchants.invisibility;

import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InvisibleArmorVisibilityTest {
    @Test
    void armorSlotsUseDistinctBits() {
        assertEquals(1, InvisibleArmorVisibility.armorSlotBit(EquipmentSlot.HEAD));
        assertEquals(2, InvisibleArmorVisibility.armorSlotBit(EquipmentSlot.CHEST));
        assertEquals(4, InvisibleArmorVisibility.armorSlotBit(EquipmentSlot.LEGS));
        assertEquals(8, InvisibleArmorVisibility.armorSlotBit(EquipmentSlot.FEET));
    }

    @Test
    void nonArmorSlotsDoNotGetABit() {
        assertEquals(0, InvisibleArmorVisibility.armorSlotBit(EquipmentSlot.MAINHAND));
        assertEquals(0, InvisibleArmorVisibility.armorSlotBit(EquipmentSlot.OFFHAND));
    }

    @Test
    void enchantmentIdStaysInRoadToLoopNamespace() {
        assertEquals("roadtoloop:invisibility",
                InvisibleArmorVisibility.INVISIBILITY_ENCHANTMENT.identifier().toString());
    }
}
