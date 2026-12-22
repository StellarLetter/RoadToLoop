package me.stellarletter.enchants.paper;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusData;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.cost.ItemCosts;
import me.stellarletter.enchants.network.CostNetworking;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Cost hooks (permanent costs). Replaces the Fabric mixins:
 * <ul>
 *   <li>{@code ItemStackCostMixin}: scorch triggers on use/consume/durability change and the
 *       brand durability multiplier ({@link PlayerItemDamageEvent});</li>
 *   <li>{@code PlayerCostMixin}: attacking with an item counts as using it;</li>
 *   <li>{@code ServerPacketCostMixin}: heaviness food cap for non-mod clients (re-sent every tick,
 *       see {@link #onTickEnd});</li>
 *   <li>{@code ServerPlayerMindDamageMixin} / {@code SignBlockEntityMindDamageMixin}: mind-damage
 *       text garbling for chat and signs.</li>
 * </ul>
 *
 * <p>Known gap: the Fabric packet transform also garbles titles, subtitles, action bars, boss bars
 * and opened-container titles ({@code ClientboundSetTitleTextPacket}, {@code
 * ClientboundSetSubtitleTextPacket}, {@code ClientboundSetActionBarTextPacket}, {@code
 * ClientboundBossEventPacket}, {@code ClientboundOpenScreenPacket}). A Bukkit plugin cannot
 * intercept those packets without a protocol library, so they stay readable to mind-damaged
 * players here.</p>
 */
public final class PaperCostListener implements Listener {
    /** The client requires food &gt; 6 to sprint, so 6 is the largest value that blocks sprinting. */
    private static final int HEAVINESS_FOOD_CAP = 6;

    private final RoadToLoopPlugin plugin;

    /**
     * Immutable snapshot of online players that had MIND_DAMAGE at the last tick end. The async
     * chat event reads it instead of the main-thread-only player data.
     */
    private volatile Set<UUID> mindDamaged = Set.of();

    public PaperCostListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    private static ServerPlayer nms(Player player) {
        return ((CraftPlayer) player).getHandle();
    }

    /** Uses the live NMS stack when possible: the brand remainder is stored on that stack. */
    private static ItemStack nmsItem(org.bukkit.inventory.ItemStack item) {
        if (item == null) {
            return ItemStack.EMPTY;
        }
        if (item instanceof CraftItemStack craft && craft.handle != null) {
            return craft.handle;
        }
        return CraftItemStack.asNMSCopy(item);
    }

    /** {@code ItemStack.use} / {@code ItemStack.useOn}: right-click with an item. */
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!event.hasItem() || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        CostStatusManager.onItemUsed(nms(event.getPlayer()), nmsItem(event.getItem()));
    }

    /** {@code ItemStack.finishUsingItem}: food, potions, etc. */
    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        if (!event.isCancelled()) {
            CostStatusManager.onItemUsed(nms(event.getPlayer()), nmsItem(event.getItem()));
        }
    }

    /** {@code Player.attack} head: the main-hand weapon is "used". */
    @EventHandler
    public void onAttack(PrePlayerAttackEntityEvent event) {
        ServerPlayer player = nms(event.getPlayer());
        CostStatusManager.onItemUsed(player, player.getMainHandItem());
    }

    /**
     * {@code ItemStack.processDurabilityChange}: a durability change means the item was used.
     * Paper fires this event after the unbreaking/enchantment processing and before the damage is
     * applied, which matches the Fabric return value the mixin adjusted.
     */
    @EventHandler
    public void onItemDamage(PlayerItemDamageEvent event) {
        ItemStack stack = nmsItem(event.getItem());
        CostStatusManager.onItemUsed(nms(event.getPlayer()), stack);
        if (event.isCancelled()) {
            return;
        }
        int adjusted = ItemCosts.adjustDurabilityForBrand(stack, event.getDamage());
        if (adjusted != event.getDamage()) {
            event.setDamage(adjusted);
        }
    }

    /**
     * Heaviness fallback for clients without the mod. The Fabric {@code ServerPacketCostMixin}
     * rewrote every outgoing health packet; here the vanilla packet is untouched, so the capped
     * value is re-sent at the end of every tick (after the scheduler's {@code
     * CostStatusManager.serverTick} ran and may have sent an uncapped value). This is more often
     * than the original's every-second force-send on purpose, because vanilla can send uncapped
     * food whenever it changes. Mod clients keep their real food value.
     *
     * <p>This handler also refreshes the mind-damage snapshot used by the async chat event.</p>
     */
    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        Set<UUID> mind = new HashSet<>();
        for (Player bukkit : Bukkit.getOnlinePlayers()) {
            ServerPlayer player = nms(bukkit);
            CostStatusData data = CostStatusManager.get(player);
            if (data.has(CostKind.MIND_DAMAGE)) {
                mind.add(bukkit.getUniqueId());
            }
            if (data.has(CostKind.HEAVINESS) && !CostNetworking.hasModClient(player)) {
                int food = Math.min(player.getFoodData().getFoodLevel(), HEAVINESS_FOOD_CAP);
                player.connection.send(new ClientboundSetHealthPacket(
                        player.getHealth(), food, player.getFoodData().getSaturationLevel()));
            }
        }
        mindDamaged = Set.copyOf(mind);
    }

    /**
     * {@code ServerPlayer.sendChatMessage} garbling: a mind-damaged receiver gets the plain chat
     * content wrapped in vanilla obfuscated ({@code §k}) styling instead of the chat message.
     * Since Paper cannot rewrite the outgoing chat packet per receiver, the event is cancelled and
     * every player viewer is sent a system message on the main thread: garbled content for
     * mind-damaged receivers, the normally rendered message for everyone else (sender included).
     */
    @EventHandler
    public void onChat(AsyncChatEvent event) {
        if (event.isCancelled() || mindDamaged.isEmpty()) {
            return;
        }
        List<Player> recipients = new ArrayList<>();
        boolean affected = false;
        for (Audience viewer : event.viewers()) {
            if (viewer instanceof Player player) {
                recipients.add(player);
                affected |= mindDamaged.contains(player.getUniqueId());
            }
        }
        Player sender = event.getPlayer();
        // Fabric's ALLOW_CHAT_MESSAGE path garbles a sender's own chat for everyone when the
        // sender has MIND_DAMAGE (roadtoloop's ServerPlayerMindDamageMixin handles receivers).
        boolean senderGarbled = mindDamaged.contains(sender.getUniqueId());
        if (!affected && !senderGarbled) {
            return;
        }
        Component message = event.message();
        ChatRenderer renderer = event.renderer();
        event.setCancelled(true);
        // AsyncChatEvent is off-thread; Bukkit sends/player state must be touched on the main thread.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (Player viewer : recipients) {
                if (!viewer.isOnline()) {
                    continue;
                }
                Component shown = senderGarbled
                        || CostStatusManager.has(nms(viewer), CostKind.MIND_DAMAGE)
                        ? garble(message)
                        : renderer.render(sender, sender.displayName(), message, viewer);
                viewer.sendMessage(shown);
            }
        });
    }

    /** {@code SignBlockEntity.updateSignText}: the four edited lines are stored garbled. */
    @EventHandler
    public void onSignChange(SignChangeEvent event) {
        if (!CostStatusManager.has(nms(event.getPlayer()), CostKind.MIND_DAMAGE)) {
            return;
        }
        for (int i = 0; i < event.lines().size(); i++) {
            event.line(i, garble(event.line(i)));
        }
    }

    /**
     * Same result as {@code MindDamageText.garble}: the plain text, the component's own style and
     * vanilla obfuscated ({@code §k}). Kept in Adventure form because Paper events use Components.
     */
    private static Component garble(Component component) {
        String text = PlainTextComponentSerializer.plainText().serialize(component);
        return Component.text(text).style(component.style().decorate(TextDecoration.OBFUSCATED));
    }
}
