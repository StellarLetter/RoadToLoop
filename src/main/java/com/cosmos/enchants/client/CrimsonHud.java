package com.cosmos.enchants.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class CrimsonHud implements HudElement {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (!ClientCrimsonState.absorbed()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int x = width / 2 - 91;
        int y = height - 43;
        int barWidth = 182;
        int barHeight = 5;
        graphics.fill(x - 1, y - 1, x + barWidth + 1, y + barHeight + 1, 0xCC000000);
        graphics.fill(x, y, x + barWidth, y + barHeight, 0xFF330000);
        int fill = Math.max(0, Math.min(barWidth, Math.round(barWidth * ClientCrimsonState.progress())));
        if (fill > 0) {
            graphics.fill(x, y, x + fill, y + barHeight, 0xFFFF3333);
        }
        graphics.centeredText(
                minecraft.font,
                Component.literal("猩红 " + ClientCrimsonState.level()),
                width / 2,
                y - 11,
                0xFFFF6666
        );
    }
}
