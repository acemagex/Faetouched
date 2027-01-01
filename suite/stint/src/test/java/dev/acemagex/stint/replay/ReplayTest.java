package dev.acemagex.stint.replay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.CellWorld;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.Moment;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.api.StintRecording.Used;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.test.CarveSweep;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * 0.20.0: a carving recorded, saved, read and played at another piece turned another way takes the same cells, chip for chip, and
 * has the same chips refused for the same reasons. Heddle's own replay judges both; the rows act-log and act-replay do it in a world.
 */
class ReplayTest {

    private static final int N = 16;
    private static final UUID CARVER = new UUID(1, 2);
    private static final ResourceLocation FILE = ResourceLocation.parse("test:log");
    private static final ResourceLocation SEQUENCE = ResourceLocation.parse("test:carving");
    private static final ResourceLocation OTHER = ResourceLocation.parse("test:other");
    private static final List<Recording.Step> STEPS = List.of(new Recording.Step("mark", ResourceLocation.parse("stint:mark")), new Recording.Step("carve", CarveStep.ID));
    private static final CarveStep.Settings FINE = settings(16);

    private static CarveStep.Settings settings(final int resolution) {
        return new CarveStep.Settings(resolution, List.of(), Optional.empty(), Optional.empty(), Optional.empty(), true, CarveStep.Look.DEFAULT);
    }

    /** A block with a corner off, so that it does not look the same turned. */
    private static CellGrid block() {
        final CellGrid g = CellGrid.full(N, N, N, N);
        final IntArrayList off = new IntArrayList();
        for (int y = 9; y < N; y++) for (int x = 0; x < 4; x++) for (int z = 12; z < N; z++) off.add(g.index(x, y, z));
        g.remove(off);
        return g;
    }

    private static CellGrid turned(final CellGrid g, final Rotation r) {
        return CellGrid.of(new CellSnapshot(9, 0, Turn.cells(g.mask(), r)));
    }

    private static CellWorld standing(final BlockPos at) {
        return new CellWorld() {
            @Override public Vec3 toWorld(final Vec3 p) { return p.scale(1.0 / N).add(at.getX(), at.getY(), at.getZ()); }
            @Override public double slack() { return 0; }
        };
    }

    /** What the carve step does with an act: Heddle's replay, by the act's own eye, reach and tally. */
    private static void carve(final CellGrid grid, final BlockPos at, final CarveStep.Chips c) {
        c.refused().addAll(CellReplay.replay(grid, c.sample(), standing(at), c.eye(), c.reach(), CarveStep.LIMITS, c.tally(), x -> Carving.cells(grid, x)).refused());
    }

    /** One act as the recorded carver did it: the cells left after it, and what of it was refused. */
    private record Done(int tick, CellMask left, List<CellReplay.Refusal> refused) { }

    private static final class Bench {
        final BlockPos at;
        final Rotation facing;
        final CellGrid grid;
        final ActLog log;
        final List<Done> done = new ArrayList<>();
        long now = 5_000;

        Bench(final BlockPos at, final Rotation facing) {
            this.at = at;
            this.facing = facing;
            this.grid = turned(block(), facing);
            this.log = new ActLog(FILE, SEQUENCE, STEPS, new Recording.Start(Optional.of(block().mask()), Map.of()), new Frame(at, facing), 7L, now, CARVER);
        }

        /** A chip or more as the pick path hands them over. {@code eye}: from the piece's corner. */
        int act(final PickSample s, final CellReplay.StrokeTally tally, final Vec3 eye) {
            final CarveStep.Chips c = new CarveStep.Chips(s, tally, eye.add(Vec3.atLowerCornerOf(at)), 4.5, new ArrayList<>());
            log.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, c, now);
            carve(grid, at, c);
            done.add(new Done((int) (now - 5_000), grid.mask(), List.copyOf(c.refused())));
            return c.refused().size();
        }

        Recording recording() {
            log.ended(true, Optional.of(grid.mask()), now);
            return log.recording();
        }

