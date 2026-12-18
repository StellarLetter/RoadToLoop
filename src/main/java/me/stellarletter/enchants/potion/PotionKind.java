package me.stellarletter.enchants.potion;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;

/**
 * 朔望之路的自定义药水种类。
 *
 * <p>兼容性约束：不注册新的 {@code Potion}/{@code MobEffect}/{@code Item}（这些注册表会同步给客户端，
 * 没装模组的客户端会进不了服）。所以：
 * <ul>
 *   <li>需要自定义行为的效果（念力、伪翼、危险、和平、发光、标记）用一个“隐形幸运”标记效果写进
 *       {@code potion_contents.custom_effects}，服务端在 {@code LivingEntity#addEffect} 处拦截它，
 *       换成真正的自定义状态（见 {@link PotionStatusManager}），玩家身上不会真的出现幸运效果。</li>
 *   <li>鳞甲（伤害吸收）与饱和直接用原版效果，由原版处理。</li>
 * </ul>
 * 标记的放大器同时充当种类 ID，因此 {@link #markerAmplifier()} 对没有标记的种类为 -1。
 */
public enum PotionKind {
    REACH("reach", "念力", MobEffectCategory.BENEFICIAL, 0, 1800, 4200, 0, 0, null, 0, 0x3FC7E8),
    FAKE_WINGS("fake_wings", "伪翼", MobEffectCategory.BENEFICIAL, 1, 3600, 9600, 0, 0, null, 0, 0xE8E8F0),
    DANGER("danger", "危险", MobEffectCategory.HARMFUL, 2, 1800, 4200, 0, 0, null, 0, 0xB33A3A),
    PEACE("peace", "和平", MobEffectCategory.BENEFICIAL, 3, 1800, 4200, 0, 0, null, 0, 0x7ED957),
    GLOW("glow", "发光", MobEffectCategory.BENEFICIAL, 4, 3600, 9600, 0, 0, null, 0, 0xFFE066),
    MARK("mark", "标记", MobEffectCategory.BENEFICIAL, 5, 1800, 4200, 0, 0, null, 0, 0x9D6BFF),
    SCALES("scales", "鳞甲", MobEffectCategory.BENEFICIAL, -1, 3600, 0, 3600, 1, MobEffects.ABSORPTION, 0, 0xC9A66B),
    SATURATION("saturation", "饱和", MobEffectCategory.BENEFICIAL, -1, 1, 0, 0, 0, MobEffects.SATURATION, 19, 0xF5A623);

    private final String id;
    private final String zhName;
    private final MobEffectCategory category;
    private final int markerAmplifier;
    private final int baseTicks;
    private final int longTicks;
    private final int strongTicks;
    private final int strongAmplifier;
    private final Holder<MobEffect> effect;
    private final int baseAmplifier;
    private final int color;

    PotionKind(
            String id,
            String zhName,
            MobEffectCategory category,
            int markerAmplifier,
            int baseTicks,
            int longTicks,
            int strongTicks,
            int strongAmplifier,
            Holder<MobEffect> effect,
            int baseAmplifier,
            int color
    ) {
        this.id = id;
        this.zhName = zhName;
        this.category = category;
        this.markerAmplifier = markerAmplifier;
        this.baseTicks = baseTicks;
        this.longTicks = longTicks;
        this.strongTicks = strongTicks;
        this.strongAmplifier = strongAmplifier;
        this.effect = effect;
        this.baseAmplifier = baseAmplifier;
        this.color = color;
    }

    public String id() {
        return id;
    }

    /** 中文短名（“念力”），用于拼回退物品名和计分板（计分板不能依赖客户端语言文件）。 */
    public String zhName() {
        return zhName;
    }

    public MobEffectCategory category() {
        return category;
    }

    /** 隐形幸运标记的放大器；-1 表示该种类直接用原版效果，没有标记。 */
    public int markerAmplifier() {
        return markerAmplifier;
    }

    public boolean hasMarker() {
        return markerAmplifier >= 0;
    }

    public boolean supports(PotionVersion version) {
        return switch (version) {
            case BASE -> baseTicks > 0;
            case LONG -> longTicks > 0;
            case STRONG -> strongTicks > 0;
        };
    }

    public int durationTicks(PotionVersion version) {
        int ticks = switch (version) {
            case BASE -> baseTicks;
            case LONG -> longTicks;
            case STRONG -> strongTicks;
        };
        if (ticks <= 0) {
            throw new IllegalArgumentException(id + " does not support " + version);
        }
        return ticks;
    }

    public int amplifier(PotionVersion version) {
        return version == PotionVersion.STRONG ? strongAmplifier : baseAmplifier;
    }

    /** 直接用原版效果的种类（鳞甲、饱和）的效果；标记种类为 null。 */
    public Holder<MobEffect> effect() {
        return effect;
    }

    public int color() {
        return color;
    }

    /**
     * 自定义状态图标（18×18，画风与原版状态图标一致但都是独立绘制的新图，
     * 位于 {@code assets/roadtoloop/textures/mob_effect/<id>.png}）。
     */
    public Identifier iconSprite() {
        return ModInfo.id("mob_effect/" + id);
    }

    public String effectTranslationKey() {
        return "effect.roadtoloop." + id;
    }

    public static PotionKind byMarkerAmplifier(int amplifier) {
        for (PotionKind kind : values()) {
            if (kind.markerAmplifier == amplifier) {
                return kind;
            }
        }
        return null;
    }

    public static PotionKind byId(String id) {
        for (PotionKind kind : values()) {
            if (kind.id.equals(id)) {
                return kind;
            }
        }
        return null;
    }
}
