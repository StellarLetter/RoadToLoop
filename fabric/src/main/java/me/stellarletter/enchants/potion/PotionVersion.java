package me.stellarletter.enchants.potion;

/**
 * 药水的三个等级：基础、红石延长、萤石强化。与原版一样，延长用红石粉，强化用萤石粉。
 * 不是每种药水都有全部等级（见 {@link PotionKind} 的定义）。
 */
public enum PotionVersion {
    BASE,
    LONG,
    STRONG
}
