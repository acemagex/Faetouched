package dev.acemagex.cantrip.cast;

import java.util.Optional;
import java.util.function.BinaryOperator;
import net.minecraft.world.phys.Vec3;

/**
 * A bolt its caster's client drew at the press, until the server's is done (0.10.0). It flies by itself until the server's
 * comes, some ticks later and that much behind; from then it is drawn ahead of that one by a gap that closes, so nobody sees
 * it leap back. What it meets on this client it only vanishes at: what was hit is the server's to say. Names no game and no
 * client, so it is tested plainly.
 */
public final class BoltLead {

    /** Flying: drawn at {@link #at}. Spent: come to something, and drawn nowhere until the server's is there too. Over: the
     *  server's bolt, if it still flies, is drawn as itself. */
    public enum State { FLYING, SPENT, OVER }

    /** The share of a bolt's speed by which the gap closes: at a half, it is seen to fly at half its speed meanwhile. */
    static final double CLOSING = 0.5;
    /** How long after the server said the bolt was cast it may still come; one that struck at once never does. */
    static final int COMING = 5;
    /** How many ticks' way past where ours was spent the server's must be to have missed what ours met: a client flies it on
     *  until it is told that it struck. */
    static final int PAST = 2;

    private final Vec3 from;
    private final double range;
    private State state = State.FLYING;
    private Vec3 at;
    /** How far it has come along its way, and how far the server's has. */
    private double flown;
    private double theirs;
    private Optional<Vec3> last = Optional.empty();
    private Vec3 ahead = Vec3.ZERO;
    private int sinceCast = -1;
    private int age;

    public BoltLead(final Vec3 from, final double range) {
        this.from = from;
        this.range = range;
        this.at = from;
    }

    public State state() {
        return state;
    }

    public Vec3 at() {
        return at;
    }

    /** What the server answered the press with. Kept for later is as good as refused: that cast is shown when it comes. Once
     *  cast it stays so: a stream's end is told by the same press, while the bolts it let go fly on. */
    public void answered(final boolean cast) {
        if (sinceCast >= 0) return;
        if (cast) sinceCast = 0;
        else state = State.OVER;
    }

    /**
     * One tick.
     *
     * @param way   how far ours goes in a tick now
     * @param other where the server's is now; empty for one that has not come, or has gone
     * @param stops where between two points something stands in its way; the second where nothing does
     */
    public State tick(final Vec3 way, final Optional<Vec3> other, final BinaryOperator<Vec3> stops) {
        if (state == State.OVER) return state;
        if (sinceCast >= 0) sinceCast++;
        if (other.isEmpty() && (last.isPresent() || sinceCast > COMING || ++age > HandCount.LOST)) return state = State.OVER;
        final double speed = way.length();
        Vec3 next = at.add(way);
        if (other.isPresent()) {
            final Vec3 now = other.get();
            if (last.isEmpty()) ahead = next.subtract(now);
            // One faster than 3.9 is seen to go slower than it does, and to leap on when its place is sent: the gap closes by
            // what is seen of it, or ours would go back.
            final double closes = CLOSING * Math.min(speed, last.map(now::distanceTo).orElse(speed));
            theirs += now.distanceTo(last.orElse(from));
            last = other;
            final double gap = ahead.length();
            ahead = gap <= closes ? Vec3.ZERO : ahead.scale(1 - closes / gap);
            next = now.add(ahead);
        }
        if (state == State.SPENT) return theirs > flown + speed * PAST ? state = State.OVER : state;
        final double left = range - flown;
        final double step = next.distanceTo(at);
        if (step > left) next = at.add(next.subtract(at).scale(left / step));
        final Vec3 stop = stops.apply(at, next);
        final boolean ends = step >= left || stop.distanceToSqr(next) > 1.0E-9;
        flown += stop.distanceTo(at);
        at = stop;
        if (ends) state = State.SPENT;
        return state;
    }
}
