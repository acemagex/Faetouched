package dev.acemagex.qualia.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The recolour cache's bookkeeping with fake handles (suite/qualia/docs/look-tints.md): the caps, least recently used
 * out but never one used in this frame or the last, the budget per frame, failures remembered, the script keys' bound,
 * every handle released exactly once.
 */
class RecolourCacheTest {

    /** Fake textures: a handle is its key; sizes per key, 64 x 32 unless set. */
    static final class Fake {
        final List<String> released = new ArrayList<>();
        final Map<String, Integer> sizes = new HashMap<>();
        final List<String> made = new ArrayList<>();
        String failing;
        String failingMake;
        final RecolourCache<String, String> cache = new RecolourCache<>(released::add);

        RecolourCache.Answer<String> get(final String key) {
            return get(key, false);
        }

        final List<String> sized = new ArrayList<>();

        RecolourCache.Answer<String> get(final String key, final boolean script) {
            return cache.get(key, new RecolourCache.Maker<>() {
                @Override
                public int pixels(final String k) throws Exception {
                    if (k.equals(failing)) throw new java.io.IOException("no resource behind " + k);
                    sized.add(k);
                    return sizes.getOrDefault(k, 64 * 32);
                }

                @Override
                public RecolourCache.Made<String> make(final String k) throws Exception {
                    if (k.equals(failingMake)) throw new java.io.IOException("its .mcmeta asks for blur or clamp");
                    made.add(k);
                    return new RecolourCache.Made<>(k, sizes.getOrDefault(k, 64 * 32));
                }
            }, script);
        }
    }

    @Test
    void aThrowFromMakeIsRememberedAndHoldsNothing() {
        final Fake f = new Fake();
        f.failingMake = "m";
        f.cache.frame(1);
        final RecolourCache.Answer<String> a = f.get("m");
        assertEquals(Optional.of(RecolourCache.Miss.FAILED), a.miss());
        assertTrue(a.reason().contains("blur or clamp"), a.reason());
        assertFalse(f.cache.holds("m"));
        assertEquals(0, f.cache.pixels());
        assertEquals(0, f.cache.made());
        f.failingMake = null;
        f.cache.frame(2);
        assertEquals(Optional.of(RecolourCache.Miss.FAILED), f.get("m").miss(), "remembered, not retried");
    }

    @Test
    void aSpentPixelBudgetDefersWithoutReadingAnything() {
        final Fake f = new Fake();
        f.sizes.put("big", RecolourCache.FRAME_PIXELS);
        f.cache.frame(1);
        assertTrue(f.get("big").handle().isPresent());
        f.sized.clear();
        assertEquals(Optional.of(RecolourCache.Miss.DEFERRED), f.get("next").miss());
        assertTrue(f.sized.isEmpty(), "no header read once the budget is spent");
    }

    @Test
    void thePixelBudgetIsCheckedBeforeMaking() {
        // two 200,000-pixel textures in one frame would be 400,000: the second waits, and is not made
        final Fake f = new Fake();
        f.sizes.put("a", 200_000);
        f.sizes.put("b", 200_000);
        f.cache.frame(1);
        assertTrue(f.get("a").handle().isPresent());
        assertEquals(Optional.of(RecolourCache.Miss.DEFERRED), f.get("b").miss());
        assertEquals(List.of("a"), f.made, "the second was sized, not made");
        f.cache.frame(2);
        assertTrue(f.get("b").handle().isPresent());
    }

    @Test
    void theEntryCapShrinksBackAfterTakeBacks() {
        final Fake f = new Fake();
        long frame = 0;
        for (int i = 0; i < RecolourCache.MAX_ENTRIES; i++) {
            if (i % 4 == 0) f.cache.frame(++frame);
            f.get("k" + i);
        }
        // in each of several frames: one insert drops the least recently used, which is asked for again at once
        for (int round = 0; round < 20; round++) {
            f.cache.frame(++frame);
            final int before = f.cache.held();
            assertTrue(f.get("n" + round).handle().isPresent());
            // the key the insert dropped is waiting for its release: the first k neither held nor released
            for (int i = 0; i < RecolourCache.MAX_ENTRIES; i++) {
                if (!f.cache.holds("k" + i) && !f.released.contains("k" + i)) {
                    f.get("k" + i); // taken back: one over the cap for the moment
                    break;
                }
            }
            assertTrue(f.cache.held() <= RecolourCache.MAX_ENTRIES + 1, "at most one over, at " + f.cache.held() + " (before " + before + ")");
        }
        f.cache.frame(++frame);
        f.get("last");
        assertTrue(f.cache.held() <= RecolourCache.MAX_ENTRIES, "back within the cap after an insert: " + f.cache.held());
    }

