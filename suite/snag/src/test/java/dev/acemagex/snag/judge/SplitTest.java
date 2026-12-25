package dev.acemagex.snag.judge;

import static dev.acemagex.snag.judge.Stacks.MS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Pace;
import dev.acemagex.snag.look.Span;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Where the extra time of a late picture goes. All of these are 20 ms long where 4 are usual, so 16 need an explanation. */
class SplitTest {

    private static final Thread.State RUNS = Thread.State.RUNNABLE;
    /** A call that Sodium makes to have land drawn, seen from inside the driver. */
    private static final StackTraceElement[] DRIVER = Stacks.stack(
            "org.lwjgl.opengl/org.lwjgl.opengl.GL32C.nglMultiDrawElementsBaseVertex!",
            "journeymap/journeymap.client.render.MapRenderer.draw",
            "minecraft/net.minecraft.client.renderer.GameRenderer.render",
            "minecraft/net.minecraft.client.Minecraft.runTick");

    private static final StackTraceElement[] MAP = Stacks.stack("journeymap/journeymap.client.render.MapRenderer.draw", "minecraft/net.minecraft.client.Minecraft.runTick");
    /** The game asks Windows for clicks and keys. */
    private static final StackTraceElement[] POLL = Stacks.stack("org.lwjgl/org.lwjgl.system.JNI.invokeV!", "org.lwjgl.glfw/org.lwjgl.glfw.GLFW.glfwPollEvents", "minecraft/com.mojang.blaze3d.platform.Window.updateDisplay", "minecraft/net.minecraft.client.Minecraft.runTick");
    /** A mod waits until the card has done what it was given. */
    private static final StackTraceElement[] CAUGHT_UP = Stacks.stack("org.lwjgl.opengl/org.lwjgl.opengl.GL32C.nglClientWaitSync!", "org.lwjgl.opengl/org.lwjgl.opengl.GL32C.glClientWaitSync", "journeymap/journeymap.client.render.MapRenderer.draw", "minecraft/net.minecraft.client.Minecraft.runTick");

    private final Judge judge = new Judge(Stacks.NAMES, Known.read());
    private final Words words = new Words(Stacks.NAMES, ZoneOffset.UTC);

    /** @param ran milliseconds in which the thread really ran @param looks one each millisecond, up to the end of the picture */
    private Split split(final int ran, final int stopped, final String asker, final List<Span> pauses, final List<Look> looks) {
        return judge.split(hitch(ran, stopped, asker, pauses, looks, Around.NOTHING));
    }

    private static Hitch hitch(final int ran, final int stopped, final String asker, final List<Span> pauses, final List<Look> looks, final Around around) {
        final List<Look> placed = new ArrayList<>();
        for (int i = 0; i < looks.size(); i++) placed.add(new Look((20 - looks.size() + i) * MS, looks.get(i).state(), looks.get(i).stack(), looks.get(i).holder()));
        return new Hitch(new Beat.Late(Beat.Kind.PICTURE, 0, 20 * MS, 4 * MS, ran * MS, ran >= 0, 0, stopped * MS, stopped > 0 ? 1 : 0, new Beat.Extra(MS, 5 * MS, 10 * MS), around), placed, pauses, List.of(), asker);
    }

    private static List<Look> looks(final int n, final StackTraceElement[] stack) {
        return Stacks.looks(n, RUNS, stack, null);
    }

    private static String said(final Split split) {
        assertEquals(split.extra(), split.pieces().stream().mapToLong(Split.Piece::time).sum(), 3.0, "the pieces add up");
        return String.join(", ", split.pieces().stream().map(p -> Math.round(p.time() / 1e6) + " " + p.why() + " " + (p.whose() ? p.mod() : "?")).toList());
    }

    @Test
    void workThatWasSeenAndWorkThatWasNot() {
        assertEquals("14 WORKING null, 2 WORKING ?", said(split(20, 0, null, List.of(), looks(14, Stacks.WORLD_DRAWN))));
        assertEquals("16 WORKING ?", said(split(20, 0, null, List.of(), List.of())));
        assertEquals(Why.WORKING, split(20, 0, null, List.of(), List.of()).main());
    }

    @Test
    void withoutWindowsCountWhatNobodySawIsUnknown() {
        assertEquals("14 WORKING null, 2 UNKNOWN ?", said(split(-1, 0, null, List.of(), looks(14, Stacks.WORLD_DRAWN))));
        assertEquals("16 UNKNOWN ?", said(split(-1, 0, null, List.of(), List.of())));
    }

    @Test
    void aSleepThatNobodySawIsUnknown() {
        assertEquals("10 UNKNOWN ?, 6 WORKING ?", said(split(10, 0, null, List.of(), List.of())));
    }

