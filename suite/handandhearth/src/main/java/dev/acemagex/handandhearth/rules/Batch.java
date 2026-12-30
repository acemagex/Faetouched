package dev.acemagex.handandhearth.rules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * What a process wants of a vessel's contents, once over, and how many times over it may be there. A lot of one kind may do for
 * more than one of the wants: an oak log is oak, and it is wood. Nothing is shared out to find whether it all comes out even.
 * It does if, for every few of the wants, the lots that do for nothing else hold no more than those want.
 *
 * @param wants how much of each, once over
 * @param most  how many times over at most
 * @param bath  how much of a fluid all of it lies in, the same however many times over it is there
 */
public record Batch(List<Long> wants, int most, OptionalLong bath) {

    /** Eight things and a fluid. */
    public static final int WANTS = 9;

    /**
     * So much of one kind.
     *
     * @param does the wants it does for: a bit for each
     */
    public record Lot(long amount, int does) { }

    public Batch(final List<Long> wants, final int most) {
        this(wants, most, OptionalLong.empty());
    }

    public Batch {
        wants = List.copyOf(wants);
        if (wants.isEmpty() || wants.size() > WANTS || wants.stream().anyMatch(w -> w < 1)) throw new IllegalArgumentException("a batch wants 1 to " + WANTS + " things, and some of each, not " + wants);
        if (most < 1) throw new IllegalArgumentException("a batch is there once at least, not " + most + " times");
    }

    /** The same in so much of its bath: all of that has to be there. */
    public int times(final List<Lot> lots, final long in) {
        return in == bath.orElse(0) ? times(lots) : 0;
    }

    /** Whether this may still become the batch in its bath, with so much of that there. */
    public boolean room(final List<Lot> lots, final long in) {
        return in <= bath.orElse(0) && room(lots);
    }

    /** How many times over exactly this is the batch; 0 if it is not. */
    public int times(final List<Lot> lots) {
        final long once = wants.stream().mapToLong(w -> w).sum();
        final long all = lots.stream().mapToLong(Lot::amount).sum();
        if (all == 0 || all % once != 0 || all / once > most) return 0;
        final int times = (int) (all / once);
        return has(lots, times) ? times : 0;
    }

    /** Whether this may still become the batch if something is added and nothing taken. */
    public boolean room(final List<Lot> lots) {
        return has(lots, most);
    }

    /** Whether each lot has its place in the batch so many times over. */
    private boolean has(final List<Lot> lots, final int times) {
        for (int few = 0; few < 1 << wants.size(); few++) {
            long wanted = 0;
            for (int w = 0; w < wants.size(); w++) if ((few >> w & 1) != 0) wanted += wants.get(w) * times;
            long there = 0;
            for (final Lot l : lots) if ((l.does() & ~few) == 0) there += l.amount();
            if (there > wanted) return false;
        }
        return true;
    }

    /**
     * A part of a batch.
     *
     * @param done what has been done to it; empty where nothing has
     * @param of   how much of it there is
     */
    public record Share(Optional<Work> done, long of) { }

    /**
     * What has been done to the whole of a batch, going by its parts: what had less of a dose thins what had more. Empty where
     * nothing was done to any. All that was done is of one stage of one process, and that one its first if a part is new.
     */
    public static Optional<Work> together(final List<Share> parts) {
        final Work first = parts.stream().flatMap(p -> p.done().stream()).findFirst().orElse(null);
        if (first == null) return Optional.empty();
        final long all = parts.stream().mapToLong(Share::of).sum();
        final Map<String, Long> doses = new HashMap<>();
        for (final Share p : parts) {
            if (p.done().isEmpty()) continue;
            final Work w = p.done().get();
            if (!w.process().equals(first.process()) || !w.stage().equals(first.stage())) throw new IllegalArgumentException(w + " and " + first + " are not of one batch");
            w.doses().forEach((name, dose) -> doses.merge(name, dose * p.of(), Long::sum));
        }
        doses.replaceAll((name, dose) -> dose / all);
        return Optional.of(new Work(first.process(), first.stage(), doses));
    }
}