    @Test
    void scriptKeysOutliveReleaseAll() {
        // the render types they bound are remembered for the game's run, worlds included
        final Fake f = new Fake();
        long frame = 0;
        for (int i = 0; i < RecolourCache.SCRIPT_KEYS; i++) {
            if (i % 4 == 0) f.cache.frame(++frame);
            f.get("s" + i, true);
        }
        f.cache.releaseAll();
        f.cache.frame(++frame);
        assertEquals(Optional.of(RecolourCache.Miss.SCRIPT_KEYS), f.get("after a reload", true).miss());
        assertTrue(f.get("s7", true).handle().isPresent(), "a key already counted is made again");
    }

    @Test
    void aHeldTextureIsReturnedWithoutMakingAgain() {
        final Fake f = new Fake();
        f.cache.frame(1);
        assertEquals(Optional.of("a"), f.get("a").handle());
        assertEquals(Optional.of("a"), f.get("a").handle());
        assertEquals(List.of("a"), f.made);
        assertEquals(1, f.cache.made());
    }

    @Test
    void theBudgetIsFourTexturesAFrame() {
        final Fake f = new Fake();
        f.cache.frame(1);
        for (int i = 0; i < 4; i++) assertTrue(f.get("t" + i).handle().isPresent());
        final RecolourCache.Answer<String> fifth = f.get("t4");
        assertEquals(Optional.of(RecolourCache.Miss.DEFERRED), fifth.miss());
        assertEquals(1, f.cache.deferred());
        f.cache.frame(2);
        assertTrue(f.get("t4").handle().isPresent());
    }

    @Test
    void theBudgetIsAlsoPixelsButOneTextureIsAlwaysAllowed() {
        final Fake f = new Fake();
        f.sizes.put("huge", 1024 * 1024);
        f.sizes.put("small", 16);
        f.cache.frame(1);
        assertTrue(f.get("huge").handle().isPresent()); // over the pixel budget alone, but the first of its frame
        assertEquals(Optional.of(RecolourCache.Miss.DEFERRED), f.get("small").miss());
        f.cache.frame(2);
        f.sizes.put("half", RecolourCache.FRAME_PIXELS / 2);
        f.sizes.put("half2", RecolourCache.FRAME_PIXELS / 2);
        assertTrue(f.get("half").handle().isPresent());
        assertTrue(f.get("half2").handle().isPresent());
        assertEquals(Optional.of(RecolourCache.Miss.DEFERRED), f.get("small").miss()); // 262,144 pixels spent
    }

    @Test
    void aFailureIsRememberedAndNotRetried() {
        final Fake f = new Fake();
        f.failing = "skins/abc";
        f.cache.frame(1);
        final RecolourCache.Answer<String> a = f.get("skins/abc");
        assertEquals(Optional.of(RecolourCache.Miss.FAILED), a.miss());
        assertTrue(a.reason().contains("no resource behind"), a.reason());
        f.failing = null;
        f.cache.frame(2);
        assertEquals(Optional.of(RecolourCache.Miss.FAILED), f.get("skins/abc").miss());
        assertEquals(1, f.cache.failed().size());
        f.cache.releaseAll(); // a reload forgets it
        f.cache.frame(3);
        assertTrue(f.get("skins/abc").handle().isPresent());
    }