    @Test
    void atWorkAndYetItDidNotRun() {
        assertEquals("11 STARVED ?, 5 WORKING null", said(split(9, 0, null, List.of(), looks(16, Stacks.WORLD_DRAWN))));
        assertEquals("16 LOCK flywheel", said(split(4, 0, null, List.of(), Stacks.looks(16, Thread.State.BLOCKED, Stacks.FLYWHEEL_LOCK, new Look.Holder("Flywheel Task Executor #3", RUNS, Stacks.FLYWHEEL_HELPER)))));
    }

    /** The state says "running" in both. Only the measured time tells a call that worked from one that slept. */
    @Test
    void aCallToWindowsThatDidNotComeBack() {
        assertEquals("16 OUTSIDE null", said(split(4, 0, null, List.of(), looks(16, POLL))));
        assertEquals("16 WORKING null", said(split(20, 0, null, List.of(), looks(16, POLL))));
        assertEquals("10 OUTSIDE null, 6 WORKING null", said(split(10, 0, null, List.of(), looks(16, POLL))));
        assertEquals("16 WORKING null", said(split(-1, 0, null, List.of(), looks(16, POLL))));
    }

    @Test
    void whoeverGaveItsProcessorAwayGotNoneBack() {
        assertEquals("16 STARVED ?", said(split(4, 0, null, List.of(), looks(16, Stacks.stack("java.base/java.lang.Thread.yield0!", "java.base/java.lang.Thread.yield", "minecraft/net.minecraft.client.Minecraft.runTick")))));
    }

    /** One look says nothing about the ten milliseconds after it. */
    @Test
    void oneLookIsNotTheWholePicture() {
        final Hitch hitch = hitch(20, 0, null, List.of(), List.of(), Around.NOTHING);
        assertEquals("12 WORKING ?, 4 WORKING journeymap", said(judge.split(new Hitch(hitch.late(), List.of(new Look(5 * MS, RUNS, MAP, null)), List.of(), List.of(), null))));
    }

    @Test
    void aClearingThatJavaOnlyReported() {
        assertEquals("10 MEMORY ?, 6 WORKING ?", said(split(10, -1, null, List.of(new Span(4 * MS, 14 * MS, "G1 Evacuation Pause")), List.of())));
    }

    /** Java rounds its reports. What is missing for that reason is no other stop. */
    @Test
    void theRestOfAClearingIsNoOtherStop() {
        final Hitch hitch = hitch(8, 12, "spark", List.of(new Span(4 * MS, 15 * MS + MS / 2, "G1 Evacuation Pause")), List.of(), Around.NOTHING);
        final Beat.Late l = hitch.late();
        final Beat.Late two = new Beat.Late(l.kind(), l.start(), l.length(), l.usual(), l.cpu(), true, 0, l.stopped(), 2, l.extra(), l.around());
        assertEquals("12 MEMORY ?, 4 WORKING ?", said(judge.split(new Hitch(two, List.of(), hitch.pauses(), List.of(), "spark"))));
    }

    @Test
    void twoWaysOfWaitingAreOneThing() {
        final Split split = new Split(10 * MS, List.of(new Split.Piece(Why.LOCK, true, null, null, null, 3 * MS), new Split.Piece(Why.WAITING, true, null, null, null, 3 * MS), new Split.Piece(Why.WORKING, true, null, null, null, 4 * MS)));
        assertEquals(Why.WAITING, split.main());
    }

    @Test
    void aWaitDoesNotReadLikeWork() {
        final StackTraceElement[] waits = Stacks.stack("java.base/jdk.internal.misc.Unsafe.park!", "minecraft/net.minecraft.client.renderer.chunk.SectionRenderDispatcher.rebuildSectionSync", "minecraft/net.minecraft.client.Minecraft.runTick");
        assertEquals("Minecraft itself: preparing land to be drawn and waiting for another part of the game", who(new Look(0, Thread.State.WAITING, waits, null)));
        final Look.Holder holder = new Look.Holder("Create helper", RUNS, Stacks.stack("create/com.simibubi.create.Create.work"));
        assertEquals("JourneyMap, held up at a lock: drawing or updating the map; Create held it", who(new Look(0, Thread.State.BLOCKED, MAP, holder)));
        assertEquals("Minecraft itself, held up in a call to Windows or to a library outside Java", who(new Look(0, RUNS, POLL, null)));
    }

    private String who(final Look look) {
        final Split.Piece p = judge.piece(look, MS);
        return words.who(new Stutter.Key(p.why(), p.whose(), p.mod(), p.what()));
    }

