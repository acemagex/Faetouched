package dev.acemagex.rote.rules;

/**
 * A hearth's fire as numbers: the ticks left of the piece of fuel that burns now, and how many pieces lie ready. It burns only for work that is
 * done by it, a second at a time.
 */
public record Fire(int left, int pieces) {

    /** What one asking gives at most: a second. */
    public static final int SHARE = 20;

    public Fire {
        if (left < 0 || pieces < 0) throw new IllegalArgumentException("a fire has no less than nothing: " + left + ", " + pieces);
    }

    public boolean cold() {
        return left == 0 && pieces == 0;
    }

    /** The ticks of work one asking gives, and the fire after it. */
    public record Drawn(int ticks, Fire after) { }

    /** @param worth the ticks one piece of its fuel burns */
    public Drawn draw(final int worth) {
        final boolean fresh = left == 0 && pieces > 0 && worth > 0;
        final int now = fresh ? worth : left;
        final int ticks = Math.min(SHARE, now);
        return new Drawn(ticks, new Fire(now - ticks, fresh ? pieces - 1 : pieces));
    }
}
