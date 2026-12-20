package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Properties;
import org.junit.jupiter.api.Test;

/**
 * Heddle's hooks with their mods absent or switched off (api-sketch-0.10.md, section 12): no hook class is loaded when
 * its mod is reported absent, so the fallbacks run (particles; the block model); a hook named in the file but missing
 * from the jar is logged and left out. That Heddle's own file names both hooks, each in the jar, is {@code tools/suite.js}
 * check's (rule 4's hooks file), which its mutants prove; a test here would fail in the mutants' copy, which breaks the file.
 */
class HooksTest {

    @Test
    void absentModsLoadNoHook() {
        final Hooks h = Hooks.load(Hooks.ownFile(), mod -> false);
        assertTrue(h.effects().isEmpty());
        assertTrue(h.geo().isEmpty());
        assertEquals("Photon absent, GeckoLib absent", h.describe());
    }

    @Test
    void aMissingClassIsLeftOutAndTheSwitchTurnsHooksOff() {
        final Properties p = new Properties();
        p.setProperty("photon", "dev.acemagex.heddle.compat.photon.client.NoSuchHook");
        final Hooks h = Hooks.load(p, mod -> true);
        assertTrue(h.effects().isEmpty(), "a class that is not there: no hook, the fallback runs");
        final Hooks none = Hooks.none();
        none.setOn(false);
        assertTrue(none.describe().endsWith("(both off)"));
    }
}
