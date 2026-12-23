package me.stellarletter.enchants.ascension;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 升格附魔与力量的自定义数值规则。只放不依赖服务端对象的纯计算，方便单元测试。
 */
public final class AscensionRules {
    /** 力量 VII 起满蓄力箭的无力量基础伤害。 */
    public static final double POWER_LOCKED_BASE = 8.0;

    private static final double GRAVITY = 0.08D;
    private static final double HORIZONTAL_AIR_DRAG = 0.91D;
    private static final double VERTICAL_AIR_DRAG = 0.98D;
    private static final double GROUND_FRICTION = 0.6D;
    private static final int MAX_SIMULATION_TICKS = 400;
    private static final Map<String, double[]> KNOCKBACK_CACHE = new ConcurrentHashMap<>();

    private AscensionRules() {
    }

    /** 耐久 IV/V 每 1 点耐久消耗实际扣除 1 点的概率。 */
    public static double unbreakingConsumeChance(boolean armor, int level) {
        return switch (level) {
            case 4 -> armor ? 0.50D : 1.0D / 6.0D;
            case 5 -> armor ? 0.35D : 1.0D / 9.0D;
            default -> 0.0D;
        };
    }

    /** 横扫之刃 IV/V 对主目标碰撞箱的额外外扩（原版横扫仍会 inflate(1.0, 0.25, 1.0)）。 */
    public static double[] sweepingExpansion(int level) {
        return switch (level) {
            case 4 -> new double[]{0.15D, 0.10D, 0.15D};
            case 5 -> new double[]{0.4D, 0.25D, 0.4D};
            default -> new double[]{0.0D, 0.0D, 0.0D};
        };
    }

    /** 击退 III~V 的 {水平格数, 最高上升格数}。 */
    public static double[] knockbackDistances(int level) {
        return switch (level) {
            case 3 -> new double[]{7.0D, 1.25D};
            case 4 -> new double[]{9.0D, 1.5D};
            case 5 -> new double[]{12.0D, 1.75D};
            default -> null;
        };
    }

    /** 冲击 III~V 的 {水平格数, 最高上升格数}。 */
    public static double[] punchDistances(int level) {
        return switch (level) {
            case 3 -> new double[]{9.0D, 1.5D};
            case 4 -> new double[]{12.0D, 1.75D};
            case 5 -> new double[]{15.0D, 2.0D};
            default -> null;
        };
    }

    /** 原版力量每级对箭矢基伤的加成：0.5 * 等级 + 0.5。 */
    public static double vanillaPowerBonus(int level) {
        return 0.5D * level + 0.5D;
    }

    /** 力量 VI~IX 的总伤害倍率：在无力量伤害上附加 250% / 550% / 1100% / 2200%。 */
    public static double powerFactor(int level) {
        return switch (level) {
            case 6 -> 3.5D;
            case 7 -> 6.5D;
            case 8 -> 12.0D;
            case 9 -> 23.0D;
            default -> 1.0D;
        };
    }

    public static boolean isCustomPowerLevel(int level) {
        return level >= 6 && level <= 9;
    }

    /** 穿透 V / VI / VII 的穿透等级（命中实体数 = 该值 + 1）：6 / 8 / 10。 */
    public static int piercingLevel(int enchantmentLevel) {
        if (enchantmentLevel < 5 || enchantmentLevel > 7) {
            return enchantmentLevel;
        }
        return 2 * enchantmentLevel - 4;
    }

    /** 火矢 / 火焰附加的自定义燃烧参数；低于自定义等级时返回 null（保持原版）。 */
    public static Burn fireAspectBurn(int level) {
        return switch (level) {
            case 3 -> new Burn(2.5D, 0.0D, 160);
            case 4 -> new Burn(5.0D, 0.0D, 160);
            case 5 -> new Burn(9.0D, 1.5D, 160);
            default -> null;
        };
    }

