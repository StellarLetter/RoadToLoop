package me.stellarletter.enchants.client;

import com.google.common.collect.Ordering;
import me.stellarletter.enchants.potion.PotionKind;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.List;

/**
 * 自定义药水状态的 HUD 图标：接在原版效果图标（{@code VanillaHudElements.MOB_EFFECTS}）之后，
 * 沿用原版 24×24 背景、25 像素间距与双行布局（增益在上、减益在下），图标借用原版效果贴图。
 */
public final class PotionEffectsHud implements HudElement {
    private static final Identifier EFFECT_BACKGROUND =
            Identifier.withDefaultNamespace("hud/effect_background");

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        List<ClientPotionState.Entry> entries = ClientPotionState.entries();
        if (entries.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        // 背包等打开时效果显示在界面上（EffectsInInventory），HUD 上不再重复画。
        if (minecraft.gui.screen() != null && minecraft.gui.screen().showsActiveEffects()) {
            return;
        }
        int beneficial = 0;
        int harmful = 0;
        for (MobEffectInstance instance : Ordering.natural().reverse().sortedCopy(minecraft.player.getActiveEffects())) {
            if (!instance.showIcon()) {
                continue;
            }
            if (instance.getEffect().value().isBeneficial()) {
                beneficial++;
            } else {
                harmful++;
            }
        }
        int top = 1 + (minecraft.isDemo() ? 15 : 0);
        for (ClientPotionState.Entry entry : entries) {
            PotionKind kind = entry.kind();
            boolean harmfulRow = kind.category() != MobEffectCategory.BENEFICIAL;
            int x = graphics.guiWidth();
            int y = top;
            if (harmfulRow) {
                harmful++;
                x -= 25 * harmful;
                y += 26;
            } else {
                beneficial++;
                x -= 25 * beneficial;
            }
            graphics.blitSprite(GuiPipeline.TEXTURED, EFFECT_BACKGROUND, x, y, 24, 24);
            graphics.blitSprite(GuiPipeline.TEXTURED, kind.iconSprite(), x + 3, y + 3, 18, 18);
        }
    }
}
