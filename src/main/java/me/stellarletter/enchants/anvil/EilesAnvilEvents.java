package me.stellarletter.enchants.anvil;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.Prediction;

import java.util.Optional;

/**
 * 伊莱斯砧的交互：
 * <ul>
 *   <li>手持「伊莱斯砧块」物品（原版铁砧 + custom_data）右键：放置岩浆回退块并记录为伊莱斯块；</li>
 *   <li>右键完整结构（4 铁砧底座 + 4 伊莱斯块顶部）：打开原版铁砧界面；</li>
 *   <li>破坏伊莱斯块：把伊莱斯砧块物品还给破坏者。</li>
 * </ul>
 */
public final class EilesAnvilEvents {
    private EilesAnvilEvents() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register(EilesAnvilEvents::useBlock);
        PlayerBlockBreakEvents.AFTER.register(EilesAnvilEvents::afterBreak);
    }

    private static InteractionResult useBlock(
            Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getMainHandItem();
        if (EilesAnvilItem.isEilesBlock(held)) {
            return placeEilesBlock(serverPlayer, level, held, hit);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        BlockPos clicked = hit.getBlockPos();
        Optional<BlockPos> anchor = EilesAnvilManager.findActive(serverLevel, clicked);
        if (anchor.isEmpty()) {
            return InteractionResult.PASS;
        }
        // 交互后立刻重发显示状态：否则要等 20 刻的周期同步，期间右键触发的预测/ack 回退会让顶部闪回岩浆块。
        EilesAnvilManager.requestSync();
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (player.distanceToSqr(clicked.getX() + 0.5D, clicked.getY() + 0.5D, clicked.getZ() + 0.5D) > 64.0D) {
            return InteractionResult.PASS;
        }
        serverPlayer.openMenu(new MenuProvider() {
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
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult placeEilesBlock(
            ServerPlayer player, Level level, ItemStack stack, BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        BlockPos placePos = hit.getBlockPos().relative(hit.getDirection());
        if (!serverLevel.isInWorldBounds(placePos)
                || !serverLevel.getBlockState(placePos).canBeReplaced()
                || !serverLevel.getWorldBorder().isWithinBounds(placePos)
                || !serverLevel.mayInteract(player, placePos)
                || !player.mayUseItemAt(placePos, hit.getDirection(), stack)) {
            return InteractionResult.PASS;
        }
        // 世界实际存岩浆块：没有模组的客户端看到的就是岩浆块。
        serverLevel.setBlock(placePos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
        EilesAnvilManager.mark(serverLevel, placePos);
        EilesAnvilManager.requestSync();
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private static void afterBreak(
            Level level, Player player, BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!EilesAnvilManager.isMarked(serverLevel, pos)) {
            return;
        }
        // 归还伊莱斯砧块物品（原版岩浆掉落保留，作为回退方块）。
        EilesAnvilManager.unmark(serverLevel, pos);
        EilesAnvilManager.requestSync();
        ItemStack item = EilesAnvilItem.create();
        if (!serverPlayer.getInventory().add(item)) {
            serverPlayer.drop(item, false, Prediction.SERVER_ONLY);
        }
    }
}
