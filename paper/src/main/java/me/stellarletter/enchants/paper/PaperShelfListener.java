package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.network.CrimsonNetworking;
import me.stellarletter.enchants.shelf.SpecialShelfContainer;
import me.stellarletter.enchants.shelf.SpecialShelfMenu;
import me.stellarletter.enchants.shelf.SpecialShelfStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Special shelf hooks, ported from the Fabric {@code shelf/ShelfEvents}: right-clicking a vanilla
 * bookshelf opens the one-slot shelf menu (modded clients swap in the shelf screen), broken
 * shelves drop their stored book, and the tick loop syncs nearby special shelves to modded
 * clients (plus the vanilla particle fallback for no-mod clients using an enchanting table).
 */
public final class PaperShelfListener implements Listener {
    /**
     * Modded clients keep the special shelves within this radius of their player so that glyphs
     * flying out of those shelves can be coloured red.
     */
    private static final double SPECIAL_SHELF_SEND_RANGE = 64.0D;
    private static final double SPECIAL_SHELF_SEND_RANGE_SQR =
            SPECIAL_SHELF_SEND_RANGE * SPECIAL_SHELF_SEND_RANGE;

    /** Last shelf set sent to each modded player, so unchanged state is not re-sent every scan. */
    private static final Map<UUID, Set<BlockPos>> LAST_SENT_SHELVES = new HashMap<>();

