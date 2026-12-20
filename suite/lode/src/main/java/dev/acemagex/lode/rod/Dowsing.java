package dev.acemagex.lode.rod;

import dev.acemagex.lode.api.VeinRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Which vein a dowsing rod is drawn to (B-173): the rule alone, over a stand-in for the world, so the plain tests read it
 * as the game does. {@link DowsingServer} gives it the records of the loaded chunks round a player.
 */
public final class Dowsing {

    /** A vein already pointed at is kept until another is nearer by more than this many blocks, so the rods do not flick. */
    public static final double KEEP = 4.0;

    private Dowsing() {
    }

    /** What the rod is drawn to: a vein's centre block, or none; and whether the player stands over that vein. */
    public record Choice(BlockPos target, boolean over, BlockPos second) {
        public static final Choice NONE = new Choice(null, false, null);

        /** A choice with no second vein. */
        public Choice(final BlockPos target, final boolean over) {
            this(target, over, null);
        }
    }

    /** The world as the rule reads it. */
    public interface World {
        /** The records of the veins placed in the loaded chunks within {@code range} blocks of {@code feet}, any ore. */
        List<VeinRecord> veinsNear(BlockPos feet, int range);

        /** True when no block of the vein's own is left within {@code radius} blocks of its centre. */
        boolean worked(VeinRecord vein, int radius);
    }

    /** The rod's settings, from its {@code lode:rod} file (veins as the {@code lode:vein} file IDs). */
    public record Settings(Set<ResourceLocation> veins, int range, int over, int worked) {
    }

    /**
     * The choice for a player whose eyes are at {@code ex, ey, ez} and whose feet are in {@code feet}. Distances are
     * horizontal, from the eyes' column to the middle of the centre block's column; depth is not counted ({@code ey} is
     * not read). A vein draws the rod when its file is one the rod lists, it is within the range, and (with
     * {@code worked} above 0) it is not worked out. Over a drawing vein, the nearest such is the target and {@code over}
     * is true; else the nearest, unless {@code current} still draws and is no more than {@link #KEEP} blocks further.
     * The choice also names the nearest other drawing vein ({@code second}, B-193), or none.
     */
    public static Choice choose(final World world, final double ex, final double ey, final double ez, final BlockPos feet,
                                final Settings s, final BlockPos current) {
        final double r2 = (double) s.range() * s.range();
        VeinRecord best = null, kept = null, overBest = null;
        double bestD = Double.MAX_VALUE, keptD = 0, overD = Double.MAX_VALUE;
        final List<VeinRecord> drawing = new ArrayList<>();
        final List<Double> dist = new ArrayList<>();
        for (final VeinRecord v : world.veinsNear(feet, s.range())) {
            if (!s.veins().contains(v.ore())) {
                continue;
            }
            final BlockPos c = v.centre();
            // horizontal: column to column, depth not counted, so a vein far below a player on the surface still draws
            final double dx = c.getX() + 0.5 - ex, dz = c.getZ() + 0.5 - ez;
            final double d = dx * dx + dz * dz;
            if (d > r2) {
                continue;
            }
            if (s.worked() > 0 && world.worked(v, s.worked())) {
                continue;
            }
            if (isOver(feet, c, s.over()) && d < overD) {
                overBest = v;
                overD = d;
            }
            if (d < bestD) {
                best = v;
                bestD = d;
            }
            if (c.equals(current)) {
                kept = v;
                keptD = d;
            }
            drawing.add(v);
            dist.add(d);
        }
        final BlockPos target;
        final boolean over;
        if (overBest != null) {
            target = overBest.centre();
            over = true;
        } else if (best == null) {
            return Choice.NONE;
        } else if (kept != null && Math.sqrt(keptD) <= Math.sqrt(bestD) + KEEP) {
            target = kept.centre();
            over = false;
        } else {
            target = best.centre();
            over = false;
        }
        // B-193: the nearest other drawing vein, so the client can ease between the two near a tie
        BlockPos second = null;
        double secondD = Double.MAX_VALUE;
        for (int i = 0; i < drawing.size(); i++) {
            final BlockPos c = drawing.get(i).centre();
            if (!c.equals(target) && dist.get(i) < secondD) {
                second = c;
                secondD = dist.get(i);
            }
        }
        return new Choice(target, over, second);
    }

    /** Over: the centre is below the feet, in a column within {@code over} of the feet's on both axes. */
    static boolean isOver(final BlockPos feet, final BlockPos c, final int over) {
        return c.getY() < feet.getY() && Math.abs(c.getX() - feet.getX()) <= over && Math.abs(c.getZ() - feet.getZ()) <= over;
    }
}
