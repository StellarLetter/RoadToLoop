package me.stellarletter.enchants.client;

import me.stellarletter.enchants.potion.ModPotions;
import me.stellarletter.enchants.potion.PotionKind;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.function.Consumer;

/**
 * 装了模组的客户端：把自定义药水物品的标记效果换成本模组的效果名与正确时长，
 * 原版客户端仍看到普通的“修改过的原版药水”提示（标记表现为隐形幸运）。
 */
public final class ClientPotionTooltip {
    private ClientPotionTooltip() {
    }

    /** @return true 表示这是我们的药水，已经输出完整提示行，调用方应取消原版提示。 */
    public static boolean addTooltip(
            PotionContents contents,
            TooltipContext context,
            Consumer<Component> lines,
            DataComponentGetter components
    ) {
        ModPotions.Applied applied = ModPotions.identify(contents).orElse(null);
        if (applied == null) {
            return false;
        }
        PotionKind kind = applied.kind();
        float durationScale = components.getOrDefault(DataComponents.POTION_DURATION_SCALE, 1.0F);
        float tickRate = context.tickRate();

        if (kind.effect() != null) {
            // 鳞甲 / 饱和：原版效果，按原版提示格式输出全部效果行。
            for (MobEffectInstance effect : contents.customEffects()) {
                addVanillaLine(effect, durationScale, tickRate, lines);
            }
            return true;
        }

        MobEffectInstance marker = findMarker(contents, kind);
        if (kind == PotionKind.GLOW) {
            // 发光药水显示原版“发光”效果行（实际效果），不重复显示标记。
            for (MobEffectInstance effect : contents.customEffects()) {
                if (effect.getEffect().is(MobEffects.GLOWING)) {
                    addVanillaLine(effect, durationScale, tickRate, lines);
                }
            }
            return true;
        }

        MutableComponent line = (MutableComponent) ModPotions.effectName(kind);
        int duration = marker != null ? marker.getDuration() : 0;
        if (marker != null && !marker.endsWithin(20)) {
            line = Component.translatable("potion.withDuration", line,
                    MobEffectUtil.formatDuration(marker, durationScale, tickRate));
        }
        lines.accept(line.withStyle(kind.category().getTooltipFormatting()));
        return true;
    }

    private static MobEffectInstance findMarker(PotionContents contents, PotionKind kind) {
        for (MobEffectInstance effect : contents.customEffects()) {
            if (ModPotions.markerKind(effect) == kind) {
                return effect;
            }
        }
        return null;
    }

    private static void addVanillaLine(
            MobEffectInstance effect, float durationScale, float tickRate, Consumer<Component> lines) {
        Holder<MobEffect> holder = effect.getEffect();
        MutableComponent line = PotionContents.getPotionDescription(holder, effect.getAmplifier());
        if (!effect.endsWithin(20)) {
            line = Component.translatable("potion.withDuration", line,
                    MobEffectUtil.formatDuration(effect, durationScale, tickRate));
        }
        lines.accept(line.withStyle(holder.value().getCategory().getTooltipFormatting()));
    }
}
