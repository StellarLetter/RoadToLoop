package me.stellarletter.enchants.client;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Second experience bar, drawn directly above the vanilla experience bar and below the health /
 * food / armor rows. Only the progress sprite is recoloured crimson.
 *
 * <p>Layout (all coordinates counted from the bottom of the GUI):
 * <ul>
 *   <li>vanilla experience bar: {@code height - 29} .. {@code height - 25}</li>
 *   <li>crimson experience bar: {@code height - 35} .. {@code height - 31}</li>
 *   <li>vanilla level number (after the unlock shift of {@link #VANILLA_NUMBER_SHIFT}):
 *       {@code height - 33} .. {@code height - 25}</li>
 *   <li>crimson level number: {@code height - 43} .. {@code height - 35}, centred directly above
 *       the vanilla number</li>
 *   <li>health / food row: {@code height - 45} .. {@code height - 37} (pushed up by
 *       {@link #STATUS_BAR_HEIGHT} through {@code HudStatusBarHeightRegistry})</li>
 *   <li>armor row: {@code height - 55} .. {@code height - 47}</li>
 * </ul>
 * The vanilla experience level number is drawn after this element (its layer is attached after
 * {@code VanillaHudElements.INFO_BAR}), so it is drawn on top of the crimson bar. After unlock the
 * vanilla number is translated down by {@link #VANILLA_NUMBER_SHIFT} in
 * {@code RoadToLoopClient}; the crimson number is centred one gap above it, so the two numbers
 * never overlap each other.
 */
public final class CrimsonHud implements HudElement {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("hud/experience_bar_background");
    private static final Identifier PROGRESS = ModInfo.id("hud/crimson_experience_bar_progress");
    private static final int BAR_WIDTH = 182;
    private static final int BAR_HEIGHT = 5;

    /** One pixel gap plus the bar height, i.e. how far the rows above the crimson bar move up. */
    public static final int STATUS_BAR_HEIGHT = BAR_HEIGHT + 1;

    /** The vanilla bar starts at {@code height - 29}; one pixel of gap sits above it. */
    private static final int BAR_Y_FROM_BOTTOM = 29 + STATUS_BAR_HEIGHT;

    /** Top of the vanilla level number before the unlock shift (vanilla: height - 35). */
    private static final int VANILLA_NUMBER_Y_FROM_BOTTOM = 35;

    /** How far the vanilla level number moves down while the crimson bar is shown. */
    public static final int VANILLA_NUMBER_SHIFT = 2;

    /** Vertical gap between the crimson level number and the vanilla level number below it. */
    private static final int NUMBER_STACK_GAP = 1;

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
        int x = width / 2 - BAR_WIDTH / 2;
        int y = height - BAR_Y_FROM_BOTTOM;

        graphics.blitSprite(GuiPipeline.TEXTURED, BACKGROUND, x, y, BAR_WIDTH, BAR_HEIGHT);
        int filled = Math.max(0, Math.min(BAR_WIDTH, Math.round(ClientCrimsonState.progress() * BAR_WIDTH)));
        if (filled > 0) {
            graphics.blitSprite(
                    GuiPipeline.TEXTURED,
                    PROGRESS,
                    BAR_WIDTH,
                    BAR_HEIGHT,
                    0,
                    0,
                    x,
                    y,
                    filled,
                    BAR_HEIGHT
            );
        }

        int level = ClientCrimsonState.level();
        boolean hasExperience = minecraft.gameMode != null && minecraft.gameMode.hasExperience();
        if (level > 0 && hasExperience) {
            Component text = Component.translatable("gui.experience.level", level);
            int numberY = height - VANILLA_NUMBER_Y_FROM_BOTTOM + VANILLA_NUMBER_SHIFT
                    - minecraft.font.lineHeight - NUMBER_STACK_GAP;
            drawLevelNumber(graphics, minecraft, text, (width - minecraft.font.width(text)) / 2, numberY);
        }
    }

    /**
     * Same centring, shadow offsets and colour as the vanilla experience level number, placed
     * directly above the (shifted) vanilla number.
     */
    private static void drawLevelNumber(GuiGraphicsExtractor graphics, Minecraft minecraft, Component text, int x, int y) {
        int color = 0xFFFF5555;
        graphics.text(minecraft.font, text, x + 1, y, 0xFF000000, false);
        graphics.text(minecraft.font, text, x - 1, y, 0xFF000000, false);
        graphics.text(minecraft.font, text, x, y + 1, 0xFF000000, false);
        graphics.text(minecraft.font, text, x, y - 1, 0xFF000000, false);
        graphics.text(minecraft.font, text, x, y, color, false);
    }
}
