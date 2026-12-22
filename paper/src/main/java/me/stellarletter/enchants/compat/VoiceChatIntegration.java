package me.stellarletter.enchants.compat;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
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
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

/**
 * Optional Simple Voice Chat (Bukkit plugin) integration, registered only when the voicechat
 * plugin is present. Mutes players with 失语/心灵损伤 and drops all voice packets addressed to
 * 心灵损伤 players, mirroring the Fabric voicechat entrypoint.
 */
public final class VoiceChatIntegration implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return "roadtoloop";
    }

    /** Safe entry: does nothing when the voicechat plugin/API is absent. */
    public static void tryRegister() {
        if (Bukkit.getPluginManager().getPlugin("voicechat") == null) {
            return;
        }
        try {
            BukkitVoicechatService service = Bukkit.getServicesManager().load(BukkitVoicechatService.class);
            if (service != null) {
                service.registerPlugin(new VoiceChatIntegration());
            }
        } catch (LinkageError e) {
            me.stellarletter.enchants.ModInfo.LOGGER.warn(
                    "Voicechat plugin present but the roadtoloop voice integration could not load: {}", e.toString());
        }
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
        if (player instanceof Player bukkit && bukkit instanceof CraftPlayer craft) {
            return craft.getHandle();
        }
        return null;
    }
}
