package me.stellarletter.enchants.client;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.shelf.SpecialBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Furnace-like shelf screen for modded clients: a custom bookshelf top area with one slot and
 * the ordinary player inventory grid below. The underlying menu is the vanilla one-row chest
 * menu so no new menu type is registered/synced and no-mod clients can still join.
 */
public final class ShelfScreen extends AbstractContainerScreen<ChestMenu> {
    private static final Identifier FURNACE_TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final Identifier SHELF_PANEL_TEXTURE = ModInfo.id("textures/gui/shelf_panel.png");

    private static final int IMAGE_WIDTH = 176;
    private static final int IMAGE_HEIGHT = 166;
    private static final int PANEL_SIZE = 64;
    private static final int SLOT_SIZE = 18;
    private static final int PANEL_X = (IMAGE_WIDTH - PANEL_SIZE) / 2;
    private static final int PANEL_Y = 6;
    private static final int SLOT_X = PANEL_X + (PANEL_SIZE - SLOT_SIZE) / 2;
    private static final int SLOT_Y = PANEL_Y + (PANEL_SIZE - SLOT_SIZE) / 2;
    private static final int INVENTORY_LABEL_Y = 72;

    public ShelfScreen(ChestMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = INVENTORY_LABEL_Y;

        this.rebuildSlots();
        this.updateSlotWidgets();
    }

    /**
     * The client-side menu is a regular one-row chest menu. Reposition its visible slots to the
     * furnace layout and move the single shelf slot to the custom top area. Slot indices (and
     * therefore server synchronization) stay unchanged.
     */
    private void rebuildSlots() {
        Slot shelf = this.menu.slots.get(0);
        Slot shelfReplacement = new Slot(shelf.container, 0, SLOT_X, SLOT_Y, Slot.Section.CONTAINER) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SpecialBook.isSpecialBook(stack);
            }
        };
        shelfReplacement.index = 0;
        this.menu.slots.set(0, shelfReplacement);

        for (int menuIndex = 9; menuIndex < 36; menuIndex++) {
            Slot old = this.menu.slots.get(menuIndex);
            int local = menuIndex - 9;
            Slot replacement = new Slot(
                    old.container,
                    9 + local,
                    8 + (local % 9) * 18,
                    84 + (local / 9) * 18,
                    Slot.Section.INVENTORY
            );
            replacement.index = menuIndex;
            this.menu.slots.set(menuIndex, replacement);
        }

        for (int menuIndex = 36; menuIndex < 45; menuIndex++) {
            Slot old = this.menu.slots.get(menuIndex);
            int local = menuIndex - 36;
            Slot replacement = new Slot(
                    old.container,
                    local,
                    8 + local * 18,
                    142,
                    Slot.Section.HOTBAR
            );
            replacement.index = menuIndex;
            this.menu.slots.set(menuIndex, replacement);
        }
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
        super.extractBackground(graphics);
        int x = this.leftPos;
        int y = this.topPos;

        // Furnace frame and the ordinary lower player inventory grid.
        graphics.blit(
                GuiPipeline.TEXTURED,
                FURNACE_TEXTURE,
                x,
                y,
                0.0F,
                0.0F,
                IMAGE_WIDTH,
                IMAGE_HEIGHT,
                256,
                256
        );

        // Replace the furnace smelting area with the custom bookshelf panel.
        graphics.fill(x + 4, y + 4, x + 172, y + 80, 0xFFC6C6C6);

        int panelX = x + PANEL_X;
        int panelY = y + PANEL_Y;
        graphics.fill(panelX - 1, panelY - 1, panelX + PANEL_SIZE + 1, panelY + PANEL_SIZE + 1, 0xFF373737);
        graphics.blit(
                GuiPipeline.TEXTURED,
                SHELF_PANEL_TEXTURE,
                panelX,
                panelY,
                0.0F,
                0.0F,
                PANEL_SIZE,
                PANEL_SIZE,
                PANEL_SIZE,
                PANEL_SIZE
        );

        int slotX = x + SLOT_X;
        int slotY = y + SLOT_Y;
        graphics.fill(slotX - 1, slotY - 1, slotX + SLOT_SIZE + 1, slotY + SLOT_SIZE + 1, 0xFF373737);
        graphics.fill(slotX, slotY, slotX + SLOT_SIZE, slotY + SLOT_SIZE, 0xFF8B8B8B);
    }
}
