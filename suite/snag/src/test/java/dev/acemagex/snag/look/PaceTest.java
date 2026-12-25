package dev.acemagex.snag.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.Test;

/** What is usual, what a screen would have shown, and how long a thread ran. */
class PaceTest {

    private static final long MS = 1_000_000L;

    @Test
    void theMiddleOneOfTheLast63() {
        final Random random = new Random(7);
        final Middle middle = new Middle(16);
        final List<Long> all = new ArrayList<>();
        assertEquals(16, middle.get());
        for (int i = 0; i < 2_000; i++) {
            final long value = random.nextInt(i % 3 == 0 ? 5 : 1_000);
            middle.add(value);
            all.add(value);
            final long[] last = all.subList(Math.max(0, all.size() - 63), all.size()).stream().mapToLong(Long::longValue).sorted().toArray();
            assertEquals(last[last.length / 2], middle.get(), "after " + i);
            assertEquals(i >= 31, middle.settled());
        }
    }

    @Test
    void aScreenThatGotNoNewPicture() {
        assertEquals(0, Pace.missed(0, 10 * MS, 60));
        assertEquals(0, Pace.missed(20 * MS, 36 * MS, 60)); // it asks at 33.3
        assertEquals(1, Pace.missed(15 * MS, 40 * MS, 60)); // at 16.7 and 33.3: the second time it got the old one again
        assertEquals(5, Pace.missed(-10 * MS, 91 * MS, 60)); // a clock below zero counts too
        // Over many pictures every moment at which the screen asks has either a new one or none.
        final Random random = new Random(3);
        for (final int screen : Pace.SCREENS) {
            long time = -50 * MS;
            int missed = 0;
            int shown = 0;
            for (int i = 0; i < 20_000; i++) {
                final long next = time + random.nextInt(1, i % 50 == 0 ? 60_000_000 : 9_000_000);
                final long every = 1_000_000_000L / screen;
                if (Math.floorDiv(next, every) > Math.floorDiv(time, every)) shown++;
                missed += Pace.missed(time, next, screen);
                time = next;
            }
            assertEquals(Math.floorDiv(time, 1_000_000_000L / screen) - Math.floorDiv(-50 * MS, 1_000_000_000L / screen), shown + missed);
        }
    }

    @Test
    void aSecondIsClosedAndTheNextBegins() {
        final List<Pace.Second> seconds = new ArrayList<>();
        final Pace pace = new Pace(seconds::add);
        long time = 5 * MS;
        for (int i = 0; i < 101; i++) {
            final long next = time + (i == 50 ? 30 * MS : 10 * MS);
            if (pace.add(time, next, i == 50, 4 * MS, 0, 1, new long[] {1, 2, 3})) pace.close(next, 10 * MS, Around.NOTHING);
            time = next;
        }
        assertEquals(1, seconds.size());
        final Pace.Second second = seconds.getFirst();
        assertEquals(98, second.pictures());
        assertEquals(1_000 * MS, second.length());
        assertEquals(1, second.late());
        assertEquals(30 * MS, second.longest());
        assertEquals("[98, 196, 294]", Arrays.toString(second.parts()));
        pace.drop();
        assertFalse(pace.add(time + 9_000 * MS, time + 9_010 * MS, false, 0, 0, 0, new long[3]), "a rest is nobody's second");
    }

    /** Java's own figure would say 0 or 16 ms for each of these. */
    @Test
    void howLongAThreadRanIsKnownForAShortTime() {
        Beat.prepare();
        assumeTrue(Cycles.known(), "only Windows tells");
        final Cycles cycles = new Cycles();
        long worked = 0;
        long slept = 0;
        for (int i = 0; i < 20; i++) {
            final long a = cycles.now();
            final long until = System.nanoTime() + 3 * MS;
            while (System.nanoTime() < until) Thread.onSpinWait();
            final long b = cycles.now();
            LockSupport.parkNanos(3 * MS);
            worked += Cycles.nanos(b - a);
            slept += Cycles.nanos(cycles.now() - b);
        }
        assertTrue(worked > 20 * 3 * MS / 2 && worked < 20 * 3 * MS * 11 / 10, worked + " ns of 60 ms at work");
        assertTrue(slept < worked / 5, slept + " ns of 60 ms or more asleep");
    }

    /** LWJGL comes with the game on the player's side alone. Without it the class loads all the same and answers "not known". */
    @Test
    void withoutLwjglHowLongAThreadRanIsNotKnown() throws ReflectiveOperationException {
        final String name = Cycles.class.getName();
        final ClassLoader bare = new ClassLoader(getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(final String wanted, final boolean resolve) throws ClassNotFoundException {
                if (wanted.startsWith("org.lwjgl.")) throw new ClassNotFoundException(wanted);
                if (!wanted.equals(name)) return super.loadClass(wanted, resolve);
                final Class<?> before = findLoadedClass(wanted);
                if (before != null) return before;
                try (InputStream in = getResourceAsStream(wanted.replace('.', '/') + ".class")) {
                    final byte[] code = in.readAllBytes();
                    return defineClass(wanted, code, 0, code.length);
                } catch (final IOException e) {
                    throw new ClassNotFoundException(wanted, e);
                }
            }
        };
        final Class<?> cycles = Class.forName(name, true, bare);
        assertEquals(bare, cycles.getClassLoader());
        final Method measure = cycles.getDeclaredMethod("measurePace");
        final Method known = cycles.getDeclaredMethod("known");
        final Method now = cycles.getDeclaredMethod("now");
        final Constructor<?> make = cycles.getDeclaredConstructor();
        for (final Method method : List.of(measure, known, now)) method.setAccessible(true);
        make.setAccessible(true);
        measure.invoke(null);
        assertEquals(false, known.invoke(null));
        assertEquals(0L, now.invoke(make.newInstance()));
    }

    /** What the drawing thread pays for each picture while Snag records. */
    @Test
    void aBeatCostsNextToNothing() {
        Beat.prepare();
        final Beat beat = Beat.picture(() -> Around.NOTHING, late -> { }, second -> { });
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 20; round++) {
            final long began = System.nanoTime();
            for (int i = 0; i < 5_000; i++) {
                beat.turnTo(Beat.Part.MOVING);
                beat.turnTo(Beat.Part.BETWEEN);
                beat.turnTo(Beat.Part.DRAWING);
                beat.next();
            }
            best = Math.min(best, (System.nanoTime() - began) / 5_000);
        }
        System.out.println("Snag: one picture costs the drawing thread " + best + " ns");
        assertTrue(best < 20_000, best + " ns a picture");
    }
}
