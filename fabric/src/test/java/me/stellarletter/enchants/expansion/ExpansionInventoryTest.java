package me.stellarletter.enchants.expansion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpansionInventoryTest {
    @Test
    void visibleAreaFollowsCapacity() {
        assertEquals(1, ExpansionInventory.rows(3));
        assertEquals(2, ExpansionInventory.rows(6));
        assertEquals(3, ExpansionInventory.rows(9));
        assertEquals(34, ExpansionInventory.panelHeight(3));
        assertEquals(52, ExpansionInventory.panelHeight(6));
        assertEquals(70, ExpansionInventory.panelHeight(9));
    }

    @Test
    void slotsFormThreeColumnGrid() {
        assertEquals(184, ExpansionInventory.slotX(0));
        assertEquals(84, ExpansionInventory.slotY(0));
        assertEquals(202, ExpansionInventory.slotX(1));
        assertEquals(84, ExpansionInventory.slotY(1));
        assertEquals(184, ExpansionInventory.slotX(3));
        assertEquals(102, ExpansionInventory.slotY(3));
        assertEquals(220, ExpansionInventory.slotX(8));
        assertEquals(120, ExpansionInventory.slotY(8));
    }

    @Test
    void expansionSlotsAreAppendedAfterVanillaInventoryMenuSlots() {
        assertEquals(46, ExpansionInventory.INVENTORY_SLOT_START);
        assertEquals(55, ExpansionInventory.INVENTORY_SLOT_END);
        for (int i = 0; i < ExpansionInventory.SLOTS; i++) {
            int x = ExpansionInventory.slotX(i);
            int y = ExpansionInventory.slotY(i);
            // Every slot must fit inside the panel's padded body.
            assertTrue(x >= ExpansionInventory.PANEL_LEFT + ExpansionInventory.PANEL_PADDING);
            assertTrue(x + 16 <= ExpansionInventory.PANEL_LEFT + ExpansionInventory.PANEL_WIDTH - ExpansionInventory.PANEL_PADDING);
            assertTrue(y >= ExpansionInventory.PANEL_TOP + ExpansionInventory.PANEL_PADDING);
            assertTrue(y + 16 <= ExpansionInventory.PANEL_TOP + 70 - ExpansionInventory.PANEL_PADDING);
        }
    }

    @Test
    void slotsBeyondCapacityAreInactiveAndLocked() {
        int[] capacity = {3};
        for (int i = 0; i < ExpansionInventory.SLOTS; i++) {
            ExpansionInventorySlot slot = new ExpansionInventorySlot(new net.minecraft.world.SimpleContainer(1), i, 0, 0,
                    () -> capacity[0]);
            assertEquals(i < 3, slot.usable());
            assertEquals(i < 3, slot.isActive());
            assertEquals(i < 3, slot.mayPickup(null));
        }

        capacity[0] = 0;
        ExpansionInventorySlot first = new ExpansionInventorySlot(new net.minecraft.world.SimpleContainer(1), 0, 0, 0,
                () -> capacity[0]);
        assertEquals(false, first.usable());
        assertEquals(false, first.isActive());
        assertEquals(false, first.mayPickup(null));
    }
}