    /** The usual wait for the card is no part of what was too much. */
    @Test
    void theUsualRestIsLeftOut() {
        final Hitch hitch = hitch(17, 0, null, List.of(), looks(16, Stacks.WORLD_DRAWN), Around.NOTHING);
        final Beat.Late l = hitch.late();
        final Beat.Late rests = new Beat.Late(l.kind(), l.start(), l.length(), l.usual(), l.cpu(), true, 3 * MS, 0, 0, l.extra(), l.around());
        assertEquals("16 WORKING null", said(judge.split(new Hitch(rests, hitch.looks(), List.of(), List.of(), null))));
    }

    @Test
    void theDriverIsTheCards() {
        assertEquals("12 CARD journeymap, 4 WORKING ?", said(split(20, 0, null, List.of(), looks(12, DRIVER))));
        assertEquals("16 CARD journeymap", said(split(4, 0, null, List.of(), looks(16, CAUGHT_UP))));
        assertEquals("The graphics card or its driver, called by JourneyMap: waiting until the graphics card has caught up", who(new Look(0, RUNS, CAUGHT_UP, null)));
        assertEquals("12 CARD null, 4 WORKING ?", said(split(8, 0, null, List.of(), looks(12, Stacks.CARD)))); // not running, but seen waiting for the card
    }

    @Test
    void stopsOfTheWholeGame() {
        assertEquals("12 MEMORY ?, 4 WORKING null", said(split(8, 12, null, List.of(new Span(4 * MS, 15 * MS, "G1 Evacuation Pause")), looks(5, Stacks.WORLD_DRAWN))));
        assertEquals("12 STANDSTILL spark, 4 WORKING null", said(split(8, 12, "spark", List.of(), looks(5, Stacks.WORLD_DRAWN))));
        assertEquals("16 STANDSTILL ?", said(split(4, 18, null, List.of(), List.of())));
    }

    @Test
    void halfAndHalfIsSeveralThings() {
        final List<Look> mixed = new ArrayList<>(looks(5, Stacks.WORLD_DRAWN));
        mixed.addAll(Stacks.looks(5, Thread.State.WAITING, Stacks.SCRIPT_WAITS_FOR_LAND, null));
        mixed.addAll(looks(6, Stacks.CARD));
        assertNull(split(9, 0, null, List.of(), mixed).main());
    }

    private static Pace.Second second(final int pictures, final int late, final Around around) {
        return new Pace.Second(0, 1_000 * MS, pictures, 4 * MS, 20 * MS, late, new int[] {1, 2, 3}, 800 * MS, 0, 0, new long[] {100 * MS, 200 * MS, 700 * MS}, around);
    }

    @Test
    void whatThePageSaysOfAll() {
        final Stutter stutter = new Stutter();
        final Around land = new Around(false, null, false, 40, 0, 0.5);
        final Around away = new Around(false, null, false, 0, 0, 0.5, true);
        for (int i = 0; i < 60; i++) stutter.second(75_600_000L + 1_000L * i, second(250, 1, i < 30 ? land : Around.NOTHING));
        stutter.second(75_660_000L, second(10, 0, away));
        for (int i = 0; i < 30; i++) {
            final Hitch drawn = hitch(20, 0, null, List.of(), looks(16, Stacks.WORLD_DRAWN), land);
            stutter.late(75_600_000L + 1_000L * i, drawn.late(), judge.split(drawn));
        }
        for (int i = 0; i < 10; i++) {
            final Hitch map = hitch(20, 0, null, List.of(), looks(12, DRIVER), Around.NOTHING);
            stutter.late(75_640_000L, map.late(), judge.split(map));
        }
        final Hitch unseen = hitch(20, 0, null, List.of(), List.of(), away);
        stutter.late(75_660_000L, unseen.late(), judge.split(unseen));
        final String text = new Page(words).write(new Diary(), stutter, 60, List.of(), 0);
        assertTrue(text.contains("<b>40 pictures came late</b>"), text);
        assertTrue(text.contains("The game drew 250 pictures a second. <b>40 in each minute came late:</b>"), text);
        assertTrue(text.contains("<b>60 times at 60 pictures a second (your screen)</b>, 120 times at 120 pictures a second and 180 times at 144 pictures a second"), text);
        assertTrue(text.contains("<td>The game's own work</td><td class=\"n\">75%</td><td class=\"n\">75%</td><td class=\"n\">30</td>"), text);
        assertTrue(text.contains("<td>It ran, and nobody saw with what</td><td class=\"n\">6%</td><td class=\"n\">6%</td>"), text);
        assertTrue(text.contains("Not counted: 1 late pictures behind a loading screen or while another window was in front."), text);
        assertTrue(text.contains("<td>The graphics card or its driver</td><td class=\"n\">19%</td><td class=\"n\">19%</td><td class=\"n\">10</td>"), text);
        assertTrue(text.contains("Minecraft itself: drawing the world <small>ModelPart.render</small></td><td class=\"n\">75%</td><td class=\"n\">30</td>"), text);
        assertTrue(text.contains("what happened in 0% of the extra time. In another 6% it knows only that this part of the game ran"), text);
        assertTrue(text.contains("63% fell into drawing, 31% fell into moving things along"), text);
        assertTrue(text.contains("<td>While new land was being made</td><td class=\"n\">0.5</td><td class=\"n\">60</td>"), text);
        assertTrue(text.contains("<td>Otherwise</td><td class=\"n\">0.5</td><td class=\"n\">20</td>"), text);
        assertTrue(text.contains("<td>21:00</td><td class=\"n\">250</td><td class=\"n\">40</td>"), text);
        assertEquals("The game's own work (81%), above all Minecraft itself: drawing the world", words.most(stutter, 60));
        assertEquals("40", stutter.aMinute());
    }

