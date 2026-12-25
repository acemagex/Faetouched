package dev.acemagex.snag.judge;

import static dev.acemagex.snag.judge.Stacks.MS;
import static dev.acemagex.snag.judge.Stacks.hitch;
import static dev.acemagex.snag.judge.Stacks.looks;
import static dev.acemagex.snag.judge.Stacks.stopped;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Sampler;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PageTest {

    private final Judge judge = new Judge(Stacks.NAMES, Known.read());
    private final Words words = new Words(Stacks.NAMES, ZoneOffset.UTC);
    private final Page page = new Page(words);
    private final Diary diary = new Diary();
    private final Stutter stutter = new Stutter();

    private void add(final long at, final Hitch hitch) {
        diary.add(at, hitch, judge.judge(hitch));
    }

    @Test
    void nothingHappened() {
        final String text = page.write(diary, stutter, 60, List.of(), diary.started() + 600_000);
        assertTrue(text.contains("10 minutes: <b>no hitch at all.</b>"), text);
        assertFalse(text.contains("When the game stood still"));
    }

    @Test
    void whatHappenedWithItsEvidence() {
        final StackTraceElement[] odd = Stacks.stack("gases/gases.Cloud<x>.lambda$tick$0", "minecraft/net.minecraft.client.Minecraft.runTick");
        add(75_600_000L, hitch(Beat.Kind.PICTURE, 300, 300, looks(40, Thread.State.BLOCKED, Stacks.FLYWHEEL_LOCK, new Look.Holder("Flywheel Task Executor #3", null, new StackTraceElement[0])), List.of(), List.of(), Around.NOTHING));
        add(75_640_000L, hitch(Beat.Kind.PICTURE, 100, 100, looks(12, Thread.State.RUNNABLE, odd, null), List.of(), List.of(), Around.NOTHING));
        add(75_650_000L, hitch(Beat.Kind.PICTURE, 900, 900, looks(12, Thread.State.RUNNABLE, odd, null), List.of(), List.of(), new Around(true, null, false, 0, 0, -1)));
        final String text = page.write(diary, stutter, 60, List.of(), diary.started() + 60_000);
        assertTrue(text.contains("the picture stood still 2 times"), text);
        assertTrue(text.contains("<td>Flywheel (part of Create)</td><td class=\"n\">1</td><td class=\"n\">0.3 s</td>"), text);
        assertTrue(text.contains("Snag looked 40 times; 100% of the time it looked at shows this"), text);
        assertTrue(text.contains("flywheel/dev.engine_room.flywheel.impl.task.ThreadGroupNotifier.postNotification:1"), text);
        assertTrue(text.contains("gases.Cloud&lt;x&gt;"), text);
        assertTrue(text.contains("Gases &amp; Co"), "names are made safe for the page");
        assertFalse(text.contains("Cloud<x>"), text);
        assertTrue(text.contains("Not listed: 1 long waits behind a loading screen"), text);
    }

    @Test
    void theTableOfCosts() {
        // 100 frames of 10 ms: 60 looks at the game's drawing, 30 at the map, 10 at a frame limit
        final List<Look> frame = new ArrayList<>(looks(60, Thread.State.RUNNABLE, Stacks.WORLD_DRAWN, null));
        frame.addAll(looks(30, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null));
        frame.addAll(looks(10, Thread.State.RUNNABLE, Stacks.FRAME_LIMIT, null));
        final Costs costs = new Costs(judge);
        for (final Look look : frame) costs.add(Beat.Kind.PICTURE, look);
        final Sampler.Result result = new Sampler.Result(1, new Sampler.Part(100, 1_000 * MS), new Sampler.Part(0, 0), Map.of("Worker-Main", 500 * MS, "idle", MS), 15 * MS, 100);
        final Costs.Table table = costs.table(result, "my <base>", 75_600_000L, "spark");
        assertEquals(9.0, table.frame(), 1e-9);
        assertEquals(List.of("null 6.0 0.0", "journeymap 3.0 0.0"), table.rows().stream().map(r -> r.mod() + " " + Math.round(r.frame() * 1e6) / 1e6 + " " + r.tick()).toList());
        assertEquals(List.of("ModelPart.render 100", "RegionImageSet.writeToDisk 100"), table.rows().stream().map(r -> r.place() + " " + r.share()).toList());
        assertEquals(List.of(new Costs.Helper("Worker-Main", 0.5)), table.helpers());
        final Costs.Table older = costs.table(result, null, 75_500_000L, null);
        final String text = page.write(diary, stutter, 60, List.of(table, older), diary.started() + 60_000);
        assertTrue(text.contains("<h3>At 21:00:00, my &lt;base&gt;</h3>"), text);
        assertTrue(text.contains("<summary>At 20:58:20: 9.0 ms a frame, 0.00 ms a tick</summary>"), text);
        assertTrue(text.contains("<td>Minecraft itself</td><td class=\"n\">6.0</td><td class=\"n\">0</td><td class=\"soft\">" + table.rows().getFirst().place() + " (100%)</td>"), text);
        assertTrue(text.contains("Below 0.30 ms a frame"), text);
        assertTrue(text.contains("Java stopped all parts of the game 100 times a second, together for 1.5% of the time; spark asks for most of these stops"), text);
    }

    /** Two looks say nothing about where a mod is at work, and the thread it costs more is the one that counts. */
    @Test
    void whereAModWasSeenMostOften() {
        final Costs costs = new Costs(judge);
        for (final Look look : looks(2, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null)) costs.add(Beat.Kind.PICTURE, look);
        for (final Look look : looks(8, Thread.State.RUNNABLE, Stacks.WORLD_DRAWN, null)) costs.add(Beat.Kind.PICTURE, look);
        for (final Look look : looks(9, Thread.State.RUNNABLE, Stacks.CREATURES_MOVED, null)) costs.add(Beat.Kind.WORLD, look);
        final Costs.Table table = costs.table(new Sampler.Result(1, new Sampler.Part(100, 100 * MS), new Sampler.Part(20, 400 * MS), Map.of(), -1, 0), null, 75_600_000L, null);
        final Costs.Row map = table.rows().stream().filter(r -> "journeymap".equals(r.mod())).findFirst().orElseThrow();
        assertTrue(map.place() == null && map.frame() > 0, map.toString());
        final Costs.Row most = table.rows().getFirst();
        assertTrue(most.tick() > most.frame(), most.toString());
        assertEquals(Owners.inShort(judge.understand(looks(1, Thread.State.RUNNABLE, Stacks.CREATURES_MOVED, null).getFirst()).line()), most.place());
    }

    @Test
    void whatHappenedToSnagItselfIsSaid() {
        diary.note(75_600_000L, "Snag was switched off.");
        assertTrue(page.write(diary, stutter, 60, List.of(), diary.started() + 60_000).contains("At 21:00:00 Snag was switched off."));
    }

    /** Many small stops held up the world, while the picture was late because of the map: two hitches, whichever is judged first. */
    @Test
    void theWorldsStopCountsBesideAnotherCauseOfThePicture() {
        final Hitch world = stopped(hitch(Beat.Kind.WORLD, 300, 20, looks(4, Thread.State.RUNNABLE, Stacks.CREATURES_MOVED, null), List.of(), List.of(), Around.NOTHING), 260, 20, "spark");
        final Hitch picture = hitch(Beat.Kind.PICTURE, 200, 200, looks(20, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null), List.of(), List.of(), Around.NOTHING);
        final Hitch same = stopped(hitch(Beat.Kind.PICTURE, 200, 20, looks(4, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null), List.of(), List.of(), Around.NOTHING), 180, 15, "spark");
        add(75_600_000L, world);
        add(75_600_000L, picture);
        assertEquals(2, diary.entries().size());
        add(75_600_000L, world);
        assertEquals(2, diary.hitches(Beat.Kind.WORLD));
        add(75_700_000L, same);
        add(75_700_000L, world);
        assertEquals(2, diary.hitches(Beat.Kind.WORLD));
    }

    @Test
    void stopsOnTopOfAnotherCauseAreSaid() {
        add(75_600_000L, stopped(hitch(Beat.Kind.PICTURE, 200, 200, looks(20, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null), List.of(), List.of(), Around.NOTHING), 70, 7, "spark"));
        final String text = page.write(diary, stutter, 60, List.of(), diary.started() + 60_000);
        assertTrue(text.contains("In it Java stopped all parts of the game 7 times, together for 0.07 seconds."), text);
        assertTrue(text.contains("For 35% of the time in these hitches"), text);
    }

    @Test
    void aLongListComesToAnEnd() {
        for (int i = 0; i < 2_100; i++) add(75_600_000L + i * 20_000L, hitch(Beat.Kind.PICTURE, 100, 100, looks(12, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null), List.of(), List.of(), Around.NOTHING));
        assertEquals(2_000, diary.entries().size());
        assertTrue(page.write(diary, stutter, 60, List.of(), diary.started() + 60_000).contains("the last 100 hitches"));
    }

    @Test
    void lengthsAsPeopleSayThem() {
        assertEquals("0.06 seconds", Words.seconds(62 * MS));
        assertEquals("0.3 seconds", Words.seconds(312 * MS));
        assertEquals("1.0 second", Words.seconds(1_010 * MS));
        assertEquals("28 seconds", Words.seconds(28_300 * MS));
    }

    @Test
    void whatWentOnAroundIt() {
        final List<Look> map = looks(12, Thread.State.RUNNABLE, Stacks.MAP_SAVED, null);
        add(75_600_000L, hitch(Beat.Kind.PICTURE, 100, 100, map, List.of(), List.of(), new Around(false, "the nether", true, 50, 50, 1)));
        assertTrue(words.line(diary.entries().getFirst()).endsWith(", just after you came into the nether."), words.line(diary.entries().getFirst()));
        add(75_700_000L, hitch(Beat.Kind.PICTURE, 100, 100, map, List.of(), List.of(), new Around(false, null, true, 3, 0, 0.2)));
        assertTrue(words.line(diary.entries().getLast()).endsWith(", with a menu open."), words.line(diary.entries().getLast()));
    }
}
