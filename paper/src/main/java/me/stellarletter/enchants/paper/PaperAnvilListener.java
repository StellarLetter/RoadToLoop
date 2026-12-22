package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.anvil.EilesAnvilItem;
import me.stellarletter.enchants.anvil.EilesAnvilManager;
import me.stellarletter.enchants.anvil.EilesAnvilMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;

/**
 * Paper 版伊莱斯砧交互（对应 Fabric 的 {@code EilesAnvilEvents}）：
 * <ul>
 *   <li>手持「伊莱斯砧块」物品（原版铁砧 + custom_data）右键：放置岩浆回退块并记录为伊莱斯块；</li>
 *   <li>右键完整结构（4 铁砧底座 + 4 伊莱斯块顶部）：打开原版铁砧界面（{@link EilesAnvilMenu}）；</li>
 *   <li>破坏伊莱斯块：把伊莱斯砧块物品还给破坏者。</li>
 * </ul>
 */
public final class PaperAnvilListener implements Listener {
    private final RoadToLoopPlugin plugin;

    public PaperAnvilListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    private static BlockPos pos(Block block) {
        return new BlockPos(block.getX(), block.getY(), block.getZ());
    }

    /** 对应 Fabric UseBlockCallback（只用主手，且只处理已通过其他监听者的交互）。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block clickedBlock = event.getClickedBlock();
        BlockFace blockFace = event.getBlockFace();
        if (clickedBlock == null || blockFace == null) {
            return;
        }
        Direction face = CraftBlock.blockFaceToNotch(blockFace);
        if (face == null) {
            return;
        }
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        ServerLevel level = player.level();
        ItemStack held = player.getMainHandItem();
        if (EilesAnvilItem.isEilesBlock(held)) {
            placeEilesBlock(event, player, level, held, pos(clickedBlock), face);
            return;
        }
        BlockPos clicked = pos(clickedBlock);
        Optional<BlockPos> anchor = EilesAnvilManager.findActive(level, clicked);
        if (anchor.isEmpty()) {
            return;
        }
        // 交互后立刻重发显示状态：否则要等 20 刻的周期同步，期间右键触发的预测/ack 回退会让顶部闪回岩浆块。
        EilesAnvilManager.requestSync();
        if (player.isSecondaryUseActive()) {
            return;
        }
        if (player.distanceToSqr(clicked.getX() + 0.5D, clicked.getY() + 0.5D, clicked.getZ() + 0.5D) > 64.0D) {
            return;
        }
        event.setCancelled(true);
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.translatable("container.repair");
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player menuPlayer) {
                return new EilesAnvilMenu(syncId, inventory,
                        ContainerLevelAccess.create(level, anchor.get()));
            }
        });
    }

    private static void placeEilesBlock(PlayerInteractEvent event, ServerPlayer player, ServerLevel level,
                                        ItemStack stack, BlockPos clicked, Direction direction) {
        BlockPos placePos = clicked.relative(direction);
        if (!level.isInWorldBounds(placePos)
                || !level.getBlockState(placePos).canBeReplaced()
                || !level.getWorldBorder().isWithinBounds(placePos)
                || !level.mayInteract(player, placePos)
                || !player.mayUseItemAt(placePos, direction, stack)) {
            return;
        }
        event.setCancelled(true);
        // 世界实际存岩浆块：没有模组的客户端看到的就是岩浆块。
        level.setBlock(placePos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
        EilesAnvilManager.mark(level, placePos);
        EilesAnvilManager.requestSync();
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
    }

    /** 对应 Fabric PlayerBlockBreakEvents.AFTER（只在该次破坏未被取消时执行）。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        ServerLevel level = ((CraftWorld) block.getWorld()).getHandle();
        BlockPos pos = pos(block);
        if (!EilesAnvilManager.isMarked(level, pos)) {
            return;
        }
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        // 归还伊莱斯砧块物品（原版岩浆掉落保留，作为回退方块）。
        EilesAnvilManager.unmark(level, pos);
        EilesAnvilManager.requestSync();
        ItemStack item = EilesAnvilItem.create();
        if (!player.getInventory().add(item)) {
            player.drop(item, false, Prediction.SERVER_ONLY);
        }
    }
}
