package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Sessions;
import dev.acemagex.stint.step.ChiselStep;
import dev.acemagex.stint.step.Spread;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Stint 0.13.0's rows for a cut that spreads (docs/api-sketch-0.13.md, section 1): {@link VeinRows}' vein on
 * {@code stint:test/spread}, whose chunks go slowly ({@value #TICKS} ticks each), so there is time to look. Internal: test only.
 */
final class SpreadRows {

    private static final Block VEIN = Blocks.WAXED_CUT_COPPER;
    private static final int SLOT = 10;
    private static final int TICKS = 10;
    private static final Spread.Pace PACE = new Spread.Pace(0.125, TICKS, Optional.empty(), 0);

    private SpreadRows() {
    }

    /** Runs a row by name; false when there is none. */
    static boolean run(final ServerLevel level, final String row) {
        switch (row) {
            case "chisel-spread" -> spread(level, row);
            case "chisel-wait" -> waits(level, row);
            case "chisel-wait-blow" -> blow(level, row);
            case "chisel-spread-left" -> left(level, row);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** The vein at its chisel, a pickaxe in hand; null when it did not get there. */
    private static FakePlayer begin(final ServerLevel level, final String row, final BlockPos at) {
        for (final BlockPos m : VeinRows.members(at)) Stint.engine().file().at(level.dimension(), m).ifPresent(Stint.engine()::prune);
        VeinRows.lay(level, at, VEIN);
        final FakePlayer p = VeinRows.toChisel(level, row, at);
        if (p != null) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        return p;
    }

    private static CompoundTag shown(final RecordView r) {
        final Rec rec = Stint.engine().file().get(r.identity()).orElseThrow();
        for (int i = 0; i < rec.steps.size(); i++) if (rec.steps.get(i).id.equals("chisel")) return Stint.engine().shown(rec, i).orElseGet(CompoundTag::new);
        return new CompoundTag();
    }

    private static int spreads(final RecordView r) {
        return shown(r).getList("spreads", Tag.TAG_COMPOUND).size();
    }

    /** When the line is dark to its last chunk. */
    private static long end(final ChiselStep.State line) {
        return line.spreads().stream().mapToLong(s -> s.end(line.layout(), PACE)).max().orElse(0);
    }

    // ---- chisel-spread: a click counts at once and is shown spreading; a second beside it; two blows end both steps' wait ------

    private static void spread(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, SLOT);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        final long now = Stint.engine().now();
        final ChiselStep.State none = VeinRows.line(key);
        final List<Vec3> leg = none.paths().get(0);
        final Direction face = Direction.from3DDataValue(Math.min(5, none.faces().get(0)));
        final Vec3 first = leg.get(0).lerp(leg.get(1), 0.5);
        Stint.engine().act(p, r.identity(), "chisel", new ChiselStep.Cut(first, face));
        final ChiselStep.State one = VeinRows.line(key);
        final BitSet cut = BitSet.valueOf(one.cut());
        if (cut.isEmpty() || one.share() <= 0 || one.spreads().size() != 1) {
            CarveRows.fail(row, "a click did not count at once with one spread kept: " + one.share() + ", " + one.spreads());
            return;
        }
        final Spread s = one.spreads().get(0);
        final BitSet dark = Spread.dark(one.layout(), cut, one.spreads(), PACE, now);
        if (s.start() != now || !s.stations().equals(cut) || dark.isEmpty() || dark.cardinality() >= cut.cardinality()) {
            CarveRows.fail(row, "the spread is not of this click from now on: " + s + " at " + now + ", " + dark.cardinality() + " of " + cut.cardinality() + " dark");
            return;
        }
        // what a client is told: the same spread, its pace from the file, the uneven dark
        final CompoundTag t = shown(r);
        final Spread.Pace pace = Spread.pace(t.getCompound("pace"));
        final List<Tag> told = List.copyOf(t.getList("spreads", Tag.TAG_COMPOUND));
        if (told.size() != 1 || !Spread.read((CompoundTag) told.get(0)).equals(s) || pace.ticks() != TICKS || pace.particles() != 2 || Math.abs(pace.chunk() - 0.125) > 1e-9
                || !pace.sound().map(Object::toString).equals(Optional.of("minecraft:block.lantern.hit")) || Math.abs(t.getFloat("grain") - 0.3F) > 1e-6) {
            CarveRows.fail(row, "a client is told " + told + " at " + pace + ", grain " + t.getFloat("grain"));
            return;
        }
        // another click while the first still runs, half a chunk before its end, so that the second outlasts it
        CarveRows.later(row, (int) (s.end(one.layout(), PACE) - now) - TICKS / 2, () -> {
            // the line's point farthest from the first click: the legs run close together, so another leg is not enough
            final Vec3 far = none.paths().stream().flatMap(List::stream).max(java.util.Comparator.comparingDouble(v -> v.distanceTo(first))).orElseThrow();
            Stint.engine().act(p, r.identity(), "chisel", new ChiselStep.Cut(far, face));
            final ChiselStep.State two = VeinRows.line(key);
            if (two.clicks() != 2 || two.spreads().size() != 2 || spreads(r) != 2) return "a click during a spread: " + two.clicks() + " counted, " + two.spreads().size() + " spreads, " + spreads(r) + " shown";
            // the first is over while the second runs, and no one is told of it any more
            CarveRows.later(row, (int) (s.end(two.layout(), PACE) - Stint.engine().now()), () -> {
                if (spreads(r) != 1) return spreads(r) + " spreads shown once the first was over";
                VeinRows.strike(p, r, "p0");
                VeinRows.strike(p, r, "p0");
                if (!VeinRows.open(level, at, "hammer")) return "two blows during a spread did not end the chisel";
                return spreads(r) == 1 ? null : "the spread is not shown once its step is over";
            });
            return CarveRows.GOING_ON;
        });
    }

    // ---- chisel-wait: the last click's spread runs out before the hammer opens ------------------------------------------

    private static void waits(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, SLOT);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        VeinRows.cut(level, p, r, at, 1);
        final long end = end(VeinRows.line(key));
        if (!VeinRows.open(level, at, "chisel") || VeinRows.line(key).share() < 1 || end <= Stint.engine().now() + TICKS) {
            CarveRows.fail(row, "the chisel did not wait for its last spread: " + r.steps() + ", " + VeinRows.line(key).share() + ", over at " + end);
            return;
        }
        if (VeinRows.line(key).spreads().size() != 8) {
            CarveRows.fail(row, VeinRows.line(key).spreads().size() + " spreads kept of " + VeinRows.line(key).clicks() + " clicks, not the last 8");
            return;
        }
        CarveRows.later(row, (int) (end - Stint.engine().now()) - 2, () -> {
            if (!VeinRows.open(level, at, "chisel")) return "the chisel passed before its last spread was over";
            CarveRows.later(row, 4, () -> passed(level, at));
            return CarveRows.GOING_ON;
        });
    }

    private static String passed(final ServerLevel level, final BlockPos at) {
        final var step = VeinRows.record(level, at).flatMap(x -> CarveRows.step(x, "chisel"));
        return step.isPresent() && step.get().state() == StepState.PASSED && step.get().score().orElse(0) > 1 - 1e-6 ? null : "its last spread over, the chisel stands at " + step;
    }

    // ---- chisel-wait-blow: the web is cut, so the first blow goes through while its last spread still runs --------------------

    private static void blow(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, SLOT);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        VeinRows.cut(level, p, r, at, 1);
        if (!VeinRows.open(level, at, "chisel") || end(VeinRows.line(key)) <= Stint.engine().now()) {
            CarveRows.fail(row, "no spread was left to strike in: " + VeinRows.record(level, at).map(x -> x.steps().toString()).orElse("no record"));
            return;
        }
        VeinRows.strike(p, r, "p0");
        final String not = passed(level, at);
        if (not != null || !VeinRows.open(level, at, "hammer") || !VeinTest.props(key, "spikes").get(0).startsWith("p0 struck")) {
            CarveRows.fail(row, "the first blow on a finished web did not go through: " + VeinTest.props(key, "spikes") + ", " + not);
            return;
        }
        CarveRows.ok(row);
    }

    // ---- chisel-spread-left: its player goes and the server restarts in the middle of the last spread ------------------------

    private static void left(final ServerLevel level, final String row) {
        final BlockPos at = CarveRows.place(level, SLOT);
        final FakePlayer p = begin(level, row, at);
        if (p == null) return;
        final RecordView r = VeinRows.record(level, at).orElseThrow();
        final String key = r.identity().asKey();
        VeinRows.cut(level, p, r, at, 1);
        final ChiselStep.State line = VeinRows.line(key);
        final long end = end(line);
        if (line.spreads().isEmpty() || end <= Stint.engine().now()) {
            CarveRows.fail(row, "no spread was running to keep: " + line.spreads().size() + " kept, over at " + end);
            return;
        }
        HeddleApi.activities().get(p, Sessions.KIND, key).ifPresent(dev.acemagex.heddle.api.Activity::end);
        Stint.restartForTest();
        final ChiselStep.State back = VeinRows.line(key);
        if (!VeinRows.open(level, at, "chisel") || back.share() < 1 || !back.spreads().equals(line.spreads())) {
            CarveRows.fail(row, "read back in the middle of a spread: " + back.share() + " cut, " + back.spreads().size() + " spreads of " + line.spreads().size());
            return;
        }
        CarveRows.later(row, (int) (end - Stint.engine().now()) + 2, () -> passed(level, at));
    }
}
