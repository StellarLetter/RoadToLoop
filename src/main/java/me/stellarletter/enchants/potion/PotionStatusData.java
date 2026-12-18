package me.stellarletter.enchants.potion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 玩家身上的自定义药水状态（持久化）。键为 {@link PotionKind#id()}，值为剩余刻数。
 * lights 记录发光药水在世界里放下的光源方块位置，便于到期 / 下线时回收。
 */
public record PotionStatusData(Map<String, Integer> remaining, List<LightPos> lights) {
    public static final PotionStatusData EMPTY = new PotionStatusData(Map.of(), List.of());

    public static final Codec<PotionStatusData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("remaining", Map.of())
                    .forGetter(PotionStatusData::remaining),
            LightPos.CODEC.listOf().optionalFieldOf("lights", List.of())
                    .forGetter(PotionStatusData::lights)
    ).apply(instance, (remaining, lights) ->
            new PotionStatusData(Map.copyOf(remaining), List.copyOf(lights))));

    public record LightPos(String dimension, int x, int y, int z) {
        public static final Codec<LightPos> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("dimension").forGetter(LightPos::dimension),
                Codec.INT.fieldOf("x").forGetter(LightPos::x),
                Codec.INT.fieldOf("y").forGetter(LightPos::y),
                Codec.INT.fieldOf("z").forGetter(LightPos::z)
        ).apply(instance, LightPos::new));
    }

    public int remaining(PotionKind kind) {
        return remaining.getOrDefault(kind.id(), 0);
    }

    public boolean has(PotionKind kind) {
        return remaining(kind) > 0;
    }

    public Map<String, Integer> mutableRemaining() {
        return new LinkedHashMap<>(remaining);
    }

    public PotionStatusData withRemaining(Map<String, Integer> newRemaining) {
        return new PotionStatusData(Map.copyOf(newRemaining), lights);
    }

    public PotionStatusData withLights(List<LightPos> newLights) {
        return new PotionStatusData(remaining, List.copyOf(newLights));
    }

    public PotionStatusData withRemaining(PotionKind kind, int ticks) {
        Map<String, Integer> copy = mutableRemaining();
        copy.put(kind.id(), ticks);
        return withRemaining(copy);
    }

    public List<LightPos> mutableLights() {
        return new ArrayList<>(lights);
    }
}
