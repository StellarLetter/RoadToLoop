package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.enchant.RallyHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Player.class)
public abstract class PlayerBlockUsingItemMixin {
    @Redirect(
            method = "blockUsingItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/component/BlocksAttacks;disable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/item/ItemStack;)V"
            )
    )
    private static void roadtoloop$rallyReducesDisable(
            BlocksAttacks blocksAttacks,
            ServerLevel level,
            LivingEntity entity,
            float seconds,
            ItemStack shieldStack
    ) {
        blocksAttacks.disable(level, entity, RallyHandler.adjustDisableSeconds(level, seconds, shieldStack), shieldStack);
    }
}
