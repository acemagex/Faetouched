package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * Brings a body that went on while its way was looked for onto that way: straight over to the farthest point of it that it can go
 * straight to, else back by the way it came until it can. Every line is looked at with its whole box first.
 */
final class Joins {
    /** No line over to the way is longer than so many blocks, and no point of it that is tried lies farther along than so many. */
    private static final double NEAR = 16;
    private static final double ALONG = 32;
    /** Points of the way are tried so many blocks apart. */
    private static final double PART = 4;
    /** Lines it looks at in all before it gives up. A placeholder. */
    private static final int MOST = 96;
    /** A straight line that takes so many times as long as open ground would is left to a search: there may be a quicker way round. */
    private static final double SLOW = 1.25;

    private final Sweep sweep;
    private final Consumer<int[]> give;
    private final List<Leg> way;
    private final List<double[]> trail;
    private int lines;
    /** Ticks that the last line takes. */
    private double took;

    /**
     * @param give  puts a cube that is missing into the map: x, y and z, in cubes
     * @param way   the way as found, from where the look began
     * @param trail where the body has been since: where the look began, each bend, and where it is now
     */
    Joins(final Floors land, final Going going, final Consumer<int[]> give, final List<Leg> way, final List<double[]> trail) {
        sweep = new Sweep(land, going);
        this.give = give;
        this.way = way;
        this.trail = trail;
    }

    /** The way from where the body stands now, or null where it cannot get onto it. */
    List<Leg> from(final double x, final double y, final double z) {
        final List<Leg> out = new ArrayList<>();
        double px = x;
        int py = (int) Math.round(y * Floors.BLOCK);
        double pz = z;
        int at = trail.size() - 1;
        while (!meets(px, py, pz, out)) {
            int to = -1;
            // as far back as it can go straight to: to where the look began, else half as far, and so on
            for (int back = at; back > 0 && to < 0; back /= 2) if (goes(px, py, pz, trail.get(at - back)[0], trail.get(at - back)[1])) to = at - back;
            if (to < 0) return null;
            sweep.legs(px, pz, trail.get(to)[0], trail.get(to)[1], out);
            px = trail.get(to)[0];
            py = sweep.y;
            pz = trail.get(to)[1];
            at = to;
        }
        return out;
    }

    /** Straight to a point near by, or null where that cannot be gone, comes to another floor, or takes long. */
    List<Leg> straight(final double x, final double y, final double z, final double toX, final double toY, final double toZ) {
        if (!goes(x, (int) Math.round(y * Floors.BLOCK), z, toX, toZ) || Math.abs(sweep.y / 16.0 - toY) >= Search.LEVEL || took > SLOW * Math.hypot(toX - x, toZ - z) / sweep.going.speed) return null;
        final List<Leg> out = new ArrayList<>();
        sweep.legs(x, z, toX, toZ, out);
        return out;
    }

    /** Straight over to the way, the farthest point of it first; then the rest of it. */
    private boolean meets(final double px, final int py, final double pz, final List<Leg> out) {
        if (way.isEmpty()) return Math.hypot(trail.get(0)[0] - px, trail.get(0)[1] - pz) < PART / 8; // it was there as the look began
        final List<double[]> spots = new ArrayList<>(); // the leg, and how far along it
        double gone = 0;
        for (int i = 0; i < way.size() && gone <= ALONG; gone += way.get(i++).far()) {
            final Leg l = way.get(i);
            if (!l.way().foot) continue;
            final double nearest = l.looked(l.along(px, pz));
            for (double s = 0; s < l.far(); s += PART) {
                spots.add(new double[] {i, l.looked(s)});
                if (nearest > s && nearest < Math.min(s + PART, l.far())) spots.add(new double[] {i, nearest});
            }
            spots.add(new double[] {i, l.far()});
        }
        for (int k = spots.size() - 1; k >= 0; k--) {
            final Leg l = way.get((int) spots.get(k)[0]);
            final double s = spots.get(k)[1];
            if (Math.hypot(l.x(s) - px, l.z(s) - pz) > NEAR || !goes(px, py, pz, l.x(s), l.z(s)) || sweep.y != l.ground(s)) continue;
            sweep.legs(px, pz, l.x(s), l.z(s), out);
            final Leg rest = rest(l, s);
            if (rest != null) out.add(rest);
            out.addAll(way.subList((int) spots.get(k)[0] + 1, way.size()));
            return true;
        }
        return false;
    }

    private boolean goes(final double px, final int py, final double pz, final double toX, final double toZ) {
        while (lines++ < MOST) {
            sweep.wants = -1;
            final double t = sweep.go(px, pz, py, toX, toZ, true);
            took = t;
            if (sweep.wants < 0) return !Double.isNaN(t);
            give.accept(new int[] {sweep.land.cubeX(sweep.wants), sweep.land.cubeY(sweep.wants), sweep.land.cubeZ(sweep.wants)});
        }
        return false;
    }

    /** What is left of a leg from a point on, which is one where its ground was looked at; null at its end. */
    private static Leg rest(final Leg l, final double along) {
        final int last = l.under().length - 1;
        final int from = l.far() < 1e-6 ? last : (int) Math.round(along / l.far() * last);
        if (from >= last) return null;
        return from == 0 ? l : new Leg(l.way(), l.x(along), l.ground(along) / 16.0, l.z(along), l.x1(), l.y1(), l.z1(), l.pace(), l.ticks() * (1 - along / l.far()), l.room(), Arrays.copyOfRange(l.under(), from, last + 1));
    }
}
