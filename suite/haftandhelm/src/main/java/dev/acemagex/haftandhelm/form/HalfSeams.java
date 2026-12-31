package dev.acemagex.haftandhelm.form;

import com.mojang.serialization.Codec;
import dev.acemagex.stint.api.Traced;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * How far each seam of a piece is sewn, by the seam's name. It is on the piece itself: lifted, stored or laid on another form,
 * the piece takes it along, and Stint's trace goes on where it was left ({@code TracePathSource.traced}).
 */
public record HalfSeams(Map<String, Traced> seams) {

    public static final HalfSeams NONE = new HalfSeams(Map.of());
    public static final Codec<HalfSeams> CODEC = Codec.unboundedMap(Codec.STRING, Traced.CODEC).xmap(HalfSeams::new, HalfSeams::seams);
    public static final StreamCodec<ByteBuf, HalfSeams> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public HalfSeams {
        seams = Map.copyOf(seams);
    }

    public Traced seam(final String name) {
        return seams.getOrDefault(name, Traced.NONE);
    }

    /** This seam as far as it is now. One not begun is not kept, so that the piece is like any other that was never sewn. */
    public HalfSeams with(final String name, final Traced now) {
        final Map<String, Traced> all = new TreeMap<>(seams);
        if (now.isNone()) all.remove(name);
        else all.put(name, now);
        return new HalfSeams(all);
    }

    /** The piece with this seam as far as it is now. */
    public static ItemStack sewn(final ItemStack piece, final Supplier<DataComponentType<HalfSeams>> kept, final String seam, final Traced now) {
        final HalfSeams all = piece.getOrDefault(kept.get(), NONE).with(seam, now);
        if (all.seams().isEmpty()) piece.remove(kept.get());
        else piece.set(kept.get(), all);
        return piece;
    }
}
