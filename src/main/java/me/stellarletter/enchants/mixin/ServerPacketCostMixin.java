package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.cost.CostPacketTransform;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 在真正发给某个玩家之前改写包（沉重饱食度回退、心灵损伤乱码）。 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerPacketCostMixin {
    @ModifyVariable(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Packet<?> roadtoloop$rewriteForPlayer(Packet<?> packet) {
        if ((Object) this instanceof ServerGamePacketListenerImpl listener) {
            ServerPlayer player = listener.player;
            if (player != null) {
                return CostPacketTransform.transform(packet, player);
            }
        }
        return packet;
    }
}
