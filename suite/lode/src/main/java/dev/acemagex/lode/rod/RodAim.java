package dev.acemagex.lode.rod;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * Where the two rods point, from the server's answer ({@link DowseState}) and the player's place and facing (B-180). Common
 * code with no client class, so the server's test can judge the very angles the drawing is given; the drawing in
 * {@code dev.acemagex.lode.client.RodRenderer} only eases toward them over time and draws.
 */
public final class RodAim {

    /** How far a rod turns at most, either way, and how far inward each swings to cross. */
    public static final float TURN_MAX = 90.0F, CROSS = 50.0F;
    /** The idle sway's swing either way, in degrees. */
    public static final float SWAY = 3.0F;

    private RodAim() {
    }

    /**
     * The angles the right and left rods should take, in degrees about their upright handles, positive turning the tip
     * to the left: with no target both sway a little together ({@code seconds} is any running clock); otherwise both turn
     * toward the eased direction ({@link #relativeTurn}), and as the player nears a vein they close by {@link #closing}:
     * the right from that turn toward {@link #CROSS}, the left toward as much the other way, fully crossed at 1 (B-191).
     */
    public static float[] want(final DowseState.Snapshot s, final double px, final double py, final double pz, final float yaw,
                               final double seconds) {
        if (s.target() == null) {
            final float sway = SWAY * Mth.sin((float) (seconds * 1.3));
            return new float[]{sway, sway};
        }
        final float c = closing(s, px, py, pz);
        final float turn = -relativeTurn(s, px, pz, yaw);
        return new float[]{Mth.lerp(c, turn, CROSS), Mth.lerp(c, turn, -CROSS)};
    }

    /**
     * The share of the target in the direction the rods point, 0.5 to 1 when it is the nearer, 0 to 0.5 when the second
     * vein is (B-193). From the two distances across (column to column, as the server measures), {@code dT} and
     * {@code dS}: with {@code t = (dS - dT) / blend} held to -1..1, the share is {@code 0.5 + 0.5 * sign(t) * ease(|t|)},
     * {@code ease} the S-shaped smoothstep. So it is exactly 0.5 at a tie, the nearer's alone once the other is
     * {@code blend} blocks farther, and it changes continuously as the player walks, whichever vein the server names as
     * target. 1 with no second vein or a {@code blend} of 0 (the target alone, as before 0.2.3). Continuous for a given
     * pair: when the server's pair itself changes while its second holds a share (a third vein becomes the second, the
     * second leaves the range or is worked out, a kept target with another vein between), the aim steps by up to that
     * share of the angle between them, and the drawing's ease over time spreads it.
     */
    public static float weight(final DowseState.Snapshot s, final double px, final double pz) {
        if (s.target() == null || s.second() == null || s.blend() <= 0) {
            return 1.0F;
        }
        final double dT = across(s.target(), px, pz), dS = across(s.second(), px, pz);
        final double t = Mth.clamp((dS - dT) / s.blend(), -1.0, 1.0);
        final double a = Math.abs(t);
        return (float) (0.5 + 0.5 * Math.signum(t) * a * a * (3.0 - 2.0 * a));
    }

    /**
     * The turn toward the eased direction, from where the player faces, in degrees, positive to the right, held to plus or
     * minus {@link #TURN_MAX}: the unit directions to the target and the second vein, weighted by {@link #weight} and
     * summed, so the rods swing through the angle between the two rather than jumping. Where the sum all but vanishes
     * (two veins exactly opposite at a tie) the target's direction is used.
     */
    public static float relativeTurn(final DowseState.Snapshot s, final double px, final double pz, final float yaw) {
        final float w = weight(s, px, pz);
        if (w >= 1.0F) {
            return relativeBearing(px, pz, yaw, s.target());
        }
        final double[] a = unit(s.target(), px, pz), b = unit(s.second(), px, pz);
        final double vx = w * a[0] + (1.0 - w) * b[0], vz = w * a[1] + (1.0 - w) * b[1];
        if (vx * vx + vz * vz < 1.0e-6) {
            return relativeBearing(px, pz, yaw, s.target());
        }
        final float bearing = (float) Math.toDegrees(Math.atan2(-vx, vz));
        return Mth.clamp(Mth.wrapDegrees(bearing - yaw), -TURN_MAX, TURN_MAX);
    }

    /**
     * How far the rods have closed, 0 (pointing) to 1 (fully crossed), for a player at {@code px, py, pz}: the greater of
     * the target's and the second vein's own closing ({@link #closingTo}), so a hand-over between two veins never opens
     * rods that one of them has closed (B-193).
     */
    public static float closing(final DowseState.Snapshot s, final double px, final double py, final double pz) {
        if (s.target() == null) {
            return 0.0F;
        }
        final float t = closingTo(s.target(), s.overCols(), s.close(), px, py, pz);
        return s.second() == null ? t : Math.max(t, closingTo(s.second(), s.overCols(), s.close(), px, py, pz));
    }

    /**
     * How far the rods have closed toward one vein (B-191). 0 when its centre is not below the player's feet. Otherwise by
     * the distance across to the middle of the centre's column, measured as the farther of the two axes (so a square of
     * columns, as the server's "over" is): fully crossed within {@code overCols + 0.5} blocks (the player's own block is
     * then within {@code overCols} columns of the centre's), 0 from {@code close} blocks beyond that, and between the two
     * an S-shaped ease (smoothstep), so the rods start and finish closing gently. A {@code close} of 0 crosses them at once
     * at the edge, as before 0.2.2.
     */
    public static float closingTo(final BlockPos t, final int overCols, final int close, final double px, final double py,
                                  final double pz) {
        if (t.getY() >= Mth.floor(py)) {
            return 0.0F;
        }
        final double m = Math.max(Math.abs(px - (t.getX() + 0.5)), Math.abs(pz - (t.getZ() + 0.5)));
        final double full = overCols + 0.5;
        if (m <= full) {
            return 1.0F;
        }
        if (close <= 0) {
            return 0.0F;
        }
        final double x = Mth.clamp((full + close - m) / close, 0.0, 1.0);
        return (float) (x * x * (3.0 - 2.0 * x));
    }

    /**
     * The target's bearing from where the player faces, in degrees, positive to the right, held to plus or minus
     * {@link #TURN_MAX}. Minecraft's yaw is 0 facing +z and grows turning right, so a bearing is {@code atan2(-dx, dz)}.
     */
    public static float relativeBearing(final double px, final double pz, final float yaw, final BlockPos target) {
        final double dx = target.getX() + 0.5 - px, dz = target.getZ() + 0.5 - pz;
        final float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
        final float rel = Mth.wrapDegrees(bearing - yaw);
        return Mth.clamp(rel, -TURN_MAX, TURN_MAX);
    }

    /** The distance across from the player to the middle of a centre's column. */
    static double across(final BlockPos c, final double px, final double pz) {
        final double dx = c.getX() + 0.5 - px, dz = c.getZ() + 0.5 - pz;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The unit direction across from the player to a centre's column (0, 0 when standing in it). */
    private static double[] unit(final BlockPos c, final double px, final double pz) {
        final double dx = c.getX() + 0.5 - px, dz = c.getZ() + 0.5 - pz;
        final double n = Math.sqrt(dx * dx + dz * dz);
        return n < 1.0e-9 ? new double[]{0.0, 0.0} : new double[]{dx / n, dz / n};
    }
}
