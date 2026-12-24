package dev.acemagex.helve.client;

/**
 * The right button across fans: which press belongs to one, and whether it is used up. The button goes down between two
 * ticks, and the game tells of the click in the next one: a fan may come or go in between.
 */
final class FanButton {

    /** The button is down since a fan took it: until it comes up, it must not work what is behind. */
    private boolean taken;
    /** A fan has used the press that is down, or that came up in this tick. */
    private boolean used;
    /** The press that is down has been told of, or was down as a tick ended. One that has not is a click still to come. */
    private boolean told;
    /** A press came up in this tick. */
    private boolean ended;

    /** A fan came. A click still to come is one on it, unless it was made on the fan before. */
    FanHand hand(final boolean down) {
        return new FanHand(down && (told || taken), taken);
    }

    /** The button went down: the press before it is over, even if no tick has seen it up. */
    void pressed() {
        taken = false;
        told = false;
    }

    /** The game tells of a click, and again every few ticks while the button stays down. */
    void clicked() {
        if (!told) used = taken;   // a new press: what the one before it did as it came up is over
        told = true;
    }

    /** At the end of each tick, before the fan hears of it. */
    void tick(final boolean down) {
        if (!down) taken = false;
        if (!told) used = taken;
        ended = told && !down;
        told = down;
    }

    /** The fan did something with the press. */
    void use() {
        used = true;
    }

    /** A fan went, for whatever reason: a press that is down was on it, and so was one that a screen ended as it opened. */
    void over(final boolean down) {
        taken = down;
        used |= down || ended;
    }

    void clear() {
        taken = false;
        used = false;
        ended = false;
    }

    boolean taken() {
        return taken;
    }

    boolean used() {
        return used;
    }
}
