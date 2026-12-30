package dev.acemagex.stint.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/**
 * How the acts of one step type are kept in a recording and handed over again ({@link StepType#recorded}, 0.25.0). The step judges a
 * played act as it judges a player's, so an act keeps all it was judged by.
 */
public interface ActForm<S, A> {

    /** What to keep of an act; empty when a step with these settings, or this act, cannot be kept: then the recording is not whole. */
    Optional<CompoundTag> save(S settings, A act, RecordedAt here);

    /** The act again, at the target that stands there. */
    DataResult<A> load(CompoundTag kept, RecordedAt there);

    /** How much of an act its step refused, once it has heard it: a played act must come out the same. */
    default int refused(final A act) {
        return 0;
    }

    /** For acts that name no place in the world. */
    static <S, A> ActForm<S, A> of(final Codec<A> codec) {
        Objects.requireNonNull(codec, "codec");
        return new ActForm<>() {
            @Override
            public Optional<CompoundTag> save(final S settings, final A act, final RecordedAt here) {
                return codec.encodeStart(NbtOps.INSTANCE, act).result().map(t -> {
                    final CompoundTag out = new CompoundTag();
                    out.put("act", t);
                    return out;
                });
            }

            @Override
            public DataResult<A> load(final CompoundTag kept, final RecordedAt there) {
                return kept.contains("act") ? codec.parse(NbtOps.INSTANCE, kept.get("act")) : DataResult.error(() -> "no act is kept in " + kept);
            }
        };
    }
}
