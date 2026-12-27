package me.stellarletter.enchants.cost;

import org.bukkit.GameMode;

/**
 * 代价造成的“绝对伤害”在哪些游戏模式下不结算。
 *
 * <p>{@code roadtoloop:absolute} 带 {@code bypasses_invulnerability} 标签，原版
 * {@code Player#isInvulnerableTo} 的创造模式无敌判定就会被绕过。因此这里单独按
 * 游戏模式豁免：状态本身（灼烧计时、代价层数）照常保留，只是不扣血。</p>
 */
public final class CostDamageRules {
    private CostDamageRules() {
    }

    /** 创造模式与旁观者不承受代价伤害。 */
    public static boolean immuneToCostDamage(GameMode gameMode) {
        return gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR;
    }
}
