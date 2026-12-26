package net.faetouched.fixes.fix.distanthorizons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;

import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import org.junit.jupiter.api.Test;

/** What is done with a thread count that Distant Horizons has laid over its settings. */
class ThreadsFromFileTest {

    /** Distant Horizons' own rule: the value laid over counts until it is cleared. */
    private static final class Threads {
        final int inFile;
        Integer laidOver;
        boolean refuses;

        Threads(int inFile, Integer laidOver) {
            this.inFile = inFile;
            this.laidOver = laidOver;
        }

        @SuppressWarnings("unchecked")
        IDhApiConfigValue<Integer> value() {
            return (IDhApiConfigValue<Integer>) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{IDhApiConfigValue.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "getValue" -> laidOver != null ? laidOver : inFile;
                        case "getTrueValue" -> inFile;
                        case "getApiValue" -> laidOver;
                        case "clearValue" -> {
                            if (!refuses) {
                                laidOver = null;
                            }
                            yield !refuses;
                        }
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }
    }

    @Test
    void theFilesNumberCountsOnceItsLandMakingIsOff() {
        final Threads threads = new Threads(2, 8);
        assertEquals("2 threads, as its settings say, instead of the 8 it chose",
                ThreadsFromFile.decide(threads.value(), true));
        assertNull(threads.laidOver);
    }

    @Test
    void whileItMakesLandItKeepsItsOwnNumber() {
        final Threads threads = new Threads(2, 8);
        assertTrue(ThreadsFromFile.decide(threads.value(), false).startsWith("its own land making is on"));
        assertEquals(8, threads.laidOver);
    }

    @Test
    void nothingToDoIsSaid() {
        assertEquals("nothing is laid over the settings: 2 threads",
                ThreadsFromFile.decide(new Threads(2, null).value(), true));
    }

    @Test
    void aRefusalIsSaid() {
        final Threads threads = new Threads(2, 8);
        threads.refuses = true;
        assertEquals("it refuses to give up the 8 threads it chose", ThreadsFromFile.decide(threads.value(), true));
        assertEquals(8, threads.laidOver);
    }
}
