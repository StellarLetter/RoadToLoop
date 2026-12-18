package me.stellarletter.enchants.anvil;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;

/**
 * 右键伊莱斯砧结构打开原版铁砧界面（MenuType.ANVIL），服务端菜单用
 * {@link EilesAnvilMenu} 替掉原版合成逻辑；客户端不需要安装模组即可看到原版铁砧界面。
 */
public final class EilesAnvilEvents {
    private EilesAnvilEvents() {
    }

    public static void init() {
        UseBlockCallback.EVENT.register(EilesAnvilEvents::useBlock);
    }

    private static InteractionResult useBlock(
            Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        BlockPos clicked = hit.getBlockPos();
        Optional<BlockPos> anchor = EilesAnvilStructure.find(level, clicked);
        if (anchor.isEmpty()) {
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
}
