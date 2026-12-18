package me.stellarletter.enchants.xp;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

public final class ModAttachments {
    public static final AttachmentType<CrimsonXpData> CRIMSON_XP = AttachmentRegistry.<CrimsonXpData>builder()
            .initializer(() -> CrimsonXpData.EMPTY)
            .persistent(CrimsonXpData.CODEC)
            .copyOnDeath()
            .buildAndRegister(ModInfo.id("crimson_xp"));

    private ModAttachments() {
    }

    public static void init() {
        // Class loading registers the attachment types.
    }
}
