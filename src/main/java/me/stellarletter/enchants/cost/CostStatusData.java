package me.stellarletter.enchants.cost;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 玩家的永久代价状态（持久化，死亡后保留）。
 *
 * @param levels             已生效的代价种类 → 等级；键为 {@link CostKind#id()}
 * @param scorchTicks        灼烧剩余刻数（0 表示没有灼烧）
 * @param lifeDrainTicks     生命枯竭距离下一次扣除生命上限还有多少刻
 * @param lifeDrainReduction 已经被生命枯竭永久扣除的生命上限点数
 * @param forgettingCurseDay 遗忘诅咒上一次触发日出的游戏日（-1 表示尚未触发）
 */
public record CostStatusData(
        Map<String, Integer> levels,
        int scorchTicks,
        int lifeDrainTicks,
        int lifeDrainReduction,
        long forgettingCurseDay
) {
    public static final CostStatusData EMPTY = new CostStatusData(Map.of(), 0, 0, 0, -1L);

    public static final Codec<CostStatusData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("levels", Map.of())
                    .forGetter(CostStatusData::levels),
            Codec.INT.optionalFieldOf("scorch_ticks", 0)
                    .forGetter(CostStatusData::scorchTicks),
            Codec.INT.optionalFieldOf("life_drain_ticks", 0)
                    .forGetter(CostStatusData::lifeDrainTicks),
            Codec.INT.optionalFieldOf("life_drain_reduction", 0)
                    .forGetter(CostStatusData::lifeDrainReduction),
            Codec.LONG.optionalFieldOf("forgetting_curse_day", -1L)
                    .forGetter(CostStatusData::forgettingCurseDay)
    ).apply(instance, (levels, scorchTicks, lifeDrainTicks, lifeDrainReduction, forgettingCurseDay) ->
            new CostStatusData(
                    Map.copyOf(levels),
                    Math.max(0, scorchTicks),
                    Math.max(0, lifeDrainTicks),
                    Math.max(0, lifeDrainReduction),
                    forgettingCurseDay
            )));

    public int level(CostKind kind) {
        return levels.getOrDefault(kind.id(), 0);
    }

    public boolean has(CostKind kind) {
        return level(kind) > 0;
    }

    public Map<String, Integer> mutableLevels() {
        return new LinkedHashMap<>(levels);
    }

    public CostStatusData withLevels(Map<String, Integer> newLevels) {
        return new CostStatusData(Map.copyOf(newLevels), scorchTicks, lifeDrainTicks,
                lifeDrainReduction, forgettingCurseDay);
    }

    public CostStatusData withLevel(CostKind kind, int level) {
        if (level <= 0) {
            return withoutLevel(kind);
        }
        Map<String, Integer> copy = mutableLevels();
        copy.put(kind.id(), level);
        return withLevels(copy);
    }

    public CostStatusData withoutLevel(CostKind kind) {
        if (!levels.containsKey(kind.id())) {
            return this;
        }
        Map<String, Integer> copy = mutableLevels();
        copy.remove(kind.id());
        return withLevels(copy);
    }

    public CostStatusData withScorchTicks(int ticks) {
        return new CostStatusData(levels, ticks, lifeDrainTicks, lifeDrainReduction, forgettingCurseDay);
    }

    public CostStatusData withLifeDrainTicks(int ticks) {
        return new CostStatusData(levels, scorchTicks, ticks, lifeDrainReduction, forgettingCurseDay);
    }

    public CostStatusData withLifeDrainReduction(int reduction) {
        return new CostStatusData(levels, scorchTicks, lifeDrainTicks, reduction, forgettingCurseDay);
    }

    public CostStatusData withForgettingCurseDay(long day) {
        return new CostStatusData(levels, scorchTicks, lifeDrainTicks, lifeDrainReduction, day);
    }
}
