package me.stellarletter.enchants.expansion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class ExpansionMenuOpener {
    private ExpansionMenuOpener() {
    }

    public static void open(ServerPlayer player) {
        ExpansionContainer container = new ExpansionContainer(player);
        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("扩容背包");
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player menuPlayer) {
                return new ExpansionMenu(syncId, inventory, container);
            }
        });
    }
}
