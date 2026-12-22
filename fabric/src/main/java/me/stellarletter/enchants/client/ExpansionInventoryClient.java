package me.stellarletter.enchants.client;

import me.stellarletter.enchants.expansion.ExpansionData;
import me.stellarletter.enchants.expansion.ExpansionInventory;
import me.stellarletter.enchants.expansion.ExpansionInventoryHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Client-only side of the expansion area that is drawn to the right of the vanilla player
 * inventory window. The panel body, border and slot backgrounds are blitted straight from the
 * vanilla inventory texture's own border/slot pixels, so no new textures or colours are introduced.
 */
public final class ExpansionInventoryClient {
    private static final Identifier INVENTORY_TEXTURE = AbstractContainerScreen.INVENTORY_LOCATION;
    private static final int TEXTURE_SIZE = 256;

    // Vanilla inventory texture strips (within 256x256) used to extend the window border.
    private static final int TOP_U = 40;
    private static final int TOP_V = 0;
    private static final int TOP_TILE_W = 16;
    private static final int TOP_TILE_H = 3;
    private static final int BOTTOM_U = 40;
    private static final int BOTTOM_V = 163;
    private static final int BOTTOM_TILE_W = 16;
    private static final int BOTTOM_TILE_H = 3;
    private static final int RIGHT_U = 173;
    private static final int RIGHT_V = 40;
    private static final int RIGHT_TILE_W = 3;
    private static final int RIGHT_TILE_H = 16;
    // Interior body colour of the vanilla inventory window.
    private static final int BODY_COLOR = 0xFFC6C6C6;
    private static final int CORNER = 6;
    // A single vanilla inventory slot cell (frame included), copied from the main inventory grid.
    private static final int SLOT_TILE_U = 7;
    private static final int SLOT_TILE_V = 83;
    private static final int SLOT_TILE_SIZE = 18;

    private ExpansionInventoryClient() {
    }

    /** Appends the nine display slots to the local player's inventory menu. */
    public static void attachInventorySlots(InventoryMenu menu, Player owner) {
        if (menu instanceof ExpansionInventoryHost host && host.roadtoloop$hasExpansionSlots()) {
            return;
        }
        SimpleContainer container = new SimpleContainer(ExpansionData.SIZE);
        for (int i = 0; i < ExpansionData.SIZE; i++) {
            ExpansionInventory.addSlot(menu, new ClientExpansionInventorySlot(container, i,
                    ExpansionInventory.slotX(i), ExpansionInventory.slotY(i),
                    () -> ExpansionInventory.capacity(owner)));
        }
        ((ExpansionInventoryHost) menu).roadtoloop$markExpansionSlots();
    }

    public static int currentCapacity() {
        Player player = Minecraft.getInstance().player;
        return player == null ? 0 : ExpansionInventory.capacity(player);
    }

    /** Whether the mouse position belongs to the drawn expansion area. */
    public static boolean isInsideExpansionArea(int leftPos, int topPos, double mouseX, double mouseY, int capacity) {
        if (capacity <= 0) {
            return false;
        }
        int x0 = leftPos + ExpansionInventory.PANEL_LEFT;
        int y0 = topPos + ExpansionInventory.PANEL_TOP;
        return mouseX >= x0 && mouseX < x0 + ExpansionInventory.PANEL_WIDTH
                && mouseY >= y0 && mouseY < y0 + ExpansionInventory.panelHeight(capacity);
    }

    public static void drawExpansionArea(GuiGraphicsExtractor graphics, int leftPos, int topPos, int capacity) {
        if (capacity <= 0) {
            return;
        }
        int x0 = leftPos + ExpansionInventory.PANEL_LEFT;
        int y0 = topPos + ExpansionInventory.PANEL_TOP;
        int width = ExpansionInventory.PANEL_WIDTH;
        int height = ExpansionInventory.panelHeight(capacity);

        // Flat body, matching the vanilla window's interior colour.
        graphics.fill(x0 + 3, y0 + 3, x0 + width - 3, y0 + height - 3, BODY_COLOR);

        // Top/bottom borders between the two right-hand corners.
        tileHorizontal(graphics, TOP_U, TOP_V, TOP_TILE_W, TOP_TILE_H,
                x0 + CORNER, y0, width - CORNER * 2);
        tileHorizontal(graphics, BOTTOM_U, BOTTOM_V, BOTTOM_TILE_W, BOTTOM_TILE_H,
                x0 + CORNER, y0 + height - BOTTOM_TILE_H, width - CORNER * 2);

        // Left border (vanilla left edge) and right border (vanilla right edge) between the corners.
        tileVertical(graphics, 0, 40, 3, 16, x0, y0 + CORNER, height - CORNER * 2);
        tileVertical(graphics, RIGHT_U, RIGHT_V, RIGHT_TILE_W, RIGHT_TILE_H,
                x0 + width - RIGHT_TILE_W, y0 + CORNER, height - CORNER * 2);

        // Rounded corners copied one for one from the vanilla inventory window.
        blit(graphics, 0, 0, CORNER, CORNER, x0, y0);
        blit(graphics, 176 - CORNER, 0, CORNER, CORNER, x0 + width - CORNER, y0);
        blit(graphics, 0, 166 - CORNER, CORNER, CORNER, x0, y0 + height - CORNER);
        blit(graphics, 176 - CORNER, 166 - CORNER, CORNER, CORNER, x0 + width - CORNER, y0 + height - CORNER);

        // Slot backgrounds for exactly the usable slots.
        for (int i = 0; i < capacity; i++) {
            blit(graphics, SLOT_TILE_U, SLOT_TILE_V, SLOT_TILE_SIZE, SLOT_TILE_SIZE,
                    leftPos + ExpansionInventory.slotX(i) - 1, topPos + ExpansionInventory.slotY(i) - 1);
        }
    }

    private static void tileHorizontal(GuiGraphicsExtractor graphics, int u, int v, int tileWidth, int tileHeight,
                                       int x, int y, int totalWidth) {
        int remaining = totalWidth;
        int cursor = x;
        while (remaining > 0) {
            int part = Math.min(tileWidth, remaining);
            blit(graphics, u, v, part, tileHeight, cursor, y);
            cursor += part;
            remaining -= part;
        }
    }

    private static void tileVertical(GuiGraphicsExtractor graphics, int u, int v, int tileWidth, int tileHeight,
                                     int x, int y, int totalHeight) {
        int remaining = totalHeight;
        int cursor = y;
        while (remaining > 0) {
            int part = Math.min(tileHeight, remaining);
            blit(graphics, u, v, tileWidth, part, x, cursor);
            cursor += part;
            remaining -= part;
        }
    }

    private static void blit(GuiGraphicsExtractor graphics, int u, int v, int width, int height, int x, int y) {
        graphics.blit(GuiPipeline.TEXTURED, INVENTORY_TEXTURE, x, y, (float) u, (float) v,
                width, height, width, height, TEXTURE_SIZE, TEXTURE_SIZE);
    }
}
