package me.stellarletter.enchants.anvil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.stellarletter.enchants.ModInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 每存储层（维度）记住哪些位置是由「伊莱斯砧块」物品放置的。
 * 这些位置的世界实际方块是岩浆块（无 mod 回退），模组客户端会用新方块模型覆盖显示。
 */
public final class EilesAnvilData extends SavedData {
    public static final Codec<EilesAnvilData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.listOf().optionalFieldOf("eiles_blocks", List.of())
                    .forGetter(EilesAnvilData::eilesBlocks)
    ).apply(instance, EilesAnvilData::new));

    public static final SavedDataType<EilesAnvilData> TYPE = new SavedDataType<>(
            ModInfo.id("eiles_anvil"),
            EilesAnvilData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    );

    private final Set<BlockPos> eilesBlocks = new HashSet<>();

    public EilesAnvilData() {
    }

    public EilesAnvilData(List<BlockPos> blocks) {
        this.eilesBlocks.addAll(blocks);
    }

    public static EilesAnvilData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<BlockPos> eilesBlocks() {
        return List.copyOf(eilesBlocks);
    }

    public Set<BlockPos> copySet() {
        return Set.copyOf(eilesBlocks);
    }

    public boolean contains(BlockPos pos) {
        return eilesBlocks.contains(pos);
    }

    public void add(BlockPos pos) {
        if (eilesBlocks.add(pos.immutable())) {
            this.setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (eilesBlocks.remove(pos)) {
            this.setDirty();
        }
    }
}