    public static Burn flameBurn(int level) {
        return switch (level) {
            case 2 -> new Burn(2.5D, 0.0D, 100);
            case 3 -> new Burn(6.0D, 1.0D, 100);
            default -> null;
        };
    }

    /** 抢夺 IV/V 的稀有掉落（加之后）总概率目标，以及首次失败后的二掷成功率。 */
    public static double rareChanceTarget(int level) {
        return switch (level) {
            case 4 -> 0.08D;
            case 5 -> 0.15D;
            default -> 0.0D;
        };
    }

    public static double rareSecondChance(int level) {
        return switch (level) {
            case 4 -> 0.85D;
            case 5 -> 0.90D;
            default -> 0.0D;
        };
    }

    /** 抢夺 IV/V 的装备掉落（加之后）总概率目标。 */
    public static double equipmentChanceTarget(int level) {
        return switch (level) {
            case 4 -> 0.16D;
            case 5 -> 0.24D;
            default -> 0.0D;
        };
    }

    /**
     * 由“水平位移格数、最高上升格数”反推得到这两项所需的初始速度。
     * 返回 {水平速度, 垂直速度}，尚未乘目标的击退抗性。
     * 采用平坦地面的默认方块摩擦 0.6、空气阻力 0.91/0.98 与重力 0.08 逐刻模拟。
     */
    public static double[] knockbackVelocity(double horizontalBlocks, double verticalBlocks) {
        String key = horizontalBlocks + ":" + verticalBlocks;
        return KNOCKBACK_CACHE.computeIfAbsent(key, ignored -> computeKnockback(horizontalBlocks, verticalBlocks))
                .clone();
    }

    private static double[] computeKnockback(double horizontalBlocks, double verticalBlocks) {
        double verticalVelocity = findVerticalVelocity(verticalBlocks);
        double horizontalVelocity = findHorizontalVelocity(verticalVelocity, horizontalBlocks);
        return new double[]{horizontalVelocity, verticalVelocity};
    }

    private static double findVerticalVelocity(double height) {
        double low = 0.0D;
        double high = 5.0D;
        for (int i = 0; i < 60; i++) {
            double mid = (low + high) / 2.0D;
            if (simulate(mid, 0.0D)[0] < height) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) / 2.0D;
    }

    private static double findHorizontalVelocity(double verticalVelocity, double distance) {
        double low = 0.0D;
        double high = 10.0D;
        for (int i = 0; i < 60; i++) {
            double mid = (low + high) / 2.0D;
            if (simulate(verticalVelocity, mid)[1] < distance) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) / 2.0D;
    }

    /** 模拟一次击退，返回 {最大上升高度, 落地并滑行后的水平位移}。 */
    static double[] simulate(double verticalVelocity, double horizontalVelocity) {
        double x = 0.0D;
        double y = 0.0D;
        double maxY = 0.0D;
        double vx = horizontalVelocity;
        double vy = verticalVelocity;
        boolean onGround = false;
        for (int tick = 0; tick < MAX_SIMULATION_TICKS; tick++) {
            x += vx;
            y += vy;
            if (y > maxY) {
                maxY = y;
            }
            if (y <= 0.0D && vy <= 0.0D) {
                y = 0.0D;
                onGround = true;
            }
            if (onGround) {
                vx *= GROUND_FRICTION * HORIZONTAL_AIR_DRAG;
                vy = 0.0D;
                if (Math.abs(vx) < 1.0E-9D) {
                    break;
                }
            } else {
                vy = (vy - GRAVITY) * VERTICAL_AIR_DRAG;
                vx *= HORIZONTAL_AIR_DRAG;
            }
        }
        return new double[]{maxY, x};
    }

    /** 一次自定义燃烧：普通目标每秒伤害、火焰免疫/抗火目标每秒伤害、持续刻数。 */
    public record Burn(double dps, double bypassDps, int durationTicks) {
    }
}
