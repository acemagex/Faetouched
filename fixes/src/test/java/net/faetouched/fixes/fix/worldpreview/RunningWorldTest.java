package net.faetouched.fixes.fix.worldpreview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Mods in small: one keeps an object that knows the world, one a field, one a number, one a table that stays. */
class RunningWorldTest {

    static final class Keeper {
        static final Keeper INSTANCE = new Keeper();
        private Object world;
    }

    static final class Statics {
        private static String folder;
        private static long seed;
        private static final Map<String, String> SETTINGS = new HashMap<>();
    }

    private static final List<RunningWorld.Place> PLACES = List.of(
            new RunningWorld.Place("small", Keeper.class.getName(), "INSTANCE", "world"),
            new RunningWorld.Place("small", Statics.class.getName(), "folder"),
            new RunningWorld.Place("small", Statics.class.getName(), "seed"),
            new RunningWorld.Place("small", Statics.class.getName(), "SETTINGS"));

    private static void world(Object world, String folder, long seed, Map<String, String> settings) {
        Keeper.INSTANCE.world = world;
        Statics.folder = folder;
        Statics.seed = seed;
        Statics.SETTINGS.clear();
        Statics.SETTINGS.putAll(settings);
    }

    @Test
    void allThatWasNotedComesBack() {
        final Object running = new Object();
        world(running, "saves/mine", 7, Map.of("a", "1", "b", "2"));

        final Runnable back = RunningWorld.remember(PLACES, getClass().getClassLoader());
        world(new Object(), "temp/stand-in", 8, Map.of("a", "9", "c", "3"));
        back.run();

        assertSame(running, Keeper.INSTANCE.world);
        assertEquals("saves/mine", Statics.folder);
        assertEquals(7, Statics.seed);
        assertEquals(Map.of("a", "1", "b", "2"), Statics.SETTINGS);
    }

    /** A mod that changed inside stops nothing: the others are still put back. */
    @Test
    void aPlaceThatIsGoneStopsNothing() {
        world(null, "saves/mine", 7, Map.of());
        final Runnable back = RunningWorld.remember(List.of(
                new RunningWorld.Place("none", "no.such.mod.Thing", "world"),
                new RunningWorld.Place("small", Statics.class.getName(), "noSuchField"),
                new RunningWorld.Place("small", Statics.class.getName(), "folder")), getClass().getClassLoader());
        Statics.folder = "temp/stand-in";
        back.run();
        assertEquals("saves/mine", Statics.folder);
    }

    /** A world that began to read its data meanwhile, or one that ended: what was noted is old by then. */
    @Test
    void nothingIsPutBackOverWhatIsNewer() {
        world(null, "saves/mine", 7, Map.of("a", "1"));
        final boolean[] newest = {true};
        final Runnable back = RunningWorld.remember(PLACES, getClass().getClassLoader(), () -> newest[0]);
        world(null, "saves/next", 9, Map.of("b", "2"));
        newest[0] = false;
        back.run();
        assertEquals("saves/next", Statics.folder);
        assertEquals(9, Statics.seed);
        assertEquals(Map.of("b", "2"), Statics.SETTINGS);

        newest[0] = true;
        back.run();
        assertEquals("saves/mine", Statics.folder, "control: asked at the end, not when it was noted");
    }

    /** Missing is a renamed field, and a renamed class of a mod that is there. A mod that isn't there is not missed. */
    @Test
    void aModThatChangedInsideIsNoticed() {
        final ClassLoader loader = getClass().getClassLoader();
        assertEquals(List.of(), RunningWorld.missing(PLACES, mod -> true, loader));
        final RunningWorld.Place gone = new RunningWorld.Place("thing", "no.such.mod.Thing", "world");
        final RunningWorld.Place renamed = new RunningWorld.Place("small", Statics.class.getName(), "noSuchField");
        final RunningWorld.Place keeper = new RunningWorld.Place("small", Statics.class.getName(), "NO_SUCH", "world");
        assertEquals(List.of(), RunningWorld.missing(List.of(gone), mod -> false, loader));
        assertEquals(List.of(gone.toString(), renamed.toString(), keeper.toString()),
                RunningWorld.missing(List.of(gone, renamed, keeper), mod -> mod.equals("thing"), loader));
    }
}
