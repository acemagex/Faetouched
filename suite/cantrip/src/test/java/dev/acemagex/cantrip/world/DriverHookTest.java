package dev.acemagex.cantrip.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Which mod's minds drive creatures: that of one that is there, and nobody's else. */
class DriverHookTest {

    @Test
    void nobodyDrivesWhereNoSuchModIs() {
        final List<String> asked = new ArrayList<>();
        assertSame(Driver.NONE, DriverHook.load(mod -> {
            asked.add(mod);
            return false;
        }));
        assertEquals(List.of("instinct"), asked);
    }

    /** Instinct is not on the tests' classpath: its driver is found and made without asking it anything. */
    @Test
    void instinctsDriverIsFoundBeforeInstinctHasLoaded() {
        assertEquals("dev.acemagex.cantrip.compat.instinct.InstinctDriver", DriverHook.load("instinct"::equals).getClass().getName());
    }
}
