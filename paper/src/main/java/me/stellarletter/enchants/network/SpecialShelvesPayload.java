package me.stellarletter.enchants.network;

import net.minecraft.core.BlockPos;

import java.util.List;

public record SpecialShelvesPayload(List<BlockPos> shelves) {
}
