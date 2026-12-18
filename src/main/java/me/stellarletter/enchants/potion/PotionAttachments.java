package me.stellarletter.enchants.potion;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

public final class PotionAttachments {
    /** 自定义药水状态。默认不复制到重生后的玩家（与原版药水效果一样，死亡会清空）。 */
    public static final AttachmentType<PotionStatusData> STATUS = AttachmentRegistry.<PotionStatusData>builder()
            .initializer(() -> PotionStatusData.EMPTY)
            .persistent(PotionStatusData.CODEC)
            .buildAndRegister(ModInfo.id("potion_status"));

    private PotionAttachments() {
    }

    public static void init() {
        // 类加载即注册
    }
}
