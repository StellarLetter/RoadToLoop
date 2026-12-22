package me.stellarletter.enchants.cost;

import me.stellarletter.enchants.network.CostNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;

/**
 * 发送给单个玩家前的包改写：
 * <ul>
 *   <li>沉重 + 无 mod 客户端：把下发的饱食度压到不能疾跑（6），服务器自己的食物数据不变；</li>
 *   <li>心灵损伤：把服务端发往该玩家的聊天/标题/界面标题文字改成原版乱码。</li>
 * </ul>
 * 只按玩家改写，不会把无 mod 客户端本来看不到的内容发给它。
 */
public final class CostPacketTransform {
    private CostPacketTransform() {
    }

    public static Packet<?> transform(Packet<?> packet, ServerPlayer player) {
        if (packet instanceof ClientboundSetHealthPacket health
                && CostStatusManager.has(player, CostKind.HEAVINESS)
                && !CostNetworking.hasModClient(player)) {
            if (health.getFood() > 6) {
                // 客户端 isSprintingPossible 要求 foodLevel > 6；只改下发给客户端的那份。
                return new ClientboundSetHealthPacket(health.getHealth(), 6, health.getSaturation());
            }
            return packet;
        }

        if (!CostStatusManager.has(player, CostKind.MIND_DAMAGE)) {
            return packet;
        }

        if (packet instanceof ClientboundSystemChatPacket chat) {
            return new ClientboundSystemChatPacket(garble(chat.content()), chat.overlay());
        }
        if (packet instanceof ClientboundSetTitleTextPacket title) {
            return new ClientboundSetTitleTextPacket(garble(title.text()));
        }
        if (packet instanceof ClientboundSetSubtitleTextPacket subtitle) {
            return new ClientboundSetSubtitleTextPacket(garble(subtitle.text()));
        }
        if (packet instanceof ClientboundSetActionBarTextPacket actionBar) {
            return new ClientboundSetActionBarTextPacket(garble(actionBar.text()));
        }
        if (packet instanceof ClientboundOpenScreenPacket open) {
            return new ClientboundOpenScreenPacket(open.getContainerId(), open.getType(), garble(open.getTitle()));
        }
        if (packet instanceof ClientboundDisguisedChatPacket disguised) {
            return new ClientboundDisguisedChatPacket(garble(disguised.message()), disguised.chatType());
        }
        return packet;
    }

    private static Component garble(Component component) {
        return MindDamageText.garble(component);
    }
}
