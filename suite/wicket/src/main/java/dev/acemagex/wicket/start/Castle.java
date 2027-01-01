package dev.acemagex.wicket.start;

import java.io.IOException;
import java.util.OptionalInt;
import java.util.concurrent.TimeUnit;

/** The castle's server as the game sees it: one process at most, begun and ended by the game. Any thread may call it. */
public final class Castle {

    public enum State { NONE, STARTING, STANDS, FAILED }

    /** Why there is no castle. The words for each are in the language file. */
    public enum Why { MEMORY, TERMS, NOT_STARTED, ENDED, TOO_SLOW, NOT_ENTERED }

    /** How a server is made; the first two are called off the game's own thread. */
    public interface Maker {
        Process start() throws Exception;

        /** The port, once the server lets players in. */
        OptionalInt ready() throws IOException;

        /** Told what went wrong, for the log. */
        void failed(Why why, Throwable cause);
    }

    private final long limitMs;
    private State state = State.NONE;
    private Why why;
    private int port;
    /** Goes up whenever what was begun is over: a thread of an earlier round then changes nothing any more. */
    private int round;
    private Process process;
    /** It stands with nobody in it, until the player has come in again. */
    private boolean rests;
    /** The newest process made, wanted or not. */
    private Process last;
    /** Held by the one round that is at work in the castle's folder. */
    private final Object folder = new Object();

    public Castle(final long limitMs) {
        this.limitMs = limitMs;
    }

    public synchronized State state() {
        return state;
    }

    public synchronized Why why() {
        return why;
    }

    public synchronized int port() {
        return port;
    }

    public synchronized void begin(final Maker maker) {
        if (state == State.STARTING || state == State.STANDS) return;
        state = State.STARTING;
        why = null;
        final int mine = ++round;
        final Thread t = new Thread(() -> run(mine, maker), "Wicket: starts the castle");
        t.setDaemon(true);
        t.start();
    }

    /** Nothing is left of it afterwards: neither the process nor a reason. */
    public synchronized void end() {
        over(State.NONE, null);
    }

    /** The player is somewhere else, and its process is kept. False: there is none to keep. */
    public synchronized boolean rest() {
        if (state != State.STANDS) return false;
        rests = true;
        return true;
    }

    public synchronized boolean rests() {
        return rests;
    }

    /** The player stands in it. */
    public synchronized void visited() {
        rests = false;
    }

    public synchronized void refuse(final Why reason) {
        over(State.FAILED, reason);
    }

    private void over(final State now, final Why reason) {
        round++;
        rests = false;
        state = now;
        why = reason;
        if (process == null) return;
        process.destroyForcibly();
        process = null;
    }

    private void run(final int mine, final Maker maker) {
        try {
            final Process p;
            synchronized (folder) {
                final Process before;
                synchronized (this) {
                    if (round != mine) return;
                    before = last;
                }
                // it uses the folder until it is gone
                if (before != null && !before.waitFor(20, TimeUnit.SECONDS)) throw new IllegalStateException("the castle's last server is still there");
                p = maker.start();
                synchronized (this) {
                    last = p;
                    if (round != mine) {
                        p.destroyForcibly();
                        return;
                    }
                    process = p;
                }
            }
            p.onExit().thenRun(() -> fail(mine, Why.ENDED, maker, null));
            final long end = System.nanoTime() + limitMs * 1_000_000;
            while (p.isAlive()) {
                final OptionalInt at = maker.ready();
                synchronized (this) {
                    if (round != mine) return;
                    if (at.isPresent()) {
                        port = at.getAsInt();
                        state = State.STANDS;
                        return;
                    }
                }
                if (System.nanoTime() > end) {
                    fail(mine, Why.TOO_SLOW, maker, null);
                    return;
                }
                Thread.sleep(100);
            }
        } catch (final Throwable e) {
            // errors too: a button that stays dark for ever says nothing
            fail(mine, Why.NOT_STARTED, maker, e);
        }
    }

    private void fail(final int mine, final Why reason, final Maker maker, final Throwable cause) {
        synchronized (this) {
            if (round != mine) return;
            // one that was lost while nobody was in it is missed by nobody: the next way in starts a new one
            if (rests) end();
            else refuse(reason);
        }
        maker.failed(reason, cause);
    }
}
