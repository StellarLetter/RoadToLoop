package me.stellarletter.enchants.command;

import me.stellarletter.enchants.RoadToLoopMod;
import me.stellarletter.enchants.anvil.EilesAnvilItem;
import me.stellarletter.enchants.anvil.EilesAnvilManager;
import me.stellarletter.enchants.anvil.EilesAnvilStructure;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusData;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.cost.ItemCosts;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptPhase;
import me.stellarletter.enchants.damage.DamageScriptStatus;
import me.stellarletter.enchants.potion.ModPotions;
import me.stellarletter.enchants.potion.PotionForm;
import me.stellarletter.enchants.potion.PotionKind;
import me.stellarletter.enchants.potion.PotionStatusData;
import me.stellarletter.enchants.potion.PotionStatusManager;
import me.stellarletter.enchants.potion.PotionVersion;
import me.stellarletter.enchants.shelf.SpecialBook;
import me.stellarletter.enchants.table.EfficiencyAscensionBonus;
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
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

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

        // 无权限，只作用于执行者自己：按效率等级重算全背包物品的采矿速度补偿。
        root.then(Commands.literal("fix").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            int changed = EfficiencyAscensionBonus.applyToInventory(player);
            player.inventoryMenu.broadcastChanges();
            ctx.getSource().sendSuccess(() -> Component.literal("已修正 " + changed + " 件物品的效率补偿"), false);
            return changed;
        }));

        root.then(Commands.literal("book")
                .requires(ADMIN_CHECK)
                .executes(ctx -> giveBook(ctx, ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> giveBook(ctx, EntityArgument.getPlayer(ctx, "player")))));

        root.then(Commands.literal("anvil")
                .requires(ADMIN_CHECK)
                .executes(ctx -> giveEilesBlock(ctx, ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> giveEilesBlock(ctx, EntityArgument.getPlayer(ctx, "player"))))
                .then(Commands.literal("build")
                        .then(Commands.argument("x", IntegerArgument.integer())
                                .then(Commands.argument("y", IntegerArgument.integer())
                                        .then(Commands.argument("z", IntegerArgument.integer())
                                                .executes(ctx -> buildEilesAnvil(ctx,
                                                        IntegerArgument.getInteger(ctx, "x"),
                                                        IntegerArgument.getInteger(ctx, "y"),
                                                        IntegerArgument.getInteger(ctx, "z"))))))));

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

        root.then(Commands.literal("potion").requires(ADMIN_CHECK)
                .then(Commands.literal("give")
                        .then(Commands.argument("kind", StringArgument.word())
                                .executes(ctx -> givePotion(ctx, ctx.getSource().getPlayerOrException(),
                                        StringArgument.getString(ctx, "kind"), "base", "potion"))
                                .then(Commands.argument("version", StringArgument.word())
                                        .executes(ctx -> givePotion(ctx, ctx.getSource().getPlayerOrException(),
                                                StringArgument.getString(ctx, "kind"),
                                                StringArgument.getString(ctx, "version"), "potion"))
                                        .then(Commands.argument("form", StringArgument.word())
                                                .executes(ctx -> givePotion(ctx, ctx.getSource().getPlayerOrException(),
                                                        StringArgument.getString(ctx, "kind"),
                                                        StringArgument.getString(ctx, "version"),
                                                        StringArgument.getString(ctx, "form")))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> givePotion(ctx, EntityArgument.getPlayer(ctx, "player"),
                                                                StringArgument.getString(ctx, "kind"),
                                                                StringArgument.getString(ctx, "version"),
                                                                StringArgument.getString(ctx, "form"))))))))
                .then(Commands.literal("status")
                        .executes(ctx -> potionStatus(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> potionStatus(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("clear")
                        .executes(ctx -> clearPotions(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> clearPotions(ctx, EntityArgument.getPlayer(ctx, "player"))))));

        root.then(Commands.literal("cost").requires(ADMIN_CHECK)
                .then(Commands.literal("give")
                        .then(Commands.argument("kind", StringArgument.word())
                                .executes(ctx -> giveCost(ctx, ctx.getSource().getPlayerOrException(),
                                        StringArgument.getString(ctx, "kind"), 1))
                                .then(Commands.argument("level", IntegerArgument.integer(1))
                                        .executes(ctx -> giveCost(ctx, ctx.getSource().getPlayerOrException(),
                                                StringArgument.getString(ctx, "kind"),
                                                IntegerArgument.getInteger(ctx, "level")))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> giveCost(ctx, EntityArgument.getPlayer(ctx, "player"),
                                                        StringArgument.getString(ctx, "kind"),
                                                        IntegerArgument.getInteger(ctx, "level")))))))
                .then(Commands.literal("clear")
                        .executes(ctx -> clearCosts(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> clearCosts(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("status")
                        .executes(ctx -> costStatus(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> costStatus(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("item")
                        .then(Commands.argument("kind", StringArgument.word())
                                .then(Commands.argument("level", IntegerArgument.integer(0))
                                        .executes(ctx -> setItemCost(ctx, ctx.getSource().getPlayerOrException(),
                                                StringArgument.getString(ctx, "kind"),
                                                IntegerArgument.getInteger(ctx, "level")))))));

        root.then(Commands.literal("reload")
                .requires(ADMIN_CHECK)
                .executes(ctx -> {
            ModConfig.load();
            RoadToLoopMod.configureDamageScript();
            EilesAnvilStructure.refresh();
            DamageScriptStatus settlement = DamageScriptManager.get().status(DamageScriptPhase.SETTLEMENT);
            DamageScriptStatus production = DamageScriptManager.get().status(DamageScriptPhase.PRODUCTION);
            String message = "roadtoloop 配置已重新加载；"
                    + damageScriptSummary(DamageScriptPhase.SETTLEMENT, settlement) + "；"
                    + damageScriptSummary(DamageScriptPhase.PRODUCTION, production);
            if (settlement.lastError() != null || production.lastError() != null) {
                ctx.getSource().sendFailure(Component.literal(message));
                return 0;
            }
            ctx.getSource().sendSuccess(() -> Component.literal(message), true);
            return 1;
        }));

        root.then(Commands.literal("damage")
                .requires(ADMIN_CHECK)
                .then(Commands.literal("reload")
                        .executes(ctx -> {
                            DamageScriptManager.get().reload();
                            DamageScriptStatus settlement = DamageScriptManager.get().status(DamageScriptPhase.SETTLEMENT);
                            DamageScriptStatus production = DamageScriptManager.get().status(DamageScriptPhase.PRODUCTION);
                            if (settlement.lastError() != null || production.lastError() != null) {
                                StringBuilder message = new StringBuilder("伤害脚本重载失败：");
                                if (settlement.lastError() != null) {
                                    message.append("伤害结算脚本：").append(settlement.lastError());
                                }
                                if (production.lastError() != null) {
                                    if (settlement.lastError() != null) {
                                        message.append("；");
                                    }
                                    message.append("伤害产生脚本：").append(production.lastError());
                                }
                                String text = message.toString();
                                ctx.getSource().sendFailure(Component.literal(text));
                                return 0;
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "伤害脚本已重新加载（伤害结算第 " + settlement.revision()
                                            + " 版，伤害产生第 " + production.revision() + " 版）"), true);
                            return 1;
                        }))
                .then(Commands.literal("status")
                        .executes(ctx -> {
                            DamageScriptStatus settlement = DamageScriptManager.get().status(DamageScriptPhase.SETTLEMENT);
                            DamageScriptStatus production = DamageScriptManager.get().status(DamageScriptPhase.PRODUCTION);
                            String details = damageScriptDetails(DamageScriptPhase.SETTLEMENT, settlement)
                                    + "\n\n"
                                    + damageScriptDetails(DamageScriptPhase.PRODUCTION, production);
                            ctx.getSource().sendSuccess(() -> Component.literal(details), false);
                            return 1;
                        })));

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

    private static int giveEilesBlock(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        // 一个完整伊莱斯砧需要 4 个顶部方块，直接给一组方便搭建。
        ItemStack stack = EilesAnvilItem.create();
        stack.setCount(4);
        if (!target.getInventory().add(stack)) {
            target.spawnAtLocation(target.level(), stack);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已给予 " + target.getGameProfile().name() + " 4 个伊莱斯砧块（放在 4 块铁砧上方）"), false);
        return 1;
    }

    private static int buildEilesAnvil(CommandContext<CommandSourceStack> ctx, int x, int y, int z) {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos anchor = new BlockPos(x, y, z);
        for (int dx = 0; dx < 2; dx++) {
            for (int dz = 0; dz < 2; dz++) {
                level.setBlock(anchor.offset(dx, 0, dz), Blocks.ANVIL.defaultBlockState(), 3);
                BlockPos top = anchor.offset(dx, 1, dz);
                level.setBlock(top, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
                EilesAnvilManager.mark(level, top);
            }
        }
        EilesAnvilManager.requestSync();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已在 " + x + " " + y + " " + z + " 放置伊莱斯砧（4 铁砧 + 4 伊莱斯块）"), true);
        return 1;
    }

    private static int givePotion(
            CommandContext<CommandSourceStack> ctx, ServerPlayer target, String kindArg, String versionArg, String formArg) {
        PotionKind kind = PotionKind.byId(kindArg);
        if (kind == null) {
            ctx.getSource().sendFailure(Component.literal("未知的药水种类：" + kindArg));
            return 0;
        }
        PotionVersion version;
        try {
            version = PotionVersion.valueOf(versionArg.toUpperCase());
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendFailure(Component.literal("未知的等级（base/long/strong）：" + versionArg));
            return 0;
        }
        if (!kind.supports(version)) {
            ctx.getSource().sendFailure(Component.literal(kind.zhName() + "药水不支持 " + versionArg + " 等级"));
            return 0;
        }
        PotionForm form = switch (formArg.toLowerCase()) {
            case "potion", "drink" -> PotionForm.POTION;
            case "splash" -> PotionForm.SPLASH;
            case "lingering" -> PotionForm.LINGERING;
            default -> null;
        };
        if (form == null) {
            ctx.getSource().sendFailure(Component.literal("未知的形态（potion/splash/lingering）：" + formArg));
            return 0;
        }
        ItemStack stack = ModPotions.create(kind, version, form);
        if (!target.getInventory().add(stack)) {
            target.spawnAtLocation(target.level(), stack);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已给予 " + target.getGameProfile().name() + " " + kind.id() + "/" + versionArg + "/" + formArg), false);
        return 1;
    }

    private static int potionStatus(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        PotionStatusData data = PotionStatusManager.get(target);
        StringBuilder builder = new StringBuilder(target.getGameProfile().name() + " 的自定义药水状态：");
        boolean any = false;
        for (PotionKind kind : PotionKind.values()) {
            int ticks = data.remaining(kind);
            if (ticks > 0) {
                any = true;
                builder.append(' ').append(kind.id()).append('=').append(ticks).append("刻");
            }
        }
        if (!any) {
            builder.append("无");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(builder.toString()), false);
        return 1;
    }

    private static int clearPotions(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        PotionStatusManager.clearAll(target);
        ctx.getSource().sendSuccess(() -> Component.literal("已清除 " + target.getGameProfile().name() + " 的自定义药水状态"), false);
        return 1;
    }

    private static int giveCost(
            CommandContext<CommandSourceStack> ctx, ServerPlayer target, String kindArg, int level) {
        CostKind kind = CostKind.byId(kindArg);
        if (kind == null) {
            ctx.getSource().sendFailure(Component.literal("未知的代价种类：" + kindArg));
            return 0;
        }
        CostStatusManager.apply(target, kind, level);
        int applied = CostStatusManager.level(target, kind);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已对 " + target.getGameProfile().name() + " 施加代价 " + kind.zhName()
                        + (kind.usesLevel() ? " " + applied + " 级" : "")), false);
        return 1;
    }

    private static int clearCosts(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        CostStatusManager.clearAll(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已清除 " + target.getGameProfile().name() + " 的全部代价状态"), false);
        return 1;
    }

    private static int costStatus(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        CostStatusData data = CostStatusManager.get(target);
        StringBuilder builder = new StringBuilder(target.getGameProfile().name() + " 的代价状态：");
        boolean any = false;
        for (CostKind kind : CostKind.values()) {
            int level = data.level(kind);
            if (level <= 0) {
                continue;
            }
            any = true;
            builder.append(' ').append(kind.id()).append('=').append(level);
            if (kind == CostKind.SCORCH) {
                builder.append('(').append(data.scorchTicks()).append("刻)");
            } else if (kind == CostKind.LIFE_DRAIN) {
                builder.append("(已扣除生命上限").append(data.lifeDrainReduction()).append("点)");
            }
        }
        if (!any) {
            builder.append("无");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(builder.toString()), false);
        return 1;
    }

    private static int setItemCost(
            CommandContext<CommandSourceStack> ctx, ServerPlayer player, String kindArg, int level) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("主手没有物品"));
            return 0;
        }
        if (level > 255) {
            ctx.getSource().sendFailure(Component.literal("等级不能超过 255"));
            return 0;
        }
        switch (kindArg) {
            case "brand" -> ItemCosts.setCosts(stack, level, ItemCosts.scorchLevel(stack));
            case "scorch" -> ItemCosts.setCosts(stack, ItemCosts.brandLevel(stack), level);
            default -> {
                ctx.getSource().sendFailure(Component.literal("未知的物品代价（brand/scorch）：" + kindArg));
                return 0;
            }
        }
        player.inventoryMenu.broadcastChanges();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "已设置主手物品的" + ("brand".equals(kindArg) ? "烙印" : "灼热") + "等级为 " + level), false);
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

    private static final DateTimeFormatter SCRIPT_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private static String damageScriptSummary(DamageScriptPhase phase, DamageScriptStatus status) {
        StringBuilder builder = new StringBuilder(phase.displayName());
        if (!status.enabled()) {
            builder.append("已禁用");
        } else if (status.loaded()) {
            builder.append("已加载（第 ").append(status.revision()).append(" 版）");
        } else {
            builder.append("未加载");
        }
        if (status.lastError() != null) {
            builder.append("；错误：").append(status.lastError());
        }
        return builder.toString();
    }

    private static String damageScriptDetails(DamageScriptPhase phase, DamageScriptStatus status) {
        StringBuilder builder = new StringBuilder(phase.displayName()).append("状态：");
        builder.append("\n启用：").append(status.enabled() ? "是" : "否");
        builder.append("\n热重载：").append(status.hotReload() ? "开" : "关");
        builder.append("\n文件：").append(status.file().isEmpty() ? "（未配置）" : status.file());
        if (status.fileMissing()) {
            builder.append("（当前不存在，沿用上一份有效脚本，若有）");
        }
        builder.append("\n已加载：").append(status.loaded() ? "是" : "否");
        if (status.loaded()) {
            builder.append("（第 ").append(status.revision()).append(" 版");
            if (status.loadedAtMillis() > 0) {
                builder.append("，")
                        .append(SCRIPT_TIME_FORMAT.format(Instant.ofEpochMilli(status.loadedAtMillis())));
            }
            builder.append("）");
        }
        builder.append("\n最后错误：").append(status.lastError() == null ? "无" : status.lastError());
        builder.append("\n最近运行错误：").append(status.lastRuntimeError() == null ? "无" : status.lastRuntimeError());
        return builder.toString();
    }
}
