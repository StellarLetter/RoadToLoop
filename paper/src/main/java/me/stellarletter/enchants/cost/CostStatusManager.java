package me.stellarletter.enchants.cost;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.network.CostNetworking;
import me.stellarletter.enchants.paper.PaperPlayerData;
import net.minecraft.core.Holder;
import org.bukkit.NamespacedKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 幕布·代价（永久“药水”效果）的服务端结算。
 *
 * <p>所有代价状态都保存在玩家附件里，死亡/牛奶/效果清除/重登都不会移除。
 * 只有管理员命令 {@code /roadtoloop cost clear} 能清掉。</p>
 */
public final class CostStatusManager {
    /** 灼烧：第一次使用灼热装备后 24 分钟，并在仍持有灼热装备时每 20 刻刷新。 */
    public static final int SCORCH_TICKS = 24 * 60 * 20;
    /** 灼烧每 40 刻（2 秒）扣一次血。 */
    public static final int SCORCH_DAMAGE_INTERVAL = 40;
    /** 灼热装备刷新灼烧的间隔：每 20 刻（1 秒）。 */
    public static final int SCORCH_REFRESH_INTERVAL = 20;
    /** 生命枯竭：每 20 分钟减少一次生命上限。 */
    public static final int LIFE_DRAIN_INTERVAL = 20 * 60 * 20;

