package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.heddle.api.GeoRef;
import java.util.Optional;
import java.util.Properties;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Heddle's hooks with their mods absent or switched off (suite/heddle/docs/scenes-picking-and-effects.md): no hook class is loaded when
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

    /** Stands in for the GeckoLib hook. */
    static final class Drawer implements GeoHook {
        @Override
        public boolean draw(final PoseStack pose, final MultiBufferSource buffers, final Draw draw) {
            return true;
        }

        @Override
        public void endFrame() {
        }

        @Override
        public void clear() {
        }
    }

    private static GeoRef model(final String name) {
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("heddle", name);
        return new GeoRef(id, id, Optional.empty());
    }

    @Test
    void aGeckoLibModelThatThrowsIsLeftOutAndTheOthersAreNot() {
        final Properties p = new Properties();
        p.setProperty("geckolib", Drawer.class.getName());
        final Hooks h = Hooks.load(p, mod -> true);
        h.geoFailed(model("bad"), new IllegalStateException("no such bone"));
        assertTrue(h.geo(model("bad")).isEmpty(), "its block model stands in");
        assertTrue(h.geo(model("good")).isPresent());
        assertTrue(h.geo().isPresent());
        h.geoFailed(model("good"), new NoSuchMethodError("another GeckoLib"));
        assertTrue(h.geo(model("third")).isEmpty(), "the hook itself does not fit: block models for all");
    }
}
