package me.stellarletter.enchants.compat;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.LocationalSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.SoundPacketEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusManager;
import net.minecraft.server.level.ServerPlayer;

/**
 * Simple Voice Chat 可选集成（通过 voicechat 入口点加载；服务器没装语音模组时本类不会被加载）。
 *
 * <ul>
 *   <li>失语 / 心灵损伤：取消该玩家的麦克风数据包，别人听不到他；</li>
 *   <li>心灵损伤：取消所有发给该玩家的语音数据包，他听不到任何人的发言。</li>
 * </ul>
 */
public final class VoiceChatIntegration implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "roadtoloop";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
        registration.registerEvent(EntitySoundPacketEvent.class, this::onEntitySound);
        registration.registerEvent(LocationalSoundPacketEvent.class, this::onLocationalSound);
        registration.registerEvent(StaticSoundPacketEvent.class, this::onStaticSound);
    }

    private void onMicrophone(MicrophonePacketEvent event) {
        ServerPlayer sender = playerOf(event.getSenderConnection());
        if (sender != null && isSilenced(sender)) {
            event.cancel();
        }
    }

    private void onEntitySound(EntitySoundPacketEvent event) {
        filterSound(event);
    }

    private void onLocationalSound(LocationalSoundPacketEvent event) {
        filterSound(event);
    }

    private void onStaticSound(StaticSoundPacketEvent event) {
        filterSound(event);
    }

    private void filterSound(SoundPacketEvent<?> event) {
        ServerPlayer receiver = playerOf(event.getReceiverConnection());
        if (receiver != null && CostStatusManager.has(receiver, CostKind.MIND_DAMAGE)) {
            event.cancel();
            return;
        }
        ServerPlayer sender = playerOf(event.getSenderConnection());
        if (sender != null && isSilenced(sender)) {
            event.cancel();
        }
    }

    private static boolean isSilenced(ServerPlayer player) {
        return CostStatusManager.has(player, CostKind.APHASIA)
                || CostStatusManager.has(player, CostKind.MIND_DAMAGE);
    }

    private static ServerPlayer playerOf(VoicechatConnection connection) {
        if (connection == null) {
            return null;
        }
        var apiPlayer = connection.getPlayer();
        if (apiPlayer == null) {
            return null;
        }
        Object player = apiPlayer.getPlayer();
        return player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }
}
