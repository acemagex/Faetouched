package dev.acemagex.pollard.rules;

import net.minecraft.world.phys.Vec3;

/**
 * How a leaning tree is drawn: how far its parts lie beside where its blocks stand, by their height above its foot. It stays
 * where it is on the ground; from the second block on it is as steep as the tree leans, higher up less and less, and it never
 * goes farther than {@code most}.
 *
 * @param most the farthest any of it goes, in blocks
 */
public record Bend(Lean lean, double most) {

    /**
     * The height the blocks above the lowest lean from: the top of the notch. So the lowest goes so little that the lines a
     * notch is cut along, which stand upright, still lie before its bark.
     */
    private static final double FROM = Bark.TOP;
    /**
     * How far past its own block anything of a tree may reach, the wood of a trunk thicker than a block counted in. Sodium
     * takes a map section to be this much wider, and a little, when it asks whether it is in view: what reaches farther is
     * gone at the edge of the screen.
     */
    public static final double ROOM = 1.1;
    private static final double AT_MOST = 1;
    private static final double AT_LEAST = 0.05;
    /** How far a falling tree has turned when nothing is left of its lean: a trunk that lies is straight. */
    private static final double STRAIGHT = Math.cos(Math.toRadians(45));

    /** For a tree with this lean, and a trunk of this radius at its foot, in pixels. */
    public static Bend of(final Lean lean, final int radius) {
        final double past = Math.max(0, radius / 16.0 - 0.5);
        return new Bend(lean, Math.clamp(ROOM - past, AT_LEAST, AT_MOST));
    }

    /**
     * How far what is this high above the foot goes, the way the tree leans. The lowest block is slanted from the ground up,
     * so a trunk stands where it stands on the soil and on roots, which do not lean.
     */
    public double out(final double up) {
        return up < 1 ? Math.max(0, up) * above(1) : above(up);
    }

    private double above(final double up) {
        final double straight = Math.tan(Math.toRadians(lean.degrees())) * (up - FROM);
        final double share = straight / most;
        return straight / Math.sqrt(Math.sqrt(1 + share * share * share * share));
    }

    public Vec3 at(final double up) {
        final double out = out(up);
        return new Vec3(lean.east() * out, 0, lean.south() * out);
    }

    /** The share of its lean a falling tree still shows, by the cosine of the angle it has turned by. */
    public static double left(final double upright) {
        return Math.clamp((upright - STRAIGHT) / (1 - STRAIGHT), 0, 1);
    }

    /** A block of wood whose lower end is this high above the foot: each end is where the tree is there, so one meets the next. */
    public Askew wood(final double up) {
        return new Askew(at(up), at(up + 1));
    }

    /** Leaves and what hangs on a tree, which go with this height above the foot: moved whole. */
    public Askew whole(final double up) {
        final Vec3 by = at(up);
        return new Askew(by, by);
    }
}
