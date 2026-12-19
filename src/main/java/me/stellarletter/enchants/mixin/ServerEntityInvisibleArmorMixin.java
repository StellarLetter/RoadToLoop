package me.stellarletter.enchants.mixin;

import com.mojang.datafixers.util.Pair;
import me.stellarletter.enchants.invisibility.InvisibleArmorVisibility;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

@Mixin(ServerEntity.class)
public abstract class ServerEntityInvisibleArmorMixin {
    @Shadow
    @Final
    private net.minecraft.world.entity.Entity entity;

    @ModifyArg(
            method = "sendPairingData",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/game/ClientboundSetEquipmentPacket;<init>(ILjava/util/List;)V"
            ),
            index = 1
    )
    private List<Pair<EquipmentSlot, ItemStack>> roadtoloop$hideInvisibleArmorOnPairing(
            List<Pair<EquipmentSlot, ItemStack>> slots
    ) {
        return entity instanceof Player
                ? InvisibleArmorVisibility.hideEnchantedArmor(slots)
                : slots;
    }
}
