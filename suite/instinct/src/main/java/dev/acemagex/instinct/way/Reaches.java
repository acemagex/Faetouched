package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * What searches that found nothing have learnt of the land, kept for the next one: the same creature that looks again, or another of
 * its pack. Only the first of them has to look all over the land that it can come to: of those that ask at once, too, since the others
 * wait for it ({@link Scout}).
 */
public final class Reaches {
    /** The land as it is now. */
    public interface Now {
        Floors.Cube at(int x, int y, int z);
    }

    /** So many are kept, and so long after they were last of use; and for so many ticks each is taken as good without a look at its land. Placeholders. */
    static final int MOST = 8;
    private static final int KEPT = 1200;
    private static final int SURE = 10;

    private static final class Kept {
        final Reach reach;
        int used;
        int seen;

        Kept(final Reach reach, final int now) {
            this.reach = reach;
            used = now;
            seen = now - SURE; // the land may have changed while it was looked at
        }
    }

    private final Now land;
    private final IntSupplier clock;
    /** The last one learnt comes first. */
    private final List<Kept> all = new ArrayList<>();
    /** How many were learnt so far, and how often one was of use. */
    private int learnt;
    private long served;
    /** The looks that take long, in the order in which they came to that. */
    private final List<Scout> longOnes = new ArrayList<>();

    /** @param clock the tick it is */
    public Reaches(final Now land, final IntSupplier clock) {
        this.land = land;
        this.clock = clock;
    }

    int now() {
        return clock.getAsInt();
    }

    /** Keeps what a search has learnt; null for nothing. */
    void keeps(final Reach reach) {
        if (reach == null) return;
        all.removeIf(k -> reach.over(k.reach));
        all.add(0, new Kept(reach, now()));
        if (all.size() > MOST) all.remove(MOST);
        learnt++;
    }

    int learnt() {
        return learnt;
    }

    /** What is known already of the land that such a body would look at from there, over a map that has room for that too; null for nothing, or if it is no longer so. */
    Reach of(final Reach.Kind kind, final double x, final double y, final double z, final Floors map) {
        if (kind == null || all.isEmpty()) return null;
        final int now = now();
        Kept best = null;
        for (final Iterator<Kept> it = all.iterator(); it.hasNext(); ) {
            final Kept k = it.next();
            if (now - k.used > KEPT) {
                it.remove();
                continue;
            }
            if (best != null && best.reach.count <= k.reach.count || !k.reach.kind.equals(kind) || !k.reach.serves(x, y, z, map)) continue;
            if (now - k.seen >= SURE) {
                if (!k.reach.lasts(land)) {
                    it.remove();
                    continue;
                }
                k.seen = now;
            }
            best = k;
        }
        if (best == null) return null;
        best.used = now;
        served++;
        return best.reach;
    }

    // ---- the looks that take long ----

    void begins(final Scout s) {
        longOnes.removeIf(l -> now() - l.had() > KEPT); // whoever forgot to stop
        longOnes.add(s);
    }

    void ends(final Scout s) {
        longOnes.remove(s);
    }

    /** An earlier one that looks over the same land now; null for none. */
    Scout before(final Scout s) {
        for (final Scout l : longOnes) {
            if (l == s) return null;
            if (l.leads(s)) return l;
        }
        return null;
    }

    public int kept() {
        return all.size();
    }

    public long served() {
        return served;
    }

    /** Bytes that they hold, about. */
    public long size() {
        return all.stream().mapToLong(k -> k.reach.size()).sum();
    }
}
