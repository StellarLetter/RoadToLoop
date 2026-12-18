package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.xp.CrimsonOrbs;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$absorbCrimson(Player player, CallbackInfo ci) {
        ExperienceOrb self = (ExperienceOrb) (Object) this;
        if (!(player instanceof ServerPlayer serverPlayer) || !CrimsonOrbs.isCrimson(self)) {
            return;
        }
        if (!player.isAlive()) {
            ci.cancel();
            return;
        }
        if (player.takeXpDelay == 0) {
            player.takeXpDelay = 2;
            player.take(self, 1);
            CrimsonXpManager.absorbPoints(serverPlayer, self.getValue());
            self.discard();
        }
        ci.cancel();
    }

    @Inject(
            method = "canMerge(Lnet/minecraft/world/entity/ExperienceOrb;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void roadtoloop$doNotMergeCrimsonWithVanilla(
            ExperienceOrb other,
            CallbackInfoReturnable<Boolean> cir
    ) {
        ExperienceOrb self = (ExperienceOrb) (Object) this;
        if (CrimsonOrbs.isCrimson(self) != CrimsonOrbs.isCrimson(other)) {
            cir.setReturnValue(false);
        }
    }
}
