package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.potion.PotionKind;
import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 危险 / 和平药水对自然刷怪的影响（只针对敌对生物）：
 * 危险 → 每个区块的刷怪尝试多跑几次；和平 → 按概率跳过刷怪尝试。
 */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
    @Unique
    private static final ThreadLocal<Boolean> roadtoloop$extraAttempt = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(
            method = "spawnCategoryForChunk(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void roadtoloop$potionSpawnRate(
            MobCategory category,
            ServerLevel level,
            LevelChunk chunk,
            NaturalSpawner.SpawnPredicate extraTest,
            NaturalSpawner.AfterSpawnCallback callback,
            CallbackInfo ci
    ) {
        if (category != MobCategory.MONSTER) {
            return;
        }
        PotionKind influence = PotionStatusManager.spawnInfluence(level, chunk.getPos());
        if (influence == PotionKind.PEACE) {
            if (level.getRandom().nextFloat() < ModConfig.peaceSpawnReduction) {
                ci.cancel();
            }
            return;
        }
        if (influence == PotionKind.DANGER && !roadtoloop$extraAttempt.get()) {
            int extra = ModConfig.dangerExtraSpawnAttempts;
            if (extra <= 0) {
                return;
            }
            roadtoloop$extraAttempt.set(true);
            try {
                for (int i = 0; i < extra; i++) {
                    NaturalSpawner.spawnCategoryForChunk(category, level, chunk, extraTest, callback);
                }
            } finally {
                roadtoloop$extraAttempt.set(false);
            }
        }
    }
}
