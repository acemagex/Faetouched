package dev.acemagex.wicket.start;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.boot.Watch;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** A game that is ended by force can't clean up, so its castle must see it. Both are played by small Java programs. */
class WatchTest {

    private final List<Process> all = new ArrayList<>();

    @AfterEach
    void nothingIsLeft() {
        all.forEach(Process::destroyForcibly);
    }

    @Test
    void aGameEndedByForceTakesItsCastleAlong() throws Exception {
        final Process game = program();
        final Process castle = program(game.pid() + "@" + began(game));
        assertFalse(castle.waitFor(500, TimeUnit.MILLISECONDS), "it ended while the game was there");
        game.destroyForcibly();
        assertTrue(castle.waitFor(30, TimeUnit.SECONDS), "left behind");
        assertEquals(0, castle.exitValue());
    }

    @Test
    void anotherProgramWithTheGamesNumberIsNotTheGame() throws Exception {
        final Process other = program();
        // so its first word may never come: it can end before that
        assertTrue(start(other.pid() + "@" + (began(other) - 60_000)).waitFor(30, TimeUnit.SECONDS), "it lives as long as a stranger");
    }

    private static long began(final Process p) {
        return p.info().startInstant().orElseThrow().toEpochMilli();
    }

    /** Started, and past its first line. */
    private Process program(final String... watched) throws IOException {
        final Process p = start(watched);
        assertEquals('+', p.getInputStream().read(), "it didn't start");
        return p;
    }

    private Process start(final String... watched) throws IOException {
        final List<String> c = new ArrayList<>(List.of(Launch.java(Path.of(System.getProperty("java.home"))).toString(), "-cp", System.getProperty("java.class.path"), Program.class.getName()));
        c.addAll(List.of(watched));
        final Process p = new ProcessBuilder(c).start();
        all.add(p);
        return p;
    }

    /** Lives for a minute at most. */
    static final class Program {
        public static void main(final String[] a) throws InterruptedException {
            if (a.length > 0) Watch.endWith(a[0]);
            System.out.print('+');
            System.out.flush();
            Thread.sleep(60_000);
        }
    }
}
