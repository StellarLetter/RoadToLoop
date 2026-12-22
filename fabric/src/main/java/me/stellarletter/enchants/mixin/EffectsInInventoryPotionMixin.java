package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ClientPotionState;
import me.stellarletter.enchants.potion.ModPotions;
import me.stellarletter.enchants.potion.PotionKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.List;

/**
 * 背包界面右侧：在原版效果面板下方追加自定义药水状态行（原版背景、同行距、同字体与配色）。
 */
@Mixin(EffectsInInventory.class)
public abstract class EffectsInInventoryPotionMixin {
    private static final Identifier ROADTOLOOP_EFFECT_BACKGROUND =
            Identifier.withDefaultNamespace("container/inventory/effect_background");

    @Shadow
    @Final
    private AbstractContainerScreen<?> screen;

    @Shadow
    @Final
    private Minecraft minecraft;

    // 注意：原版在没有任何原版效果时会在方法开头提前 return（字节码里有两个 return，TAIL 只会
    // 落在最后那个 return 前），所以必须注入在 HEAD，才能做到只有自定义状态时也显示。
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void roadtoloop$customPotionRows(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        List<ClientPotionState.Entry> entries = ClientPotionState.entries();
        if (entries.isEmpty() || minecraft.player == null || minecraft.level == null) {
            return;
        }
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) screen;
        int x0 = accessor.roadtoloop$leftPos() + accessor.roadtoloop$imageWidth() + 2;
        int availableWidth = screen.width - x0;
        if (availableWidth < 32) {
            return;
        }
        int maxWidth = availableWidth >= 120 ? availableWidth - 7 : 32;
        Collection<MobEffectInstance> active = minecraft.player.getActiveEffects();
        int vanillaCount = active.size();
        int vanillaStep = 33;
        if (vanillaCount > 5) {
            vanillaStep = 132 / (vanillaCount - 1);
        }
        int total = vanillaCount + entries.size();
        int yStep = 33;
        if (total > 5) {
            yStep = 132 / (total - 1);
        }
        int y = accessor.roadtoloop$topPos() + vanillaStep * vanillaCount;
        Font font = screen.getFont();
        float tickRate = minecraft.level.tickRateManager().tickrate();
        for (ClientPotionState.Entry entry : entries) {
            PotionKind kind = entry.kind();
            Component name = ModPotions.effectName(kind);
            Component duration = MobEffectUtil.formatDuration(
                    new MobEffectInstance(MobEffects.LUCK, entry.ticks()), 1.0F, tickRate);
            int nameWidth = 32 + font.width(name) + 7;
            int durationWidth = 32 + font.width(duration) + 7;
            int textureWidth = Math.min(maxWidth, Math.max(nameWidth, durationWidth));
            graphics.blitSprite(GuiPipeline.TEXTURED, ROADTOLOOP_EFFECT_BACKGROUND, x0, y, textureWidth, 32);
            int textX = x0 + 32;
            int textY = y + 7;
            int maxTextWidth = textureWidth - 32 - 7;
            if (maxTextWidth > 0) {
                FormattedCharSequence text = font.width(name) > maxTextWidth
                        ? ComponentRenderUtils.clipText(name, font, maxTextWidth)
                        : name.getVisualOrderText();
                graphics.text(font, text, textX, textY, -1);
                graphics.text(font, duration, textX, textY + 9, -8355712);
            }
            graphics.blitSprite(GuiPipeline.TEXTURED, kind.iconSprite(), x0 + 7, y + 7, 18, 18);
            y += yStep;
        }
    }
}
