package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.cost.ItemCosts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 物品上的代价（烙印、灼热）的词条结算：
 * <ul>
 *   <li>烙印 n 级：把最终耐久损耗乘以 {@code 0.5n + 1}（烙印 II 即两倍，可用次数约减半）。</li>
 *   <li>灼热：第一次使用带灼热的物品（使用、放置、攻击、消耗耐久）时触发 {灼烧}。</li>
 * </ul>
 */
@Mixin(ItemStack.class)
public abstract class ItemStackCostMixin {
    @Inject(
            method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD")
    )
    private void roadtoloop$costOnUse(
            Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer serverPlayer) {
            CostStatusManager.onItemUsed(serverPlayer, (ItemStack) (Object) this);
        }
    }

    @Inject(method = "useOn", at = @At("HEAD"))
    private void roadtoloop$costOnUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (context.getLevel() instanceof ServerLevel && context.getPlayer() instanceof ServerPlayer serverPlayer) {
            CostStatusManager.onItemUsed(serverPlayer, (ItemStack) (Object) this);
        }
    }

    @Inject(method = "processDurabilityChange", at = @At("RETURN"), cancellable = true)
    private void roadtoloop$costOnDurability(
            int amount, ServerLevel level, ServerPlayer player, CallbackInfoReturnable<Integer> cir) {
        ItemStack self = (ItemStack) (Object) this;
        if (player != null) {
            // 挖方块、攻击、装备被打等最终都会让耐久变化，视为“使用了该装备”。
            CostStatusManager.onItemUsed(player, self);
        }
        int changed = cir.getReturnValueI();
        if (changed > 0) {
            cir.setReturnValue(ItemCosts.adjustDurabilityForBrand(self, changed));
        }
    }
}
