package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.ShapeHit;
import dev.acemagex.stint.step.CarveDrag;
import dev.acemagex.stint.step.CarveFrames;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.heddle.api.CellReplay;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A held drag across a workpiece, frame by frame, as a client makes it (B-190): the crosshair moves from one point to
 * another at a frame rate, Stint's aim meets the cells as drawn (the confirmed grid less this client's predictions), the
 * chip is decided, its cells predicted at once, and the chip handed to the server with the hit Heddle would report.
 * {@link Order} says which hit that is: the hover of this frame's ray (0.7.2's order: carving's frame after the
 * picker's pass) or of the frame before, taken just after the last chip (0.7.1's: carving's frame a pass early).
 * {@code guarded} chips through {@link CarveFrames}; otherwise by the drag rule alone, with the hover of the frame before
 * 0.7.1's own rule, which took every face it laid bare for a new one but the one met right after a chip. The server's half
 * is the caller's: a plain test replays on its own grid, the console row {@code carve-drag} through the pick path on a
 * real workpiece. Test code (the test switch's), pure.
 */
public final class CarveSweep {

    public enum Order { HOVER_NOW, HOVER_BEFORE }

    /** A flick of the mouse over a whole face: two frames at 60 a second, so the hover of the frame before is farther from the chip than the server takes. */
    public static final double FLICK = 0.034;

    /**
     * The player walking during a sweep, {@code perTick} (blocks) each tick, the look held as it would be standing still.
     * {@code aheadAfter} is 0.12.1's client (B-204): what the ray meets after a chip read from where the eye is at the tick's
     * end, not where it was when the chip was decided, and every other face the stroke laid bare taken for a new one.
     */
    public record Walk(Vec3 perTick, boolean aheadAfter) {
        public static final Walk NONE = new Walk(Vec3.ZERO, false);
    }

    /** What a sweep did: chips handed over, chips the server refused, and whether the cells drawn match the server's at the end. */
    public record Result(int chips, int refused, boolean agrees) { }

    private CarveSweep() {
    }

    /**
     * Sweeps from {@code from} to {@code to} (points in the grid's frame, in blocks) over {@code seconds} at {@code fps},
     * the eye at {@code eye} (the grid's frame, in blocks), chips of {@code size}. {@code replay} replays one sample on the
     * server and answers how many of its chips were refused; {@code server} is the server's grid after it.
     */
    public static Result run(final CellGrid start, final Vec3 eye, final Vec3 from, final Vec3 to, final int fps, final double seconds, final int size,
                             final Order order, final boolean guarded, final CellReplay.ReplayLimits limits, final BlockPos anchor,
                             final ToIntFunction<PickSample> replay, final Supplier<CellGrid> server) {
        return run(start, eye, from, to, fps, seconds, size, order, guarded, limits, anchor, replay, server, Walk.NONE);
    }

    /** As the sweep above, the player walking meanwhile. */
    public static Result run(final CellGrid start, final Vec3 eye, final Vec3 from, final Vec3 to, final int fps, final double seconds, final int size,
                             final Order order, final boolean guarded, final CellReplay.ReplayLimits limits, final BlockPos anchor,
                             final ToIntFunction<PickSample> replay, final Supplier<CellGrid> server, final Walk walk) {
        final CellGrid drawn = start.copy();
        final CarveFrames frames = new CarveFrames();
        final CarveDrag raw = new CarveDrag();
        final int[] chips = {0};
        final int[] refused = {0};
        CarveDrag.Pair before = null;
        final int n = (int) Math.round(fps * seconds);
        for (int i = 0; i <= n; i++) {
            final long millis = Math.round(i * 1000.0 / fps);
            final double f = n == 0 ? 0 : i / (double) n;
            final Vec3 look = from.add(to.subtract(from).scale(f)).subtract(eye).normalize();
            final double ticks = i * 20.0 / fps;
            final Vec3 at = eye.add(walk.perTick().scale(ticks));
            final Supplier<Optional<ShapeHit>> aim = () -> clip(drawn, at, look);
            final CarveDrag.Pair pair = aim.get().map(CarveSweep::pair).orElse(null);
            final CarveDrag.Pair hover = order == Order.HOVER_NOW || i == 0 ? pair : before;
            final Predicate<ShapeHit> take = a -> {
                final CellChip chip = new CellChip(a.part(), a.face(), Carving.tag(size, a.face(), a.point().scale(drawn.resolution())));
                final CarveDrag.Pair hit = hover != null ? hover : pair;
                final PickSample s = PickSample.hit(new Anchor.Face(anchor, hit.face(), 0.5F, 0.5F), hit.face(), hit.cell(), (int) millis).withChips(List.of(chip));
                final IntList cells = Carving.cells(drawn, chip);
                if (!cells.isEmpty()) drawn.remove(new IntArrayList(cells));
                refused[0] += replay.applyAsInt(s);
                chips[0]++;
                return true;
            };
            if (guarded && i > 0 && !walk.aheadAfter()) {
                frames.drag(aim, CarveSweep::pair, hover, true, false, millis, take);
            } else {
                final boolean chip = guarded ? i == 0 ? frames.press(pair, hover, limits, walk.aheadAfter() ? null : start, millis) : frames.frame(pair, hover, true, false, millis)
                        : i == 0 ? raw.press(pair) : raw.frame(pair, true, false, order == Order.HOVER_NOW && CarveFrames.uncovered(start, pair));
                if (chip && take.test(aim.get().orElseThrow())) {
                    final Vec3 then = walk.aheadAfter() ? eye.add(walk.perTick().scale(Math.floor(ticks) + 1)) : at;
                    final CarveDrag.Pair after = clip(drawn, then, look).map(CarveSweep::pair).orElse(null);
                    if (guarded) frames.chipped(after);
                    else raw.chipped(after);
                }
            }
            // the picker's pass of this frame, after the chip: what the frame after sees as "the frame before's" hover
            before = aim.get().map(CarveSweep::pair).orElse(null);
        }
        return new Result(chips[0], refused[0], drawn.mask().equals(server.get().mask()));
    }

    private static CarveDrag.Pair pair(final ShapeHit h) {
        return new CarveDrag.Pair(h.part(), h.face());
    }

    /** The ray from the eye along {@code look}, 4.5 blocks, against the cells as drawn (the grid's frame, in blocks). */
    static Optional<ShapeHit> clip(final CellGrid drawn, final Vec3 eye, final Vec3 look) {
        return new PickShape.Cells(drawn.snapshot()).clip(eye, eye.add(look.scale(4.5)));
    }
}
