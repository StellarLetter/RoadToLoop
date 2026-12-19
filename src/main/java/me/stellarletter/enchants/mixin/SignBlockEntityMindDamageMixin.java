package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 心灵损伤玩家编辑告示牌时，服务器在写入前先把四行都替换成原版乱码样式。
 * 其他玩家看到并保存下来的也是乱码，这样他的“打字”无法传达信息。
 */
@Mixin(SignBlockEntity.class)
public abstract class SignBlockEntityMindDamageMixin {
    @Inject(method = "updateSignText", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$garbleSignEdit(
            Player player, SignTextSlot slot, List<FilteredText> lines, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || !CostStatusManager.has(serverPlayer, CostKind.MIND_DAMAGE)) {
            return;
        }
        SignBlockEntity self = (SignBlockEntity) (Object) this;
        if (self.isWaxed()
                || self.getLevel() == null
                || !player.getUUID().equals(self.getPlayerWhoMayEdit())) {
            return;
        }
        SignText current = self.getText(slot);
        SignText.Mutable mutable = current.asMutable();
        List<Component> currentMessages = current.getMessages(false);
        for (int i = 0; i < lines.size() && i < SignText.LINES; i++) {
            Style style = i < currentMessages.size()
                    ? currentMessages.get(i).getStyle().withObfuscated(true)
                    : Style.EMPTY.withObfuscated(true);
            mutable.setLine(i, Component.literal(lines.get(i).filteredOrEmpty()).setStyle(style));
        }
        self.setText(mutable.asImmutable(), slot);
        self.setAllowedPlayerEditor(null);
        self.getLevel().sendBlockUpdated(self.getBlockPos(), self.getBlockState(), self.getBlockState(), 3);
        ci.cancel();
    }
}
