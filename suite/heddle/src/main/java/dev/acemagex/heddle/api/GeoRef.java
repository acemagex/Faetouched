package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * A GeckoLib model for a prop that needs bones (Stint's contract, L2): the files as GeckoLib reads them, full paths
 * with their suffixes ({@code <ns>:geo/<name>.geo.json}, {@code <ns>:textures/<path>.png},
 * {@code <ns>:animations/<name>.animation.json}). Drawn through Heddle's GeckoLib hook only when GeckoLib is installed;
 * otherwise the prop's {@link PropModel} is drawn. The prop's state names the animation to loop. Stored
 * {@code { "model", "texture", "animations"? }}.
 *
 * <p>Since 0.10.0.
 */
public record GeoRef(ResourceLocation model, ResourceLocation texture, Optional<ResourceLocation> animations) {
    public GeoRef {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(animations, "animations");
    }

    public static final Codec<GeoRef> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("model").forGetter(GeoRef::model),
            ResourceLocation.CODEC.fieldOf("texture").forGetter(GeoRef::texture),
            ResourceLocation.CODEC.optionalFieldOf("animations").forGetter(GeoRef::animations)).apply(i, GeoRef::new));

    public static final StreamCodec<ByteBuf, GeoRef> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, GeoRef::model, ResourceLocation.STREAM_CODEC, GeoRef::texture,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), GeoRef::animations, GeoRef::new);
}
