package dev.acemagex.wicket.boot;

/** Ends this process as soon as the game's is gone, however that one ended. */
public final class Watch {

    /** Two looks at one process may differ a little on some systems. A number given out anew belongs to a later one. */
    private static final long SAME_MS = 10_000;

    private Watch() {
    }

    /** @param game the game's process: its number, "@", and when it began in milliseconds, or 0 if that isn't known */
    public static void endWith(final String game) {
        final String[] p = game.split("@");
        final long began = Long.parseLong(p[1]);
        final ProcessHandle found = ProcessHandle.of(Long.parseLong(p[0]))
                .filter(h -> began == 0 || h.info().startInstant().map(t -> Math.abs(t.toEpochMilli() - began) < SAME_MS).orElse(true)).orElse(null);
        final Thread t = new Thread(() -> {
            if (found != null) found.onExit().join();
            // nothing in the castle is kept, so nothing has to be saved
            Runtime.getRuntime().halt(0);
        }, "Wicket: ends with the game");
        t.setDaemon(true);
        t.start();
    }
}
