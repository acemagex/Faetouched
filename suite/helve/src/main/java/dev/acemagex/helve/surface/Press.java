package dev.acemagex.helve.surface;

import dev.acemagex.helve.api.Hold;

/**
 * One press of one player, from the button going down to its end. The server counts the ticks itself, so a slow or dishonest client
 * can't shorten a hold; the client only says when the player let go or looked away.
 */
final class Press {

    enum Step { WAIT, HELD }

    private final Hold hold;
    private int revision;
    private int ticks;
    private boolean counting;

    Press(final Hold hold, final int revision) {
        this.hold = hold;
        this.revision = revision;
        this.counting = hold.ticks() > 0;
    }

    /** One tick with the button down. */
    Step tick() {
        if (!counting || ++ticks < hold.ticks()) return Step.WAIT;
        ticks = 0;
        counting = hold.repeats();
        return Step.HELD;
    }

    /** The part's revision that this press works on: the one it began on, then the one its own work left behind. */
    int revision() {
        return revision;
    }

    void workedOn(final int next) {
        revision = next;
    }

    boolean counting() {
        return counting;
    }

    /** The hold counts no more; the press itself goes on until the player lets go. */
    void stopCounting() {
        counting = false;
    }

    int holdTicks() {
        return hold.ticks();
    }
}
