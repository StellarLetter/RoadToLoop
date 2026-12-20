package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.anvil.EilesAnvilManager;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 滤掉发给正在显示伊莱斯砧假方块的玩家的真实方块更新。
 * 原版在右键方块后会无条件重发被点方块及其相邻方块（handleUseItemOn 末尾），携带的是世界里的岩浆块/铁砧；
 * 这些更新会让客户端短暂画出兜底方块。显示中的位置改由 EilesDisplayPayload 负责，这里直接丢弃。
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class EilesDisplayBlockUpdateMixin {
    @Inject(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void roadtoloop$hideDisplayedBlockUpdates(Packet<?> packet, io.netty.channel.ChannelFutureListener listener,
                                                      CallbackInfo ci) {
        if (packet instanceof ClientboundBlockUpdatePacket update
                && (Object) this instanceof ServerGamePacketListenerImpl game
                && EilesAnvilManager.isDisplayed(game.player, update.getPos())) {
            ci.cancel();
        }
    }
}
