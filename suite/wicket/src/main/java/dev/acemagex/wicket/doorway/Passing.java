package dev.acemagex.wicket.doorway;

import dev.acemagex.wicket.doorway.Doorway.Place;

/**
 * Notices whoever goes through a door that stands free, from its front. One may walk round such a door, so it is not enough
 * that an eye is in the opening. And whoever has just come out of it stands right in its plane: only once they were clearly
 * before it does the next step back count.
 */
public final class Passing {

    /** So far before the plane counts as clearly. */
    static final double CLEAR = 0.05;
    /** Nobody walks as far as this between two pictures: they were put somewhere else. */
    static final double LEAP = 2;

    /** Null if the eye wasn't before the door since it last went past the plane. */
    private Place before;

    /** One picture later: whether the eye has gone through since the last one. */
    public boolean through(final Doorway door, final Place eye) {
        final Place from = before;
        if (eye.ahead() < 0) {
            if (from != null || eye.ahead() < -CLEAR) before = eye;
            return false;
        }
        before = null;
        if (from == null || eye.ahead() - from.ahead() > LEAP) return false;
        // where it went through the plane
        final double k = from.ahead() / (from.ahead() - eye.ahead());
        final double right = from.right() + (eye.right() - from.right()) * k, up = from.up() + (eye.up() - from.up()) * k;
        return Math.abs(right) < door.wide() / 2 && up > 0 && up < door.high();
    }
}