    @Test
    void theEntryCapDropsTheLeastRecentlyUsedNeverOneInUse() {
        final Fake f = new Fake();
        long frame = 0;
        // fill the cache, four a frame, each touched only in its own frame
        for (int i = 0; i < RecolourCache.MAX_ENTRIES; i++) {
            if (i % 4 == 0) f.cache.frame(++frame);
            assertTrue(f.get("k" + i).handle().isPresent());
        }
        assertEquals(RecolourCache.MAX_ENTRIES, f.cache.held());
        f.cache.frame(++frame);
        f.get("k0"); // k0 used now: kept although oldest
        assertTrue(f.get("new").handle().isPresent());
        assertTrue(f.cache.holds("k0"));
        assertFalse(f.cache.holds("k1")); // the least recently used not in use went
        assertTrue(f.released.isEmpty()); // released at the next frame's start, not mid-frame
        f.cache.frame(++frame);
        assertEquals(List.of("k1"), f.released);
        assertEquals(1, f.cache.released());
    }

    @Test
    void aDroppedKeyAskedForAgainBeforeItsReleaseIsTakenBack() {
        // its location is named by its key: made anew, the texture manager would close the waiting one at the register,
        // and the release at the next frame's start would take the new one (the missing-texture checker on the mob)
        final Fake f = new Fake();
        long frame = 0;
        for (int i = 0; i < RecolourCache.MAX_ENTRIES; i++) {
            if (i % 4 == 0) f.cache.frame(++frame);
            f.get("k" + i);
        }
        f.cache.frame(++frame);
        assertTrue(f.get("new").handle().isPresent()); // drops k0
        assertFalse(f.cache.holds("k0"));
        final int madeBefore = f.made.size();
        assertEquals(Optional.of("k0"), f.get("k0").handle()); // asked for again in the same frame
        assertEquals(madeBefore, f.made.size(), "taken back, not made anew");
        assertTrue(f.cache.holds("k0"));
        f.cache.frame(++frame);
        assertFalse(f.released.contains("k0"), "not released at the next frame's start");
    }

    @Test
    void aFullCacheOfTexturesInUseRefusesANewOne() {
        final Fake f = new Fake();
        f.cache.frame(1);
        for (int i = 0; i < RecolourCache.MAX_ENTRIES; i++) {
            if (i % 4 == 0 && i > 0) {
                // stay in frames 1 and 2 only: everything counts as in use in frame 2
                f.cache.frame(i < 128 ? 1 : 2);
            }
            f.get("k" + i);
        }
        assertEquals(RecolourCache.MAX_ENTRIES, f.cache.held());
        f.cache.frame(2);
        assertEquals(Optional.of(RecolourCache.Miss.FULL), f.get("new").miss());
    }

    /** A lookup runs per entity, per frame: a texture there is no room for is sized (its header read) once, not at each. */
    @Test
    void aTextureThatDoesNotFitIsSizedOnce() {
        final Fake f = new Fake();
        f.sizes.put("held", RecolourCache.MAX_PIXELS);
        f.cache.frame(1);
        assertTrue(f.get("held").handle().isPresent());
        for (int frame = 2; frame < 12; frame++) {
            f.cache.frame(frame);
            f.get("held");
            for (int entity = 0; entity < 5; entity++) assertEquals(Optional.of(RecolourCache.Miss.FULL), f.get("new").miss());
        }
        assertEquals(List.of("held", "new"), f.sized, "no header read twice while the cache is full");

        // the same for one that waits on the frame's pixel budget
        final Fake g = new Fake();
        g.sizes.put("wide", RecolourCache.FRAME_PIXELS);
        g.cache.frame(1);
        assertTrue(g.get("small").handle().isPresent());
        for (int entity = 0; entity < 5; entity++) assertEquals(Optional.of(RecolourCache.Miss.DEFERRED), g.get("wide").miss());
        assertEquals(List.of("small", "wide"), g.sized);
        g.cache.frame(2);
        assertTrue(g.get("wide").handle().isPresent());

        // a resource reload may bring another picture: sized anew
        f.cache.releaseAll();
        f.sizes.put("new", 16);
        f.cache.frame(12);
        assertTrue(f.get("new").handle().isPresent());
        assertEquals(16, f.cache.pixels());
        assertEquals(List.of("held", "new", "new"), f.sized);
    }

