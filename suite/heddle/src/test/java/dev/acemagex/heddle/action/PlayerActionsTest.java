package dev.acemagex.heddle.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.BreakRequest;
import dev.acemagex.heddle.api.TouchGuard;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.tool.ToolRulesImpl;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * What of acting as a player needs no game (suite/heddle/docs/actions-and-guards.md): a break request's defaults and switches,
 * the never-break arithmetic at its edges, the override test for a tool's own wear, and the guards' registration
 * rules. Breaks, costs on real stacks and guards answering are test-world rows (module H).
 */
class PlayerActionsTest {

    private static final ResourceLocation CAUSE = ResourceLocation.fromNamespaceAndPath("heddle", "test_cause");

    @Test
    void aRequestChecksEverythingByDefault() {
        final BreakRequest r = BreakRequest.of(CAUSE);
        assertTrue(r.correctToolOnly());
        assertTrue(r.reachChecked());
        assertTrue(r.hardnessLimit().isEmpty());
        assertFalse(r.dropsCollected());
        final BreakRequest h = r.anyDistance().collectDrops().maxHardness(5);
        assertFalse(h.reachChecked());
        assertTrue(h.dropsCollected());
        assertEquals(5.0, h.hardnessLimit().getAsDouble(), 1e-9);
        assertTrue(h.correctToolOnly());
        assertTrue(r.reachChecked(), "requests are immutable");
        assertFalse(r.anyTool().correctToolOnly());
        assertThrows(IllegalArgumentException.class, () -> r.maxHardness(-1));
        assertThrows(IllegalArgumentException.class, () -> r.maxHardness(Float.NaN));
    }

    @Test
    void neverTheLastPoint() {
        // 2 points left: a cost of 1 with the break's own point to come would take the last; without it, it would not
        assertTrue(PlayerActionsImpl.wouldBreak(1, 1, 2));
        assertFalse(PlayerActionsImpl.wouldBreak(1, 0, 2));
        assertFalse(PlayerActionsImpl.wouldBreak(1, 1, 3));
        assertTrue(PlayerActionsImpl.wouldBreak(0, 1, 1));
        assertTrue(PlayerActionsImpl.wouldBreak(Integer.MAX_VALUE, Integer.MAX_VALUE, 5), "no overflow");
    }

    public static class Base {                     // public: the unreadable test defines a subclass in another loader
        void mine(final String block) { }
    }

    static class Plain extends Base { }

    static class Own extends Base {
        @Override
        void mine(final String block) { }
    }

    static class BelowOwn extends Own { }

    @Test
    void aToolsOwnWearIsFoundBelowItsBase() {
        assertFalse(PlayerActionsImpl.declaresBelow(Plain.class, Base.class, "mine", String.class));
        assertTrue(PlayerActionsImpl.declaresBelow(Own.class, Base.class, "mine", String.class));
        assertTrue(PlayerActionsImpl.declaresBelow(BelowOwn.class, Base.class, "mine", String.class));
        assertFalse(PlayerActionsImpl.declaresBelow(Base.class, Base.class, "mine", String.class), "the base's own does not count");
    }

    /** A class whose declared methods cannot all be resolved: one names a type the class loader refuses. */
    public static class Unreadable extends Base {
        @SuppressWarnings("unused")
        void other(final Missing m) { }
    }

    /** Stands for a class missing at run time; a loader below hides it. */
    public static class Missing { }

    @Test
    void anUnreadableClassCountsAsDeclaring() throws Exception {
        final ClassLoader parent = PlayerActionsTest.class.getClassLoader();
        final String outer = PlayerActionsTest.class.getName();
        final ClassLoader hiding = new ClassLoader(parent) {
            @Override
            protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
                if (name.equals(outer + "$Missing")) throw new ClassNotFoundException(name);
                if (name.equals(outer + "$Unreadable")) {
                    synchronized (getClassLoadingLock(name)) {
                        final Class<?> had = findLoadedClass(name);
                        if (had != null) return had;
                        try (java.io.InputStream in = parent.getResourceAsStream(name.replace('.', '/') + ".class")) {
                            final byte[] b = in.readAllBytes();
                            return defineClass(name, b, 0, b.length);
                        } catch (final java.io.IOException e) {
                            throw new ClassNotFoundException(name, e);
                        }
                    }
                }
                return super.loadClass(name, resolve);
            }
        };
        final Class<?> unreadable = Class.forName(outer + "$Unreadable", false, hiding);
        assertTrue(PlayerActionsImpl.declaresBelow(unreadable, Base.class, "mine", String.class));
    }

    @Test
    void guardsAreRegisteredOnceAndFixed() {
        final PlayerActionsImpl actions = new PlayerActionsImpl(new ToolRulesImpl());
        final TouchGuard yes = q -> Verdict.yes();
        actions.registerGuard(CAUSE, yes);
        assertThrows(IllegalStateException.class, () -> actions.registerGuard(CAUSE, yes));
        actions.fix();
        assertEquals(1, actions.guardCount());
        assertThrows(IllegalStateException.class, () -> actions.registerGuard(ResourceLocation.fromNamespaceAndPath("heddle", "late"), yes));
    }
}
