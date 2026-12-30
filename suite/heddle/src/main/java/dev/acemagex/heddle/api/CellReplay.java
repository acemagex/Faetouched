package dev.acemagex.heddle.api;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Replays a held sample's chips against the grid a handler keeps (suite/heddle/docs/scenes-picking-and-effects.md): the client asks, the
 * server decides. For each chip in order, refused when its cell is outside the grid or not solid, its face (in the
 * grid's frame) not open now, the centre of that face farther than the reach plus the slack from the eye, farther than
 * {@link ReplayLimits#fromHit()} cells from the sample's hit cell, past {@link ReplayLimits#perSecond()} for the stroke,
 * or when the change would pass {@link CellChanges#MAX_CELLS}; each chip kept is handed to {@code take}, which names the
 * cells it removes (a cube, for carving), and they are gone at once for the next chip. All the kept chips' cells are
 * removed as one change (one version step). It never throws on anything a client sent. Implemented by Heddle only.
 *
 * <p>Since 0.13.0.
 */
public final class CellReplay {

    /** The slack a chip's face may lie past the reach, as a pick's sample may (suite/heddle/docs/scenes-picking-and-effects.md: "within your reach plus 1 block"). */
    public static final double SLACK = 1.0;

    private CellReplay() {
    }

    /** What a replay did: the change to send to the watchers (empty when nothing was kept) and each refused chip with its reason. */
    public record Replayed(CellChanges changes, List<Refusal> refused) {
        public Replayed {
            Objects.requireNonNull(changes, "changes");
            refused = List.copyOf(refused);
        }
    }

    /** A chip refused, and why. */
    public record Refusal(CellChip chip, Reason reason) { }

    /** Why a chip was refused. <b>Not frozen:</b> a switch over it needs a default branch. */
    public enum Reason { OUTSIDE, EMPTY, FACE_COVERED, OUT_OF_REACH, FAR_FROM_HIT, RATE, LIMIT }

    /**
     * The bounds a mod chooses (Stint's call; the analyst's check, finding 10): a chip at most {@code fromHit} cells (each
     * way) from its sample's hit cell, and at most {@code perSecond} chips kept a second over a stroke, with a second's
     * worth allowed at its start. 0 means no bound.
     */
    public record ReplayLimits(int fromHit, int perSecond) {
        public static final ReplayLimits NONE = new ReplayLimits(0, 0);

        public ReplayLimits {
            if (fromHit < 0 || perSecond < 0) throw new IllegalArgumentException("a bound is 0 (none) or more");
        }
    }

    /** The chips kept so far in one held stroke, for the rate bound: a mod keeps one per open stroke. Implemented by Heddle only. */
    public static final class StrokeTally {
        private int kept;

        public int kept() {
            return kept;
        }
    }

    /**
     * Replays one sample's chips. The sample's {@code part} is its hit cell (a cell pick's); {@code where} places the
     * grid in the world now ({@link Targets#cellWorld}).
     */
    public static Replayed replay(final CellGrid grid, final PickSample sample, final CellWorld where, final Vec3 eye, final double reach,
                                  final ReplayLimits limits, final StrokeTally tally, final Function<CellChip, IntList> take) {
        final IntOpenHashSet gone = new IntOpenHashSet();
        final IntArrayList order = new IntArrayList();
        final List<Refusal> refused = new ArrayList<>();
        boolean full = false;
        for (final CellChip chip : sample.chips()) {
            if (full) {
                refused.add(new Refusal(chip, Reason.LIMIT));
                continue;
            }
            final Reason why = check(grid, gone, chip, sample, where, eye, reach, limits, tally);
            if (why != null) {
                refused.add(new Refusal(chip, why));
                continue;
            }
            final IntList cells = take.apply(chip);
            final IntArrayList now = new IntArrayList();
            for (int i = 0; i < cells.size(); i++) {
                final int c = cells.getInt(i);
                if (grid.solid(c) && !gone.contains(c) && !now.contains(c)) now.add(c);
            }
            if (order.size() + now.size() > CellChanges.MAX_CELLS) {
                full = true;
                refused.add(new Refusal(chip, Reason.LIMIT));
                continue;
            }
            for (int i = 0; i < now.size(); i++) {
                gone.add(now.getInt(i));
                order.add(now.getInt(i));
            }
            tally.kept++;
        }
        return new Replayed(order.isEmpty() ? CellChanges.none(grid.id(), grid.version()) : grid.remove(order), refused);
    }

    private static Reason check(final CellGrid grid, final IntOpenHashSet gone, final CellChip chip, final PickSample sample, final CellWorld where,
                                final Vec3 eye, final double reach, final ReplayLimits limits, final StrokeTally tally) {
        final int c = chip.cell();
        if (!grid.inside(c)) return Reason.OUTSIDE;
        if (!grid.solid(c) || gone.contains(c)) return Reason.EMPTY;
        final Direction f = chip.face();
        final int x = grid.x(c);
        final int y = grid.y(c);
        final int z = grid.z(c);
        final int nx = x + f.getStepX();
        final int ny = y + f.getStepY();
        final int nz = z + f.getStepZ();
        if (grid.solid(nx, ny, nz) && !gone.contains(grid.index(nx, ny, nz))) return Reason.FACE_COVERED;
        final Vec3 centre = where.toWorld(new Vec3(x + 0.5 + f.getStepX() * 0.5, y + 0.5 + f.getStepY() * 0.5, z + 0.5 + f.getStepZ() * 0.5));
        if (centre.distanceTo(eye) > reach + where.slack() + SLACK) return Reason.OUT_OF_REACH;
        if (limits.fromHit() > 0) {
            if (sample.at().isEmpty() || !grid.inside(sample.part())) return Reason.FAR_FROM_HIT;
            final int h = sample.part();
            final int d = Math.max(Math.abs(x - grid.x(h)), Math.max(Math.abs(y - grid.y(h)), Math.abs(z - grid.z(h))));
            if (d > limits.fromHit()) return Reason.FAR_FROM_HIT;
        }
        if (limits.perSecond() > 0) {
            final double allowed = limits.perSecond() * (1.0 + sample.millis() / 1000.0);
            if (tally.kept + 1 > allowed) return Reason.RATE;
        }
        return null;
    }
}
