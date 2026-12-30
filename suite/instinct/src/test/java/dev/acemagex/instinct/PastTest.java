package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.core.show.Past;
import dev.acemagex.instinct.core.show.Pose;
import dev.acemagex.instinct.core.show.Rewind;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.core.show.Strokes;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What the debug view keeps to look back at: the last ticks as they were, no more of them and in no more memory than it may, and the way through them. */
class PastTest {
    private static final int LESHY = 5;
    private static final int HOUND = 6;

    private static Shot in(final String state, final int since, final String why) {
        return Shot.NONE.with(Shot.Part.NOW, new Shot.Now(state, since, 1000, why, null));
    }

    private static Pose at(final double x) {
        return new Pose(x, 64, 0, 90, 1.5f, 4, 3.5f);
    }

    /** So many ticks of one that walks along x, a block in a tick, and is in another state from each of these ticks on. */
    private static Past walk(final int ticks, final Map<Integer, Shot> from) {
        final Past past = new Past(Past.BYTES);
        Shot s = in("stroll", 0, "the start");
        for (int i = 0; i < ticks; i++) {
            s = from.getOrDefault(i, s);
            past.tick(5000 + i);
            past.keep(Map.of(LESHY, s), Map.of(LESHY, at(i)));
        }
        return past;
    }

    @Test
    void eachTickIsAsItWas() {
        final Shot hunts = in("hunt", 40, "it saw someone");
        final Rewind r = new Rewind(walk(100, Map.of(40, hunts)));
        assertEquals(0, r.ago());
        assertEquals(99, r.frame().poses().get(LESHY).x());
        r.step(-60);
        assertEquals(3, r.ago());
        assertEquals(5039, r.frame().time());
        assertEquals(39, r.frame().poses().get(LESHY).x());
        assertEquals("stroll", r.frame().shots().get(LESHY).now().state());
        r.step(1);
        assertSame(hunts, r.frame().shots().get(LESHY));
        r.step(-1000);
        assertEquals(0, r.at());
        assertEquals(4.95, r.ago(), 1e-9);
        r.step(1000);
        assertEquals(0, r.ago());
    }

    /** Thirty seconds, also of one that was gone meanwhile; and none at all once those are over. */
    @Test
    void theOldestGo() {
        final Past past = walk(1000, Map.of());
        assertEquals(Past.TICKS, past.size());
        assertEquals(400, past.frames().get(0).poses().get(LESHY).x());
        for (int i = 1000; i < 1300; i++) past.tick(5000 + i);
        assertEquals(15, new Rewind(past).ago(), 0.051);
        assertEquals(300, past.size());
        for (int i = 1300; i < 1700; i++) past.tick(5000 + i);
        assertTrue(past.isEmpty());
        assertEquals(0, past.bytes());
    }

    /** While the game stands still (/tick freeze) no time goes by, but what comes to be known then is there. */
    @Test
    void aTickThatStandsStillIsOne() {
        final Past past = walk(10, Map.of());
        final int bytes = past.bytes();
        final Shot known = in("stroll", 0, "the start").with(Shot.Part.SIGHT, new Shot.Sight(List.of(), HOUND, null, null));
        for (int i = 0; i < 700; i++) {
            past.tick(5009);
            past.keep(Map.of(LESHY, known), Map.of(LESHY, at(9)));
        }
        assertEquals(10, past.size());
        assertSame(known, new Rewind(past).frame().shots().get(LESHY));
        assertTrue(past.bytes() > bytes && past.bytes() < bytes + 1000, bytes + " became " + past.bytes());
        // the only one there is
        final Past one = new Past(Past.BYTES);
        for (int i = 0; i < 5; i++) {
            one.tick(7);
            one.keep(Map.of(LESHY, known), Map.of());
        }
        final int once = one.bytes();
        one.keep(Map.of(LESHY, known), Map.of());
        assertEquals(1, one.size());
        assertEquals(once, one.bytes());
    }

    /** What was stopped stays as it was, whatever comes in or is thrown away meanwhile. */
    @Test
    void whatIsHeldStays() {
        final Past past = walk(50, Map.of());
        final Rewind r = new Rewind(past);
        for (int i = 50; i < 800; i++) {
            past.tick(5000 + i);
            past.keep(Map.of(HOUND, in("x", i, null)), Map.of());
        }
        past.clear();
        assertEquals(50, r.frames().size());
        assertEquals(0, r.ago());
        assertEquals(LESHY, r.last());
        assertTrue(r.knows(LESHY));
        assertFalse(r.knows(HOUND));
    }

