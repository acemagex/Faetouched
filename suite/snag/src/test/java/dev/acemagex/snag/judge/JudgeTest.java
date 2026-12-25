package dev.acemagex.snag.judge;

import static dev.acemagex.snag.judge.Stacks.MS;
import static dev.acemagex.snag.judge.Stacks.frame;
import static dev.acemagex.snag.judge.Stacks.hitch;
import static dev.acemagex.snag.judge.Stacks.looks;
import static dev.acemagex.snag.judge.Stacks.stopped;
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
        assertEquals(new Verdict(Why.LOCK, "flywheel", "waking its helper threads, which prepare models, and one of them held the door shut", "drawing the world", "Flywheel Task Executor #3", "flywheel", 100, 40, List.of()), judge.judge(hitch));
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

    /** What it looked like over new land on a full computer: 12 stops that spark's profiler asked for, each waiting for a thread without a processor. */
    @Test
    void stopsThatAProfilerAsksForAreItsOwn() {
        final Hitch hitch = stopped(frame(200, looks(6, RUNS, Stacks.MAP_SAVED, null)), 120, 12, "spark");
        assertEquals(Why.STANDSTILL, judge.judge(hitch).why());
        assertEquals("At 21:00:00 the game stood still for 0.2 seconds: spark had all parts of the game stopped to look at one of them, and they waited until the last had come to a halt.", said(hitch));
        assertNull(judge.judge(stopped(frame(200, looks(6, RUNS, Stacks.MAP_SAVED, null)), 120, 12, null)).mod());
    }

    @Test
    void fewStopsLeaveTheRealCause() {
        assertEquals("journeymap", judge.judge(stopped(frame(200, looks(20, RUNS, Stacks.MAP_SAVED, null)), 40, 12, "spark")).mod());
    }

    /** Java's report says 30 ms for the clearing. The other 80 it waited for a thread to halt, and nobody else had asked for a stop. */
    @Test
    void theWaitBeforeAClearingBelongsToIt() {
        final Hitch hitch = hitch(Beat.Kind.PICTURE, 200, 20, looks(4, RUNS, Stacks.MAP_SAVED, null), List.of(new Span(100 * MS, 130 * MS, "G1 Evacuation Pause")), List.of(), Around.NOTHING);
        assertEquals(Why.MEMORY, judge.judge(stopped(hitch, 110, 1, "spark")).why());
        assertEquals("spark", judge.judge(stopped(hitch, 110, 9, "spark")).mod());
    }

    /** The drawing thread was inside the driver all the time, where a stop doesn't reach it. A long one at the end keeps it from coming back. */
    @Test
    void whileTheCardWorksOnlyALongStopMatters() {
        final List<Span> many = new ArrayList<>();
        for (int i = 0; i < 12; i++) many.add(new Span((30 + 14 * i) * MS, (40 + 14 * i) * MS, "stop"));
        assertEquals(Why.CARD, judge.judge(stopped(hitch(Beat.Kind.PICTURE, 200, 20, looks(30, RUNS, Stacks.CARD, null), List.of(), many, Around.NOTHING), 120, 12, "spark")).why());
        assertEquals(Why.STANDSTILL, judge.judge(stopped(hitch(Beat.Kind.PICTURE, 200, 20, looks(4, RUNS, Stacks.CARD, null), List.of(), List.of(new Span(75 * MS, 195 * MS, "stop")), Around.NOTHING), 120, 1, null)).why());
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

    /** Seen in the full game: the computer was full for 0.4 seconds only, and the figure from the second before said that it had room. */
    @Test
    void theFigureFromTheSecondBeforeIsNotSaidOfTheHitch() {
        final Hitch hitch = hitch(Beat.Kind.PICTURE, 300, 30, looks(40, RUNS, Stacks.WORLD_DRAWN, null), List.of(), List.of(), new Around(false, null, false, 0, 0, 0.2));
        assertEquals("At 21:00:00 the game stood still for 0.3 seconds: the game wanted to go on and Windows held it up, though processors were still free the second before; why is unknown.", said(hitch));
        final Hitch crowded = new Hitch(hitch.late().crowded(List.of(new Span(50 * MS, 250 * MS, "not woken"))), hitch.looks(), List.of(), List.of(), null);
        assertEquals("At 21:00:00 the game stood still for 0.3 seconds: the game wanted to go on and got no free processor: the whole computer was busy.", said(crowded));
    }

    /** Planted in the full game: 64 threads of the highest rank for 0.4 seconds. The watcher has that rank too and got to look once. */
    @Test
    void whenNotEvenTheWatcherGetsATurnNoProcessorWasFree() {
        final Around full = new Around(false, null, false, 0, 0, 0.99);
        assertEquals(Why.STARVED, judge.judge(hitch(Beat.Kind.PICTURE, 440, 110, looks(1, RUNS, Stacks.WORLD_DRAWN, null), List.of(), List.of(), full)).why());
        assertEquals(Why.STARVED, judge.judge(hitch(Beat.Kind.PICTURE, 440, 110, List.of(), List.of(), List.of(), full)).why());
        // it ran most of the time: a long calculation that can't be looked at
        assertEquals(Why.UNKNOWN, judge.judge(hitch(Beat.Kind.PICTURE, 440, 300, looks(1, RUNS, Stacks.WORLD_DRAWN, null), List.of(), List.of(), full)).why());
        // it waited for something, the lock's holder or the card, when it was seen
        assertEquals(Why.UNKNOWN, judge.judge(hitch(Beat.Kind.PICTURE, 440, 10, looks(1, Thread.State.BLOCKED, Stacks.FLYWHEEL_LOCK, null), List.of(), List.of(), full)).why());
        assertEquals(Why.UNKNOWN, judge.judge(hitch(Beat.Kind.PICTURE, 440, 10, looks(1, RUNS, Stacks.CARD, null), List.of(), List.of(), full)).why());
        // too short to say that the watcher was kept waiting
        assertEquals(Why.UNKNOWN, judge.judge(hitch(Beat.Kind.PICTURE, 120, 10, List.of(), List.of(), List.of(), full)).why());
        // all of it stops of the whole game, which keep the watcher waiting too
        assertEquals(Why.STANDSTILL, judge.judge(stopped(hitch(Beat.Kind.PICTURE, 440, 10, looks(1, RUNS, Stacks.WORLD_DRAWN, null), List.of(), List.of(), full), 400, 9, "spark")).why());
    }

    @Test
    void whoHoldsTheLockIsNamed() {
        final Look.Holder map = new Look.Holder("JM-Worker", RUNS, Stacks.MAP_SAVED);
        final Diary diary = new Diary();
        final Hitch hitch = frame(300, looks(40, Thread.State.BLOCKED, Stacks.WORLD_DRAWN, map));
        diary.add(75_600_000L, hitch, judge.judge(hitch));
        assertEquals("At 21:00:00 the game stood still for 0.3 seconds: Minecraft itself was drawing the world and waiting for something \"JM-Worker\" held, and JourneyMap was at work there.", words.line(diary.entries().getFirst()));
        assertEquals("JourneyMap", words.who(diary.entries().getFirst()));
    }

    @Test
    void aWaitThatJavaCallsRunningIsAWait() {
        // the thread hardly ran, but not because Windows held it up: it kept giving its turn away
        final StackTraceElement[] yields = Stacks.above(Stacks.SCRIPT_WAITS_FOR_LAND, 1, "java.base/java.lang.Thread.yield0!", "java.base/java.lang.Thread.yield");
        final Verdict v = judge.judge(hitch(Beat.Kind.WORLD, 900, 10, looks(80, RUNS, yields, null), List.of(), List.of(), Around.NOTHING));
        assertEquals(Why.WAITING, v.why());
        assertEquals("kubejs", v.mod());
        final Verdict clock = judge.judge(hitch(Beat.Kind.WORLD, 900, 10, looks(80, RUNS, Stacks.above(Stacks.SCRIPT_WAITS_FOR_LAND, 1, "minecraft/net.minecraft.Util.getNanos"), null), List.of(), List.of(), Around.NOTHING));
        assertEquals(Why.WAITING, clock.why());
        // the same in a mod's own loop
        final StackTraceElement[] loop = Stacks.stack("java.base/java.lang.Thread.yield", "gases/gases.Cloud.waitForOthers", "minecraft/net.minecraft.client.Minecraft.tick");
        assertEquals(Why.WAITING, judge.judge(hitch(Beat.Kind.PICTURE, 300, 10, looks(40, RUNS, loop, null), List.of(), List.of(), Around.NOTHING)).why());
    }

    @Test
    void whatRunsInsideAWaitForLandIsNotTheWait() {
        // while a script waits for land, the game runs other tasks; one of them is a mod's and takes all the time
        final StackTraceElement[] inside = Stacks.above(Stacks.SCRIPT_WAITS_FOR_LAND, 2, "java.base/java.util.HashMap.get", "gases/gases.Cloud.load", "minecraft/net.minecraft.util.thread.BlockableEventLoop.doRunTask",
                "minecraft/net.minecraft.server.level.ServerChunkCache$MainThreadExecutor.pollTask");
        final Verdict v = judge.judge(hitch(Beat.Kind.WORLD, 900, 900, looks(80, RUNS, inside, null), List.of(), List.of(), Around.NOTHING));
        assertEquals("gases", v.mod());
        assertEquals(Why.WORKING, v.why());
        // the game's own task there says nothing about who is slow: the script asked for the land
        final StackTraceElement[] own = Stacks.above(Stacks.SCRIPT_WAITS_FOR_LAND, 2, "minecraft/net.minecraft.world.level.chunk.LevelChunk.<init>", "minecraft/net.minecraft.util.thread.BlockableEventLoop.doRunTask",
                "minecraft/net.minecraft.server.level.ServerChunkCache$MainThreadExecutor.pollTask");
        assertEquals("kubejs", judge.judge(hitch(Beat.Kind.WORLD, 900, 900, looks(80, RUNS, own, null), List.of(), List.of(), Around.NOTHING)).mod());
    }

    @Test
    void aLookStandsForTheTimeUntilTheNext() {
        // 60 looks in the first 0.3 seconds at the map, then 14 in 1.4 seconds at the drawing: the drawing took the time
        final List<Look> looks = new ArrayList<>();
        for (int i = 0; i < 60; i++) looks.add(new Look((20 + 5 * i) * MS, RUNS, Stacks.MAP_SAVED, null));
        for (int i = 0; i < 70; i++) looks.add(new Look((320 + 20 * i) * MS, RUNS, Stacks.WORLD_DRAWN, null));
        final Verdict v = judge.judge(new Hitch(new Beat.Late(Beat.Kind.PICTURE, 0, 1_720 * MS, 10 * MS, 1_720 * MS, -1, 0, Around.NOTHING), looks, List.of(), List.of(), null));
        assertNull(v.mod());
        assertEquals("drawing the world", v.place());
        assertEquals(82, v.shows());
    }

    @Test
    void timeNobodyLookedAtIsNotGuessed() {
        // three looks in a row, then nothing for more than a second
        final List<Look> looks = List.of(new Look(20 * MS, RUNS, Stacks.MAP_SAVED, null), new Look(25 * MS, RUNS, Stacks.MAP_SAVED, null), new Look(30 * MS, RUNS, Stacks.MAP_SAVED, null));
        assertEquals(Why.UNKNOWN, judge.judge(new Hitch(new Beat.Late(Beat.Kind.PICTURE, 0, 1_500 * MS, 10 * MS, 1_500 * MS, -1, 0, Around.NOTHING), looks, List.of(), List.of(), null)).why());
    }

    @Test
    void twoThingsInOneHitchAreBothSaid() {
        final StackTraceElement[] waits = Stacks.stack("flywheel/dev.engine_room.flywheel.impl.task.WaitGroup.await", "flywheel/dev.engine_room.flywheel.impl.visualization.VisualizationManagerImpl.tick", "minecraft/net.minecraft.client.Minecraft.tick");
        final List<Look> looks = new ArrayList<>(looks(20, Thread.State.BLOCKED, Stacks.FLYWHEEL_LOCK, null));
        looks.addAll(looks(18, RUNS, waits, null));
        assertEquals("waking its helper threads, which prepare models, and one of them held the door shut, and waiting for its helper threads to finish preparing models", judge.judge(frame(300, looks)).doing());
    }

    @Test
    void aClickUnderTheFrameLimitIsWork() {
        final StackTraceElement[] click = Stacks.above(Stacks.FRAME_LIMIT, 0, "journeymap/journeymap.client.ui.Screen.open", "minecraft/net.minecraft.client.MouseHandler.onPress", "org.lwjgl.glfw/org.lwjgl.glfw.GLFWMouseButtonCallbackI.callback");
        final Verdict v = judge.judge(frame(400, looks(40, RUNS, click, null)));
        assertEquals(Why.WORKING, v.why());
        assertEquals("journeymap", v.mod());
    }

    @Test
    void aFrameLimitIsNoHitch() {
        assertEquals(Why.ON_PURPOSE, judge.judge(frame(100, looks(15, RUNS, Stacks.FRAME_LIMIT, null))).why());
    }

    @Test
    void aRestThatLastsTooLongIsAThreadThatWasNotWoken() {
        assertEquals(Why.ON_PURPOSE, judge.understand(new Look(0, RUNS, Stacks.WORLD_RESTS, null)).why());
        final Hitch hitch = hitch(Beat.Kind.WORLD, 200, 10, looks(30, RUNS, Stacks.WORLD_RESTS, null), List.of(), List.of(), new Around(false, null, false, 0, 0, 0.99));
        assertEquals("At 21:00:00 the world stood still behind the picture for 0.2 seconds: the game wanted to go on and got no free processor: the whole computer was busy.", said(hitch));
        final StackTraceElement[] task = Stacks.above(Stacks.WORLD_RESTS, 5, "java.base/java.util.HashMap.get", "gases/gases.Cloud.load", "minecraft/net.minecraft.server.MinecraftServer.doRunTask", "minecraft/net.minecraft.server.MinecraftServer.pollTask");
        assertEquals("gases", judge.judge(hitch(Beat.Kind.WORLD, 200, 200, looks(30, RUNS, task, null), List.of(), List.of(), Around.NOTHING)).mod());
    }

    @Test
    void aWaitForTheCard() {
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
        final Hitch hitch = new Hitch(new Beat.Late(Beat.Kind.PICTURE, 0, 300 * MS, 10 * MS, 300 * MS, -1, 0, Around.NOTHING), late, List.of(), List.of(), null);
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
    void theWorldsEndOfThePauseMayComeFirst() {
        final Diary diary = new Diary();
        for (final Beat.Kind kind : List.of(Beat.Kind.WORLD, Beat.Kind.PICTURE)) {
            final Hitch hitch = hitch(kind, 200, 20, List.of(), List.of(new Span(10 * MS, 190 * MS, "G1 Compaction Pause")), List.of(), Around.NOTHING);
            diary.add(75_600_000L, hitch, judge.judge(hitch));
        }
        assertEquals(1, diary.entries().size());
        assertEquals(1, diary.hitches(Beat.Kind.PICTURE));
        // and without a picture's it counts itself
        final Hitch alone = hitch(Beat.Kind.WORLD, 200, 20, List.of(), List.of(new Span(10 * MS, 190 * MS, "G1 Compaction Pause")), List.of(), Around.NOTHING);
        final Diary other = new Diary();
        other.add(75_600_000L, alone, judge.judge(alone));
        assertEquals(1, other.hitches(Beat.Kind.WORLD));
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
