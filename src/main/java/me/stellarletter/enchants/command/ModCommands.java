package me.stellarletter.enchants.command;

import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.shelf.SpecialBook;
import me.stellarletter.enchants.xp.CrimsonXpData;
import me.stellarletter.enchants.xp.CrimsonXpManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class ModCommands {
    private ModCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                register(dispatcher));
    }

    public static final net.minecraft.server.permissions.PermissionProviderCheck<CommandSourceStack> ADMIN_CHECK =
            Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS);

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("roadtoloop");

        root.then(Commands.literal("backpack").executes(ctx -> {
            me.stellarletter.enchants.expansion.ExpansionMenuOpener.open(ctx.getSource().getPlayerOrException());
            return 1;
        }));

        root.then(Commands.literal("book")
                .requires(ADMIN_CHECK)
                .executes(ctx -> giveBook(ctx, ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> giveBook(ctx, EntityArgument.getPlayer(ctx, "player")))));

        root.then(Commands.literal("xp")
                .requires(ADMIN_CHECK)
                .then(Commands.literal("get")
                        .executes(ctx -> getXp(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> getXp(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("add")
                        .then(Commands.argument("points", IntegerArgument.integer(1))
                                .executes(ctx -> addPoints(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> addPoints(ctx, EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("set")
                        .then(Commands.argument("level", IntegerArgument.integer(0))
                                .executes(ctx -> setLevel(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> setLevel(ctx, EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("unlock")
                        .executes(ctx -> unlock(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> unlock(ctx, EntityArgument.getPlayer(ctx, "player"))))));

        root.then(Commands.literal("reload")
                .requires(ADMIN_CHECK)
                .executes(ctx -> {
            ModConfig.load();
            ctx.getSource().sendSuccess(() -> Component.literal("roadtoloop 配置已重新加载"), true);
            return 1;
        }));

        if (ModConfig.debug) {
            DebugCommands.register(root);
        }

        dispatcher.register(root);
    }

    private static int giveBook(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        ItemStack stack = SpecialBook.create();
        if (!target.getInventory().add(stack)) {
            target.spawnAtLocation(target.level(), stack);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("已给予 " + target.getGameProfile().name() + " 特殊书"), false);
        return 1;
    }

    private static int getXp(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        CrimsonXpData data = CrimsonXpManager.get(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                target.getGameProfile().name() + " 的猩红经验：" + data.level()
                        + " 级，进度 " + Math.round(data.progress() * 100.0F) + "%"
                        + (data.absorbed() ? "" : "（尚未吸收过，不显示）")
        ), false);
        return 1;
    }

    private static int addPoints(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        int points = IntegerArgument.getInteger(ctx, "points");
        CrimsonXpManager.addPoints(target, points);
        ctx.getSource().sendSuccess(() -> Component.literal("已为 " + target.getGameProfile().name() + " 增加 " + points + " 点猩红经验"), false);
        return 1;
    }

    private static int setLevel(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        int level = IntegerArgument.getInteger(ctx, "level");
        CrimsonXpManager.setLevel(target, level);
        ctx.getSource().sendSuccess(() -> Component.literal("已将 " + target.getGameProfile().name() + " 的猩红等级设为 " + level), false);
        return 1;
    }

    private static int unlock(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        CrimsonXpManager.setAbsorbed(target, true);
        ctx.getSource().sendSuccess(() -> Component.literal("已解锁 " + target.getGameProfile().name() + " 的猩红经验显示"), false);
        return 1;
    }
}
