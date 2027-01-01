package dev.acemagex.stint.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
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

    /**
     * How much work each of these acts is (0.32.0): all that were recorded one after another on one step, as {@link #load} gave them; one
     * measure for each. A worker plays them at the rate of the step type's pace file. By default each is one. What the player's
     * hand did in between, and how long it stood still, is no work.
     */
    default List<Measure> measure(final S settings, final List<A> acts) {
        return Collections.nCopies(acts.size(), Measure.ONE);
    }

    /** The ticks in which a stroke must be done, from its first act, where the step judges that (0.32.0): a worker keeps well inside it. */
    default OptionalInt strokeWithin(final S settings) {
        return OptionalInt.empty();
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
