package me.stellarletter.enchants.paper;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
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
import me.stellarletter.enchants.expansion.ExpansionMenuOpener;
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
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Paper command executor mirroring the Fabric /roadtoloop command tree. */
public final class PaperCommands implements BasicCommand {
    public static final String ADMIN_PERMISSION = "roadtoloop.admin";

    private static final DateTimeFormatter SCRIPT_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final RoadToLoopPlugin plugin;

    public PaperCommands(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean canUse(CommandSender sender) {
        return true;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        try {
            if (args.length == 0) {
                sender.sendMessage("用法：/roadtoloop <backpack|fix|book|anvil|xp|potion|cost|reload|damage|debug>");
                return;
            }
            switch (args[0]) {
                case "backpack" -> {
                    ExpansionMenuOpener.open(requirePlayer(source));
                    sender.sendMessage("已打开扩容背包");
                }
                case "fix" -> {
                    ServerPlayer player = requirePlayer(source);
                    int changed = EfficiencyAscensionBonus.applyToInventory(player);
                    player.inventoryMenu.broadcastChanges();
                    sender.sendMessage("已修正 " + changed + " 件物品的效率补偿");
                }
                case "book" -> giveBook(source, sender, args);
                case "anvil" -> anvil(source, sender, args);
                case "xp" -> xp(source, sender, args);
                case "potion" -> potion(source, sender, args);
                case "cost" -> cost(source, sender, args);
                case "reload" -> {
                    if (!requireAdmin(sender)) return;
                    plugin.configureDamageScript();
                    EilesAnvilStructure.refresh();
                    DamageScriptStatus settlement = DamageScriptManager.get().status(DamageScriptPhase.SETTLEMENT);
                    DamageScriptStatus production = DamageScriptManager.get().status(DamageScriptPhase.PRODUCTION);
                    String message = "roadtoloop 配置已重新加载；"
                            + damageScriptSummary(DamageScriptPhase.SETTLEMENT, settlement) + "，"
                            + damageScriptSummary(DamageScriptPhase.PRODUCTION, production);
                    sender.sendMessage(message);
                }
                case "damage" -> damage(sender, args);
                default -> sender.sendMessage("未知的子命令：" + args[0]);
            }
        } catch (IllegalArgumentException e) {
            sender.sendMessage(e.getMessage());
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length == 0 || args.length == 1) {
            String prefix = args.length == 0 ? "" : args[0];
            return filter(List.of("backpack", "fix", "book", "anvil", "xp", "potion", "cost", "reload", "damage", "debug"), prefix);
        }
        return switch (args[0]) {
            case "anvil" -> args.length == 2 ? filter(List.of("build"), args[1]) : List.of();
            case "xp" -> args.length == 2 ? filter(List.of("get", "add", "set", "unlock"), args[1]) : List.of();
            case "potion" -> args.length == 2 ? filter(List.of("give", "status", "clear"), args[1]) : List.of();
            case "cost" -> args.length == 2 ? filter(List.of("give", "clear", "status", "item"), args[1]) : List.of();
            case "damage" -> args.length == 2 ? filter(List.of("reload", "status"), args[1]) : List.of();
            default -> List.of();
        };
    }

    private static Collection<String> filter(List<String> options, String prefix) {
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(prefix)) {
                out.add(option);
            }
        }
        return out;
    }

    private static ServerPlayer requirePlayer(CommandSourceStack source) {
        if (source.getSender() instanceof Player player) {
            return ((CraftPlayer) player).getHandle();
        }
        throw new IllegalArgumentException("请在游戏内执行该命令");
    }

    private static boolean requireAdmin(CommandSender sender) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage("你没有权限执行该命令");
            return false;
        }
        return true;
    }

    private static ServerPlayer targetPlayer(CommandSourceStack source, String[] args, int index, CommandSender sender) {
        if (args.length > index && args[index] != null && !args[index].isEmpty()) {
            Player target = Bukkit.getPlayerExact(args[index]);
            if (target == null) {
                sender.sendMessage("未找到玩家：" + args[index]);
                return null;
            }
            return ((CraftPlayer) target).getHandle();
        }
        Player player = source.getSender() instanceof Player p ? p : null;
        if (player == null) {
            sender.sendMessage("请在游戏内执行或指定玩家");
            return null;
        }
        return ((CraftPlayer) player).getHandle();
    }

    private void giveBook(CommandSourceStack source, CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return;
        ServerPlayer target = targetPlayer(source, args, 1, sender);
        if (target == null) return;
        ItemStack stack = SpecialBook.create();
        if (!target.getInventory().add(stack)) {
            target.spawnAtLocation(target.level(), stack);
        }
        sender.sendMessage("已给予 " + target.getGameProfile().name() + " 特殊书");
    }

    private void anvil(CommandSourceStack source, CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length >= 2 && args[1].equals("build")) {
            if (args.length < 5) {
                sender.sendMessage("用法：/roadtoloop anvil build <x> <y> <z>");
                return;
            }
            int x = Integer.parseInt(args[2]);
            int y = Integer.parseInt(args[3]);
            int z = Integer.parseInt(args[4]);
            ServerLevel level = requirePlayer(source).level();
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
            sender.sendMessage("已在 " + x + " " + y + " " + z + " 放置伊莱斯砧（4 铁砧 + 4 伊莱斯块）");
            return;
        }
        ServerPlayer target = targetPlayer(source, args, 1, sender);
        if (target == null) return;
        ItemStack stack = EilesAnvilItem.create();
        stack.setCount(4);
        if (!target.getInventory().add(stack)) {
            target.spawnAtLocation(target.level(), stack);
        }
        sender.sendMessage("已给予 " + target.getGameProfile().name() + " 4 个伊莱斯砧块（放在 4 块铁砧上方）");
    }

    private void xp(CommandSourceStack source, CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) {
            sender.sendMessage("用法：/roadtoloop xp <get|add|set|unlock> ...");
            return;
        }
        switch (args[1]) {
            case "get" -> {
                ServerPlayer target = targetPlayer(source, args, 2, sender);
                if (target == null) return;
                CrimsonXpData data = CrimsonXpManager.get(target);
                sender.sendMessage(target.getGameProfile().name() + " 的猩红经验：" + data.level()
                        + " 级，进度 " + Math.round(data.progress() * 100.0F) + "%"
                        + (data.absorbed() ? "" : "（尚未吸收过，不显示）"));
            }
            case "add" -> {
                if (args.length < 3) {
                    sender.sendMessage("用法：/roadtoloop xp add <points> [player]");
                    return;
                }
                int points = Integer.parseInt(args[2]);
                ServerPlayer target = targetPlayer(source, args, 3, sender);
                if (target == null) return;
                CrimsonXpManager.addPoints(target, points);
                sender.sendMessage("已为 " + target.getGameProfile().name() + " 增加 " + points + " 点猩红经验");
            }
            case "set" -> {
                if (args.length < 3) {
                    sender.sendMessage("用法：/roadtoloop xp set <level> [player]");
                    return;
                }
                int level = Integer.parseInt(args[2]);
                ServerPlayer target = targetPlayer(source, args, 3, sender);
                if (target == null) return;
                CrimsonXpManager.setLevel(target, level);
                sender.sendMessage("已将 " + target.getGameProfile().name() + " 的猩红等级设为 " + level);
            }
            case "unlock" -> {
                ServerPlayer target = targetPlayer(source, args, 2, sender);
                if (target == null) return;
                CrimsonXpManager.setAbsorbed(target, true);
                sender.sendMessage("已解锁 " + target.getGameProfile().name() + " 的猩红经验显示");
            }
            default -> sender.sendMessage("未知的 xp 子命令：" + args[1]);
        }
    }

    private void potion(CommandSourceStack source, CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) {
            sender.sendMessage("用法：/roadtoloop potion <give|status|clear> ...");
            return;
        }
        switch (args[1]) {
            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage("用法：/roadtoloop potion give <kind> [version] [form] [player]");
                    return;
                }
                String kindArg = args[2];
                String versionArg = args.length >= 4 ? args[3] : "base";
                String formArg = args.length >= 5 ? args[4] : "potion";
                PotionKind kind = PotionKind.byId(kindArg);
                if (kind == null) {
                    sender.sendMessage("未知的药水种类：" + kindArg);
                    return;
                }
                PotionVersion version;
                try {
                    version = PotionVersion.valueOf(versionArg.toUpperCase());
                } catch (IllegalArgumentException e) {
                    sender.sendMessage("未知的等级（base/long/strong）：" + versionArg);
                    return;
                }
                if (!kind.supports(version)) {
                    sender.sendMessage(kind.zhName() + "药水不支持 " + versionArg + " 等级");
                    return;
                }
                PotionForm form = switch (formArg.toLowerCase()) {
                    case "potion", "drink" -> PotionForm.POTION;
                    case "splash" -> PotionForm.SPLASH;
                    case "lingering" -> PotionForm.LINGERING;
                    default -> null;
                };
                if (form == null) {
                    sender.sendMessage("未知的形态（potion/splash/lingering）：" + formArg);
                    return;
                }
                ServerPlayer target = targetPlayer(source, args, 5, sender);
                if (target == null) return;
                ItemStack stack = ModPotions.create(kind, version, form);
                if (!target.getInventory().add(stack)) {
                    target.spawnAtLocation(target.level(), stack);
                }
                sender.sendMessage("已给予 " + target.getGameProfile().name() + " "
                        + kind.id() + "/" + versionArg + "/" + formArg);
            }
            case "status" -> {
                ServerPlayer target = targetPlayer(source, args, 2, sender);
                if (target == null) return;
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
                sender.sendMessage(builder.toString());
            }
            case "clear" -> {
                ServerPlayer target = targetPlayer(source, args, 2, sender);
                if (target == null) return;
                PotionStatusManager.clearAll(target);
                sender.sendMessage("已清除 " + target.getGameProfile().name() + " 的自定义药水状态");
            }
            default -> sender.sendMessage("未知的 potion 子命令：" + args[1]);
        }
    }

    private void cost(CommandSourceStack source, CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) {
            sender.sendMessage("用法：/roadtoloop cost <give|clear|status|item> ...");
            return;
        }
        switch (args[1]) {
            case "give" -> {
                if (args.length < 3) {
                    sender.sendMessage("用法：/roadtoloop cost give <kind> [level] [player]");
                    return;
                }
                CostKind kind = CostKind.byId(args[2]);
                if (kind == null) {
                    sender.sendMessage("未知的代价种类：" + args[2]);
                    return;
                }
                int level = 1;
                int playerIndex = 4;
                if (args.length >= 4) {
                    try {
                        level = Integer.parseInt(args[3]);
                    } catch (NumberFormatException e) {
                        playerIndex = 3;
                    }
                }
                ServerPlayer target = targetPlayer(source, args, playerIndex, sender);
                if (target == null) return;
                CostStatusManager.apply(target, kind, level);
                int applied = CostStatusManager.level(target, kind);
                sender.sendMessage("已对 " + target.getGameProfile().name() + " 施加代价 " + kind.zhName()
                        + (kind.usesLevel() ? " " + applied + " 级" : ""));
            }
            case "clear" -> {
                ServerPlayer target = targetPlayer(source, args, 2, sender);
                if (target == null) return;
                CostStatusManager.clearAll(target);
                sender.sendMessage("已清除 " + target.getGameProfile().name() + " 的全部代价状态");
            }
            case "status" -> {
                ServerPlayer target = targetPlayer(source, args, 2, sender);
                if (target == null) return;
                CostStatusData data = CostStatusManager.get(target);
                StringBuilder builder = new StringBuilder(target.getGameProfile().name() + " 的代价状态：");
                boolean any = false;
                for (CostKind kind : CostKind.values()) {
                    int level = data.level(kind);
                    if (level <= 0) continue;
                    any = true;
                    builder.append(' ').append(kind.id()).append('=').append(level);
                    if (kind == CostKind.SCORCH) {
                        builder.append('(').append(data.scorchTicks()).append("刻）");
                    } else if (kind == CostKind.LIFE_DRAIN) {
                        builder.append("(已扣除生命上限 ").append(data.lifeDrainReduction()).append("点)");
                    }
                }
                if (!any) {
                    builder.append("无");
                }
                sender.sendMessage(builder.toString());
            }
            case "item" -> {
                if (args.length < 4) {
                    sender.sendMessage("用法：/roadtoloop cost item <brand|scorch> <level>");
                    return;
                }
                ServerPlayer player = requirePlayer(source);
                ItemStack stack = player.getMainHandItem();
                if (stack.isEmpty()) {
                    sender.sendMessage("主手没有物品");
                    return;
                }
                int level = Integer.parseInt(args[3]);
                if (level > 255) {
                    sender.sendMessage("等级不能超过 255");
                    return;
                }
                switch (args[2]) {
                    case "brand" -> ItemCosts.setCosts(stack, level, ItemCosts.scorchLevel(stack));
                    case "scorch" -> ItemCosts.setCosts(stack, ItemCosts.brandLevel(stack), level);
                    default -> {
                        sender.sendMessage("未知的物品代价（brand/scorch）：" + args[2]);
                        return;
                    }
                }
                player.inventoryMenu.broadcastChanges();
                sender.sendMessage("已设置主手物品的" + ("brand".equals(args[2]) ? "烙印" : "灼热") + "等级为 " + level);
            }
            default -> sender.sendMessage("未知的 cost 子命令：" + args[1]);
        }
    }

    private void damage(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) return;
        if (args.length < 2) {
            sender.sendMessage("用法：/roadtoloop damage <reload|status>");
            return;
        }
        switch (args[1]) {
            case "reload" -> {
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
                    sender.sendMessage(message.toString());
                    return;
                }
                sender.sendMessage("伤害脚本已重新加载（伤害结算第 " + settlement.revision()
                        + " 版，伤害产生第 " + production.revision() + " 版）");
            }
            case "status" -> {
                DamageScriptStatus settlement = DamageScriptManager.get().status(DamageScriptPhase.SETTLEMENT);
                DamageScriptStatus production = DamageScriptManager.get().status(DamageScriptPhase.PRODUCTION);
                sender.sendMessage(damageScriptDetails(DamageScriptPhase.SETTLEMENT, settlement)
                        + "\n\n" + damageScriptDetails(DamageScriptPhase.PRODUCTION, production));
            }
            default -> sender.sendMessage("未知的 damage 子命令：" + args[1]);
        }
    }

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
                builder.append("，").append(SCRIPT_TIME_FORMAT.format(Instant.ofEpochMilli(status.loadedAtMillis())));
            }
            builder.append("）");
        }
        builder.append("\n最后错误：").append(status.lastError() == null ? "无" : status.lastError());
        builder.append("\n最近运行错误：").append(status.lastRuntimeError() == null ? "无" : status.lastRuntimeError());
        return builder.toString();
    }
}
