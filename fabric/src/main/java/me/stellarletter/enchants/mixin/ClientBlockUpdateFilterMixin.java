package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ClientEilesDisplayState;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-side replacement for the old server-side packet drop: real block updates for positions that
 * the client currently renders as Eiles fake blocks are held until the next eiles_display payload.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientBlockUpdateFilterMixin {
    @Inject(method = "handleBlockUpdate", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$deferDisplayedBlockUpdates(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        if (ClientEilesDisplayState.isDisplayed(packet.getPos())) {
            ClientEilesDisplayState.deferBlockUpdate(packet.getPos(), packet.getBlockState());
            ci.cancel();
        }
    }
}
