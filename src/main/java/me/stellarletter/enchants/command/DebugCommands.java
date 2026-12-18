package me.stellarletter.enchants.command;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.shelf.SpecialBook;
import me.stellarletter.enchants.shelf.SpecialShelfStore;
import me.stellarletter.enchants.table.EnchantmentTablePosAccess;
import me.stellarletter.enchants.table.ShelfScanner;
import me.stellarletter.enchants.xp.CrimsonXpData;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class DebugCommands {
    private DebugCommands() {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        var debug = Commands.literal("debug").requires(ModCommands.ADMIN_CHECK);

        debug.then(Commands.literal("putbook")
                .then(Commands.argument("x", IntegerArgument.integer())
                        .then(Commands.argument("y", IntegerArgument.integer())
                                .then(Commands.argument("z", IntegerArgument.integer())
                                        .executes(DebugCommands::putBook)))));

        debug.then(Commands.literal("scan")
                .then(Commands.argument("x", IntegerArgument.integer())
                        .then(Commands.argument("y", IntegerArgument.integer())
                                .then(Commands.argument("z", IntegerArgument.integer())
                                        .executes(DebugCommands::scan)))));

        debug.then(Commands.literal("openenchant")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("x", IntegerArgument.integer())
                                .then(Commands.argument("y", IntegerArgument.integer())
                                        .then(Commands.argument("z", IntegerArgument.integer())
                                                .executes(DebugCommands::openEnchant))))));

        debug.then(Commands.literal("openshelf")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("x", IntegerArgument.integer())
                                .then(Commands.argument("y", IntegerArgument.integer())
                                        .then(Commands.argument("z", IntegerArgument.integer())
                                                .executes(DebugCommands::openShelf))))));

        debug.then(Commands.literal("setitem")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(DebugCommands::setItem)));

        debug.then(Commands.literal("click")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("slot", IntegerArgument.integer(0, 2))
                                .executes(DebugCommands::click))));

        debug.then(Commands.literal("state")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(DebugCommands::state)));

        debug.then(Commands.literal("setabsorbed")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("value", IntegerArgument.integer(0, 1))
                                .executes(DebugCommands::setAbsorbed))));

        debug.then(Commands.literal("dropcrimson")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgument.integer(1))
                                .executes(DebugCommands::dropCrimson))));

        debug.then(Commands.literal("expset")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("slot", IntegerArgument.integer(0, 8))
                                .then(Commands.argument("count", IntegerArgument.integer(1))
                                        .executes(DebugCommands::expSet)))));

        debug.then(Commands.literal("expinfo")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(DebugCommands::expInfo)));

        root.then(debug);
    }

    private static BlockPos pos(CommandContext<CommandSourceStack> ctx) {
        return new BlockPos(
                IntegerArgument.getInteger(ctx, "x"),
                IntegerArgument.getInteger(ctx, "y"),
                IntegerArgument.getInteger(ctx, "z")
        );
    }

    private static int putBook(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos pos = pos(ctx);
        SpecialShelfStore.get(level).setBook(pos, SpecialBook.create());
        ctx.getSource().sendSuccess(() -> Component.literal("已在 " + pos + " 的书架存储中放入特殊书"), false);
        return 1;
    }

    private static int scan(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos pos = pos(ctx);
        ShelfScanner.ScanResult result = ShelfScanner.scan(level, pos);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "扫描 " + pos + "：有效书架=" + result.effectiveCount() + "，特殊=" + result.specialCount()
                        + "，位置=" + result.specialPositions()
        ), false);
        return 1;
    }

    private static int openEnchant(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        BlockPos pos = pos(ctx);
        ServerLevel level = ctx.getSource().getLevel();
        player.openMenu(new net.minecraft.world.MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("测试附魔台");
            }

            @Override
            public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
                    int syncId, net.minecraft.world.entity.player.Inventory inventory,
                    net.minecraft.world.entity.player.Player menuPlayer
            ) {
                return new EnchantmentMenu(syncId, inventory, ContainerLevelAccess.create(level, pos));
            }
        });
        ctx.getSource().sendSuccess(() -> Component.literal("已为 " + player.getGameProfile().name() + " 打开附魔台菜单 " + pos), false);
        return 1;
    }

    private static int openShelf(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos pos = pos(ctx);
        me.stellarletter.enchants.shelf.ShelfEvents.openShelfMenu(player, level, pos);
        ctx.getSource().sendSuccess(() -> Component.literal("已为 " + player.getGameProfile().name() + " 打开书架菜单 " + pos), false);
        return 1;
    }

    private static int setItem(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        if (!(player.containerMenu instanceof EnchantmentMenu menu)) {
            ctx.getSource().sendFailure(Component.literal("目标玩家当前没有打开附魔台菜单"));
            return 0;
        }
        ItemStack stack = player.getMainHandItem().copy();
        menu.slots.get(0).set(stack);
        menu.slots.get(1).set(new ItemStack(Items.LAPIS_LAZULI, 64));
        player.giveExperienceLevels(100 - player.experienceLevel);
        menu.slotsChanged(menu.slots.get(0).container);
        menu.broadcastChanges();
        ctx.getSource().sendSuccess(() -> Component.literal("已放入测试物品 " + stack.getItem() + "，并补满青金石/等级"), false);
        return 1;
    }

    private static int click(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        if (!(player.containerMenu instanceof EnchantmentMenu menu)) {
            ctx.getSource().sendFailure(Component.literal("目标玩家当前没有打开附魔台菜单"));
            return 0;
        }
        int slot = IntegerArgument.getInteger(ctx, "slot");
        boolean result = menu.clickMenuButton(player, slot);
        menu.broadcastChanges();
        ctx.getSource().sendSuccess(() -> Component.literal("模拟点击槽位 " + slot + "：结果=" + result), false);
        return 1;
    }

    private static int state(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        StringBuilder builder = new StringBuilder();
        CrimsonXpData xp = CrimsonXpManager.get(player);
        builder.append("猩红=").append(xp.level()).append(" 进度=").append(Math.round(xp.progress() * 100)).append("% 已吸收=").append(xp.absorbed());
        builder.append(" 总点数=").append(CrimsonXpManager.totalPoints(xp));
        builder.append(" 原版等级=").append(player.experienceLevel);
        if (player.containerMenu instanceof EnchantmentMenu menu) {
            builder.append(" | tablePos=")
                    .append(((EnchantmentTablePosAccess) menu).roadtoloop$getTablePos());
            builder.append(" costs=");
            for (int cost : menu.costs) {
                builder.append(cost).append(",");
            }
            builder.append(" clues=");
            for (int clue : menu.enchantClue) {
                builder.append(clue).append(",");
            }
            builder.append(" levels=");
            for (int level : menu.levelClue) {
                builder.append(level).append(",");
            }
            ItemStack stack = menu.slots.get(0).getItem();
            builder.append(" | item=").append(stack.getItem());
            ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            builder.append(" enchantments={");
            enchantments.entrySet().forEach(entry -> builder
                    .append(entry.getKey().getRegisteredName()).append(":").append(entry.getIntValue()).append(" "));
            builder.append("}");
        } else {
            builder.append(" | 菜单=").append(player.containerMenu.getClass().getName());
        }
        builder.append(" carried=").append(player.inventoryMenu.getCarried());
        final String message = builder.toString();
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int setAbsorbed(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        int value = IntegerArgument.getInteger(ctx, "value");
        CrimsonXpManager.setAbsorbed(player, value != 0);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已将 " + player.getGameProfile().name() + " 的已吸收标志设为 " + (value != 0)
        ), false);
        return 1;
    }

    private static int dropCrimson(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        int amount = IntegerArgument.getInteger(ctx, "amount");
        me.stellarletter.enchants.xp.CrimsonOrbs.spawn(player.level(), player.getX(), player.getY() + 0.5D, player.getZ(), amount);
        ctx.getSource().sendSuccess(() -> Component.literal("已在 " + player.getGameProfile().name() + " 附近生成 " + amount + " 点猩红经验"), false);
        return 1;
    }

    private static int expSet(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        int slot = IntegerArgument.getInteger(ctx, "slot");
        int count = IntegerArgument.getInteger(ctx, "count");
        me.stellarletter.enchants.expansion.ExpansionStorage.setItem(player, slot, new ItemStack(Items.STONE, count));
        ctx.getSource().sendSuccess(() -> Component.literal("已在扩容槽 " + slot + " 放入 " + count + " 个石头"), false);
        return 1;
    }

    private static int expInfo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        StringBuilder builder = new StringBuilder("扩容容量=")
                .append(me.stellarletter.enchants.expansion.ExpansionStorage.capacity(player))
                .append(" 物品=");
        var data = me.stellarletter.enchants.expansion.ExpansionStorage.get(player);
        for (int i = 0; i < data.items().size(); i++) {
            if (!data.items().get(i).isEmpty()) {
                builder.append("[").append(i).append("]=").append(data.items().get(i).getItem())
                        .append("x").append(data.items().get(i).getCount()).append(" ");
            }
        }
        String message = builder.toString();
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
}
