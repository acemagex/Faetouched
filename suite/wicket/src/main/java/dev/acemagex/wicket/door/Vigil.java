package dev.acemagex.wicket.door;

/**
 * What may happen to the player who waits in a world while they walk in the castle. Once the way is open they live there and can be
 * hurt. The first blow brings them into the world, and until they are in it nothing else harms them: so nobody dies in a world they
 * can't get into, whatever they chose in that very moment. The game's thread leads from one state to the next, the world's own
 * thread asks and strikes, so every step is taken whole.
 */
public final class Vigil {

    public enum State {
        /** The world is on its way, or its land is. They stand still, and nothing touches them. */
        COMING,
        /** The way is open. They fall, drift and can be hurt, but not killed. */
        OPEN,
        /** They were hurt, and are to go through at once. Nothing else harms them until they are there. */
        STRUCK,
        /** They are through, and haven't seen anything of it yet. */
        THROUGH,
        /** It is a world like any other. */
        OVER,
        /** They have left it and may step back in as long as it isn't closed. It stands still, and so do they. */
        STANDS,
        /** They have walked back into the castle, and it goes on without them. */
        AWAY,
        /** The world is closed without them. They stand still again, and nothing touches them. */
        SHUT
    }

    private State state = State.COMING;
    private boolean alive;
    /** They have been in it. From then on a death there is one like any other. */
    private boolean been;

    public synchronized State state() {
        return state;
    }

    private synchronized boolean go(final State to, final State... from) {
        for (final State s : from) {
            if (state != s) continue;
            state = to;
            return true;
        }
        return false;
    }

    public boolean open() {
        return go(State.OPEN, State.COMING);
    }

    /** A blow has landed. True: it is the one that brings them through. */
    public boolean strike() {
        return go(State.STRUCK, State.OPEN, State.AWAY);
    }

    public boolean through() {
        return go(State.THROUGH, State.OPEN, State.STRUCK, State.STANDS, State.AWAY);
    }

    public synchronized boolean over() {
        if (!go(State.OVER, State.THROUGH)) return false;
        been = true;
        return true;
    }

    /** A world that was opened in the game's own way: they have been in it for long. */
    public synchronized void isPlayed() {
        been = true;
        state = State.OVER;
    }

    /** They leave a world that they play. */
    public boolean stand() {
        return go(State.STANDS, State.OVER);
    }

    /** They walk back out of it through the castle's door. */
    public boolean away() {
        return go(State.AWAY, State.OVER);
    }

    /** A world that is played can't be shut so any more. */
    public boolean shut() {
        return go(State.SHUT, State.COMING, State.OPEN, State.STRUCK, State.STANDS, State.AWAY);
    }

    /** Nothing of their own goes on: no gravity, no hunger, no time. */
    public boolean isStill() {
        final State s = state();
        return s == State.COMING || s == State.STANDS || s == State.SHUT;
    }

    /** Nobody steers them: where the world carries them, there they are. */
    public boolean isCarried() {
        final State s = state();
        return s == State.OPEN || s == State.STRUCK || s == State.AWAY;
    }

    public boolean mayBeHurt() {
        final State s = state();
        return s == State.OPEN || s == State.OVER || s == State.AWAY;
    }

    public synchronized boolean mayDie() {
        return been;
    }

    /**
     * Asked at each tick of theirs.
     *
     * @param dead whether they are dead now
     * @return whether they died since they wait, though nothing has asked whether they may. A world may also have been left dead,
     *         and that stays
     */
    public synchronized boolean diedHere(final boolean dead) {
        if (!dead) alive = true;
        return dead && alive && !mayDie();
    }
}
