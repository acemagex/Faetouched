package dev.acemagex.snag.judge;

import static dev.acemagex.snag.judge.Stacks.MS;
import static dev.acemagex.snag.judge.Stacks.frame;
import static dev.acemagex.snag.judge.Stacks.hitch;
import static dev.acemagex.snag.judge.Stacks.looks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Span;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JudgeTest {

    private static final Thread.State RUNS = Thread.State.RUNNABLE;
    private final Judge judge = new Judge(Stacks.NAMES, Known.read());
    private final Words words = new Words(Stacks.NAMES, ZoneOffset.UTC);

    private String said(final Hitch hitch) {
        final Diary diary = new Diary();
        diary.add(75_600_000L, hitch, judge.judge(hitch));
        return words.line(diary.entries().getFirst());
    }

    @Test
    void flywheelsLock() {
        final Look.Holder helper = new Look.Holder("Flywheel Task Executor #3", RUNS, Stacks.FLYWHEEL_HELPER);
        final Hitch hitch = frame(300, looks(40, Thread.State.BLOCKED, Stacks.FLYWHEEL_LOCK, helper));
        assertEquals(new Verdict(Why.LOCK, "flywheel", "waking its helper threads, which prepare models, and one of them held the door shut", "drawing the world", "Flywheel Task Executor #3", 40, 40, List.of()), judge.judge(hitch));
        assertEquals("At 21:00:00 the game stood still for 0.3 seconds: Flywheel (part of Create) was waking its helper threads, which prepare models, and one of them held the door shut.", said(hitch));
    }

    @Test
    void theGamesOwnDrawingIsNotBlamedOnWhoeverCallsIt() {
        final Verdict v = judge.judge(frame(200, looks(30, RUNS, Stacks.WORLD_DRAWN, null)));
        assertNull(v.mod());
        assertEquals("drawing the world", v.place());
        assertEquals("At 21:00:00 the game stood still for 0.2 seconds: Minecraft itself was drawing the world.", said(frame(200, looks(30, RUNS, Stacks.WORLD_DRAWN, null))));
    }

    @Test
    void creaturesAreNotBlamedOnTheModThatGuardsTheirTicks() {
        assertNull(judge.judge(hitch(Beat.Kind.WORLD, 300, 300, looks(30, RUNS, Stacks.CREATURES_MOVED, null), List.of(), List.of(), Around.NOTHING)).mod());
    }

    @Test
    void aWaitForLandBelongsToWhoAskedForIt() {
        final Hitch hitch = hitch(Beat.Kind.WORLD, 2300, 10, looks(80, Thread.State.WAITING, Stacks.SCRIPT_WAITS_FOR_LAND, null), List.of(), List.of(), new Around(false, null, false, 60, 0, 0.4));
        final Verdict v = judge.judge(hitch);
        assertEquals("kubejs", v.mod());
        assertEquals(Why.WAITING, v.why());
        assertEquals("At 21:00:00 the world stood still behind the picture for 2.3 seconds: KubeJS was waiting for a piece of land that was not ready yet, while new land was being made.", said(hitch));
    }

    @Test
    void theMapsFiles() {
        final Verdict v = judge.judge(frame(120, looks(15, RUNS, Stacks.MAP_SAVED, null)));
        assertEquals(Why.DISK, v.why());
        assertEquals("journeymap", v.mod());
        assertEquals("saving pieces of the map to disk", v.doing());
    }

    @Test
    void javasMemoryComesBeforeWhateverWasOnTheStack() {
        final Verdict v = judge.judge(hitch(Beat.Kind.PICTURE, 200, 20, looks(8, RUNS, Stacks.MAP_SAVED, null), List.of(new Span(20 * MS, 180 * MS, "G1 Evacuation Pause")), List.of(new Span(20 * MS, 180 * MS, "standstill")), Around.NOTHING));
        assertEquals(Why.MEMORY, v.why());
        assertNull(v.mod());
    }

    @Test
    void aStandstillWithoutJavasMemoryStaysUnknown() {
        assertEquals(Why.STANDSTILL, judge.judge(hitch(Beat.Kind.PICTURE, 200, 20, looks(4, RUNS, Stacks.MAP_SAVED, null), List.of(), List.of(new Span(20 * MS, 180 * MS, "standstill")), Around.NOTHING)).why());
    }

    @Test
    void anUnrelatedShortPauseIsNotTheCause() {
        assertEquals("journeymap", judge.judge(hitch(Beat.Kind.PICTURE, 200, 200, looks(30, RUNS, Stacks.MAP_SAVED, null), List.of(new Span(20 * MS, 40 * MS, "G1 Evacuation Pause")), List.of(), Around.NOTHING)).mod());
    }

    @Test
    void whoDoesNotGetAProcessorIsNotBlamed() {
        final Hitch hitch = hitch(Beat.Kind.PICTURE, 300, 30, looks(40, RUNS, Stacks.WORLD_DRAWN, null), List.of(), List.of(), new Around(false, null, false, 0, 0, 0.99));
        assertEquals(Why.STARVED, judge.judge(hitch).why());
        assertEquals("At 21:00:00 the game stood still for 0.3 seconds: the game wanted to go on and got no free processor: the whole computer was busy.", said(hitch));
    }

    @Test
    void waitsOnPurposeAndForTheCard() {
        assertEquals(Why.ON_PURPOSE, judge.judge(frame(100, looks(15, RUNS, Stacks.FRAME_LIMIT, null))).why());
        assertEquals(Why.CARD, judge.judge(frame(100, looks(15, RUNS, Stacks.CARD, null))).why());
    }

    @Test
    void twoLooksAreTooFewForAName() {
        final Verdict v = judge.judge(frame(60, looks(2, RUNS, Stacks.MAP_SAVED, null)));
        assertEquals(Why.UNKNOWN, v.why());
        assertEquals("At 21:00:00 the game stood still for 0.06 seconds: the cause is unknown; it was too short to look often enough.", said(frame(60, looks(2, RUNS, Stacks.MAP_SAVED, null))));
    }

    @Test
    void looksThatDisagreeNameNobody() {
        final List<Look> mixed = new ArrayList<>(looks(10, RUNS, Stacks.MAP_SAVED, null));
        mixed.addAll(looks(10, RUNS, Stacks.WORLD_DRAWN, null));
        final Verdict v = judge.judge(frame(200, mixed));
        assertEquals(Why.UNKNOWN, v.why());
        assertNull(v.mod());
        assertEquals(50, v.seen().getFirst().percent());
    }

    @Test
    void looksAtTheEndAloneNameNobody() {
        // 300 ms, and all looks in the last 40 of them: what happened before is not known
        final List<Look> late = new ArrayList<>();
        for (int i = 0; i < 8; i++) late.add(new Look((260 + 5 * i) * MS, RUNS, Stacks.MAP_SAVED, null));
        final Hitch hitch = new Hitch(new Beat.Late(Beat.Kind.PICTURE, 0, 300 * MS, 10 * MS, 300 * MS, Around.NOTHING), late, List.of(), List.of());
        assertEquals(Why.UNKNOWN, judge.judge(hitch).why());
    }

    @Test
    void theSameCauseSoonAgainIsOneEntry() {
        final Diary diary = new Diary();
        final Hitch hitch = frame(120, looks(15, RUNS, Stacks.MAP_SAVED, null));
        final Hitch longer = frame(310, looks(30, RUNS, Stacks.MAP_SAVED, null));
        diary.add(75_600_000L, hitch, judge.judge(hitch));
        diary.add(75_604_000L, longer, judge.judge(longer));
        diary.add(75_700_000L, hitch, judge.judge(hitch));
        assertEquals(2, diary.entries().size());
        assertEquals(3, diary.hitches(Beat.Kind.PICTURE));
        assertEquals("Between 21:00:00 and 21:00:04 the game stood still 2 times, 0.1 to 0.3 seconds each: JourneyMap was saving pieces of the map to disk.", words.line(diary.entries().getFirst()));
    }

    @Test
    void aPauseOfEverythingIsOneHitchNotTwo() {
        final Diary diary = new Diary();
        for (final Beat.Kind kind : Beat.Kind.values()) {
            final Hitch hitch = hitch(kind, 200, 20, List.of(), List.of(new Span(10 * MS, 190 * MS, "G1 Compaction Pause")), List.of(), Around.NOTHING);
            diary.add(75_600_000L, hitch, judge.judge(hitch));
        }
        assertEquals(1, diary.entries().size());
        assertEquals("At 21:00:00 the game stood still for 0.2 seconds: Java stopped everything to clear its memory.", words.line(diary.entries().getFirst()));
    }

    @Test
    void loadingScreensAreOnlyCounted() {
        final Diary diary = new Diary();
        final Hitch hitch = hitch(Beat.Kind.PICTURE, 900, 900, looks(60, RUNS, Stacks.MAP_SAVED, null), List.of(), List.of(), new Around(true, null, false, 0, 0, -1));
        diary.add(0, hitch, judge.judge(hitch));
        assertEquals(0, diary.entries().size());
        assertEquals(1, diary.whileLoading());
    }
}
