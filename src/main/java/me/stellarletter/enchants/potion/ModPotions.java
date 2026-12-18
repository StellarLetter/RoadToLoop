package me.stellarletter.enchants.potion;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.List;
import java.util.Optional;

/**
 * 自定义药水的定义与物品读写。
 *
 * <p>所有自定义药水都是原版 {@code minecraft:potion} / {@code splash_potion} / {@code lingering_potion}，
 * 带自定义名称、自定义颜色与 {@code custom_effects}，{@code potion} 字段留空。
 * 这样原版配方（它们都要求某个具体 {@code potion} id）不会误匹配自定义药水，
 * 没装模组的客户端也能照常显示（名称用 fallback 文本）并使用。
 */
public final class ModPotions {
    private static final String NAME_PREFIX = "item.roadtoloop.potion.";

    private ModPotions() {
    }

    /** 由 {@link #identify} 识别的结果；version 可能为 null（时长被修改过的药水）。 */
    public record Applied(PotionKind kind, PotionVersion version) {
    }

    /** 自定义名称（翻译键 + 中文回退，未装模组的客户端显示回退文本）。 */
    public static Component displayName(PotionKind kind, PotionForm form) {
        String key = NAME_PREFIX + kind.id() + form.nameSuffix();
        String fallback = form.zhPrefix() + kind.zhName() + "药水";
        return Component.translatableWithFallback(key, fallback);
    }

    /** 效果行的显示名（翻译键 + 中文回退）。 */
    public static Component effectName(PotionKind kind) {
        return Component.translatableWithFallback(kind.effectTranslationKey(), kind.zhName());
    }

    /**
     * 药水物品里的 custom_effects 列表。标记种类写一个隐形幸运标记（放大器 = 种类 ID）；
     * 发光药水另外带真正的原版发光效果；鳞甲/饱和直接写原版效果。
     */
    public static List<MobEffectInstance> effectsFor(PotionKind kind, PotionVersion version) {
        if (!kind.supports(version)) {
            throw new IllegalArgumentException(kind + " does not support " + version);
        }
        int duration = kind.durationTicks(version);
        if (kind.effect() != null) {
            return List.of(new MobEffectInstance(kind.effect(), duration, kind.amplifier(version)));
        }
        MobEffectInstance marker = new MobEffectInstance(
                MobEffects.LUCK, duration, kind.markerAmplifier(), false, false, false);
        if (kind == PotionKind.GLOW) {
            return List.of(marker, new MobEffectInstance(MobEffects.GLOWING, duration));
        }
        return List.of(marker);
    }

    public static ItemStack create(PotionKind kind, PotionVersion version, PotionForm form) {
        ItemStack stack = new ItemStack(form.item());
        stack.set(DataComponents.CUSTOM_NAME, displayName(kind, form));
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(
                Optional.empty(),
                Optional.of(0xFF000000 | kind.color()),
                effectsFor(kind, version),
                Optional.empty()
        ));
        return stack;
    }

    /**
     * 识别药水内容是否为我们的自定义药水。原版药水都带 {@code potion} 字段，直接排除。
     */
    public static Optional<Applied> identify(PotionContents contents) {
        if (contents == null || contents.potion().isPresent()) {
            return Optional.empty();
        }
        List<MobEffectInstance> effects = contents.customEffects();
        for (MobEffectInstance effect : effects) {
            PotionKind kind = markerKind(effect);
            if (kind != null) {
                PotionVersion version = null;
                for (PotionVersion candidate : PotionVersion.values()) {
                    if (kind.supports(candidate) && kind.durationTicks(candidate) == effect.getDuration()) {
                        version = candidate;
                        break;
                    }
                }
                return Optional.of(new Applied(kind, version));
            }
        }
        if (effects.size() == 1) {
            MobEffectInstance effect = effects.getFirst();
            PotionKind kind = effectKind(effect);
            if (kind != null) {
                PotionVersion version = null;
                if (kind == PotionKind.SATURATION) {
                    version = PotionVersion.BASE;
                } else {
                    for (PotionVersion candidate : PotionVersion.values()) {
                        if (kind.supports(candidate)
                                && kind.amplifier(candidate) == effect.getAmplifier()
                                && kind.durationTicks(candidate) == effect.getDuration()) {
                            version = candidate;
                            break;
                        }
                    }
                }
                return Optional.of(new Applied(kind, version));
            }
        }
        return Optional.empty();
    }

    /** 隐形幸运标记 → 种类；否则 null。标记不显示粒子也不显示图标，正常幸运药水不会被误判。 */
    public static PotionKind markerKind(MobEffectInstance effect) {
        if (!effect.getEffect().is(MobEffects.LUCK)
                || effect.isVisible()
                || effect.isAmbient()
                || effect.showIcon()) {
            return null;
        }
        return PotionKind.byMarkerAmplifier(effect.getAmplifier());
    }

    private static PotionKind effectKind(MobEffectInstance effect) {
        Holder<MobEffect> holder = effect.getEffect();
        for (PotionKind kind : PotionKind.values()) {
            if (kind.effect() != null && kind.effect().is(holder)) {
                if (kind == PotionKind.SATURATION) {
                    return effect.getAmplifier() == kind.amplifier(PotionVersion.BASE) ? kind : null;
                }
                return kind;
            }
        }
        return null;
    }
}