    /** No-mod fallback particles around the enchanting table the player is using. */
    private static final DustParticleOptions RED_DUST = new DustParticleOptions(0xFF3333, 1.2F);
    private static final ColorParticleOption RED_SWIRL =
            ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFFFF3333);
    private static final DustColorTransitionOptions RED_DUST_TRANSITION =
            new DustColorTransitionOptions(0xFF3333, 0x7A1010, 1.2F);
    private static final int RED_SWIRL_INTERVAL = 5;
    private static final int RED_DUST_TRANSITION_INTERVAL = 10;

    /**
     * Paper has no {@code EnchantmentMenuMixin} accessor; the table position lives in the
     * private {@code access} field of the vanilla menu.
     */
    private static final Field ENCHANTMENT_ACCESS = findEnchantmentAccess();

    private final RoadToLoopPlugin plugin;

    public PaperShelfListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    private static Field findEnchantmentAccess() {
        try {
            Field field = EnchantmentMenu.class.getDeclaredField("access");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ModInfo.LOGGER.warn("Cannot read EnchantmentMenu.access; no-mod shelf particles are disabled");
            return null;
        }
    }

    /** Position of the enchanting table behind an open enchant menu, or null. */
    private static BlockPos activeEnchantTable(Player player) {
        if (ENCHANTMENT_ACCESS == null || !(player.containerMenu instanceof EnchantmentMenu menu)) {
            return null;
        }
        try {
            ContainerLevelAccess access = (ContainerLevelAccess) ENCHANTMENT_ACCESS.get(menu);
            return access == null ? null : access.getPosition();
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null
                || event.getClickedBlock().getType() != Material.BOOKSHELF) {
            return;
        }
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        if (player.isSecondaryUseActive()) {
            return;
        }
        Block block = event.getClickedBlock();
        BlockPos pos = new BlockPos(block.getX(), block.getY(), block.getZ());
        if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) {
            return;
        }
        openShelfMenu(player, player.level(), pos);
        // Consume the interaction (and the held item use) like the Fabric SUCCESS_SERVER result.
        event.setCancelled(true);
    }

    /** AFTER-equivalent of the Fabric block-break hook: drop the stored book on a successful break. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.BOOKSHELF) {
            return;
        }
        dropStoredBook(
                ((CraftWorld) block.getWorld()).getHandle(),
                new BlockPos(block.getX(), block.getY(), block.getZ())
        );
    }

    public static void openShelfMenu(ServerPlayer player, ServerLevel level, BlockPos pos) {
        // 模组客户端通过 ShelfScreen 显示旧版单格面板（槽位 0）；无模组客户端走原版单行箱子，
        // 有效槽位在正中间（槽位 4），其余槽位显示指向中间的紫色玻璃板提示。
        int bookSlot = CrimsonNetworking.hasModClient(player)
                ? SpecialShelfContainer.MOD_CLIENT_BOOK_SLOT
                : SpecialShelfContainer.VANILLA_BOOK_SLOT;
        SpecialShelfContainer container = new SpecialShelfContainer(level, pos, bookSlot);
        var opened = player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("书架");
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player menuPlayer) {
                return new SpecialShelfMenu(syncId, inventory, container);
            }
        });
        if (opened.isPresent()) {
            CrimsonNetworking.sendShelfUi(player, opened.getAsInt());
        }
    }

    private static void dropStoredBook(ServerLevel level, BlockPos pos) {
        ItemStack book = SpecialShelfStore.get(level).takeBook(pos);
        if (!book.isEmpty()) {
            level.addFreshEntity(new ItemEntity(
                    level,
                    pos.getX() + 0.5D,
                    pos.getY() + 0.5D,
                    pos.getZ() + 0.5D,
                    book
            ));
        }
    }

    public static void forgetPlayer(ServerPlayer player) {
        LAST_SENT_SHELVES.remove(player.getUUID());
    }

    /**
     * Cleans up shelves removed by explosions, pistons or world edits, syncs the special shelf
     * positions near each modded player, and sends the vanilla red dust fallback around the
     * enchanting table a no-mod player is currently using.
     */
    public static void serverTick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            SpecialShelfStore store = SpecialShelfStore.get(level);
            Set<BlockPos> tables = new HashSet<>();
            Set<BlockPos> specialShelves = new HashSet<>();
            if (!store.positions().isEmpty()) {
                for (BlockPos shelfPos : new ArrayList<>(store.positions())) {
                    if (!level.isLoaded(shelfPos)) {
                        continue;
                    }
                    if (!level.getBlockState(shelfPos).is(Blocks.BOOKSHELF)) {
                        dropStoredBook(level, shelfPos);
                        continue;
                    }
                    for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
                        BlockPos tablePos = shelfPos.subtract(offset);
                        if (!level.getBlockState(tablePos).is(Blocks.ENCHANTING_TABLE)) {
                            continue;
                        }
                        if (EnchantingTableBlock.isValidBookShelf(level, tablePos, offset)) {
                            tables.add(tablePos);
                            // Only a shelf that is valid for a table emits vanilla glyph particles.
                            specialShelves.add(shelfPos);
                        }
                    }
                }
            }

            for (ServerPlayer player : level.players()) {
                BlockPos activeTable = null;
                BlockPos candidate = activeEnchantTable(player);
                if (candidate != null && tables.contains(candidate)) {
                    activeTable = candidate;
                }

                if (CrimsonNetworking.hasModClient(player)) {
                    // Modded clients tint glyphs by their source shelf, so they need the nearby
                    // special shelves themselves. Sending an empty list clears glyphs when the
                    // last special shelf is removed.
                    if (CrimsonNetworking.canSendSpecialShelves(player)) {
                        Set<BlockPos> nearby = new HashSet<>();
                        for (BlockPos shelfPos : specialShelves) {
                            if (shelfPos.distSqr(player.blockPosition()) <= SPECIAL_SHELF_SEND_RANGE_SQR) {
                                nearby.add(shelfPos);
                            }
                        }
                        if (!nearby.equals(LAST_SENT_SHELVES.get(player.getUUID()))) {
                            CrimsonNetworking.sendSpecialShelves(player, new ArrayList<>(nearby));
                            LAST_SENT_SHELVES.put(player.getUUID(), Set.copyOf(nearby));
                        }
                    }
                } else if (activeTable != null) {
                    // No-mod fallback: red dust replaces the red glyph visual only for the player
                    // using this particular table, and is not sent to modded clients.
                    double x = activeTable.getX() + 0.5D;
                    double y = activeTable.getY() + 1.5D;
                    double z = activeTable.getZ() + 0.5D;
                    level.sendParticles(player, RED_DUST, true, false, x, y, z, 3, 0.45D, 0.35D, 0.45D, 0.02D);
                    long gameTime = level.getGameTime();
                    if (gameTime % RED_SWIRL_INTERVAL == 0L) {
                        level.sendParticles(player, RED_SWIRL, true, false, x, y, z, 1, 0.45D, 0.25D, 0.45D, 0.01D);
                    }
                    if (gameTime % RED_DUST_TRANSITION_INTERVAL == 0L) {
                        level.sendParticles(player, RED_DUST_TRANSITION, true, false, x, y, z, 1, 0.45D, 0.35D, 0.45D, 0.0D);
                    }
                }
            }
        }
    }
}
