package com.cosmos.enchants.client;

import com.cosmos.enchants.shelf.SpecialBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Modded-client shelf screen. It uses the ordinary vanilla one-row chest menu (so no new menu
 * type is registered or synced and no-mod clients can still join), but hides the eight locked
 * container slots and centers the single usable shelf slot.
 */
public final class ShelfChestScreen extends AbstractContainerScreen<ChestMenu> {
    public ShelfChestScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 132);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 38;

        Slot old = this.menu.slots.get(0);
        this.menu.slots.set(0, new Slot(old.container, old.index, 80, 18, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SpecialBook.isSpecialBook(stack);
            }
        });
        this.updateSlotWidgets();
    }

    @Override
    protected void updateSlotWidgets() {
        List<SlotWidget> widgets = new ArrayList<>();
        Minecraft minecraft = Minecraft.getInstance();
        for (int i = 0; i < this.menu.slots.size(); i++) {
            if (i > 0 && i < 9) {
                continue;
            }
            Slot slot = this.menu.slots.get(i);
            widgets.add(new SlotWidget(
                    slot,
                    minecraft,
                    this.imageWidth,
                    this.leftPos,
                    this.topPos,
                    SlotWidget.defaultTooltip(minecraft)
            ));
        }
        this.setSlotWidgets(widgets);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.fill(x - 1, y - 1, x + this.imageWidth + 1, y + this.imageHeight + 1, 0xFF000000);
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFFC6C6C6);

        for (int i = 0; i < this.menu.slots.size(); i++) {
            if (i > 0 && i < 9) {
                continue;
            }
            Slot slot = this.menu.slots.get(i);
            int sx = x + slot.x;
            int sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF373737);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
        }
    }
}