    /** Ten pictures of 9 ms cost the most time, and a screen of 60 never shows them. One of 40 ms it does. */
    @Test
    void onlyWhatTheScreenMissesIsSeen() {
        final Stutter stutter = new Stutter();
        stutter.second(75_600_000L, second(250, 11, Around.NOTHING));
        for (int i = 0; i < 10; i++) stutter.late(75_600_000L, picture(9), new Split(6 * MS, List.of(new Split.Piece(Why.WORKING, true, "create", null, null, 6 * MS))));
        stutter.late(75_600_000L, picture(40), new Split(37 * MS, List.of(new Split.Piece(Why.MEMORY, false, null, null, null, 37 * MS))));
        assertEquals("Java stopped everything to clear its memory (100%)", words.most(stutter, 60));
        assertTrue(words.most(stutter, 144).startsWith("Java stopped everything to clear its memory (62%)"), words.most(stutter, 144));
        final String text = new Page(words).write(new Diary(), stutter, 60, List.of(), 0);
        assertTrue(text.contains("clear its memory</td><td class=\"n\">100%</td><td class=\"n\">38%</td><td class=\"n\">1</td>"), text);
        assertTrue(text.contains("own work</td><td class=\"n\">0%</td><td class=\"n\">62%</td><td class=\"n\">10</td>"), text);
        final Stutter small = new Stutter();
        small.second(75_600_000L, second(250, 1, Around.NOTHING));
        small.late(75_600_000L, picture(9), new Split(6 * MS, List.of(new Split.Piece(Why.WORKING, true, "create", null, null, 6 * MS))));
        assertEquals("The game's own work (100%), above all Create", words.most(small, 60));
    }

    private static Beat.Late picture(final long ms) {
        return new Beat.Late(Beat.Kind.PICTURE, 0, ms * MS, 3 * MS, ms * MS, true, 0, 0, 0, Beat.Extra.NONE, Around.NOTHING);
    }

    /** Neither the game nor Snag, which has the highest rank, was woken. */
    @Test
    void aFullComputerIsKnownWithoutLooks() {
        final Hitch hitch = hitch(4, 0, null, List.of(), List.of(), Around.NOTHING);
        assertEquals("12 STARVED ?, 4 UNKNOWN ?", said(judge.split(new Hitch(hitch.late(), List.of(), List.of(), List.of(), List.of(new Span(8 * MS, 24 * MS, "not woken")), null))));
        final Beat.Late l = new Beat.Late(Beat.Kind.PICTURE, 0, 100 * MS, 4 * MS, 9 * MS, true, 0, 0, 0, Beat.Extra.NONE, Around.NOTHING);
        assertEquals(Why.STARVED, judge.judge(new Hitch(l, List.of(), List.of(), List.of(), List.of(new Span(8 * MS, 90 * MS, "not woken")), null)).why());
        assertEquals(Why.UNKNOWN, judge.judge(new Hitch(l, List.of(), List.of(), List.of(), List.of(), null)).why());
    }

    @Test
    void aSmoothPlayHasNoTables() {
        final Stutter stutter = new Stutter();
        stutter.second(75_600_000L, second(250, 0, Around.NOTHING));
        final String text = new Page(words).write(new Diary(), stutter, 0, List.of(), 0);
        assertTrue(text.contains("<b>no hitch at all.</b>") && text.contains("<b>0.0 in each minute came late:</b>"), text);
        assertFalse(text.contains("What held them up"), text);
    }
}
