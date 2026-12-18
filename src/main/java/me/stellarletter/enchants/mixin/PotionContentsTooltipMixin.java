package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ClientPotionTooltip;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(PotionContents.class)
public abstract class PotionContentsTooltipMixin {
    @Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$customPotionTooltip(
            TooltipContext context,
            Consumer<Component> lines,
            TooltipFlag flag,
            DataComponentGetter components,
            CallbackInfo ci
    ) {
        if (ClientPotionTooltip.addTooltip((PotionContents) (Object) this, context, lines, components)) {
            ci.cancel();
        }
    }
}
