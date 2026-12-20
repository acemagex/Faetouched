package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellReplay;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Which frames of a held stroke take a chip (B-190, Stint 0.7.2), so that every chip a client shows as taken is one its
 * server keeps. On top of the drag rule ({@link CarveDrag}) two conditions, the client's halves of the server's replay
 * checks ({@link CellReplay}):
 * <ul>
 * <li><b>The hover agrees.</b> Heddle reports each chip with the hit its picker holds when the chip is handed over
 * ({@code Picks.chip}), and the server refuses a chip more than {@link CellReplay.ReplayLimits#fromHit()} cells from it.
 * A chip is taken only when that hover names the very cell and face aimed at. 0.7.1 decided its chips before the
 * picker's pass of the frame, so the hover sent was the frame before's, taken just after the last chip and often deep
 * in the hole it had opened: the server refused the chip, then every chip made through the cells it had predicted gone
 * ({@code FACE_COVERED}), and those cells came back when their predictions ended (the author, 2026-12-14).</li>
 * <li><b>The rate.</b> At most the server's {@link CellReplay.ReplayLimits#perSecond()} chips a second over the stroke,
 * with a second's worth at its start, counted from this client's press, which comes no earlier than Heddle's.</li>
 * </ul>
 * A frame that would chip but fails either takes nothing and remembers nothing, so the next frame tries again.
 * <p>A held frame reads the aim through one supplier, before its chip and after it ({@link #drag}; B-204, 0.12.2), so
 * both are the eye of one moment. Until 0.12.1 the client read the second at the end of the tick, up to a whole tick of
 * walking further on: the face just uncovered was not the one remembered, and the next frame chipped it. Pure, in
 * a common package so a plain test and the console row {@code carve-drag} run it; the client keeps one.
 */
public final class CarveFrames {

    private final CarveDrag drag = new CarveDrag();
    private CellReplay.ReplayLimits limits = CellReplay.ReplayLimits.NONE;
    /** The cells as they stood at the press. */
    private CellGrid start;
    private long pressMillis;
    private int taken;

    /** The press: whether to chip the cell aimed at, its bounds the server's for this piece. {@code hover}: the picker's now; {@code cells}: as the player sees them, before this chip, kept as they are (null: no face counts as laid bare by the stroke). */
    public boolean press(final CarveDrag.Pair aim, final CarveDrag.Pair hover, final CellReplay.ReplayLimits bounds, final CellGrid cells, final long nowMillis) {
        start = cells;
        limits = Objects.requireNonNull(bounds, "bounds");
        pressMillis = nowMillis;
        taken = 0;
        return drag.press(aim) && kept(aim, hover, nowMillis);
    }

    /** A frame with the button held: whether to chip the cell aimed at now. */
    public boolean frame(final CarveDrag.Pair aim, final CarveDrag.Pair hover, final boolean moved, final boolean predicting, final long nowMillis) {
        return drag.frame(aim, moved, predicting, uncovered(start, aim)) && kept(aim, hover, nowMillis);
    }

    /** Whether a cell that stood at the press covered this face: the stroke has laid it bare since. */
    public static boolean uncovered(final CellGrid start, final CarveDrag.Pair p) {
        if (start == null || p == null) return false;
        return start.solid(start.x(p.cell()) + p.face().getStepX(), start.y(p.cell()) + p.face().getStepY(), start.z(p.cell()) + p.face().getStepZ());
    }

    /**
     * A frame with the button held, whole: decides on the cell aimed at, takes its chip, and remembers what the same ray
     * meets past it. {@code aim} must read one moment however often it is asked: it is asked again after the chip.
     * {@code take} chips, and answers false when no chip went out.
     */
    public <A> void drag(final Supplier<Optional<A>> aim, final Function<A, CarveDrag.Pair> pair, final CarveDrag.Pair hover, final boolean moved,
                         final boolean predicting, final long nowMillis, final Predicate<A> take) {
        final Optional<A> at = aim.get();
        if (!frame(at.map(pair).orElse(null), hover, moved, predicting, nowMillis)) return;
        if (take.test(at.get())) chipped(aim.get().map(pair).orElse(null));
    }

    /** A chip was taken; {@code after}: the pair the ray meets past it, from the eye the chip was decided at. */
    public void chipped(final CarveDrag.Pair after) {
        taken++;
        drag.chipped(after);
    }

    /** Whether the server would keep a chip at {@code aim} reported with {@code hover}, as far as this client can tell. */
    boolean kept(final CarveDrag.Pair aim, final CarveDrag.Pair hover, final long nowMillis) {
        if (aim == null || !aim.equals(hover)) return false;
        if (limits.perSecond() <= 0) return true;
        return taken + 1 <= limits.perSecond() * (1.0 + Math.max(0, nowMillis - pressMillis) / 1000.0);
    }

    public int taken() {
        return taken;
    }
}
