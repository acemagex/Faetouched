package dev.acemagex.wicket.door;

/**
 * For work that is done beside somebody who looks on: between two pictures a little of it, and then a rest for as many pictures as it
 * takes. A heavy piece is followed by a long rest, so however uneven the pieces are, the work never takes more than its share.
 */
public final class Rests {

    /** So much is done at once, in nanoseconds. A single piece may take longer. */
    static final long PORTION = 2_000_000;
    /** A rest is so many times as long as what was done before it. */
    static final int LONGER = 5;

    private long until;
    private boolean begun;

    /** Whether something may be done again. */
    public boolean isOver(final long now) {
        return !begun || now - until >= 0;
    }

    /** Whether the portion has room for one more piece. */
    public static boolean hasRoom(final long from, final long now) {
        return now - from < PORTION;
    }

    public void after(final long from, final long now) {
        begun = true;
        until = now + LONGER * (now - from);
    }
}
