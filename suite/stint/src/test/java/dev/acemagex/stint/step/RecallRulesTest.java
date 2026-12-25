package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** The memory step's rules and spike accuracy (docs/api-sketch-0.3.md, sections 4 and 5), with no game. */
class RecallRulesTest {

    @Test
    void aSequenceKeepsItsRepeatRule() {
        for (int seed = 0; seed < 50; seed++) {
            final int[] never = Recall.draw(5, 8, Recall.Repeats.NEVER, new Random(seed));
            assertEquals(5, never.length, "cut to the pool");
            final Set<Integer> seen = new HashSet<>();
            for (final int i : never) assertTrue(seen.add(i), "an anchor twice under never");
            final int[] apart = Recall.draw(3, 12, Recall.Repeats.APART, new Random(seed));
            assertEquals(12, apart.length);
            for (int k = 1; k < apart.length; k++) assertTrue(apart[k] != apart[k - 1], "twice in a row under apart, seed " + seed);
            for (final int i : apart) assertTrue(i >= 0 && i < 3);
        }
        assertEquals(0, Recall.draw(0, 5, Recall.Repeats.ANY, new Random(1)).length, "an empty pool, no sequence");
        assertEquals(1, Recall.draw(1, 5, Recall.Repeats.APART, new Random(1)).length, "one anchor, once, under apart");
        // control: under any, a long sequence over two anchors does repeat in a row somewhere
        final int[] any = Recall.draw(2, 40, Recall.Repeats.ANY, new Random(7));
        boolean twice = false;
        for (int k = 1; k < any.length; k++) if (any[k] == any[k - 1]) twice = true;
        assertTrue(twice);
    }

    @Test
    void theTimetableIsTheSameForEveryone() {
        // show at 1000, flashes of 10 ticks, 6 between: flash k lit from 1000 + 16k for 10 ticks
        assertEquals(1016, Recall.flashStart(1000, 1, 10, 6));
        assertEquals(-1, Recall.litAt(999.9, 1000, 3, 10, 6));
        assertEquals(0, Recall.litAt(1000, 1000, 3, 10, 6));
        assertEquals(0, Recall.litAt(1009.9, 1000, 3, 10, 6));
        assertEquals(-1, Recall.litAt(1010, 1000, 3, 10, 6), "between flashes");
        assertEquals(1, Recall.litAt(1016, 1000, 3, 10, 6));
        assertEquals(2, Recall.litAt(1041, 1000, 3, 10, 6));
        assertEquals(-1, Recall.litAt(1042, 1000, 3, 10, 6), "after the last");
        assertEquals(1042, Recall.showEnd(1000, 3, 10, 6), "answers from the last flash's end");
        assertEquals(1000, Recall.showEnd(1000, 0, 10, 6));
    }

    @Test
    void aFramesTimeKeepsItsPartialTickInAnOldWorld() {
        assertEquals(20000001.5, Recall.time(20_000_001L, 0.5F), 0, "about 11 days of play: exact, not to the nearest 2 ticks");
        // a flash that ends at 20,000,004 is still lit half a tick before (the old sum rounded up to its end: dark)
        assertEquals(0, Recall.litAt(Recall.time(20_000_003L, 0.5F), 19_999_994L, 1, 10, 6));
    }