        /** A held drag across the south face, in frames of 60 a second. */
        void drag(final Vec3 from, final Vec3 to, final int size) {
            final CellReplay.StrokeTally tally = new CellReplay.StrokeTally();
            final Vec3 eye = new Vec3(0.4, 1.1, 3.1);
            CarveSweep.run(grid.copy(), eye, from, to, 60, 0.5, size, CarveSweep.Order.HOVER_NOW, true, CarveStep.LIMITS, at, s -> {
                now = Math.max(now, 5_000 + done.size() / 3);
                return act(s, tally, eye);
            }, () -> grid);
        }

        void chip(final CellReplay.StrokeTally tally, final Vec3 eye, final int cell, final Direction face, final int tag, final int millis) {
            act(PickSample.hit(new Anchor.Face(at, face, 0.5F, 0.5F), face, cell, millis).withChips(List.of(new CellChip(cell, face, tag))), tally, eye);
        }
    }

    /** A stint at a piece there: what it does with an act, and whether the act ended it. */
    private static Replay.Work work(final BiFunction<String, CarveStep.Chips, Optional<String>> hand, final BooleanSupplier ended, final Supplier<CellMask> cells) {
        return new Replay.Work() {
            @Override public Optional<String> hand(final String step, final Object act) { return hand.apply(step, (CarveStep.Chips) act); }
            @Override public boolean ended() { return ended.getAsBoolean(); }
            @Override public Optional<CellMask> cells() { return Optional.of(cells.get()); }
        };
    }

    private static Rec.Played played(final Rotation turn) {
        return new Rec.Played(new UUID(5, 6), CARVER, turn, Map.of());
    }

    /** A replay with the player's own times. */
    private static Replay replay(final Recording rec, final BlockPos at, final Rec.Played played, final Replay.Work work) {
        return new Replay(rec, Replay.acts(rec, new Frame(at, played.turn)), played, work, Timing.recorded(rec));
    }

    /** A replay at a like piece at the origin, each act first changed so. */
    private static Replay changed(final Recording rec, final UnaryOperator<CarveStep.Chips> change, final BooleanSupplier ended) {
        final CellGrid grid = block();
        final Replay play = replay(rec, BlockPos.ZERO, played(Rotation.NONE), work((step, c) -> {
            final CarveStep.Chips now = change.apply(c);
            carve(grid, BlockPos.ZERO, now);
            if (now != c) c.refused().addAll(now.refused());
            return Optional.empty();
        }, ended, grid::mask));
        for (int t = 0; t < 200; t++) play.tick();
        assertTrue(play.over());
        return play;
    }

    /** Two drags, a stroke faster than the server allows, and chips from too far off. */
    private static Bench carved(final BlockPos at, final Rotation facing) {
        final Bench c = new Bench(at, facing);
        c.drag(new Vec3(0.1, 0.8, 1), new Vec3(0.9, 0.3, 1), 2);
        c.now += 7;
        c.drag(new Vec3(0.3, 0.9, 1), new Vec3(0.35, 0.1, 1), 3);
        final CellReplay.StrokeTally fast = new CellReplay.StrokeTally();
        final Vec3 above = new Vec3(0.6, 2.4, 0.3);
        for (int i = 0; i < 15 * 15; i++) c.chip(fast, above, c.grid.index(i % 15, 15, i / 15), Direction.UP, 1, 0);
        // only just out of reach of some of the west face, so which are refused hangs on where the eye is
        final CellReplay.StrokeTally far = new CellReplay.StrokeTally();
        for (int z = 0; z < N; z++) c.chip(far, new Vec3(-5.3, 0.5, -1.2), c.grid.index(0, 4, z), Direction.WEST, 1, 40 * z);
        return c;
    }

    private static Recording saved(final Recording r) {
        final Tag t = Recording.CODEC.encodeStart(NbtOps.INSTANCE, r).getOrThrow();
        final Recording back = Recording.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow();
        assertEquals(r, back);
        return back;
    }

    private static long refusedFor(final Bench c, final CellReplay.Reason why) {
        return c.done.stream().flatMap(d -> d.refused().stream()).filter(f -> f.reason() == why).count();
    }

    @Test
    void theSameCarvingComesOutHoweverThePieceStands() {
        for (final Rotation facing : new Rotation[] {Rotation.NONE, Rotation.CLOCKWISE_90}) {
            final Bench was = carved(new BlockPos(30, 64, -7), facing);
            // controls: it took cells, and chips were refused by pace and by reach, some of each let through
            final int taken = block().mask().count() - was.grid.mask().count();
            assertTrue(taken > 300, "only " + taken + " cells taken");
            assertTrue(refusedFor(was, CellReplay.Reason.RATE) > 0 && refusedFor(was, CellReplay.Reason.RATE) < 100, "by pace: " + refusedFor(was, CellReplay.Reason.RATE));
            assertTrue(refusedFor(was, CellReplay.Reason.OUT_OF_REACH) > 0 && refusedFor(was, CellReplay.Reason.OUT_OF_REACH) < N, "by reach: " + refusedFor(was, CellReplay.Reason.OUT_OF_REACH));
            final Recording rec = saved(was.recording());
            assertEquals(was.done.size(), rec.acts().size());
            for (final Rotation turn : Rotation.values()) {
                final BlockPos there = new BlockPos(-812, -3, 4_001);
                final CellGrid grid = turned(block(), turn);
                final Rotation between = turn.getRotated(Turn.back(facing));
                final int[] played = {0};
                final long begun = 77_000;
                final long[] now = {begun};
                final Replay play = replay(rec, there, played(turn), work((step, c) -> {
                    assertEquals("carve", step);
                    carve(grid, there, c);
                    final Done want = was.done.get(played[0]);
                    final String at = facing + " to " + turn + ", act " + played[0];
                    assertEquals(want.tick(), now[0] - begun, at);
                    assertEquals(Turn.cells(want.left(), between), grid.mask(), at);
                    assertEquals(want.refused().stream().map(f -> new CellReplay.Refusal(Carving.turned(f.chip(), Turn.cell(f.chip().cell(), N, between), between), f.reason())).toList(), c.refused(), at);
                    played[0]++;
                    return Optional.empty();
                }, () -> played[0] == was.done.size(), grid::mask));
                for (; !play.over() && now[0] < begun + 1_000; now[0]++) play.tick();
                assertEquals(Optional.empty(), play.stopped());
                assertEquals(was.done.size(), played[0]);
            }
        }
    }

    @Test
    void theEyeIsTheCarversWhereverTheWorkerStands() {
        final Bench c = new Bench(BlockPos.ZERO, Rotation.NONE);
        c.chip(new CellReplay.StrokeTally(), new Vec3(0.5, 1.6, 3), c.grid.index(8, 8, 15), Direction.SOUTH, 1, 0);
        final List<Vec3> eyes = new ArrayList<>();
        for (final Object act : Replay.acts(c.recording(), new Frame(new BlockPos(10, 0, 0), Rotation.CLOCKWISE_90))) eyes.add(((CarveStep.Chips) act).eye());
        // south of the piece becomes west of it
        assertEquals(1, eyes.size());
        assertEquals(0, new Vec3(10 - 2, 1.6, 0.5).distanceTo(eyes.get(0)), 1e-9, "" + eyes);
    }

    /** The hit is nothing the server judges by, and is kept as it was all the same. */
    @Test
    void whereTheHandWasTurnsWithThePiece() {
        final BlockPos at = new BlockPos(3, 70, -9);
        final Bench c = new Bench(at, Rotation.CLOCKWISE_90);
        final int cell = c.grid.index(2, 15, 5);
        for (final Direction face : new Direction[] {Direction.UP, Direction.WEST}) {
            c.act(PickSample.hit(new Anchor.Face(at.above(), face, 0.25F, 0.75F), face, cell, 40).withChips(List.of(new CellChip(cell, face, 1))), new CellReplay.StrokeTally(), new Vec3(-2, 1.6, 0.5));
        }
        final Recording rec = saved(c.recording());
        final BlockPos there = new BlockPos(100, 5, 100);
        final List<PickSample> same = Replay.acts(rec, new Frame(at, Rotation.CLOCKWISE_90)).stream().map(a -> ((CarveStep.Chips) a).sample()).toList();
        final List<PickSample> back = Replay.acts(rec, new Frame(there, Rotation.NONE)).stream().map(a -> ((CarveStep.Chips) a).sample()).toList();
        assertEquals(Optional.of(new Anchor.Face(at.above(), Direction.UP, 0.25F, 0.75F)), same.get(0).at());
        assertEquals(Optional.of(new Anchor.Face(at.above(), Direction.WEST, 0.25F, 0.75F)), same.get(1).at());
        assertEquals(List.of(Direction.UP, Direction.WEST), same.stream().map(PickSample::face).toList());
        // turned back a quarter, its west side looks south, and the point a quarter from the west and three from the north lies three from the west and three from the south
        assertEquals(Optional.of(new Anchor.Face(there.above(), Direction.UP, 0.75F, 0.75F)), back.get(0).at());
        assertEquals(Optional.of(new Anchor.Face(there.above(), Direction.SOUTH, 0.25F, 0.75F)), back.get(1).at());
        assertEquals(List.of(Direction.UP, Direction.SOUTH), back.stream().map(PickSample::face).toList());
    }

    @Test
    void itSaysWhenAnActComesOutAnotherWay() {
        final Recording rec = saved(carved(BlockPos.ZERO, Rotation.NONE).recording());
        assertTrue(rec.acts().stream().anyMatch(a -> a.refused() > 0));
        assertEquals(Optional.empty(), changed(rec, c -> c, () -> true).stopped());
        // judged by a longer arm, the chips out of reach are taken
        final Optional<String> why = changed(rec, c -> new CarveStep.Chips(c.sample(), c.tally(), c.eye(), 64, new ArrayList<>()), () -> true).stopped();
        assertTrue(why.orElse("").endsWith("came out another way: 0 of it refused, not 1"), "" + why);
    }

    @Test
    void itSaysWhenThePieceDiffersInTheEndOrTheStintGoesOn() {
        final Recording rec = saved(carved(BlockPos.ZERO, Rotation.NONE).recording());
        assertEquals(Optional.of("every act was played, and the stint goes on"), changed(rec, c -> c, () -> false).stopped());
        // a step that took the acts and did nothing, as on a piece whose chunk is gone
        final CellMask whole = block().mask();
        final List<Recording.Act> taken = rec.acts().stream().map(a -> new Recording.Act(a.at(), a.step(), a.kept(), 0)).toList();
        final Replay idle = replay(new Recording(FILE, SEQUENCE, STEPS, rec.start(), rec.luck(), rec.used(), rec.scores(), taken, rec.left(), Optional.empty()), BlockPos.ZERO, played(Rotation.NONE),
                work((step, c) -> Optional.empty(), () -> true, () -> whole));
        for (int t = 0; t < 200; t++) idle.tick();
        assertEquals(Optional.of("every act was played, and the piece is not as the recorded one was left"), idle.stopped());
    }

    @Test
    void anEndNoActBroughtAboutIsNoRecording() {
        final CarveStep.Chips chip = chips(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F));
        final ActLog late = log();
        late.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chip, 3);
        late.ended(true, Optional.empty(), 9);
        assertEquals(Optional.of("its stint ended by itself, not by an act"), late.recording().lacks());
        final ActLog cut = log();
        cut.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chip, 3);
        cut.ended(false, Optional.empty(), 3);
        assertEquals(Optional.of("its stint was cut short"), cut.recording().lacks());
        final ActLog right = log();
        right.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chip, 3);
        right.ended(true, Optional.empty(), 3);
        assertEquals(Optional.empty(), right.recording().lacks());
    }

    private static SequenceFile sequence(final String traceKeys) {
        final String json = "{ \"format\": 1, \"steps\": [ { \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"count\": 3 } },"
                + " { \"id\": \"trace\", \"type\": \"stint:trace\"" + traceKeys + ", \"settings\": { \"path\": { \"type\": \"stint:web\", \"along\": \"spikes\" } } },"
                + " { \"id\": \"last\", \"type\": \"stint:hammer\", \"settings\": { \"props\": \"spikes\" } } ] }";
        final List<String> log = new ArrayList<>();
        return StintData.readAll(Map.of(), Map.of(SEQUENCE, TestEnv.json(json)), TestEnv.ENV, log::add).sequence(SEQUENCE).orElseThrow(() -> new AssertionError(log.toString()));
    }

    /** A step ended by an act of another asks for that act twice, and the first is refused: it is in no log. */
    @Test
    void aSequenceWithAStepEndedByAnotherIsNotWhole() {
        assertEquals(Optional.empty(), Recorder.lacking(sequence("")));
        assertEquals(Optional.of("a step of its sequence is ended by an act of another"), Recorder.lacking(sequence(", \"ended_by\": \"last\"")));
    }

    @Test
    void itStopsAtTheFirstActRefusedAndSaysWhich() {
        final Recording rec = carved(BlockPos.ZERO, Rotation.NONE).recording();
        final int[] handed = {0};
        final Replay play = replay(rec, BlockPos.ZERO, played(Rotation.NONE),
                work((step, c) -> ++handed[0] == 3 ? Optional.of("too far") : Optional.empty(), () -> false, () -> null));
        for (int t = 0; t < 200; t++) play.tick();
        assertTrue(play.over());
        assertEquals(3, handed[0]);
        assertEquals(Optional.of("act 3 of " + rec.acts().size() + " was not taken: too far"), play.stopped());
    }

    @Test
    void anActThatCannotBeReadIsNamedBeforeAnythingBegins() {
        final Recording rec = new Recording(FILE, SEQUENCE, STEPS, new Recording.Start(Optional.empty(), Map.of()), 0, List.of(), Map.of(), List.of(new Recording.Act(0, "carve", new CompoundTag(), 0)), Optional.empty(), Optional.empty());
        assertEquals("act 1 of 1 cannot be read", assertThrows(IllegalStateException.class, () -> Replay.acts(rec, new Frame(BlockPos.ZERO, Rotation.NONE))).getMessage());
    }

    private static CarveStep.Chips chips(final Anchor hit) {
        return new CarveStep.Chips(PickSample.hit(hit, Direction.UP, 0, 0).withChips(List.of(new CellChip(0, Direction.UP, 1))), new CellReplay.StrokeTally(), Vec3.ZERO, 4.5, new ArrayList<>());
    }

    private static ActLog log() {
        return new ActLog(FILE, SEQUENCE, STEPS, new Recording.Start(Optional.empty(), Map.of()), new Frame(BlockPos.ZERO, Rotation.NONE), 7L, 0, CARVER);
    }

    @Test
    void aLogThatMissesSomethingSaysWhatAndIsNotPlayed() {
        final CarveStep.Chips chip = chips(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F));
        final Recording.Start start = new Recording.Start(Optional.empty(), Map.of());
        final ActLog whole = log();
        whole.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chip, 3);
        assertEquals(Optional.empty(), whole.recording().lacks());
        assertEquals(Optional.empty(), whole.recording().unfit(SEQUENCE, STEPS, start));

        final ActLog helped = log();
        helped.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chip, 3);
        helped.taken(Optional.of(new UUID(3, 4)), "carve", CarveStep.ID, FINE, chip, 4);
        helped.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chip, 5);
        assertEquals(Optional.of("not only its player worked on it"), helped.recording().lacks());
        assertEquals(1, helped.recording().acts().size());
        assertEquals(Optional.of("the recording is not whole: not only its player worked on it"), saved(helped.recording()).unfit(SEQUENCE, STEPS, start));

        // a step type with no form, a carving of real blocks, a hit on something that is no block
        final ActLog other = log();
        other.taken(Optional.of(CARVER), "sing", OTHER, FINE, chip, 3);
        assertEquals(Optional.of("the acts of its step sing (test:other) have no form to keep"), other.recording().lacks());
        final ActLog coarse = log();
        coarse.taken(Optional.of(CARVER), "carve", CarveStep.ID, settings(1), chip, 3);
        assertTrue(coarse.recording().lacks().isPresent());
        final ActLog zone = log();
        zone.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chips(new Anchor.ZonePoint(Vec3.ZERO, Direction.UP)), 3);
        assertTrue(zone.recording().lacks().isPresent());
    }

    @Test
    void itIsPlayedOnlyOnWorkThatStartsTheSame() {
        final CellMask cells = block().mask();
        final CellMask guide = Carving.guide(N, N, N, N, List.of(new int[] {6, 0, 6, 9, 16, 9}), new IntArrayList());
        final Recording.Start start = new Recording.Start(Optional.of(cells), Map.of("carve", guide));
        final Recording rec = saved(new Recording(FILE, SEQUENCE, STEPS, start, 0, List.of(), Map.of(), List.of(), Optional.empty(), Optional.empty()));
        assertEquals(Optional.empty(), rec.unfit(SEQUENCE, STEPS, start));
        assertEquals(Optional.of("the steps of test:carving changed since it was recorded"), rec.unfit(OTHER, STEPS, start));
        assertEquals(Optional.of("the steps of test:carving changed since it was recorded"), rec.unfit(SEQUENCE, List.of(STEPS.get(1), STEPS.get(0)), start));
        // turned the wrong way it is another piece, and another guide
        final CellMask wrong = Turn.cells(cells, Rotation.CLOCKWISE_90);
        assertNotEquals(cells, wrong);
        assertEquals(Optional.of("the piece does not start as the recorded one did"), rec.unfit(SEQUENCE, STEPS, new Recording.Start(Optional.of(wrong), Map.of("carve", guide))));
        assertEquals(Optional.of("the piece is to be carved into something else"),
                rec.unfit(SEQUENCE, STEPS, new Recording.Start(Optional.of(cells), Map.of("carve", Turn.cells(guide, Rotation.CLOCKWISE_90)))));
    }

    /** 0.25.0: what it used up, its luck and its scores are kept with the acts. */
    @Test
    void aRecordingKeepsWhatItUsedAndItsLuck() {
        final ActLog l = log();
        l.drew(OTHER, 2);
        l.drew(OTHER, 1);
        l.drew(FILE, 1);
        l.taken(Optional.of(CARVER), "carve", CarveStep.ID, FINE, chips(new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F)), 3);
        l.scored(Map.of("carve", 0.625));
        l.ended(true, Optional.empty(), 3);
        final Recording rec = saved(l.recording());
        assertEquals(List.of(new Used(OTHER, 3), new Used(FILE, 1)), rec.used());
        assertEquals(7L, rec.luck());
        assertEquals(Map.of("carve", 0.625), rec.scores());
        assertEquals(3, rec.ticks());
        assertEquals(1, rec.size());
    }

    /** 0.25.0: a pause of the worker's shifts the acts after it, and none is left out or played early. */
    @Test
    void aReplayGoesOnWhereItStoodWhenItWasNotCalled() {
        final Bench c = new Bench(BlockPos.ZERO, Rotation.NONE);
        for (int i = 0; i < 3; i++) {
            c.now = 5_000 + 4 * i;
            c.chip(new CellReplay.StrokeTally(), new Vec3(0.5, 1.6, 3), c.grid.index(8, 4 + i, 15), Direction.SOUTH, 1, 0);
        }
        final Recording rec = c.recording();
        final List<Integer> when = new ArrayList<>();
        final int[] calls = {0};
        final CellGrid grid = block();
        final Rec.Played at = played(Rotation.NONE);
        final Replay.Work work = work((step, x) -> {
            carve(grid, BlockPos.ZERO, x);
            when.add(calls[0]);
            return Optional.empty();
        }, () -> when.size() == 3, grid::mask);
        final Replay first = replay(rec, BlockPos.ZERO, at, work);
        for (; calls[0] < 6; calls[0]++) first.tick();
        assertEquals(List.of(0, 4), when);
        assertEquals(6, first.elapsed());
        // another in its place, as after a restart: it goes by the record's count alone
        final Replay second = replay(rec, BlockPos.ZERO, at, work);
        for (; calls[0] < 20; calls[0]++) second.tick();
        assertEquals(List.of(0, 4, 8), when);
        assertTrue(second.over());
        assertEquals(Optional.empty(), second.stopped());
    }

    /** 0.32.0: it waits for the work at an act, and what follows comes as long after it as ever; what is past it stops it, and nothing is handed over. */
    @Test
    void itWaitsForTheRightMomentAndStopsPastIt() {
        final Bench c = new Bench(BlockPos.ZERO, Rotation.NONE);
        for (int i = 0; i < 3; i++) {
            c.now = 5_000 + 4 * i;
            c.chip(new CellReplay.StrokeTally(), new Vec3(0.5, 1.6, 3), c.grid.index(8, 4 + i, 15), Direction.SOUTH, 1, 0);
        }
        final Recording rec = c.recording();
        final int[] now = {0};
        final int[] past = {1_000};
        final List<Integer> when = new ArrayList<>();
        final CellGrid[] grid = {block()};
        final Replay.Work work = new Replay.Work() {
            @Override public Optional<String> hand(final String step, final Object act) {
                carve(grid[0], BlockPos.ZERO, (CarveStep.Chips) act);
                when.add(now[0]);
                return Optional.empty();
            }
            @Override public Moment moment(final String step, final Object act) {
                if (now[0] >= past[0]) return Moment.never(Component.literal("it is cold"));
                return when.size() == 1 && now[0] < 20 ? Moment.NOT_YET : Moment.NOW;
            }
            @Override public boolean ended() { return when.size() == 3; }
            @Override public Optional<CellMask> cells() { return Optional.of(grid[0].mask()); }
        };
        final Replay play = replay(rec, BlockPos.ZERO, played(Rotation.NONE), work);
        for (; now[0] < 40; now[0]++) {
            play.tick();
            assertEquals(now[0] >= 4 && now[0] < 20, play.waiting(), "at " + now[0]);
        }
        assertEquals(List.of(0, 20, 24), when);
        assertEquals(Optional.empty(), play.stopped());
        when.clear();
        grid[0] = block();
        now[0] = 0;
        past[0] = 22;
        final Replay late = replay(rec, BlockPos.ZERO, played(Rotation.NONE), work);
        for (; now[0] < 40; now[0]++) late.tick();
        assertEquals(List.of(0, 20), when);
        assertEquals(Optional.of("act 3 of 3 can no longer be done: it is cold"), late.stopped());
        assertFalse(late.waiting());
    }

    /** 0.25.0: what a held button drew, at a table that stands another way. */
    @Test
    void aStrokeIsKeptAndTurnsWithItsTable() {
        final TraceForm form = new TraceForm();
        final Spot here = new Spot(new Frame(new BlockPos(10, 60, 10), Rotation.NONE));
        final Spot there = new Spot(new Frame(new BlockPos(-4, 3, 7), Rotation.CLOCKWISE_90));
        final TraceStep.Sample s = new TraceStep.Sample(2, new Vec3(10.25, 61, 10), OptionalInt.empty(), true);
        final TraceStep.Sample back = (TraceStep.Sample) form.load(form.save(null, s, here).orElseThrow(), there).getOrThrow();
        // a quarter from the north west corner along the north side lies a quarter down the east side
        assertEquals(0, new Vec3(-3, 4, 7.25).distanceTo(back.point()), 1e-9, "" + back);
        assertEquals(2, back.stroke());
        assertTrue(back.again());
        for (final TraceStep.Act a : List.of(new TraceStep.Pressed(3), new TraceStep.Missed(4), new TraceStep.Over(5, StrokeEnd.values()[0]))) {
            assertEquals(a, form.load(form.save(null, a, here).orElseThrow(), there).getOrThrow());
        }
        final TraceStep.Sample cell = new TraceStep.Sample(2, Vec3.ZERO, OptionalInt.of(31), false);
        assertEquals(cell, form.load(form.save(null, cell, here).orElseThrow(), here).getOrThrow());
        // which way a surface's cells lie is not known here
        assertEquals(Optional.empty(), form.save(null, cell, there));
        assertFalse(form.load(form.save(null, cell, here).orElseThrow(), there).isSuccess());
    }

    @Test
    void aRecordingOfAnotherFormatIsNotRead() {
        final CompoundTag t = (CompoundTag) Recording.CODEC.encodeStart(NbtOps.INSTANCE, log().recording()).getOrThrow();
        assertEquals(2, t.getInt("format"));
        t.putInt("format", 1);
        assertFalse(Recording.CODEC.parse(NbtOps.INSTANCE, t).isSuccess());
    }
}
