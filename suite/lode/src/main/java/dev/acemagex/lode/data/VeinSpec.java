package dev.acemagex.lode.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One entry of the {@code lode:vein} datapack registry: a {@link VeinFile} read with the game's biome and block holder
 * sets (sketch section 2). Files live at {@code data/<namespace>/lode/vein/<path>.json}; read when the server starts,
 * like other worldgen data, and not again on {@code /reload} (though a {@code /reload} rebinds the tags they name).
 */
public record VeinSpec(VeinFile<HolderSet<Biome>, HolderSet<Block>, Block> file) {

    public static final ResourceKey<Registry<VeinSpec>> REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("lode", "vein"));

    /**
     * A vein block must be a full block you cannot see through, with no fluid, that does not fall, melt, hide a
     * silverfish or burn, and that blocks motion: the parts of the cover rule a block's default state answers alone.
     * Blocks exist before datapack registries are read, so a bad file is refused at load, naming the file.
     */
    static final Codec<Block> VEIN_BLOCK = BuiltInRegistries.BLOCK.byNameCodec().validate(b -> {
        final BlockState s = b.defaultBlockState();
        final boolean ok = s.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && s.getFluidState().isEmpty()
                && !(b instanceof Fallable) && !(b instanceof IceBlock) && !(b instanceof InfestedBlock)
                && !s.ignitedByLava() && s.blocksMotion();
        return ok ? DataResult.success(b)
                : DataResult.error(() -> "vein: " + BuiltInRegistries.BLOCK.getKey(b) + " is not a full opaque block that stays put");
    });

    public static final Codec<VeinSpec> CODEC = VeinFile.codec(
            RegistryCodecs.homogeneousList(Registries.BIOME),
            RegistryCodecs.homogeneousList(Registries.BLOCK),
            VEIN_BLOCK
    ).xmap(VeinSpec::new, VeinSpec::file);
}
