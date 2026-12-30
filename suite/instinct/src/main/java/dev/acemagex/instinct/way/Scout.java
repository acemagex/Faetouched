package dev.acemagex.instinct.way;

/**
 * A search among others over the same land. It is told what they have learnt, as it begins and once it takes long, and leaves behind
 * what it learns itself. While an earlier one is looking all over the land that it stands on, it need not do the same: it
 * {@link #waits}, and then knows what that one found.
 */
public final class Scout {
    /** From so many places on a search takes long: most that find a way look at fewer. A placeholder. */
    static final int LONG = 100;
    /** It waits for no other that had no turn for so many ticks: that may be far from every player, or be waiting too. */
    private static final int WITHIN = 4;

    private final Reaches reaches;
    private final Floors map;
    private final Search.Ask ask;
    /** With how much of its area is read by now; null for one that leaves nothing and is told nothing. */
    private Reach.Kind kind;
    /** Null once it is done: it holds far more than its answer. */
    private Search search;
    private Route route;
    private int looked;
    /** How much was known as it last asked what is; and the tick of its last turn. */
    private int heard = -1;
    private int had;
    /** Whether the others know that it takes long: never without a kind. */
    private boolean told;
    /** Whom it waits for, and the tick in which it looked for one. */
    private Scout leader;
    private int sought = Integer.MIN_VALUE;

    /** @param map what the search gets to see of the land; it grows by what others have seen */
    public Scout(final Reaches reaches, final Floors map, final Body body, final Search.Ask ask) {
        this.reaches = reaches;
        this.map = map;
        this.ask = ask;
        search = new Search(map, body, ask);
        kind = search.kind();
        had = reaches.now();
    }

    /** What it looks at is noted there, for somebody who looks on: to be said before it begins, or null once nobody does. */
    public void notes(final Trace to) {
        if (search != null) search.notes(to);
    }

    /** Goes on looking: {@link Search#work}. */
    public Search.Now work(final int places) {
        if (search == null) return Search.Now.DONE;
        had = reaches.now();
        if (kind != null) kind = search.kind();
        if (kind != null && heard != reaches.learnt() && (heard < 0 || told) && !search.knows()) {
            heard = reaches.learnt();
            final Reach known = reaches.of(kind, ask.x0(), ask.y0(), ask.z0(), map);
            if (known != null) search.learns(known);
        }
        final Search.Now now = search.work(places);
        looked = search.looked();
        kind = kind == null ? null : search.kind();
        if (told && kind == null) { // it goes on through deep water, where no other may follow: nobody waits for that
            told = false;
            reaches.ends(this);
        }
        if (now == Search.Now.DONE) {
            route = search.route();
            reaches.keeps(search.reach());
            stop();
        } else if (kind != null && !told && looked >= LONG) {
            told = true;
            reaches.begins(this);
        }
        return now;
    }

    /**
     * Whether its turn would be lost time: another like it began before, is still at it, and looks over the same land for about the same
     * goal. Once that one is done this goes on, with what is known then.
     */
    public boolean waits() {
        if (!told || search == null || search.knows() || heard != reaches.learnt()) return false; // it hears of news in a turn of its own
        final int now = reaches.now();
        if (sought != now) {
            sought = now;
            leader = reaches.before(this);
        }
        return leader != null && leader.search != null;
    }

    /** Whether another may wait for this one. */
    boolean leads(final Scout other) {
        return search != null && reaches.now() - had <= WITHIN && kind.equals(other.kind) && search.meets(other.search);
    }

    int had() {
        return had;
    }

    /** The cube it is waiting for: {@link Search#wants}. */
    public int[] wants() {
        return search.wants();
    }

    public int looked() {
        return looked;
    }

    /** {@link Search#route}; null where it was stopped before it was done. */
    public Route route() {
        return search == null ? route : search.route();
    }

    /** Nobody wants it any more, or it is done. */
    public void stop() {
        if (told) reaches.ends(this);
        search = null;
    }
}
