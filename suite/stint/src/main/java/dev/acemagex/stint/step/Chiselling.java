package dev.acemagex.stint.step;

import java.util.BitSet;
import net.minecraft.world.phys.Vec3;

/**
 * The chisel's rules (0.11.0, docs/api-sketch-0.11.md, section 1): which stations of a line a click cuts. Pure; the
 * stations are {@link Tracing.Layout}'s, spaced by the reach ({@link #spacing}), not by the tolerance.
 */
public final class Chiselling {

    /** Stations in one reach: fine enough that a cut ends where its reach does, and that a sliver can be told. */
    static final int PER_REACH = 16;
    /** The share of the reach under which an uncut stretch beside a cut one goes with it. */
    static final double SLIVER = 0.25;

    private Chiselling() {
    }

    /** How far apart the stations lie for a reach. */
    public static double spacing(final double reach) {
        return reach / PER_REACH;
    }

    /**
     * One click: every station within half the reach, straight distance, of the line's point nearest the click, on every
     * path, so two legs on one line are cut together, and always the station clicked, at every pass of the line through
     * the place (a reload may ask for a reach shorter than the stations lie apart); then the slivers left beside a cut. Returns the place cut, or null
     * when the click is farther than {@code tolerance} from the line or nothing there was still uncut.
     */
    public static Vec3 cut(final Tracing.Layout layout, final BitSet cut, final Vec3 click, final double reach, final double tolerance) {
        final Tracing.Nearest n = Tracing.nearest(layout, click);
        if (n.path() < 0 || n.distance() > tolerance) return null;
        final Vec3 at = Tracing.at(layout, n.path(), n.along());
        final Vec3[] middles = Tracing.middles(layout);
        final BitSet clicked = Tracing.through(layout, at);
        boolean any = false;
        for (int i = 0; i < middles.length; i++) {
            if (cut.get(i) || !clicked.get(i) && middles[i].distanceTo(at) > reach / 2 + 1e-6) continue;
            cut.set(i);
            any = true;
        }
        if (!any) return null;
        slivers(layout, cut, reach * SLIVER);
        return at;
    }

    /** Cuts each uncut stretch shorter than {@code least} that a cut one bounds, its other side cut too or the path's end. */
    static void slivers(final Tracing.Layout layout, final BitSet cut, final double least) {
        for (int p = 0; p < layout.paths().size(); p++) {
            final int from = layout.first()[p];
            final int to = from + layout.count()[p];
            int i = cut.nextClearBit(from);
            while (i < to) {
                final int set = cut.nextSetBit(i);
                final int end = set < 0 ? to : Math.min(to, set);
                final boolean beside = i > from || end < to;
                if (beside && (end - i) * layout.spacing() < least - 1e-9) cut.set(i, end);
                i = cut.nextClearBit(end);
            }
        }
    }
}
