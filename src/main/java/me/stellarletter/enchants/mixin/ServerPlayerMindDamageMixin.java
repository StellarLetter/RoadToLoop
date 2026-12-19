package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.cost.MindDamageText;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 心灵损伤玩家收到的玩家聊天也改成乱码（不向他发送可读的玩家聊天包）。 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMindDamageMixin {
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$garbleReceivedChat(
            OutgoingChatMessage message, boolean filtered, ChatType.Bound chatType, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (CostStatusManager.has(self, CostKind.MIND_DAMAGE)) {
            self.sendSystemMessage(MindDamageText.garble(message.content()));
            ci.cancel();
        }
    }
}