    @Test
    void oneGoesFromChangeToChange() {
        // hunts, enters the same state anew, and is told of again without a change
        final Shot hunts = in("hunt", 20, "it saw someone");
        final Past past = walk(80, Map.of(20, hunts, 30, in("hunt", 30, "it lost them"), 40, in("hunt", 30, "it lost them")));
        Shot s = in("hunt", 30, "it lost them");
        for (int i = 80; i < 90; i++) {
            past.tick(5000 + i);
            past.keep(Map.of(HOUND, s), Map.of());
        }
        final Rewind r = new Rewind(past);
        assertEquals(List.of(20, 30, 80), r.changes(LESHY)); // the last: it is gone
        assertEquals(List.of(), r.changes(HOUND)); // that it began to be seen is none
        r.change(-1, LESHY);
        assertEquals(80, r.at());
        r.change(-1, LESHY);
        r.change(-1, LESHY);
        assertEquals(20, r.at());
        assertSame(hunts, r.frame().shots().get(LESHY));
        r.change(-1, LESHY);
        assertEquals(0, r.at()); // none before it
        r.step(25);
        r.change(1, LESHY);
        assertEquals(30, r.at());
        r.change(1, HOUND);
        assertEquals(89, r.at());
    }

    /** A press is one tick; held it waits, goes as the game goes, and then faster. */
    @Test
    void aKeyHeldDownGoesOn() {
        final Strokes s = new Strokes();
        s.press();
        int gone = s.along(true);
        assertEquals(1, gone);
        for (int held = 2; held <= 20; held++) gone += s.along(true);
        assertEquals(14, gone);
        for (int held = 21; held <= 160; held++) gone += s.along(true);
        assertTrue(gone > Past.TICKS, "all of it in eight seconds: " + gone);
        assertEquals(0, s.along(false));
    }

    /** Pressed again before a tick saw it let go, or twice within one: each counts, and none of it is holding. */
    @Test
    void everyPressCounts() {
        final Strokes s = new Strokes();
        for (int i = 0; i < 30; i++) {
            s.press();
            assertEquals(1, s.along(true), "press " + i);
        }
        s.press();
        s.press();
        assertEquals(2, s.along(false));
        assertEquals(0, s.along(false));
    }

    /** One that stops the view or goes to a change does so once, however long it is held. */
    @Test
    void holdingIsOnePress() {
        final Strokes s = new Strokes();
        s.press();
        assertEquals(1, s.presses());
        for (int i = 0; i < 60; i++) assertEquals(0, s.presses());
    }

    /** The game still takes it for held, since the release never came to it: it goes nowhere until it is pressed anew. */
    @Test
    void aKeyThatSticksDoesNothing() {
        final Strokes s = new Strokes();
        s.press();
        for (int i = 0; i < 20; i++) s.along(true);
        s.clear();
        for (int i = 0; i < 60; i++) assertEquals(0, s.along(true), "tick " + i);
        s.press();
        assertEquals(1, s.along(true));
    }

    /**
     * As it would come over at the worst: sixteen that search without an end, each look a longer list of places. It keeps to
     * its cap, with fewer ticks; and its count is never less than what is really there, sharing left out.
     */
    @Test
    void itTakesNoMoreThanItMay() throws IOException {
        final int most = 1 << 20;
        final Past past = new Past(most);
        final Map<Integer, Shot> there = new HashMap<>();
        int counted = 0;
        for (int i = 0; i < 700; i++) {
            for (int c = i % 4; c < 16; c += 4) {
                final int look = i / 4;
                final Shot was = there.getOrDefault(c, Shot.NONE);
                final int[] places = new int[Math.min(4096, 512 * (look % 9 + 1))];
                final Shot is = was.with(Shot.Part.SEARCH, new Shot.Search(look / 9, new Shot.Places(c, 0, 0, true, 1, places), i, i, i, "looking", false));
                there.put(c, was.then(is.since(was)));
            }
            past.tick(i);
            past.keep(there, Map.of());
            assertTrue(past.bytes() <= most, i + ": " + past.bytes());
            counted = Math.max(counted, past.bytes());
        }
        assertTrue(counted > most * 0.9, "it never came near its cap: " + counted);
        assertTrue(past.size() > 5 && past.size() < Past.TICKS, "" + past.size());
        final java.util.Set<Object> arrays = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        long real = 0;
        for (final Past.Frame f : past.frames()) for (final Shot s : f.shots().values()) if (s.search() != null && arrays.add(s.search().at().at())) real += 4L * s.search().at().at().length;
        assertTrue(real <= past.bytes() && real > past.bytes() * 0.8, "its places take " + real + ", and it counts " + past.bytes());
    }

    /** What the view says while they look back is in the language file. */
    @Test
    void itHasItsWords() throws IOException {
        try (InputStream in = PastTest.class.getResourceAsStream("/assets/instinct/lang/en_us.json")) {
            final Map<?, ?> lang = (Map<?, ?>) Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            for (final String w : List.of("ago", "change", "unchanged", "before_changes", "is_gone", "ended", "state", "ticks", "ticks.one", "keys", "keeps", "keeps_nothing", "drew", "drew_nothing", "no_past", "left")) assertTrue(lang.containsKey("instinct.show." + w), w);
            for (final String w : List.of("pin", "stop", "back", "on", "earlier", "later")) assertTrue(lang.containsKey("key.instinct.show." + w), w);
        }
    }
}
