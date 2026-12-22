package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.EnchantTableCrimson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.inventory.EnchantmentOptionButton;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders the special offer row the way vanilla renders an ordinary row, with two extra crimson
 * numbers: the crimson level requirement is drawn left of the vanilla green level requirement, and
 * the per-use crimson cost (1/2/3) is drawn beside the level icon on the left. Disabled rows keep
 * the vanilla disabled sprites and colours.
 */
@Mixin(EnchantmentOptionButton.class)
public abstract class EnchantmentOptionButtonMixin {
    private static final WidgetSprites ROADTOOLOOP_SLOT_SPRITES = new WidgetSprites(
            Identifier.withDefaultNamespace("container/enchanting_table/enchantment_slot"),
            Identifier.withDefaultNamespace("container/enchanting_table/enchantment_slot_disabled"),
            Identifier.withDefaultNamespace("container/enchanting_table/enchantment_slot_highlighted")
    );

    private static final Identifier[] ROADTOOLOOP_ENABLED_LEVEL_SPRITES = new Identifier[]{
            Identifier.withDefaultNamespace("container/enchanting_table/level_1"),
            Identifier.withDefaultNamespace("container/enchanting_table/level_2"),
            Identifier.withDefaultNamespace("container/enchanting_table/level_3")
    };

    private static final Identifier[] ROADTOOLOOP_DISABLED_LEVEL_SPRITES = new Identifier[]{
            Identifier.withDefaultNamespace("container/enchanting_table/level_1_disabled"),
            Identifier.withDefaultNamespace("container/enchanting_table/level_2_disabled"),
            Identifier.withDefaultNamespace("container/enchanting_table/level_3_disabled")
    };

    @Shadow
    @Final
    private EnchantmentMenu menu;

    @Shadow
    @Final
    private int index;

    @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$renderCrimsonOffer(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (!EnchantTableCrimson.isSpecial(this.menu, this.index)) {
            return;
        }
        AbstractWidget widget = (AbstractWidget) (Object) this;
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        graphics.blitSprite(
                GuiPipeline.TEXTURED,
                ROADTOOLOOP_SLOT_SPRITES.get(widget.isActive(), widget.isHighlighted()),
                widget.getX(),
                widget.getY(),
                widget.getWidth(),
                widget.getHeight()
        );
        int requirement = this.menu.costs[this.index];
        if (requirement != 0) {
            boolean active = widget.isActive();
            String costText = Integer.toString(EnchantTableCrimson.cost(this.index));
            String requirementText = Integer.toString(requirement);
            int costWidth = font.width(costText);
            int requirementWidth = font.width(requirementText);
            int left = widget.getX();
            int top = widget.getY();
            int textTop = top + 2;
            // Same right edge as vanilla's requirement number.
            int requirementX = left + 20 + 86 - requirementWidth;
            int crimsonRequirementX = requirementX - requirementWidth - 2;
            int glyphStart = left + 20 + costWidth + 2;
            int glyphWidth = crimsonRequirementX - glyphStart - 2;
            int crimsonColor = active ? EnchantTableCrimson.ACTIVE_TEXT_COLOR : -12550384;
            int vanillaColor = active ? -8323296 : -12550384;
            int glyphColor = active ? (widget.isHighlighted() ? -128 : -9937334) : -13357275;

            graphics.blitSprite(
                    GuiPipeline.TEXTURED,
                    active
                            ? ROADTOOLOOP_ENABLED_LEVEL_SPRITES[this.index]
                            : ROADTOOLOOP_DISABLED_LEVEL_SPRITES[this.index],
                    left + 1,
                    top,
                    16,
                    16
            );
            // Crimson cost per use, beside the 1/2/3 level icon.
            graphics.text(font, costText, left + 18, textTop + 7, crimsonColor);
            if (glyphWidth >= EnchantTableCrimson.MIN_GLYPH_WIDTH) {
                FormattedText message = EnchantmentNames.getInstance().getRandomName(font, glyphWidth);
                graphics.textWithWordWrap(font, message, glyphStart, textTop, glyphWidth, glyphColor, false);
            }
            // Crimson level requirement, left of the vanilla green requirement.
            graphics.text(font, requirementText, crimsonRequirementX, textTop + 7, crimsonColor);
            graphics.text(font, requirementText, requirementX, textTop + 7, vanillaColor);
        }
        ci.cancel();
    }
}
