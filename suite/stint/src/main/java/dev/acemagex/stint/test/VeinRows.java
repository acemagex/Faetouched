package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.ChiselPicks;
import dev.acemagex.stint.step.ChiselStep;
import dev.acemagex.stint.step.HammerPicks;
import dev.acemagex.stint.step.SetProps;
import dev.acemagex.stint.step.TraceStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Stint 0.8.0's server rows (docs/api-sketch-0.8.md, section 10): the veins' new order on a vein 4 wide, 3 high and 3
 * deep, rock on every side but its north one, worked by {@link CarveRows}' stand-in. The test files are
 * {@code stint:test/vein}, {@code test/web_gone}, {@code test/clock}, {@code test/clock_kept} and (0.11.0) {@code test/chisel},
 * each on a block of its own. Their yield records the score it is handed ({@link TestScore}). Internal: test only.
 */
final class VeinRows {

    private VeinRows() {
    }

    /** Runs a row by name; false when there is none. */
    static boolean run(final ServerLevel level, final String row) {
        switch (row) {
            case "vein-order" -> order(level, row);
            case "vein-chisel" -> chisel(level, row);
            case "vein-chisel-early" -> chiselEarly(level, row);
            case "vein-web-gone" -> webGone(level, row);
            case "vein-clock" -> clock(level, row);
            case "vein-clock-kept" -> clockKept(level, row);
            default -> {
                return FinishRows.run(level, row) || SpreadRows.run(level, row) || EarRows.run(level, row) || SoundRows.run(level, row);
            }
        }
        return true;
    }

    private static final Direction OPEN = Direction.NORTH;

    /** The vein, its lowest corner at the place's: members 4 x 3 x 3, stone round and over it, the north side open. */
    private static BlockPos vein(final ServerLevel level, final int slot, final Block block) {
        final BlockPos at = CarveRows.place(level, slot);
        lay(level, at, block);
        return at;
    }

