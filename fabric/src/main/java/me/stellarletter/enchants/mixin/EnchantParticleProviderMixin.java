package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ClientShelfState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Colours enchant glyphs by their source shelf: only glyphs that fly out of a shelf holding a
 * special book turn red; glyphs from ordinary shelves keep their vanilla colour. The particle's
 * velocity points from the table to the source shelf, so the origin block can be recovered
 * without changing vanilla particle spawning.
 */
@Mixin(targets = "net.minecraft.client.particle.FlyTowardsPositionParticle$EnchantProvider")
public abstract class EnchantParticleProviderMixin {
    @Inject(
            method = "createParticle(Lnet/minecraft/core/particles/SimpleParticleType;Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/util/RandomSource;)Lnet/minecraft/client/particle/Particle;",
            at = @At("RETURN")
    )
    private void roadtoloop$redGlyphs(
            SimpleParticleType type,
            ClientLevel level,
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            RandomSource random,
            CallbackInfoReturnable<Particle> cir
    ) {
        Particle particle = cir.getReturnValue();
        if (particle instanceof SingleQuadParticle quad
                && ClientShelfState.isSpecialGlyph(x, y, z, vx, vy, vz)) {
            quad.setColor(1.0F, 0.22F, 0.22F);
        }
    }
}
