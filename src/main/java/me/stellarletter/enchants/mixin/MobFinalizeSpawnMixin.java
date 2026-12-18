package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.DangerEquipment;
import me.stellarletter.enchants.potion.PotionKind;
import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 危险药水：玩家刷怪半径内自然生成的敌对生物，装备更好。
 */
@Mixin(Mob.class)
public abstract class MobFinalizeSpawnMixin {
    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void roadtoloop$dangerPotionGear(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            EntitySpawnReason reason,
            SpawnGroupData groupData,
            CallbackInfoReturnable<SpawnGroupData> cir
    ) {
        if (reason != EntitySpawnReason.NATURAL) {
            return;
        }
        Mob self = (Mob) (Object) this;
        if (self.getType().getCategory() != MobCategory.MONSTER) {
            return;
        }
        if (!(level.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (PotionStatusManager.spawnInfluence(serverLevel, ChunkPos.containing(self.blockPosition())) == PotionKind.DANGER) {
            DangerEquipment.upgrade(self);
        }
    }
}