    static void lay(final ServerLevel level, final BlockPos at, final Block block) {
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, 0), at.offset(4, 3, 3))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        for (final BlockPos p : BlockPos.betweenClosed(at, at.offset(3, 2, 2))) level.setBlock(p, block.defaultBlockState(), 3);
    }

    static List<BlockPos> members(final BlockPos at) {
        final List<BlockPos> out = new ArrayList<>();
        for (final BlockPos p : BlockPos.betweenClosed(at, at.offset(3, 2, 2))) out.add(p.immutable());
        return out;
    }

    static Optional<RecordView> record(final ServerLevel level, final BlockPos at) {
        return Stint.engine().at(level.dimension(), at);
    }

    private static Optional<StepView> step(final ServerLevel level, final BlockPos at, final String id) {
        return record(level, at).flatMap(r -> CarveRows.step(r, id));
    }

    static boolean open(final ServerLevel level, final BlockPos at, final String id) {
        return step(level, at, id).map(StepView::state).orElse(null) == StepState.PENDING;
    }

    private static FakePlayer begin(final ServerLevel level, final String row, final BlockPos at) {
        final FakePlayer p = CarveRows.standIn(level, Vec3.atBottomCenterOf(at).add(1.5, 0, -2));
        CarveRows.mark(Stint.engine(), p, at, OPEN);
        if (open(level, at, "spikes")) return p;
        CarveRows.fail(row, "the vein's stint did not reach its spikes (" + CarveRows.lastStart + ")");
        return null;
    }

    private static SetProps.State spikes(final String key) {
        final CompoundTag t = VeinTest.state(key, "spikes");
        return new SetProps().state().codec().parse(NbtOps.INSTANCE, t).getOrThrow();
    }

    /** Sets the three spikes at the face points given. */
    private static void set(final FakePlayer p, final RecordView r, final List<Anchor.Face> at) {
        for (final Anchor.Face f : at) Stint.engine().act(p, r.identity(), "spikes", new SetProps.Place(f.pos(), f.face(), f.u(), f.v()));
    }

    /** A strike on a spike as the client sends it: an attack click on the volume its key names. */
    static void strike(final FakePlayer p, final RecordView r, final String key) {
        new HammerPicks().picked(new PickEvent(p, new PickReport(HammerPicks.SCENE, r.identity(), key, PickButton.ATTACK, PickPhase.CLICK, 1,
                List.of(PickSample.hit(new Anchor.Face(r.target().members().get(0), OPEN, 0.5F, 0.5F), OPEN, 0, 0)))));
    }

    private static TraceStep.State trace(final String key) {
        final CompoundTag t = VeinTest.state(key, "trace");
        return t == null ? TraceStep.State.NONE : new TraceStep(id -> Optional.empty()).state().codec().parse(NbtOps.INSTANCE, t).getOrThrow();
    }

    private static int cover(final String key) {
        return java.util.BitSet.valueOf(trace(key).covered()).cardinality();
    }

    /** How far the farthest member's middle lies from the traced paths' points and the middles between them. */
    private static double farthest(final List<BlockPos> members, final List<List<Vec3>> paths) {
        double worst = 0;
        for (final BlockPos m : members) {
            final Vec3 c = Vec3.atCenterOf(m);
            double best = Double.MAX_VALUE;
            for (final List<Vec3> p : paths) {
                for (int i = 1; i < p.size(); i++) for (int k = 0; k <= 4; k++) best = Math.min(best, p.get(i - 1).lerp(p.get(i), k / 4.0).distanceTo(c));
            }
            worst = Math.max(worst, best);
        }
        return worst;
    }

    private static boolean gone(final ServerLevel level, final BlockPos at) {
        return members(at).stream().allMatch(m -> level.getBlockState(m).isAir());
    }

    private static boolean near(final OptionalDouble a, final double b) {
        return a != null && a.isPresent() && Math.abs(a.getAsDouble() - b) < 1e-6;
    }

    // ---- vein-order: spikes, a trace cut short by the first blow, every spike struck home -------------------------

    private static void order(final ServerLevel level, final String row) {
        final BlockPos at = vein(level, 12, Blocks.POLISHED_DIORITE);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        // the ideal places lie round the whole vein: some on faces rock still covers
        final List<Anchor.Face> ideals = spikes(key).ideals();
        if (ideals.size() != 3 || ideals.stream().allMatch(f -> f.face() == OPEN)) {
            CarveRows.fail(row, "the ideal places are not laid round the whole vein: " + ideals);
            return;
        }
        // three spikes bunched on one open block, none anywhere near the far side
        final BlockPos low = at;
        set(p, r, List.of(new Anchor.Face(low, OPEN, 0.1F, 0.1F), new Anchor.Face(low, OPEN, 0.5F, 0.5F), new Anchor.Face(low, OPEN, 0.9F, 0.9F)));
        final TraceStep.State web = trace(key);
        if (!open(level, at, "trace") || web.counts().isEmpty()) {
            CarveRows.fail(row, "no web to trace after the spikes: " + record(level, at).map(x -> x.steps().toString()).orElse("no record"));
            return;
        }
        final double far = farthest(members(at), web.paths());
        if (far > 2) {
            CarveRows.fail(row, "the web leaves a block " + far + " away: it does not wrap the vein");
            return;
        }
        // the spikes stand on one block, so two legs are short and one goes round the vein: a short one traced to its end,
        // then a bare hand's blows: refused, and the trace goes on
        final List<List<Vec3>> legs = new ArrayList<>(web.paths());
        legs.sort(java.util.Comparator.comparingInt(List::size));
        final List<Vec3> leg = legs.get(0);
        for (int i = 1; i < leg.size(); i++) {
            for (int k = 0; k <= 8; k++) Stint.engine().act(p, r.identity(), "trace", new TraceStep.Sample(3, leg.get(i - 1).lerp(leg.get(i), k / 8.0)));
        }
        strike(p, r, "p1");
        strike(p, r, "p1");
        if (!open(level, at, "trace")) {
            CarveRows.fail(row, "a bare hand's blows ended the trace: " + record(level, at).map(x -> x.steps().toString()).orElse("no record") + ", "
                    + cover(key) + " stations, legs of " + web.counts() + " points");
            return;
        }
        // half of the long leg, and let go: what was drawn stays, the next press somewhere else (0.11.0, the author's word)
        final int whole = cover(key);
        final List<Vec3> next = legs.get(legs.size() - 1);
        for (int i = 1; i < next.size() / 2; i++) {
            for (int k = 0; k <= 8; k++) Stint.engine().act(p, r.identity(), "trace", new TraceStep.Sample(4, next.get(i - 1).lerp(next.get(i), k / 8.0)));
        }
        final int half = cover(key);
        Stint.engine().act(p, r.identity(), "trace", new TraceStep.Sample(5, leg.get(0)));
        if (whole <= 0 || half < whole + 20 || cover(key) < half) {
            CarveRows.fail(row, "a leg let go halfway lost what was drawn: " + whole + " stations, " + half + " with the half, then " + cover(key));
            return;
        }
        // a pickaxe's blow warns, and the next ends the trace with what it has, and lands
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        strike(p, r, "p1");
        if (!open(level, at, "trace")) {
            CarveRows.fail(row, "one blow ended the trace with no warning");
            return;
        }
        strike(p, r, "p1");
        final double traced = step(level, at, "trace").flatMap(s -> s.score().isPresent() ? Optional.of(s.score().getAsDouble()) : Optional.empty()).orElse(-1.0);
        if (step(level, at, "trace").map(StepView::state).orElse(null) != StepState.PASSED || traced <= 0 || traced >= 0.95) {
            CarveRows.fail(row, "the first blow did not end the trace with its share: " + step(level, at, "trace"));
            return;
        }
        if (!open(level, at, "hammer") || !VeinTest.props(key, "spikes").get(1).startsWith("p1 struck")) {
            CarveRows.fail(row, "the blow that ended the trace did not land: " + VeinTest.props(key, "spikes"));
            return;
        }
        final double cut = (step(level, at, "spikes").orElseThrow().score().orElse(-1) + traced) / 2;
        // two blows a spike: one more each leaves one short, so nothing pops yet
        strike(p, r, "p1");
        strike(p, r, "p0");
        strike(p, r, "p2");
        strike(p, r, "p2");
        TestScore.SCORES.remove(key);
        CarveRows.later(row, 20, () -> {
            if (gone(level, at)) return "the vein popped with a spike one blow short";
            strike(p, record(level, at).orElseThrow(), "p0");
            CarveRows.later(row, 20, () -> {
                if (record(level, at).isPresent() || !gone(level, at)) return "the last blow did not pop the vein: " + record(level, at).map(x -> x.steps().toString()).orElse("no record");
                return near(TestScore.SCORES.get(key), cut) ? null : "the yield's score is " + TestScore.SCORES.get(key) + ", not the spikes' and the trace's mean " + cut;
            });
            return CarveRows.GOING_ON;
        });
    }

    // ---- vein-chisel: the web cut by clicks of a pickaxe until all of it is dark, then three strikes a spike (0.11.0) ------

    static ChiselStep.State line(final String key) {
        final CompoundTag t = VeinTest.state(key, "chisel");
        return t == null ? ChiselStep.State.NONE : new ChiselStep(id -> Optional.empty()).state().codec().parse(NbtOps.INSTANCE, t).getOrThrow();
    }

    /** A click at a point of the line, as the client sends it: the use button on the volume of the line's faces. */
    private static void click(final FakePlayer p, final RecordView r, final Vec3 at, final Direction face) {
        final Vec3 in = at.subtract(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        final BlockPos on = BlockPos.containing(in);
        final Anchor.Face a = dev.acemagex.heddle.api.AnchorFrames.faceAnchor(on, face, at);
        new ChiselPicks().picked(new PickEvent(p, new PickReport(ChiselPicks.SCENE, r.identity(), "faces", PickButton.USE, PickPhase.CLICK, 1,
                List.of(PickSample.hit(a, face, 0, 0)))));
    }

    /** The vein marked, its spikes set on one open block, the chisel open with its line; null when it did not get there. */
    static FakePlayer toChisel(final ServerLevel level, final String row, final BlockPos at) {
        final FakePlayer p = begin(level, row, at);
        if (p == null) return null;
        final RecordView r = record(level, at).orElseThrow();
        set(p, r, List.of(new Anchor.Face(at, OPEN, 0.1F, 0.1F), new Anchor.Face(at, OPEN, 0.5F, 0.5F), new Anchor.Face(at, OPEN, 0.9F, 0.9F)));
        if (open(level, at, "chisel") && !line(r.identity().asKey()).counts().isEmpty()) return p;
        CarveRows.fail(row, "no line to chisel after the spikes: " + record(level, at).map(x -> x.steps().toString()).orElse("no record"));
        return null;
    }

    /** Clicks along the line every half block, until {@code most} of it is cut or the step is over; how many clicks. */
    static int cut(final ServerLevel level, final FakePlayer p, final RecordView r, final BlockPos at, final double most) {
        final ChiselStep.State line = line(r.identity().asKey());
        int clicks = 0;
        int k = 0;
        for (final List<Vec3> path : line.paths()) {
            for (int i = 0; i < path.size(); i++, k++) {
                final Direction face = Direction.from3DDataValue(Math.min(5, line.faces().get(k)));
                final List<Vec3> places = i == 0 ? List.of(path.get(0)) : List.of(path.get(i - 1).lerp(path.get(i), 0.5), path.get(i));
                for (final Vec3 v : places) {
                    if (!open(level, at, "chisel") || line(r.identity().asKey()).share() >= most) return clicks;
                    Stint.engine().act(p, r.identity(), "chisel", new ChiselStep.Cut(v, face));
                    clicks++;
                }
            }
        }
        return clicks;
    }

    private static void chisel(final ServerLevel level, final String row) {
        final BlockPos at = vein(level, 16, Blocks.CUT_COPPER);
        final FakePlayer p = toChisel(level, row, at);
        if (p == null) return;
        final RecordView r = record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        final ChiselStep.State web = line(key);
        final Vec3 first = web.paths().get(0).get(0).lerp(web.paths().get(0).get(1), 0.5);
        final Direction face = Direction.from3DDataValue(web.faces().get(0));
        // a bare hand cuts nothing; a pickaxe's click cuts about a block of it; the same place again, and a place off the line, nothing
        click(p, r, first, face);
        if (line(key).clicks() != 0) {
            CarveRows.fail(row, "a bare hand cut the web");
            return;
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        click(p, r, first, face);
        final double length = java.util.Arrays.stream(web.layout().lengths()).sum();
        final double one = line(key).share() * length;
        if (line(key).clicks() != 1 || one < 0.5 || one > 4) {
            CarveRows.fail(row, "one click cut " + one + " blocks of " + length + " (" + line(key).clicks() + " clicks counted)");
            return;
        }
        click(p, r, first, face);
        // a block straight out from the longest leg's middle, which is still whole
        int leg = 0;
        for (int i = 1; i < web.counts().size(); i++) if (web.counts().get(i) > web.counts().get(leg)) leg = i;
        int before = 0;
        for (int i = 0; i < leg; i++) before += web.counts().get(i);
        final int mid = web.counts().get(leg) / 2;
        final Direction out = Direction.from3DDataValue(web.faces().get(before + mid));
        final Vec3 off = web.paths().get(leg).get(mid).add(out.getStepX(), out.getStepY(), out.getStepZ());
        Stint.engine().act(p, r.identity(), "chisel", new ChiselStep.Cut(off, out));
        if (line(key).clicks() != 1) {
            CarveRows.fail(row, "a click on a cut place, or a block off the line, cut something");
            return;
        }
        final double little = line(key).share();
        cut(level, p, r, at, 0.9);
        if (!open(level, at, "chisel") || line(key).share() <= little) {
            CarveRows.fail(row, "the chisel is not still open with most of the web cut: " + step(level, at, "chisel") + ", " + line(key).share());
            return;
        }
        cut(level, p, r, at, 2);
        if (step(level, at, "chisel").filter(s -> s.state() == StepState.PASSED && near(s.score(), 1)).isEmpty() || !open(level, at, "hammer")) {
            CarveRows.fail(row, "the whole web cut did not pass the chisel with 1: " + step(level, at, "chisel") + ", " + line(key).share());
            return;
        }
        final double cut = (step(level, at, "spikes").orElseThrow().score().orElse(-1) + 1) / 2;
        // three strikes a spike: each sinks it a third, and nothing is home after two
        for (int k = 0; k < 2; k++) for (final String s : List.of("p0", "p1", "p2")) strike(p, r, s);
        final String struck = VeinTest.props(key, "spikes").get(0);
        if (!struck.startsWith("p0 struck")) {
            CarveRows.fail(row, "after two strikes the spike reads " + struck);
            return;
        }
        TestScore.SCORES.remove(key);
        CarveRows.later(row, 20, () -> {
            if (gone(level, at)) return "the vein popped after two strikes a spike";
            for (final String s : List.of("p0", "p1", "p2")) strike(p, record(level, at).orElseThrow(), s);
            CarveRows.later(row, 20, () -> !gone(level, at) || record(level, at).isPresent() ? "the third strikes did not pop the vein"
                    : near(TestScore.SCORES.get(key), cut) ? null : "the yield's score is " + TestScore.SCORES.get(key) + ", not the mean of the spikes' and 1, " + cut);
            return CarveRows.GOING_ON;
        });
    }

    // ---- vein-chisel-early: the hammer's second blow ends the chisel with the share cut -----------------------------

    private static void chiselEarly(final ServerLevel level, final String row) {
        final BlockPos at = vein(level, 17, Blocks.CUT_COPPER);
        final FakePlayer p = toChisel(level, row, at);
        if (p == null) return;
        final RecordView r = record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        cut(level, p, r, at, 0.4);
        final double share = line(key).share();
        strike(p, r, "p0");
        if (!open(level, at, "chisel") || share < 0.4 || share > 0.8) {
            CarveRows.fail(row, "one blow ended the chisel with no warning, or the share is odd: " + share);
            return;
        }
        strike(p, r, "p0");
        if (!open(level, at, "hammer") || !step(level, at, "chisel").map(s -> near(s.score(), share)).orElse(false)) {
            CarveRows.fail(row, "the second blow did not end the chisel with its share " + share + ": " + step(level, at, "chisel"));
            return;
        }
        final double spikes = step(level, at, "spikes").orElseThrow().score().orElse(-1);
        for (final String s : List.of("p0", "p0", "p1", "p1", "p1", "p2", "p2", "p2")) strike(p, r, s);
        TestScore.SCORES.remove(key);
        CarveRows.later(row, 20, () -> !gone(level, at) ? "the vein did not pop"
                : near(TestScore.SCORES.get(key), (spikes + share) / 2) ? null : "the yield's score is " + TestScore.SCORES.get(key) + ", not the mean of " + spikes + " and " + share);
    }

    // ---- vein-web-gone: no web can be laid, so the trace is passed over and the spikes alone score -------------------

    private static void webGone(final ServerLevel level, final String row) {
        final BlockPos at = vein(level, 13, Blocks.POLISHED_GRANITE);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        set(p, r, List.copyOf(spikes(key).ideals()));
        if (!open(level, at, "hammer") || step(level, at, "trace").map(StepView::state).orElse(null) != StepState.PASSED) {
            CarveRows.fail(row, "with no web to trace the stint does not go on: " + record(level, at).map(x -> x.steps().toString()).orElse("no record"));
            return;
        }
        for (final String s : List.of("p0", "p1", "p2")) strike(p, r, s);
        TestScore.SCORES.remove(key);
        CarveRows.later(row, 20, () -> !gone(level, at) ? "the vein did not pop"
                : near(TestScore.SCORES.get(key), 1) ? null : "the yield's score is " + TestScore.SCORES.get(key) + ", not the spikes' own 1");
    }

    // ---- vein-clock: the clock runs out in the trace, across a restart; the vein waits to be hammered, for nothing ---

    private static void clock(final ServerLevel level, final String row) {
        final BlockPos at = vein(level, 14, Blocks.SMOOTH_SANDSTONE);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        set(p, r, List.copyOf(spikes(key).ideals()));
        if (!open(level, at, "trace")) {
            CarveRows.fail(row, "no trace after the spikes");
            return;
        }
        // the record read back from its file while the clock runs, as after a restart: nobody holds it then
        Stint.restartForTest();
        CarveRows.later(row, 20, () -> {
            if (!open(level, at, "trace")) return "the trace ended before its clock ran out";
            CarveRows.later(row, 50, () -> {
                final Engine e = Stint.engine();
                if (!open(level, at, "hammer") || gone(level, at)) return "past the clock the vein does not wait to be hammered: " + record(level, at).map(x -> x.steps().toString()).orElse("no record");
                CarveRows.mark(e, p, at, OPEN);
                for (final String s : List.of("p0", "p1", "p2")) strike(p, record(level, at).orElseThrow(), s);
                TestScore.SCORES.remove(key);
                CarveRows.later(row, 20, () -> !gone(level, at) ? "the vein did not pop after the clock"
                        : near(TestScore.SCORES.get(key), 0) ? null : "the yield's score is " + TestScore.SCORES.get(key) + " after the clock ran out, not 0");
                return CarveRows.GOING_ON;
            });
            return CarveRows.GOING_ON;
        });
    }

    // ---- vein-clock-kept: the last blow lands in time, its pop ends after the clock would have ------------------------

    private static void clockKept(final ServerLevel level, final String row) {
        final BlockPos at = vein(level, 15, Blocks.SMOOTH_RED_SANDSTONE);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        set(p, r, List.copyOf(spikes(key).ideals()));
        // played once with the clock run out and set back by an operator: the new stint owes the old clock nothing
        final dev.acemagex.stint.record.Rec rec = Stint.engine().file().get(r.identity()).orElseThrow();
        rec.clockOut = true;
        Stint.engine().end(rec, dev.acemagex.stint.api.StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.empty());
        CarveRows.mark(Stint.engine(), p, at, OPEN);
        if (!open(level, at, "spikes") || rec.clock.isPresent() || rec.clockOut) {
            CarveRows.fail(row, "a reset left the last stint's clock on the record");
            return;
        }
        set(p, r, List.copyOf(spikes(key).ideals()));
        strike(p, r, "p0");
        for (final String s : List.of("p0", "p1", "p2")) strike(p, r, s);
        TestScore.SCORES.remove(key);
        // the clock is 40 ticks and the spikes take 40 to sink: the pop comes at or after the clock's end
        CarveRows.later(row, 70, () -> !gone(level, at) ? "the vein did not pop"
                : near(TestScore.SCORES.get(key), 0.5) ? null : "the yield's score is " + TestScore.SCORES.get(key) + ", not the spikes' 1 and the trace's 0 together");
    }
}