    /** 绝对伤害：自定义伤害类型，bypass 标签在 data/minecraft/tags/damage_type 下。 */
    private static final ResourceKey<DamageType> ABSOLUTE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ModInfo.id("absolute"));
    private static final Identifier LIFE_DRAIN_MODIFIER = ModInfo.id("cost_life_drain");
    /** 每 20 刻结算一次的“日出 / 孤独诅咒”节拍。 */
    private static final int SECOND = 20;

    private static final NamespacedKey KEY = PaperPlayerData.key("cost_status");

    private CostStatusManager() {
    }

    public static CostStatusData get(ServerPlayer player) {
        return PaperPlayerData.get(player, KEY, CostStatusData.CODEC, CostStatusData.EMPTY);
    }

    private static void store(ServerPlayer player, CostStatusData data) {
        PaperPlayerData.set(player, KEY, CostStatusData.CODEC, data);
    }

    public static boolean has(ServerPlayer player, CostKind kind) {
        return get(player).has(kind);
    }

    public static int level(ServerPlayer player, CostKind kind) {
        return get(player).level(kind);
    }

    /** 施加（或覆盖）一种代价。不区分等级的种类强制为 1 级。 */
    public static void apply(ServerPlayer player, CostKind kind, int level) {
        int value = kind.usesLevel() ? Math.clamp(level, 1, 255) : 1;
        CostStatusData data = get(player).withLevel(kind, value);
        if (kind == CostKind.SCORCH) {
            data = data.withScorchTicks(SCORCH_TICKS);
        }
        store(player, data);
        if (kind == CostKind.ETERNAL_WEAKNESS) {
            ensureEternalWeakness(player);
        } else if (kind == CostKind.LIFE_DRAIN) {
            ensureLifeDrain(player, data.lifeDrainReduction());
        }
        CostNetworking.send(player, data);
        if (kind == CostKind.HEAVINESS) {
            syncClientHealth(player);
        }
    }

    /**
     * 移除一种代价。生命枯竭已经扣掉的生命上限不会返还（那是已经发生的事实）；
     * 要完全恢复请使用 {@link #clearAll(ServerPlayer)}。
     */
    public static void remove(ServerPlayer player, CostKind kind) {
        CostStatusData data = get(player).withoutLevel(kind);
        if (kind == CostKind.SCORCH) {
            data = data.withScorchTicks(0);
        }
        if (kind == CostKind.LIFE_DRAIN) {
            data = data.withLifeDrainTicks(0);
        }
        store(player, data);
        if (kind == CostKind.ETERNAL_WEAKNESS) {
            player.removeEffect(MobEffects.WEAKNESS);
        }
        CostNetworking.send(player, data);
        if (kind == CostKind.HEAVINESS) {
            syncClientHealth(player);
        }
    }

    /** 管理员清理：清除全部代价状态，并把生命枯竭扣掉的生命上限还回去。 */
    public static void clearAll(ServerPlayer player) {
        CostStatusData old = get(player);
        store(player, CostStatusData.EMPTY);
        ensureLifeDrain(player, 0);
        if (old.has(CostKind.ETERNAL_WEAKNESS)) {
            player.removeEffect(MobEffects.WEAKNESS);
        }
        CostNetworking.send(player, CostStatusData.EMPTY);
        syncClientHealth(player);
    }

    /** 玩家进入服务器 / 重生：重新应用那些需要落到属性或原版效果上的代价。 */
    public static void onJoin(ServerPlayer player) {
        CostStatusData data = get(player);
        ensureLifeDrain(player, data.lifeDrainReduction());
        if (data.has(CostKind.ETERNAL_WEAKNESS)) {
            ensureEternalWeakness(player);
        }
        CostNetworking.send(player, data);
        if (data.has(CostKind.HEAVINESS)) {
            syncClientHealth(player);
        }
    }

    /** 玩家使用了一件物品：如果它带灼热，触发（或刷新）灼烧。 */
    public static void onItemUsed(ServerPlayer player, ItemStack used) {
        int scorch = ItemCosts.scorchLevel(used);
        if (scorch <= 0) {
            return;
        }
        CostStatusData data = get(player);
        int newLevel = Math.max(data.level(CostKind.SCORCH), scorch);
        data = data.withLevel(CostKind.SCORCH, newLevel).withScorchTicks(SCORCH_TICKS);
        store(player, data);
    }

    /** 每服务端刻调用。 */
    public static void serverTick(ServerPlayer player) {
        CostStatusData old = get(player);
        CostStatusData data = old;

        if (data.has(CostKind.ETERNAL_WEAKNESS)) {
            ensureEternalWeakness(player);
        }
        if (data.has(CostKind.HEAVINESS) && player.isSprinting()) {
            player.setSprinting(false);
        }
        if (data.has(CostKind.DECAY)) {
            if (player.getFoodData().getFoodLevel() != 1) {
                player.getFoodData().setFoodLevel(1);
            }
            if (player.getFoodData().getSaturationLevel() != 0.0F) {
                player.getFoodData().setSaturation(0.0F);
            }
        }

        if (data.has(CostKind.SCORCH)) {
            // 仍持有灼热装备时，每秒把 24 分钟重置一次。
            if (player.tickCount % SCORCH_REFRESH_INTERVAL == 0) {
                int held = highestHeldScorch(player);
                if (held > 0) {
                    data = data.withLevel(CostKind.SCORCH, Math.max(data.level(CostKind.SCORCH), held))
                            .withScorchTicks(SCORCH_TICKS);
                }
            }
            if (player.tickCount % SCORCH_DAMAGE_INTERVAL == 0
                    && !player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                absoluteDamage(player, data.level(CostKind.SCORCH));
            }
            int remaining = data.scorchTicks() - 1;
            if (remaining <= 0) {
                data = data.withoutLevel(CostKind.SCORCH).withScorchTicks(0);
            } else {
                data = data.withScorchTicks(remaining);
            }
        } else if (data.scorchTicks() != 0) {
            data = data.withScorchTicks(0);
        }

        if (data.has(CostKind.LIFE_DRAIN)) {
            int timer = data.lifeDrainTicks() + 1;
            if (timer >= LIFE_DRAIN_INTERVAL) {
                timer -= LIFE_DRAIN_INTERVAL;
                int amount = data.level(CostKind.LIFE_DRAIN);
                int reduction = Math.min(65535, data.lifeDrainReduction() + amount);
                data = data.withLifeDrainReduction(reduction);
                ensureLifeDrain(player, reduction);
                player.sendSystemMessage(Component.translatableWithFallback(
                        "roadtoloop.cost.life_drain.trigger",
                        "生命枯竭：生命上限减少了 %s 点", amount));
            }
            data = data.withLifeDrainTicks(timer);
        } else if (data.lifeDrainTicks() != 0) {
            data = data.withLifeDrainTicks(0);
        }

        if (player.tickCount % SECOND == 0 && data.has(CostKind.LONELINESS_CURSE)) {
            applyLonelinessCurse(player, data.level(CostKind.LONELINESS_CURSE));
        }

        if (!data.equals(old)) {
            store(player, data);
        }
        if (player.tickCount % 20 == 0) {
            CostNetworking.send(player, data);
            if (data.has(CostKind.HEAVINESS)) {
                syncClientHealth(player);
            }
        }
    }

    /**
     * 原版只在生命/饱食度数值发生变化时发送 {@code ClientboundSetHealthPacket}。
     * 沉重对无 mod 客户端的饱食度遮盖需要每秒主动重发一次，否则刚施加/重发后
     * 客户端看不到被压低的饱食度，也就仍能开始疾跑。包的改写由
     * {@code ServerPacketCostMixin} 完成。
     */
    private static void syncClientHealth(ServerPlayer player) {
        if (CostNetworking.hasModClient(player)) {
            return;
        }
        int food = player.getFoodData().getFoodLevel();
        if (has(player, CostKind.HEAVINESS) && food > 6) {
            // Same cap the Fabric outgoing-packet mixin applies for no-mod heaviness players.
            food = 6;
        }
        player.connection.send(new ClientboundSetHealthPacket(
                player.getHealth(),
                food,
                player.getFoodData().getSaturationLevel()));
    }

    /** 其他玩家每隔 10n 格内有任何其他玩家时，范围内所有其他玩家每秒受 1 点绝对伤害。 */
    private static void applyLonelinessCurse(ServerPlayer cursed, int level) {
        double radius = 10.0D * level;
        double radiusSq = radius * radius;
        List<ServerPlayer> targets = new ArrayList<>();
        for (ServerPlayer other : cursed.level().players()) {
            if (other == cursed || other.isSpectator() || other.isDeadOrDying()) {
                continue;
            }
            if (other.distanceToSqr(cursed) <= radiusSq) {
                targets.add(other);
            }
        }
        if (targets.isEmpty()) {
            return;
        }
        for (ServerPlayer target : targets) {
            absoluteDamage(target, 1.0F);
        }
    }

    /** 物品栏（不含装备栏）或副手里的最高灼热等级。 */
    public static int highestHeldScorch(ServerPlayer player) {
        int highest = 0;
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.getNonEquipmentItems()) {
            highest = Math.max(highest, ItemCosts.scorchLevel(stack));
        }
        return Math.max(highest, ItemCosts.scorchLevel(player.getOffhandItem()));
    }

    private static void ensureEternalWeakness(ServerPlayer player) {
        MobEffectInstance current = player.getEffect(MobEffects.WEAKNESS);
        if (current != null && current.getDuration() == MobEffectInstance.INFINITE_DURATION) {
            return;
        }
        int amplifier = current == null ? 0 : current.getAmplifier();
        player.addEffect(new MobEffectInstance(
                MobEffects.WEAKNESS, MobEffectInstance.INFINITE_DURATION, amplifier, false, false, true));
    }

    private static void ensureLifeDrain(ServerPlayer player, int reduction) {
        AttributeInstance instance = player.getAttribute(Attributes.MAX_HEALTH);
        if (instance == null) {
            return;
        }
        double applied = Math.min(Math.max(0, reduction), Math.max(0.0D, instance.getBaseValue() - 1.0D));
        if (applied <= 0.0D) {
            if (instance.hasModifier(LIFE_DRAIN_MODIFIER)) {
                instance.removeModifier(LIFE_DRAIN_MODIFIER);
            }
            return;
        }
        AttributeModifier existing = instance.getModifier(LIFE_DRAIN_MODIFIER);
        if (existing == null || existing.amount() != -applied) {
            instance.addOrUpdateTransientModifier(
                    new AttributeModifier(LIFE_DRAIN_MODIFIER, -applied, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /**
     * 绝对伤害：使用数据包定义的 {@code roadtoloop:absolute} 伤害类型，
     * 它加入了全部 bypass 标签（护甲、保护魔咒、抗性、效果、无敌刻、无敌）。
     * 灼烧的“只有抗火能挡”在调用前单独判断。
     *
     * <p>因为该伤害类型绕过原版无敌，创造模式与旁观者需要按游戏模式单独豁免
     * （见 {@link CostDamageRules#immuneToCostDamage}）：代价状态照常保留，只是不扣血。</p>
     */
    public static void absoluteDamage(ServerPlayer target, float amount) {
        if (amount <= 0.0F || target.isDeadOrDying()
                || CostDamageRules.immuneToCostDamage(target.getBukkitEntity().getGameMode())) {
            return;
        }
        ServerLevel level = target.level();
        Holder<DamageType> type = level.registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE)
                .get(ABSOLUTE)
                .orElse(null);
        if (type == null) {
            // 数据包未加载时至少保证伤害生效（不过会经过原版减免）。
            target.hurtServer(level, level.damageSources().genericKill(), amount);
            return;
        }
        // 原版 actuallyHurt 在护甲/魔抗/抗性之后还会扣伤害吸收（金苹果等）。
        // “绝对伤害”不应被吸收抵消：临时把吸收值挪开，结算完再放回。
        float absorption = target.getAbsorptionAmount();
        if (absorption > 0.0F) {
            target.setAbsorptionAmount(0.0F);
        }
        try {
            target.hurtServer(level, new DamageSource(type), amount);
        } finally {
            if (!target.isRemoved() && target.isAlive() && absorption > 0.0F) {
                target.setAbsorptionAmount(absorption);
            }
        }
    }
}
