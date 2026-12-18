package me.stellarletter.enchants.cost;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

public final class CostAttachments {
    /**
     * 永久代价状态。死亡、喝牛奶、{@code /effect clear} 都不会清除；
     * {@code copyOnDeath} 保证死亡重生后仍然保留（与原版药水不同）。
     */
    public static final AttachmentType<CostStatusData> STATUS = AttachmentRegistry.<CostStatusData>builder()
            .initializer(() -> CostStatusData.EMPTY)
            .persistent(CostStatusData.CODEC)
            .copyOnDeath()
            .buildAndRegister(ModInfo.id("cost_status"));

    private CostAttachments() {
    }

    public static void init() {
        // 类加载即注册
    }
}
