package dev.acemagex.helve.client;

/**
 * What the right button does to an open fan. A fan that came while it was down is picked from by letting go, any other by a click. A choice
 * that asks for a hold is only ever picked by letting go of a full bar, so reading it with the button down never picks it.
 */
final class FanHand {

    enum Act { NONE, PICK, CLOSE }

    /** The choice under the crosshair, as far as the button cares. */
    record Under(String key, int revision, boolean grey, int hold) {
    }

    private boolean down;
    /** The button has been down since before the fan came. */
    private boolean opening;
    private Under on;
    private int held;

    FanHand(final boolean down) {
        this.down = down;
        this.opening = down;
    }

    private static boolean takes(final Under c) {
        return c != null && !c.grey();
    }

    private static boolean holds(final Under c) {
        return takes(c) && c.hold() > 0;
    }

    /** The button went down. The game says so again and again while it stays down; only the first counts. */
    Act press(final Under at) {
        if (down) return Act.NONE;
        down = true;
        if (at == null) return Act.CLOSE;
        return takes(at) && !holds(at) ? Act.PICK : Act.NONE;
    }

    /** Every tick, after any press. */
    Act tick(final boolean nowDown, final Under at) {
        if (!down) return Act.NONE;
        if (nowDown) {
            if (!holds(at) || !same(on, at)) {
                on = holds(at) ? at : null;
                held = 0;
            } else if (held < at.hold()) held++;
            return Act.NONE;
        }
        final boolean first = opening;
        final boolean full = holds(at) && same(on, at) && ready();
        down = false;
        opening = false;
        on = null;
        held = 0;
        if (first && at == null) return Act.CLOSE;
        return full || first && takes(at) && !holds(at) ? Act.PICK : Act.NONE;
    }

    /** Another offer under the same name empties the bar; a new look doesn't. */
    private static boolean same(final Under a, final Under b) {
        return a != null && a.key().equals(b.key()) && a.revision() == b.revision();
    }

    boolean ready() {
        return on != null && held >= on.hold();
    }

    /** How full the bar is, 0 to 1; below 0 with none. */
    float bar(final float partial) {
        return on == null ? -1 : Math.min(1, (held + partial) / on.hold());
    }
}
