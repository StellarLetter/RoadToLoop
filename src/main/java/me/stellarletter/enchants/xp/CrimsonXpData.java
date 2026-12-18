package me.stellarletter.enchants.xp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record CrimsonXpData(int level, float progress, boolean absorbed) {
    public static final CrimsonXpData EMPTY = new CrimsonXpData(0, 0.0F, false);

    public static final Codec<CrimsonXpData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("level").forGetter(CrimsonXpData::level),
            Codec.FLOAT.fieldOf("progress").forGetter(CrimsonXpData::progress),
            Codec.BOOL.fieldOf("absorbed").forGetter(CrimsonXpData::absorbed)
    ).apply(instance, CrimsonXpData::new));

    public CrimsonXpData withLevel(int newLevel) {
        return new CrimsonXpData(newLevel, progress, absorbed);
    }

    public CrimsonXpData withProgress(float newProgress) {
        return new CrimsonXpData(level, newProgress, absorbed);
    }

    public CrimsonXpData withAbsorbed(boolean newAbsorbed) {
        return new CrimsonXpData(level, progress, newAbsorbed);
    }
}
