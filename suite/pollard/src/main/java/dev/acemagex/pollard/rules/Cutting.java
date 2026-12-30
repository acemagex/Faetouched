package dev.acemagex.pollard.rules;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import net.minecraft.nbt.CompoundTag;

/**
 * How far the cuts begun on a log have got. A cut let be keeps its depth, whoever made it. How deep the one being made is
 * follows from when its hold began, so the two sides work out the same and nothing is sent while somebody cuts.
 *
 * @param sawn  the ticks of cutting done at each place, before the hold there is now
 * @param at    the place that is being cut; 0 when nobody cuts
 * @param start the tick that hold began
 */
public record Cutting(Map<Integer, Integer> sawn, int at, long start) {

    public static final Cutting NONE = new Cutting(Map.of(), 0, 0);

    private static final String SAWN = "sawn";
    private static final String AT = "at";
    private static final String START = "start";

    /** Kept as it is sent. */
    public static final Codec<Cutting> CODEC = CompoundTag.CODEC.xmap(Cutting::read, Cutting::write);

    public Cutting {
        sawn = Map.copyOf(sawn);
    }

    /** Whether somebody is cutting. */
    public boolean goes() {
        return at > 0;
    }

    /** The ticks of cutting done at a place by now, between ticks too. */
    public double done(final int place, final double now) {
        return sawn.getOrDefault(place, 0) + (goes() && place == at ? Math.max(0, now - start) : 0);
    }

    /** Somebody begins to cut here, or goes on where it was let be. */
    public Cutting on(final int place, final long now) {
        return new Cutting(sawn, place, now);
    }

    /** The cut is let be: what is done stays done, but for the last tick, since only a hold cuts through. */
    public Cutting still(final long now, final int whole) {
        if (!goes()) return this;
        final Map<Integer, Integer> next = new HashMap<>(sawn);
        final int done = (int) Math.min(whole - 1, done(at, now));
        if (done > 0) next.put(at, done);
        return new Cutting(next, 0, 0);
    }

    /** A hold nobody ended counts for nothing. */
    public Cutting unheld() {
        return new Cutting(sawn, 0, 0);
    }

    /** Nobody cuts, and nothing is begun at these places, which are gone. */
    public Cutting without(final IntPredicate gone) {
        final Map<Integer, Integer> next = new HashMap<>(sawn);
        next.keySet().removeIf(gone::test);
        return new Cutting(next, 0, 0);
    }

    public CompoundTag write() {
        final CompoundTag out = new CompoundTag();
        out.putIntArray(SAWN, new TreeMap<>(sawn).entrySet().stream().flatMapToInt(e -> IntStream.of(e.getKey(), e.getValue())).toArray());
        out.putInt(AT, at);
        out.putLong(START, start);
        return out;
    }

    public static Cutting read(final CompoundTag tag) {
        final int[] pairs = tag.getIntArray(SAWN);
        final Map<Integer, Integer> sawn = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) sawn.put(pairs[i], pairs[i + 1]);
        return new Cutting(sawn, tag.getInt(AT), tag.getLong(START));
    }
}
