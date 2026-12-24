package dev.acemagex.helve.client;

import java.util.Objects;

/**
 * What the right button does to an open fan. A fan that came while it was down is picked from by letting go, any other by a click. A choice
 * that asks for a hold is only ever picked by letting go of a full bar, so reading it with the button down never picks it.
 */
final class FanHand {

    /** {@code USED}: it was let go to choose, but on nothing that can be picked so, or clicked on nothing too early. Nothing happens, and no other mod may count it as a press of its own. */
    enum Act { NONE, USED, PICK, CLOSE }

    /** The choice under the crosshair, as far as the button cares. */
    record Under(String key, int revision, boolean grey, int hold) {
    }

    /** Ticks: let go sooner, and where the fan opened, it was a tap that opened it and no choice. */
    private static final int TAP = 5;

    private boolean down;
    /** The button is down from a press that has done its work already, in another fan. */
    private boolean spent;
    /** The button has been down since before the fan came. */
    private boolean opening;
    private int age;
    /** What was under the crosshair as the fan came. */
    private String first;
    private Under on;
    private int held;

    /** @param spent whether that press picked or closed another fan */
    FanHand(final boolean down, final boolean spent) {
        this.down = down;
        this.spent = down && spent;
        this.opening = down && !spent;
    }

    private static boolean takes(final Under c) {
        return c != null && !c.grey();
    }

    private static boolean holds(final Under c) {
        return takes(c) && c.hold() > 0;
    }

    /**
     * The button went down. The game says so again and again while it stays down; only the first counts.
     *
     * @param early the fan has only just come: it may be a second click made before the player saw it, so on nothing it closes nothing
     */
    Act press(final Under at, final boolean early) {
        if (down) return Act.NONE;
        down = true;
        if (at == null) return early ? Act.USED : Act.CLOSE;
        return takes(at) && !holds(at) ? Act.PICK : Act.NONE;
    }

    /** The button went down again before a tick has seen it up. Letting go did nothing then: the new press, which the game tells of next, does what it would have. */
    void again() {
        down = false;
        spent = false;
        opening = false;
        on = null;
        held = 0;
    }

    /** Every tick, after any press. */
    Act tick(final boolean nowDown, final Under at) {
        final String key = at == null ? null : at.key();
        if (age++ == 0) first = key;
        if (!down) return Act.NONE;
        if (spent) {
            down = nowDown;
            spent = nowDown;
            return Act.NONE;
        }
        if (nowDown) {
            if (!holds(at) || !same(on, at)) {
                on = holds(at) ? at : null;
                held = 0;
            } else if (held < at.hold()) held++;
            return Act.NONE;
        }
        final boolean opened = opening && (age > TAP || !Objects.equals(first, key));
        final boolean full = holds(at) && same(on, at) && ready();
        down = false;
        opening = false;
        on = null;
        held = 0;
        if (opened && at == null) return Act.CLOSE;
        if (full || opened && takes(at) && !holds(at)) return Act.PICK;
        return opened ? Act.USED : Act.NONE;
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