    @Test
    void thePixelCapDropsEnoughOrNothing() {
        final Fake f = new Fake();
        f.sizes.put("big1", 2_097_152);
        f.sizes.put("big2", 2_097_152);
        f.sizes.put("big3", 2_097_152);
        f.cache.frame(1);
        assertTrue(f.get("big1").handle().isPresent());
        f.cache.frame(2);
        assertTrue(f.get("big2").handle().isPresent());
        f.get("big1"); // big1 used in frame 2 too
        assertEquals(4_194_304, f.cache.pixels());
        f.cache.frame(3);
        // both in use (used in frame 2, the last): sized, it cannot fit, and is not made at all
        assertEquals(Optional.of(RecolourCache.Miss.FULL), f.get("big3").miss());
        assertFalse(f.made.contains("big3"));
        assertTrue(f.released.isEmpty());
        f.cache.frame(5); // both out of use now; big2 is the least recently used
        assertTrue(f.get("big3").handle().isPresent());
        assertTrue(f.cache.holds("big1"));
        assertFalse(f.cache.holds("big2"));
        assertEquals(4_194_304, f.cache.pixels());
        f.cache.frame(6);
        assertEquals(List.of("big2"), f.released);
    }

    @Test
    void releaseAllReleasesEveryHandleOnce() {
        final Fake f = new Fake();
        f.cache.frame(1);
        f.get("a");
        f.get("b");
        f.cache.frame(2);
        f.get("c");
        f.cache.releaseAll();
        assertEquals(List.of("a", "b", "c"), f.released.stream().sorted().toList());
        assertEquals(0, f.cache.held());
        assertEquals(0, f.cache.pixels());
        assertEquals(3, f.cache.released());
        f.cache.releaseAll();
        assertEquals(3, f.released.size());
    }

    @Test
    void scriptKeysAreBounded() {
        final Fake f = new Fake();
        long frame = 0;
        for (int i = 0; i < RecolourCache.SCRIPT_KEYS; i++) {
            if (i % 4 == 0) f.cache.frame(++frame);
            f.get("s" + i, true);
        }
        f.cache.frame(++frame);
        assertEquals(Optional.of(RecolourCache.Miss.SCRIPT_KEYS), f.get("one too many", true).miss());
        assertTrue(f.get("look-file key", false).handle().isPresent()); // look files' keys are not bounded by it
        assertTrue(f.get("s5", true).handle().isPresent()); // a key already counted is no new one, held or made again
    }

    @Test
    void keysAreNamedByWhatTheyAreMadeFrom() {
        final ResourceLocation cow = ResourceLocation.parse("minecraft:textures/entity/cow/cow.png");
        assertEquals("qualia:recoloured/colourise/3a7bd5/minecraft/textures/entity/cow/cow.png", new RecolourKey(cow, Recolour.Mode.COLOURISE, 0x3A7BD5).location().toString());
        assertEquals("qualia:recoloured/hue_shift/190/minecraft/textures/entity/cow/cow.png", new RecolourKey(cow, Recolour.Mode.HUE_SHIFT, 190).location().toString());
        assertEquals("colourise #3A7BD5", new RecolourKey(cow, Recolour.Mode.COLOURISE, 0x3A7BD5).describe());
        assertEquals(new RecolourKey(cow, Recolour.Mode.HUE_SHIFT, 190), new RecolourKey(cow, Recolour.Mode.HUE_SHIFT, 190));
        // 0.7.0: a multiply alone, and a texture mode with a multiply (suite/qualia/docs/look-tints.md)
        assertEquals("qualia:recoloured/multiply/e040c0/minecraft/textures/entity/cow/cow.png", RecolourKey.multiply(cow, 0xE040C0).location().toString());
        assertEquals("qualia:recoloured/colourise/3a7bd5/m808080/minecraft/textures/entity/cow/cow.png", new RecolourKey(cow, Recolour.Mode.COLOURISE, 0x3A7BD5, 0x808080).location().toString());
        assertEquals("multiply #E040C0", RecolourKey.multiply(cow, 0xE040C0).describe());
        assertEquals("hue_shift 190 + multiply #808080", new RecolourKey(cow, Recolour.Mode.HUE_SHIFT, 190, 0x808080).describe());
        assertEquals(RecolourKey.multiply(cow, 0xE040C0), new RecolourKey(cow, Recolour.Mode.MULTIPLY, 42, 0xE040C0), "a multiply alone ignores the argument");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> new RecolourKey(cow, Recolour.Mode.MULTIPLY, 0, LookPlan.NO_TINT));
    }
}
