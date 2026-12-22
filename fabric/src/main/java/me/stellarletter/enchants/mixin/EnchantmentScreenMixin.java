package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ClientCrimsonState;
import me.stellarletter.enchants.client.EnchantTableCrimson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.EnchantmentOptionButton;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes the special enchanting-table offer require crimson experience like vanilla requires
 * ordinary levels: the option is disabled (greyed out, not clickable) until the player holds the
 * required crimson level, and its tooltip explains both the requirement and the per-use cost.
 */
@Mixin(EnchantmentScreen.class)
public abstract class EnchantmentScreenMixin {
    @Shadow
    @Final
    private EnchantmentOptionButton[] enchantmentOptions;

    @Inject(method = "tickTooltipAndActiveState", at = @At("TAIL"))
    private void roadtoloop$applyCrimsonRequirement(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null
                || !(minecraft.player.containerMenu instanceof EnchantmentMenu enchantMenu)) {
            return;
        }
        for (int i = 0; i < this.enchantmentOptions.length; i++) {
            EnchantmentOptionButton option = this.enchantmentOptions[i];
            if (!option.active || !EnchantTableCrimson.isSpecial(enchantMenu, i)) {
                continue;
            }
            if (!minecraft.player.hasInfiniteMaterials()
                    && ClientCrimsonState.level() < EnchantTableCrimson.requirement(enchantMenu, i)) {
                option.active = false;
            }
        }
    }

    @Inject(method = "getTooltip", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$crimsonTooltip(int index, Component clue, CallbackInfoReturnable<Tooltip> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null
                || !(minecraft.player.containerMenu instanceof EnchantmentMenu enchantMenu)) {
            return;
        }
        if (EnchantTableCrimson.isSpecial(enchantMenu, index)) {
            cir.setReturnValue(EnchantTableCrimson.buildTooltip(enchantMenu, index, clue));
        }
    }
}
