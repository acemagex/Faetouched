package dev.acemagex.cantrip.staff;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** {@code cantrip:cut_gem}: the spell a gem was cut into [contract 2.6]. A later format's still names its spell. */
public record CutGem(int format, ResourceLocation spell, CompoundTag rest) {

    public static final int FORMAT = 1;

    public static CutGem of(final ResourceLocation spell) {
        return new CutGem(FORMAT, spell, new CompoundTag());
    }

    /** The format is always written; a gem without it is of the first. Fields this version does not know are written back. */
    public static final Codec<CutGem> CODEC = new KeepUnknown<CutGem>(RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("format").forGetter(g -> Optional.of(g.format())),
            ResourceLocation.CODEC.fieldOf("spell").forGetter(CutGem::spell)).apply(i, (format, spell) -> new CutGem(format.orElse(1), spell, new CompoundTag()))),
            CutGem::rest, (g, rest) -> new CutGem(g.format(), g.spell(), rest)).codec();

    public static final StreamCodec<RegistryFriendlyByteBuf, CutGem> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