    @Test
    void anAnswerIsJudgedOnItsFaceOrWithinTheRadius() {
        final Anchor.Face notch = new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F);
        final Anchor.Face near = new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.75F, 0.5F);   // 0.25 away
        final Anchor.Face far = new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.85F, 0.5F);    // 0.35 away
        assertTrue(Recall.right(Recall.Judge.POINT, notch, near, 0.3));
        assertFalse(Recall.right(Recall.Judge.POINT, notch, far, 0.3), "just outside the radius");
        assertTrue(Recall.right(Recall.Judge.POINT, notch, far, 0.351), "at the radius (a face point's u is a float: 0.85F lies a hair past 0.85)");
        // a block: any point of any face of the flashed block ("blocks flash"), never another block
        assertTrue(Recall.right(Recall.Judge.FACE, notch, far, 0));
        assertTrue(Recall.right(Recall.Judge.FACE, notch, new Anchor.Face(BlockPos.ZERO, Direction.NORTH, 0.5F, 0.5F), 0));
        assertFalse(Recall.right(Recall.Judge.FACE, notch, new Anchor.Face(new BlockPos(1, 0, 0), Direction.UP, 0.5F, 0.5F), 9));
    }

    @Test
    void aMissEndsTheAttemptOrNotAndTheScoreIsTheShareRight() {
        final List<Boolean> twoThenMiss = List.of(true, true, false);
        assertTrue(Recall.over(twoThenMiss, 6, Recall.OnMiss.END), "one shot: a miss ends it");
        assertFalse(Recall.over(twoThenMiss, 6, Recall.OnMiss.CONTINUE));
        assertEquals(2.0 / 6, Recall.score(twoThenMiss, 6), 1e-12, "the share repeated before the miss");
        assertEquals(1, Recall.score(List.of(true, true, true), 3), 1e-12);
        assertEquals(0, Recall.score(List.of(), 4), 1e-12, "nothing answered: 0, the floor's rough");
        assertTrue(Recall.over(List.of(true, false, true, true), 4, Recall.OnMiss.CONTINUE));
        assertEquals(0.75, Recall.score(List.of(true, false, true, true), 4), 1e-12, "continue: the share right");
    }

    /** A bar of five members along x on a floor of full blocks. */
    private static final List<BlockPos> BAR = List.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(2, 0, 0), new BlockPos(3, 0, 0), new BlockPos(4, 0, 0));
    private static final Predicate<BlockPos> FLOOR = p -> p.getY() < 0;

    @Test
    void idealPlacesSpreadAndAreTheSameEachTime() {
        final List<Anchor.Face> a = Ideals.pick(BAR, FLOOR, 2, 3);
        final List<Anchor.Face> b = Ideals.pick(BAR, FLOOR, 2, 3);
        assertEquals(3, a.size());
        assertEquals(a, b, "deterministic, so every client is shown the server's");
        // spread: every pair at least two blocks apart on a bar five long
        for (int i = 0; i < a.size(); i++) for (int j = i + 1; j < a.size(); j++) assertTrue(a.get(i).world().distanceTo(a.get(j).world()) >= 2, a.toString());
        // never on a buried face
        for (final Anchor.Face f : a) assertTrue(f.face() != Direction.DOWN);
        assertEquals(0, Ideals.pick(List.of(BlockPos.ZERO), p -> true, 2, 3).size(), "a buried member has none");
    }

    @Test
    void accuracyFallsFromTheIdealPlaceAndTheScoreIsTheMean() {
        assertEquals(1, Ideals.accuracy(0, 1), 1e-12);
        assertEquals(0.5, Ideals.accuracy(0.5, 1), 1e-12);
        assertEquals(0, Ideals.accuracy(1.2, 1), 1e-12, "past the radius: 0 (the author's B: a badly placed spike gives 0)");
        assertEquals((1 + 0.5 + 0) / 3.0, Ideals.score(List.of(1.0, 0.5, 0.0), 3), 1e-12);
        assertEquals(0.5, Ideals.score(List.of(1.0), 2), 1e-12, "a spike never set counts 0");
        final List<Anchor.Face> ideals = Ideals.pick(BAR, FLOOR, 2, 3);
        final int first = Ideals.nearest(ideals, List.of(), ideals.get(1));
        assertEquals(1, first);
        assertEquals(-1, Ideals.nearest(ideals, List.of(0, 1, 2), ideals.get(1)), "every place taken");
        assertTrue(Ideals.nearest(ideals, List.of(1), ideals.get(1)) != 1, "a taken place is never matched again");
        // a spike far from every untaken place scores 0 and takes none; one on its marker takes it
        final Anchor.Face far = new Anchor.Face(new BlockPos(100, 0, 0), Direction.UP, 0.5F, 0.5F);
        assertEquals(-1, Ideals.match(ideals, List.of(), far, 1), "far: no place taken");
        assertEquals(2, Ideals.match(ideals, List.of(), ideals.get(2), 1));
    }

    @Test
    void aLoopingShowingPlaysPassAfterPass() {
        // three flashes of 10 ticks, 6 between: a pass is 42 ticks; with a pause of 40 the period is 82
        assertEquals(82, Recall.period(3, 10, 6, 40));
        assertEquals(0, Recall.litAt(1000, 1000, 3, 10, 6, 40));
        assertEquals(2, Recall.litAt(1041, 1000, 3, 10, 6, 40), "the first pass's last flash");
        assertEquals(-1, Recall.litAt(1042, 1000, 3, 10, 6, 40), "the pause after the first pass");
        assertEquals(-1, Recall.litAt(1081, 1000, 3, 10, 6, 40), "still the pause");
        assertEquals(0, Recall.litAt(1082, 1000, 3, 10, 6, 40), "the second pass begins");
        assertEquals(1, Recall.litAt(1098, 1000, 3, 10, 6, 40));
        assertEquals(1082, Recall.passStart(1090, 1000, 3, 10, 6, 40));
        assertEquals(2, Recall.pass(1170, 1000, 3, 10, 6, 40), "the third pass");
        // the least pause, 2: the next pass begins two ticks after the last flash
        assertEquals(-1, Recall.litAt(1043, 1000, 3, 10, 6, 2));
        assertEquals(0, Recall.litAt(1044, 1000, 3, 10, 6, 2));
        // control: a showing that does not loop (a gap below 0) plays once, as 0.3.1's did
        assertEquals(-1, Recall.litAt(1082, 1000, 3, 10, 6, -1));
        assertEquals(1000, Recall.passStart(1500, 1000, 3, 10, 6, -1));
        // a flash sounds again in the next pass: its key holds the pass's start
        assertTrue(Recall.sounds(Recall.flashKey(Recall.passStart(1082, 1000, 3, 10, 6, 40), 0), Recall.flashKey(Recall.passStart(1000, 1000, 3, 10, 6, 40), 0)));
    }

    @Test
    void aLoopingShowingStopsAtTheFirstAnswer() {
        // the author: "on loop with a delay between loops until the first left click is input"
        assertTrue(Recall.drawn(40, false), "looping, nothing answered: drawn");
        assertFalse(Recall.drawn(40, true), "looping, an answer given: no flash after it");
        // control: a showing that plays once ends by its own time, answered or not, as in 0.3.x
        assertTrue(Recall.drawn(-1, false));
        assertTrue(Recall.drawn(-1, true));
    }

    @Test
    void onlyALoopingShowingKeepsAPause() {
        // begin writes the pause only for a looping showing; a one-pass state holds none, as 0.3.x's, and plays once
        assertEquals(40, Recall.loopGapAtBegin(true, 40));
        assertEquals(2, Recall.loopGapAtBegin(true, 2));
        assertEquals(-1, Recall.loopGapAtBegin(false, 40), "no loop: no pause written");
    }

    @Test
    void aReplayIsSilentWhileLoopingAndRefusedOtherwise() {
        // looping: a right-click does nothing and says nothing, whatever stands
        assertEquals(Recall.ReplayAnswer.SILENT, Recall.replay(true, false, 0, 100, 200));
        assertEquals(Recall.ReplayAnswer.SILENT, Recall.replay(true, true, 3, 300, 200));
        // one pass (0.3.x): refused with no replay left, mid-showing, or once answered; replayed otherwise
        assertEquals(Recall.ReplayAnswer.REFUSED, Recall.replay(false, false, 0, 300, 200));
        assertEquals(Recall.ReplayAnswer.REFUSED, Recall.replay(false, false, 1, 100, 200));
        assertEquals(Recall.ReplayAnswer.REFUSED, Recall.replay(false, true, 1, 300, 200));
        assertEquals(Recall.ReplayAnswer.REPLAYED, Recall.replay(false, false, 1, 300, 200));
    }

    @Test
    void anAttemptLeftStaysOpenAndItsShowingIsNotRepeated() {
        // the author's R7: a take-up after leaving goes on where the attempt stood
        assertFalse(Recall.showAgain(false, true), "seen, nothing answered yet: not shown again (leaving mid-showing included)");
        assertFalse(Recall.showAgain(true, true), "answers given: not shown again");
        assertFalse(Recall.showAgain(true, false), "answers given: never shown again");
        // control: a showing nobody held as it began (it began as its holder left) is shown on the take-up
        assertTrue(Recall.showAgain(false, false));
    }

    @Test
    void aFlashedPointsBlockGlowsFaintly() {
        // the author's R4: the flash's colour at a quarter of its opacity
        assertEquals(0x3FFFFFFF, Recall.faint(0xFFFFFFFF));
        assertEquals(0x20E0B040, Recall.faint(0x80E0B040));
        assertEquals(0x00123456, Recall.faint(0x00123456), "a transparent flash, a transparent glow");
        // control: the colour itself is kept, only the opacity falls
        assertEquals(0xFFFFFF, Recall.faint(0xFFFFFFFF) & 0xFFFFFF);
    }

    @Test
    void aSpikeOnItsMarkerScoresOneOnAOneBlockVein() {
        // one block: its cells all sit closer than the default spacing of 1.5, yet each spike on its marker takes it
        final List<Anchor.Face> ideals = Ideals.pick(List.of(BlockPos.ZERO), p -> false, 2, 3);
        assertEquals(3, ideals.size());
        final List<Integer> taken = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            final int m = Ideals.match(ideals, taken, ideals.get(i), 1);
            assertEquals(i, m, "marker " + i);
            assertEquals(1, Ideals.accuracy(ideals.get(m).world().distanceTo(ideals.get(i).world()), 1), 1e-12);
            taken.add(m);
        }
        // the decision set_props makes: a spike the strict rules would have refused (too close, set under lenient
        // placement) scores by where it stands, 1 on its marker
        final List<Integer> none = new java.util.ArrayList<>();
        final SetProps.Scored onMarker = SetProps.scored(ideals, none, ideals.get(1), 1, true);
        assertEquals(1, onMarker.ideal());
        assertEquals(1, onMarker.accuracy(), 1e-12, "on its marker, refused softly or not");
        // control: far from every marker, 0 and no marker taken, refused softly or not
        final Anchor.Face far = new Anchor.Face(new BlockPos(100, 0, 0), Direction.UP, 0.5F, 0.5F);
        assertEquals(new SetProps.Scored(-1, 0), SetProps.scored(ideals, none, far, 1, true));
        assertEquals(new SetProps.Scored(-1, 0), SetProps.scored(ideals, none, far, 1, false));
    }

    @Test
    void aFlashSoundsOnceAsItLights() {
        final long first = Recall.flashKey(1000, 0);
        assertTrue(Recall.sounds(first, Long.MIN_VALUE), "the first flash lights");
        assertFalse(Recall.sounds(first, first), "drawn again after a rebuild: silent");
        assertFalse(Recall.sounds(Recall.flashKey(1000, -1), first), "dark: silent");
        assertTrue(Recall.sounds(Recall.flashKey(1000, 1), first), "the next flash");
        // control: a showing again (a new start) sounds its first flash, though its index is the same
        assertTrue(Recall.sounds(Recall.flashKey(1200, 0), first));
    }
}
