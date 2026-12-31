package dev.acemagex.wicket.doorway;

/**
 * How a wheel with things on its rim moves: it is held and pulled, flies on when it is let go, is braked, and settles on the
 * nearest thing. It turns without end. Where it stands is a number of places, counted on and on: at 3.25 a quarter of the way
 * from place 3 to place 4 is in the centre. A place holds the thing {@code place mod places}, or none if there are too few.
 *
 * <p>Everything is reckoned exactly by time and not picture by picture, so it moves the same at any frame rate. It knows
 * nothing of the game.
 */
public final class Wheel {

    private enum How { REST, HELD, FREE, TO }

    /** Nearer and slower than this it stands. */
    private static final double STILL = 1e-4;

    private int things;
    private double at, speed, pulled;
    private How how = How.REST;
    private long goal;
    private double pull;

    public Wheel(final int things, final int centred) {
        this.things = things;
        this.at = centred;
    }

    public int things() {
        return things;
    }

    public int places() {
        return Math.max(things, Feel.PLACES);
    }

    /** The thing at a place, or -1 where there is none. */
    public int thing(final long place) {
        final int i = (int) Math.floorMod(place, (long) places());
        return i < things ? i : -1;
    }

    public double at() {
        return at;
    }

    /** Places a second; above 0 the later things come. */
    public double speed() {
        return speed;
    }

    public boolean held() {
        return how == How.HELD;
    }

    /** Of all the places that hold this thing the one nearest to the centre. */
    public long placeOf(final int thing) {
        return thing + places() * Math.round((at - thing) / places());
    }

    /** The place in the centre. */
    public long place() {
        return (long) Math.floor(at + 0.5);
    }

    /** The thing in the centre, or -1. */
    public int centred() {
        return thing(place());
    }

    /** The thing in the centre came to stay: a click on it means it, not one that happens to come by. */
    public boolean settled() {
        return how == How.REST || how == How.TO && goal == place() && Math.abs(speed) < Feel.SLOW;
    }

    /** The list has changed. What was in the centre is thing {@code centred} now. */
    public void set(final int now, final int centred) {
        final double off = things == 0 || now == 0 ? 0 : Math.clamp(at - nearest(at), -0.5, 0.5);
        things = now;
        at = centred + off;
        if (now == 0) {
            speed = 0;
            how = How.REST;
        } else if (how != How.HELD) settle();
    }

    // ---------------------------------------------------------------- the hand

    public void grab() {
        if (things == 0) return;
        how = How.HELD;
        pulled = 0;
        speed = 0;
    }

    /** While it is held: so many places further since the last call. */
    public void pull(final double places) {
        if (how == How.HELD) pulled += places;
    }

    public void letGo() {
        if (how != How.HELD) return;
        speed = Math.clamp(speed, -Feel.FASTEST, Feel.FASTEST);
        how = How.FREE;
    }

    /** Turns quickly to a place. */
    public void turnTo(final long place) {
        if (things > 0) to(place, Feel.TURN);
    }

    /** Turns to the next thing in a direction, 1 or -1, over places without one. A second call before it is there goes one further. */
    public void next(final int way) {
        if (things == 0) return;
        long p = how == How.TO ? goal : nearest(at);
        do p += way; while (thing(p) < 0);
        turnTo(p);
    }

    // ---------------------------------------------------------------- time

    /** Goes on by so many seconds. How many things came into the centre meanwhile. */
    public int step(final double seconds) {
        if (seconds <= 0) return 0;
        final long before = place();
        switch (how) {
            case HELD -> {
                at += pulled;
                // the hand's speed over the last moments: one picture alone says too little, and a hand that rests lets it die
                speed += (pulled / seconds - speed) * -Math.expm1(-seconds / Feel.HAND);
                pulled = 0;
            }
            case FREE -> {
                final double fast = Math.abs(speed), until = fast > Feel.SLOW ? Math.log(fast / Feel.SLOW) / Feel.DAMPING : 0;
                run(Math.min(seconds, until));
                if (seconds >= until) {
                    settle();
                    spring(seconds - until);
                }
            }
            case TO -> spring(seconds);
            case REST -> {
            }
        }
        int came = 0;
        final long after = place();
        final int way = Long.signum(after - before);
        // more than once round in one picture is one round for the ear
        for (long p = before, left = places(); p != after && left > 0; left--) if (thing(p += way) >= 0) came++;
        return came;
    }

    private void run(final double seconds) {
        final double left = Math.exp(-Feel.DAMPING * seconds);
        at += speed * (1 - left) / Feel.DAMPING;
        speed *= left;
    }

    /** A spring that brings it to its goal as quickly as one can without swinging. */
    private void spring(final double seconds) {
        final double off = at - goal, c = speed + pull * off, left = Math.exp(-pull * seconds);
        at = goal + (off + c * seconds) * left;
        speed = (speed - pull * c * seconds) * left;
        if (Math.abs(at - goal) < STILL && Math.abs(speed) < STILL * 10) {
            at = goal;
            speed = 0;
            how = How.REST;
        }
    }

    private void settle() {
        to(nearest(at), Feel.SNAP);
    }

    private void to(final long place, final double pull) {
        how = How.TO;
        goal = place;
        this.pull = pull;
    }

    /** The nearest place with a thing. There must be one. */
    private long nearest(final double from) {
        final long r = Math.round(from);
        for (long d = 0; ; d++) {
            final boolean later = thing(r + d) >= 0, sooner = thing(r - d) >= 0;
            if (later && sooner) return Math.abs(r + d - from) <= Math.abs(r - d - from) ? r + d : r - d;
            if (later) return r + d;
            if (sooner) return r - d;
        }
    }
}
