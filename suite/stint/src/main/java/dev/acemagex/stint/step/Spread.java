package dev.acemagex.stint.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * One click's cut going dark outward from the place clicked, a chunk at a time (0.13.0, B-223,
 * docs/api-sketch-0.13.md, section 1; the author: "the affected area should spread out from where you click in chunks,
 * with a small particle effect and tink sound on each chunk as it propogates"). Pure. The cut counts at the click; this
 * is how it is shown, worked out from the game's time alone, so every client sees the same of it whenever it comes.
 *
 * @param number the count of clicks that cut, this one included: which spread of its line it is
 * @param start  the game time it began
 * @param at     the line's place clicked
 * @param runs   the stations this click cut, as runs: {@code from << 16 | to}, the last not in it
 */
public record Spread(int number, long start, Vec3 at, List<Integer> runs) {

    /** Spreads kept of one line at a time; the oldest is then simply drawn whole. */
    static final int MOST = 8;
    /** A spread is refused at load when it could take longer than this. */
    static final int MAX_TICKS = 200;

    static final Codec<Spread> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("n").forGetter(Spread::number),
            Codec.LONG.fieldOf("start").forGetter(Spread::start),
            Vec3.CODEC.fieldOf("at").forGetter(Spread::at),
            Codec.INT.listOf().fieldOf("runs").forGetter(Spread::runs)).apply(i, Spread::new));

    /** The pace, from data: how much line a chunk takes each way, the ticks from one to the next, and what each gives off. */
    public record Pace(double chunk, int ticks, Optional<ResourceLocation> sound, int particles) {

        /** The longest a click of this reach can spread: half of it each way, and a sliver past that. */
        int longest(final double reach) {
            return (Spread.chunk(reach * (0.5 + Chiselling.SLIVER), chunk) + 1) * ticks;
        }
    }

    public static Spread of(final int number, final long start, final Vec3 at, final BitSet cut) {
        final List<Integer> runs = new ArrayList<>();
        for (int i = cut.nextSetBit(0); i >= 0; ) {
            final int end = cut.nextClearBit(i);
            runs.add(i << 16 | end);
            i = cut.nextSetBit(end);
        }
        return new Spread(number, start, at, List.copyOf(runs));
    }

    public BitSet stations() {
        final BitSet out = new BitSet();
        for (final int r : runs) if (r >>> 16 < (r & 0xFFFF)) out.set(r >>> 16, r & 0xFFFF);
        return out;
    }

    /** Which chunk a place this far from the click is in; one on a border is in the nearer, so a cut's very end is no chunk of its own. */
    static int chunk(final double distance, final double size) {
        return Math.max(0, (int) Math.ceil(distance / size - 1e-6) - 1);
    }

    /** Each station's chunk, by its middle's straight distance from the click, the measure that chose what is cut; -1 for one this click did not cut. */
    int[] chunks(final Vec3[] middles, final double size) {
        final int[] out = new int[middles.length];
        java.util.Arrays.fill(out, -1);
        final BitSet mine = stations();
        for (int i = mine.nextSetBit(0); i >= 0 && i < out.length; i = mine.nextSetBit(i + 1)) out[i] = chunk(middles[i].distanceTo(at), size);
        return out;
    }

    /** Its last chunk. */
    public int last(final Tracing.Layout layout, final Pace pace) {
        int last = 0;
        for (final int c : chunks(Tracing.middles(layout), pace.chunk)) last = Math.max(last, c);
        return last;
    }

    /** The game time it is over: every chunk dark, and the last for its own ticks. */
    public long end(final Tracing.Layout layout, final Pace pace) {
        return start + (last(layout, pace) + 1L) * pace.ticks;
    }

    /** The last chunk dark at a game time: the first at once, whatever the clocks say. */
    public int reached(final Pace pace, final long now) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, Math.floorDiv(now - start, (long) pace.ticks)));
    }

    /** The last chunk a client that learns of it now has missed: -1 for none, also when it began only a chunk ago, the clocks being a little apart. */
    public int heardBefore(final Pace pace, final long now) {
        final int reached = reached(pace, now);
        return reached <= 1 ? -1 : reached - 1;
    }

    /** What a client goes on with once told anew: what it is told, after those it knew that are not over by its own clock. */
    public static List<Spread> going(final List<Spread> known, final List<Spread> told, final Tracing.Layout layout, final Pace pace, final long now) {
        final List<Spread> out = new ArrayList<>();
        for (final Spread s : known) if (told.stream().noneMatch(x -> x.number == s.number) && s.end(layout, pace) > now) out.add(s);
        out.addAll(told);
        return out;
    }

    /** The cut stations that are drawn dark: all but those a spread has not reached. */
    public static BitSet dark(final Tracing.Layout layout, final BitSet cut, final List<Spread> spreads, final Pace pace, final long now) {
        return dark(layout, cut, spreads, pace, now, s -> -1);
    }

    /** As the one above, for a client whose clock may be set back: {@code come}, the chunk a spread has already come to there, which stays dark. */
    public static BitSet dark(final Tracing.Layout layout, final BitSet cut, final List<Spread> spreads, final Pace pace, final long now, final ToIntFunction<Spread> come) {
        final BitSet out = (BitSet) cut.clone();
        if (spreads.isEmpty()) return out;
        final Vec3[] middles = Tracing.middles(layout);
        for (final Spread s : spreads) {
            final int reached = Math.max(come.applyAsInt(s), s.reached(pace, now));
            final int[] chunks = s.chunks(middles, pace.chunk);
            for (int i = 0; i < chunks.length; i++) if (chunks[i] > reached) out.clear(i);
        }
        return out;
    }

    /** The places one chunk darkens, for its chips: the middle station of each stretch of it, two legs on one line once. */
    public List<Integer> places(final Tracing.Layout layout, final Pace pace, final int chunk) {
        final Vec3[] middles = Tracing.middles(layout);
        final int[] chunks = chunks(middles, pace.chunk);
        final List<Integer> out = new ArrayList<>();
        // two stretches with their middles this near are one line gone over twice: two legs' stations lie out of step with
        // each other, so the middles of one stretch on each can be two stations apart
        final double near = layout.spacing() * 2.5;
        for (int p = 0; p < layout.paths().size(); p++) {
            final int end = layout.first()[p] + layout.count()[p];
            for (int i = layout.first()[p]; i < end; ) {
                int j = i;
                while (j < end && chunks[j] == chunk) j++;
                if (j > i) {
                    final int middle = (i + j) / 2;
                    if (out.stream().noneMatch(o -> middles[o].distanceTo(middles[middle]) < near)) out.add(middle);
                }
                i = Math.max(j, i + 1);
            }
        }
        return out;
    }

    /** Where a station's middle lies. */
    public static Vec3 middle(final Tracing.Layout layout, final int station) {
        return Tracing.middles(layout)[station];
    }

    /** The face a station lies on: that of the piece of line its middle is on (6 where there is none). */
    public static int face(final Tracing.Layout layout, final List<byte[]> faces, final int station) {
        int p = 0;
        while (p + 1 < layout.paths().size() && station >= layout.first()[p + 1]) p++;
        final List<Vec3> path = layout.paths().get(p);
        final double at = Math.min(layout.lengths()[p], (station - layout.first()[p] + 0.5) * layout.spacing());
        double before = 0;
        int seg = 0;
        for (int i = 1; i < path.size(); i++) {
            final double length = path.get(i).distanceTo(path.get(i - 1));
            if (length < 1e-9) continue;
            seg = i - 1;
            if (before + length >= at) break;
            before += length;
        }
        return seg < faces.get(p).length ? faces.get(p)[seg] : 6;
    }

    /** A chunk's share of the full sound: a little quieter each time, never under half. */
    public static float volume(final int chunk) {
        return Math.max(0.5F, 1 - 0.1F * chunk);
    }

    /** A chunk's pitch, the same for everybody who hears it: 1.3 to 1.6, no two chunks of a spread running alike. */
    public float pitch(final int chunk) {
        final int mixed = Math.floorMod(number * 5 + chunk * 3, 7);
        return 1.3F + 0.05F * mixed;
    }

    // ---- as clients are told ---------------------------------------------------------------------------------------

    CompoundTag shown() {
        final CompoundTag t = new CompoundTag();
        t.putInt("n", number);
        t.putLong("start", start);
        t.putDouble("x", at.x);
        t.putDouble("y", at.y);
        t.putDouble("z", at.z);
        t.putIntArray("runs", runs);
        return t;
    }

    public static Spread read(final CompoundTag t) {
        final List<Integer> runs = new ArrayList<>();
        for (final int r : t.getIntArray("runs")) runs.add(r);
        return new Spread(t.getInt("n"), t.getLong("start"), new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")), runs);
    }

    static CompoundTag shown(final Pace p) {
        final CompoundTag t = new CompoundTag();
        t.putDouble("chunk", p.chunk);
        t.putInt("ticks", p.ticks);
        t.putInt("particles", p.particles);
        p.sound.ifPresent(s -> t.putString("sound", s.toString()));
        return t;
    }

    public static Pace pace(final CompoundTag t) {
        return new Pace(Math.max(1e-3, t.getDouble("chunk")), Math.max(1, t.getInt("ticks")),
                t.contains("sound") ? Optional.ofNullable(ResourceLocation.tryParse(t.getString("sound"))) : Optional.empty(), t.getInt("particles"));
    }
}
