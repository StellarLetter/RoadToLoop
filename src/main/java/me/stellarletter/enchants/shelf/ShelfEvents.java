package me.stellarletter.enchants.shelf;

import me.stellarletter.enchants.network.CrimsonNetworking;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import me.stellarletter.enchants.table.EnchantmentTablePosAccess;

public final class ShelfEvents {
    /**
     * Modded clients keep the special shelves within this radius of their player so that glyphs
     * flying out of those shelves can be coloured red. The state is world-space: it does not depend
     * on the player having an enchanting table screen open.
     */
    private static final double SPECIAL_SHELF_SEND_RANGE = 64.0D;
    private static final double SPECIAL_SHELF_SEND_RANGE_SQR =
            SPECIAL_SHELF_SEND_RANGE * SPECIAL_SHELF_SEND_RANGE;

    /** Last shelf set sent to each modded player, so unchanged state is not re-sent every scan. */
    private static final Map<UUID, Set<BlockPos>> LAST_SENT_SHELVES = new HashMap<>();

    private ShelfEvents() {
    }

    public static void forgetPlayer(ServerPlayer player) {
        LAST_SENT_SHELVES.remove(player.getUUID());
    }

    public static void init() {
        UseBlockCallback.EVENT.register(ShelfEvents::useShelf);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (state.is(Blocks.BOOKSHELF) && level instanceof ServerLevel serverLevel) {
                dropStoredBook(serverLevel, pos);
            }
        });
    }

    private static InteractionResult useShelf(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.getBlockState(pos).is(Blocks.BOOKSHELF)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) {
            return InteractionResult.PASS;
        }
        openShelfMenu(serverPlayer, serverPlayer.level(), pos);
        return InteractionResult.SUCCESS_SERVER;
    }

    public static void openShelfMenu(ServerPlayer player, ServerLevel level, BlockPos pos) {
        SpecialShelfContainer container = new SpecialShelfContainer(level, pos);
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

    static void dropStoredBook(ServerLevel level, BlockPos pos) {
        ItemStack book = SpecialShelfStore.get(level).takeBook(pos);
        if (!book.isEmpty()) {
            net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(
                    level,
                    pos.getX() + 0.5D,
                    pos.getY() + 0.5D,
                    pos.getZ() + 0.5D,
                    book
            );
            level.addFreshEntity(item);
        }
    }

    /**
     * Cleans up shelves removed by explosions, pistons or world edits, syncs the special shelf
     * positions near each modded player (the client colours glyphs per source shelf), and sends the
     * vanilla red dust fallback around the enchanting table a no-mod player is currently using.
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

            DustParticleOptions dust = new DustParticleOptions(0xFF3333, 1.2F);
            for (ServerPlayer player : level.players()) {
                BlockPos activeTable = null;
                if (player.containerMenu instanceof EnchantmentMenu menu) {
                    BlockPos candidate = ((EnchantmentTablePosAccess) menu).roadtoloop$getTablePos();
                    if (candidate != null && tables.contains(candidate)) {
                        activeTable = candidate;
                    }
                }

                if (CrimsonNetworking.hasModClient(player)) {
                    // Modded clients tint glyphs by their source shelf, so they need the nearby
                    // special shelves themselves, not just the table the player is using. Sending
                    // an empty list clears glyphs when the last special shelf is removed.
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
                    level.sendParticles(
                            player,
                            dust,
                            true,
                            false,
                            activeTable.getX() + 0.5D,
                            activeTable.getY() + 1.5D,
                            activeTable.getZ() + 0.5D,
                            3,
                            0.45D,
                            0.35D,
                            0.45D,
                            0.02D
                    );
                }
            }
        }
    }
}
