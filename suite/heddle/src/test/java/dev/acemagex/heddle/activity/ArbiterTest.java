package dev.acemagex.heddle.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.ActivityAnchor;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.heddle.api.Keep;
import dev.acemagex.heddle.api.WhenOutranked;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/**
 * The arbiter's rules with no game (suite/heddle/docs/activities.md): conflicts by claim and priority, pause and resume
 * in order, one at a time, end times (paused ones too), idle and distance time-outs (paused ones skipped), ends by a
 * rule, restoring from saved entries; the saved form; the player's clock over a fake game time.
 */
class ArbiterTest {

    private static final ActivityListener QUIET = new ActivityListener() { };

    private static ActivitySet.Kind kind(final String name, final ActivityRules rules) {
        return new ActivitySet.Kind(ResourceLocation.fromNamespaceAndPath("test", name), rules, QUIET);
    }

    private static final ActivitySet.Kind BURST = kind("burst", ActivityRules.builder().build());
    private static final ActivitySet.Kind STRIKE = kind("strike", ActivityRules.builder().claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(10).oneAtATime().build());
    private static final ActivitySet.Kind STRIKE_TOO = kind("strike_too", ActivityRules.builder().claims(Set.of(Claims.BEAT)).priority(10).build());
    private static final ActivitySet.Kind SESSION = kind("session", ActivityRules.builder().claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(20)
            .whenOutranked(WhenOutranked.END).idleTicks(200).maxDistance(8).build());
    private static final ActivitySet.Kind GRABBY = kind("grabby", ActivityRules.builder().claims(Set.of(Claims.BEAT)).priority(30)
            .whenOutranked(WhenOutranked.END).build());
    private static final ActivitySet.Kind ENDS_ON_OUTRANK = kind("ends", ActivityRules.builder().claims(Set.of(Claims.ATTACK)).priority(5)
            .whenOutranked(WhenOutranked.END).build());
    private static final ActivityAnchor ANCHOR = new ActivityAnchor(ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), BlockPos.ZERO);

    private static ActivitySet.Begin begin(final ActivitySet set, final ActivitySet.Kind k, final String key, final long now) {
        return set.begin(k, key, Optional.empty(), OptionalLong.empty(), now);
    }

    @Test
    void claimsNothingRunsBesideAnything() {
        final ActivitySet set = new ActivitySet();
        assertEquals(ActivitySet.Status.STARTED, begin(set, BURST, "a", 0).status());
        assertEquals(ActivitySet.Status.STARTED, begin(set, BURST, "b", 0).status());
        assertEquals(ActivitySet.Status.STARTED, begin(set, STRIKE, "s", 0).status());
        assertEquals(ActivitySet.Status.ALREADY_RUNNING, begin(set, BURST, "a", 1).status());
        assertEquals(3, set.live().size());
    }

    @Test
    void equalPriorityIsRefusedAndOneAtATimeHolds() {
        final ActivitySet set = new ActivitySet();
        begin(set, STRIKE, "s", 0);
        final ActivitySet.Begin same = begin(set, STRIKE_TOO, "t", 0);
        assertEquals(ActivitySet.Status.REFUSED_CLAIMED, same.status());
        assertEquals("s", same.blocking().key);
        assertEquals(ActivitySet.Status.REFUSED_ONE_AT_A_TIME, begin(set, STRIKE, "other", 0).status());
    }

    @Test
    void higherPausesOrEndsAndResumesInOrder() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live low = begin(set, ENDS_ON_OUTRANK, "low", 0).activity();
        final ActivitySet.Live strike = begin(set, STRIKE, "s", 0).activity();       // ends "low" (it ends when outranked)
        assertFalse(low.running());
        final ActivitySet.Begin s = begin(set, SESSION, "vein", 0);
        assertEquals(ActivitySet.Status.STARTED, s.status());
        assertTrue(strike.paused());
        assertEquals(ActivitySet.Type.PAUSED, s.events().get(0).type());
        assertSame(s.activity(), s.events().get(0).by());
        final List<ActivitySet.Event> ended = set.end(s.activity(), EndReason.OWNER, 0);
        assertEquals(List.of(ActivitySet.Type.ENDED, ActivitySet.Type.RESUMED), ended.stream().map(ActivitySet.Event::type).toList());
        assertFalse(strike.paused());
    }

    @Test
    void aStillConflictingActivityKeepsAPausedOneWaiting() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live strike = begin(set, STRIKE, "s", 0).activity();
        final ActivitySet.Live session = begin(set, SESSION, "vein", 0).activity();
        final ActivitySet.Live grabby = begin(set, GRABBY, "g", 0).activity();       // ends the session (it ends when outranked)
        assertFalse(session.running());
        assertTrue(strike.paused(), "the grabby one still claims the beat");
        set.end(grabby, EndReason.OWNER, 0);
        assertFalse(strike.paused());
    }

    @Test
    void endTimesComeEvenWhilePaused() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live strike = set.begin(STRIKE, "s", Optional.empty(), OptionalLong.of(100), 0).activity();
        begin(set, SESSION, "vein", 0);
        assertTrue(strike.paused());
        assertTrue(set.tick(99, false, true, a -> 0).isEmpty());
        final List<ActivitySet.Event> e = set.tick(100, false, true, a -> 0);
        assertEquals(EndReason.EXPIRED, e.get(0).reason());
        assertFalse(strike.running());
    }

    @Test
    void timeOutsSkipPausedOnesAndCountTouches() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live session = set.begin(SESSION, "vein", Optional.of(ANCHOR), OptionalLong.empty(), 0).activity();
        assertTrue(set.tick(150, true, true, a -> 3).isEmpty());
        session.touch(150);
        assertTrue(set.tick(300, true, true, a -> 3).isEmpty(), "touched at 150: idle until 350");
        assertEquals(EndReason.TOO_FAR, set.tick(301, true, true, a -> 9).get(0).reason());
        final ActivitySet set2 = new ActivitySet();
        set2.begin(SESSION, "v", Optional.of(ANCHOR), OptionalLong.empty(), 0);
        assertEquals(EndReason.TOO_FAR, set2.tick(1, true, true, a -> Double.NaN).get(0).reason(), "another dimension");
        final ActivitySet set3 = new ActivitySet();
        set3.begin(SESSION, "v", Optional.empty(), OptionalLong.empty(), 0);
        assertEquals(EndReason.IDLE, set3.tick(200, true, true, a -> 0).get(0).reason());
        assertTrue(new ActivitySet().tick(10_000, false, true, a -> 0).isEmpty());
    }

    @Test
    void endWhereEndsExactlyItsKinds() {
        final ActivitySet.Kind keeps = kind("keeps", ActivityRules.builder().onDeath(Keep.KEEP).build());
        final ActivitySet set = new ActivitySet();
        begin(set, BURST, "a", 0);
        begin(set, keeps, "k", 0);
        final List<ActivitySet.Event> e = set.endWhere(a -> a.kind.rules().onDeath() == Keep.END, EndReason.DEATH, 0);
        assertEquals(1, e.size());
        assertEquals("a", e.get(0).activity().key);
        assertEquals(List.of("k"), set.live().stream().map(a -> a.key).toList());
    }

    @Test
    void savedEntriesRoundTripAndRestore() {
        final ActivitySet set = new ActivitySet();
        set.begin(STRIKE, "s", Optional.empty(), OptionalLong.of(500), 7);
        final ActivitySet.Live session = set.begin(SESSION, "vein", Optional.of(ANCHOR), OptionalLong.empty(), 9).activity();
        final CompoundTag timed = new CompoundTag();
        timed.putDouble("period", 8);
        session.setTimed(Optional.of(timed));
        final ActivityEntry.Entries saved = set.entries();
        final Tag tag = ActivityEntry.Entries.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        final ActivityEntry.Entries back = ActivityEntry.Entries.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(saved, back);
        final Map<ResourceLocation, ActivitySet.Kind> known = Map.of(SESSION.id(), SESSION);        // the strike's kind is gone
        final java.util.List<ActivityEntry> gone = new java.util.ArrayList<>();
        final ActivitySet restored = ActivitySet.restore(back.entries(), known::get, 50, gone::add);
        assertEquals(1, gone.size());
        assertEquals(STRIKE.id(), gone.get(0).kind());
        assertEquals(1, restored.live().size());
        final ActivitySet.Live r = restored.live().get(0);
        assertEquals(9, r.begun);
        assertEquals(8.0, r.timed().orElseThrow().getDouble("period"), 1e-9);
        assertTrue(restored.tick(249, true, true, a -> 0).isEmpty(), "restored counts as touched at login (50)");
    }

    private static final ResourceLocation P = ResourceLocation.fromNamespaceAndPath("test", "p");
    private static final ResourceLocation Q = ResourceLocation.fromNamespaceAndPath("test", "q");

    private static ActivitySet.Kind on(final String name, final int priority, final ResourceLocation... claims) {
        return kind(name, ActivityRules.builder().priority(priority).claims(Set.of(claims)).build());
    }

    @Test
    void theHigherPausedOneResumesFirst() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live a = begin(set, on("a", 10, P), "a", 0).activity();
        final ActivitySet.Live b = begin(set, on("b", 15, P), "b", 0).activity();   // pauses a
        final ActivitySet.Live c = begin(set, on("c", 20, P), "c", 0).activity();   // pauses b; a stays paused
        assertTrue(a.paused());
        assertTrue(b.paused());
        set.end(c, EndReason.OWNER, 0);
        assertFalse(b.paused(), "the 15 resumes");
        assertTrue(a.paused(), "the 10 waits behind it");
        set.end(b, EndReason.OWNER, 0);
        assertFalse(a.paused());
    }

    @Test
    void aPausedHigherOneHoldsItsClaims() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live a = begin(set, on("a", 10, P, Q), "a", 0).activity();
        final ActivitySet.Live b = begin(set, on("b", 20, P), "b", 0).activity();   // pauses a
        assertTrue(a.paused());
        assertEquals(ActivitySet.Status.REFUSED_CLAIMED, begin(set, on("c", 5, Q), "c", 0).status(), "a lower newcomer cannot slip in ahead of a");
        set.end(b, EndReason.OWNER, 0);
        assertFalse(a.paused());
    }

    @Test
    void aLowerOneDoesNotResumeIntoAPausedHigherOnesClaim() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live l = begin(set, on("l", 10, Q), "l", 0).activity();
        final ActivitySet.Live h = begin(set, on("h", 20, P, Q), "h", 0).activity();   // pauses l
        final ActivitySet.Live x = begin(set, on("x", 30, P), "x", 0).activity();      // pauses h; l must stay paused
        assertTrue(h.paused());
        assertTrue(l.paused(), "h, paused but higher, still holds Q");
        set.end(x, EndReason.OWNER, 0);
        assertFalse(h.paused(), "the 20 resumes");
        assertTrue(l.paused(), "the 10 waits behind it");
    }

    @Test
    void timeSpentPausedDoesNotCountAsIdle() {
        final ActivitySet.Kind idles = kind("idles", ActivityRules.builder().claims(Set.of(P)).priority(10).idleTicks(100).build());
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live a = begin(set, idles, "a", 0).activity();
        final ActivitySet.Live hi = begin(set, on("hi", 20, P), "hi", 10).activity();   // pauses a at 10
        set.end(hi, EndReason.OWNER, 500);                                                // resumes a at 500
        assertFalse(a.paused());
        assertTrue(set.tick(550, true, true, x -> 0).isEmpty(), "idle counts from the resume");
        assertEquals(EndReason.IDLE, set.tick(600, true, true, x -> 0).get(0).reason());
    }

    @Test
    void aRestoredSetSettlesWhenItsPauserIsGone() {
        final ActivitySet.Kind low = on("low", 10, P);
        final ActivitySet.Kind high = on("high", 20, P);
        final ActivitySet set = new ActivitySet();
        begin(set, low, "l", 0);
        begin(set, high, "h", 0);
        final ActivityEntry.Entries saved = set.entries();
        final ActivitySet restored = ActivitySet.restore(saved.entries(), id -> id.equals(low.id()) ? low : null, 40, gone -> { });
        assertTrue(restored.live().get(0).paused(), "restored as saved");
        final List<ActivitySet.Event> e = restored.settle(40);
        assertEquals(ActivitySet.Type.RESUMED, e.get(0).type());
        assertFalse(restored.live().get(0).paused());
    }

    @Test
    void survivalOnlyKindsEndOutsideSurvivalAtTheCheck() {
        final ActivitySet.Kind sv = kind("sv", ActivityRules.builder().survivalOnly().build());
        final ActivitySet set = new ActivitySet();
        begin(set, sv, "s", 0);
        begin(set, BURST, "b", 0);
        assertTrue(set.tick(20, false, false, x -> 0).isEmpty(), "only at the once-a-second check");
        final List<ActivitySet.Event> e = set.tick(20, true, false, x -> 0);
        assertEquals(1, e.size());
        assertEquals(EndReason.GAME_MODE, e.get(0).reason());
        assertEquals("b", set.live().get(0).key);
    }

    @Test
    void droppingASetEndsItsHandlesQuietly() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live a = begin(set, BURST, "a", 0).activity();
        set.drop();
        assertFalse(a.running());
        assertTrue(set.live().isEmpty());
    }

    @Test
    void theRulesBuilderChecksItsNumbers() {
        assertThrows(IllegalArgumentException.class, () -> ActivityRules.builder().idleTicks(0));
        assertThrows(IllegalArgumentException.class, () -> ActivityRules.builder().maxDistance(-1));
        final ActivityRules d = ActivityRules.builder().build();
        assertEquals(Keep.END, d.onDeath());
        assertEquals(Keep.KEEP, d.onReload());
        assertEquals(WhenOutranked.PAUSE, d.whenOutranked());
        assertTrue(d.claims().isEmpty());
    }

    @Test
    void theClockStandsStillWhileAway() {
        final long[] game = {1_000};
        final PlayerClock.State s = PlayerClock.State.reading(() -> game[0], 0);
        game[0] = 1_600;
        assertEquals(600, s.now());
        final CompoundTag saved = PlayerClock.write(s);          // saved at logout (or an autosave)
        game[0] = 50_000;                                         // the player is away
        final PlayerClock.State back = PlayerClock.read(() -> game[0], saved);
        assertEquals(600, back.now());
        game[0] = 50_020;
        assertEquals(620, back.now());
        assertEquals(0, PlayerClock.read(() -> game[0], new CompoundTag()).now(), "an unreadable clock starts at 0");
        final CompoundTag future = saved.copy();
        future.putInt("format", 9);
        assertEquals(0, PlayerClock.read(() -> game[0], future).now());
    }

    @Test
    void afterACrashTheClockResumesFromTheLastSave() {
        final long[] game = {0};
        final PlayerClock.State s = PlayerClock.State.reading(() -> game[0], 100);
        game[0] = 400;
        final CompoundTag autosave = PlayerClock.write(s);       // an autosave while playing: 500
        game[0] = 900;                                            // the crash: nothing written after the autosave
        final PlayerClock.State back = PlayerClock.read(() -> game[0], autosave);
        assertEquals(500, back.now());
    }

    @SuppressWarnings("unused")
    private static ResourceKey<Level> overworld() {
        return ANCHOR.dimension();
    }

    /** 0.21.0: an activity begun with its own idle time and distance ends by them, not by its kind's, also after a save. */
    @Test
    void anActivitysOwnLimitsStandInForItsKinds() {
        final ActivitySet set = new ActivitySet();
        set.begin(SESSION, "tree", Optional.of(ANCHOR), OptionalLong.empty(), OptionalInt.of(1000), OptionalDouble.of(20), 0);
        assertTrue(set.tick(999, true, true, a -> 19).isEmpty(), "past the kind's 200 ticks and 8 blocks, within its own");
        assertEquals(EndReason.IDLE, set.tick(1000, true, true, a -> 0).get(0).reason());

        final ActivitySet kept = new ActivitySet();
        kept.begin(SESSION, "tree", Optional.of(ANCHOR), OptionalLong.empty(), OptionalInt.of(1000), OptionalDouble.of(20), 0);
        final Tag saved = ActivityEntry.Entries.CODEC.encodeStart(NbtOps.INSTANCE, kept.entries()).getOrThrow();
        final ActivitySet back = ActivitySet.restore(ActivityEntry.Entries.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().entries(), id -> SESSION, 0, gone -> { });
        assertTrue(back.tick(999, true, true, a -> 19).isEmpty());
        assertEquals(EndReason.TOO_FAR, back.tick(999, true, true, a -> 21).get(0).reason());
        assertThrows(IllegalArgumentException.class, () -> BeginRequest.of(SESSION.id(), "x").idleTicks(0));
        assertThrows(IllegalArgumentException.class, () -> BeginRequest.of(SESSION.id(), "x").maxDistance(Double.NaN));
    }

    /** 0.21.0: the owner's own word for an end travels with that end only. */
    @Test
    void anOwnersNoteTravelsWithItsEnd() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live strike = begin(set, STRIKE, "s", 0).activity();
        final ActivitySet.Live session = begin(set, SESSION, "x", 0).activity();
        final List<ActivitySet.Event> events = set.end(session, EndReason.OWNER, "command", 1);
        assertEquals("command", events.get(0).note());
        assertEquals(ActivitySet.Type.RESUMED, events.get(1).type());
        assertNull(events.get(1).note());
        assertNull(set.end(strike, EndReason.OWNER, 2).get(0).note());
    }

    /** The change counter the login path compares (ActivitiesImpl.onLogin's stamps): every pause, resume and end counts. */
    @Test
    void everyPauseResumeAndEndCountsAChange() {
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live strike = begin(set, STRIKE, "s", 0).activity();
        final long begun = strike.changes();
        final ActivitySet.Live session = begin(set, SESSION, "x", 1).activity();
        assertTrue(strike.paused());
        assertEquals(begun + 1, strike.changes(), "paused");
        set.end(session, EndReason.OWNER, 2);
        assertFalse(strike.paused());
        assertEquals(begun + 2, strike.changes(), "resumed");
        set.end(strike, EndReason.OWNER, 3);
        assertEquals(begun + 3, strike.changes(), "ended");
        assertEquals(begun + 3, strike.changes(), "reading it changes nothing");
    }

    /**
     * An owner told of a change may begin or end an activity itself, and is told of that at once; what is left of the first
     * list may then be out of date, and is not told (ActivitiesImpl.tell asks this of every event).
     */
    @Test
    void aChangeOvertakenWhileTellingIsNotTold() {
        final ActivitySet.Kind low = on("low", 10, P);
        final ActivitySet.Kind high = on("high", 20, P);
        final ActivitySet set = new ActivitySet();
        final ActivitySet.Live waiting = begin(set, low, "w", 0).activity();
        final ActivitySet.Live first = begin(set, high, "one", 0).activity();                      // pauses it
        final List<ActivitySet.Event> events = set.end(first, EndReason.OWNER, 1);                  // ended, then resumed
        assertTrue(events.stream().allMatch(ActivitySet.Event::stands), "nothing has changed since");
        final ActivitySet.Begin again = begin(set, high, "two", 1);                                 // its owner, told of the end, begins the next
        assertTrue(waiting.paused());
        assertTrue(events.get(0).stands(), "an end stands");
        assertFalse(events.get(1).stands(), "the resume does not: it is paused again");
        assertTrue(again.events().get(0).stands(), "the pause does");
        // and a pause overtaken by a resume
        set.end(again.activity(), EndReason.OWNER, 2);
        assertFalse(again.events().get(0).stands());
    }
}
