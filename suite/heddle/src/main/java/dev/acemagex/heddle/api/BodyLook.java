package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * How a {@link Drawing.Body} looks (suite/heddle/docs/scenes-cell-bodies.md): two sprites of the block atlas, named as the atlas
 * names them ({@code minecraft:block/stripped_oak_log}, not a texture path as a decal's), one for the sides (its grain
 * running along y, as a log stands) and one for the two ends, and the colour the guide (the staff) is drawn in, its alpha
 * ignored (how see-through the guide is is the player's setting). Stored
 * {@code { "side", "end", "guide"?: <argb> }}.
 *
 * <p>Since 0.13.0.
 */
public record BodyLook(ResourceLocation side, ResourceLocation end, int guideArgb) {

    /** The second drawing trial's gold, the colour the author saw ("The gold staff core functions."). */
    public static final int TRIAL_GOLD = 0xFFE8B040;

    public BodyLook {
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(end, "end");
    }

    /** Stripped oak, the trial's wood, with the trial's gold. */
    public static final BodyLook STRIPPED_OAK = new BodyLook(ResourceLocation.withDefaultNamespace("block/stripped_oak_log"),
            ResourceLocation.withDefaultNamespace("block/stripped_oak_log_top"), TRIAL_GOLD);

    public static final Codec<BodyLook> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("side").forGetter(BodyLook::side),
            ResourceLocation.CODEC.fieldOf("end").forGetter(BodyLook::end),
            Codec.INT.optionalFieldOf("guide", TRIAL_GOLD).forGetter(BodyLook::guideArgb)).apply(i, BodyLook::new));

    public static final StreamCodec<ByteBuf, BodyLook> STREAM_CODEC = StreamCodec.of((b, l) -> {
        ResourceLocation.STREAM_CODEC.encode(b, l.side());
        ResourceLocation.STREAM_CODEC.encode(b, l.end());
        b.writeInt(l.guideArgb());
    }, b -> new BodyLook(ResourceLocation.STREAM_CODEC.decode(b), ResourceLocation.STREAM_CODEC.decode(b), b.readInt()));
}
