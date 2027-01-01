package dev.acemagex.instinct.way;

import java.util.ArrayList;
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

    private final Sweep sweep;
    private final Consumer<int[]> give;
    private final List<Leg> way;
    private final List<double[]> trail;
    private int lines;

    /**
     * @param give  puts a cube that is missing into the map: x, y and z, in cubes
     * @param way   the way as found, from where the look began
     * @param adrift whether that leads out of deep water
     * @param trail where the body has been since: where the look began, each bend, and where it is now
     */
    Joins(final Floors land, final Going going, final Consumer<int[]> give, final List<Leg> way, final boolean adrift, final List<double[]> trail) {
        sweep = new Sweep(land, going);
        sweep.adrift = adrift;
        this.give = give;
        this.way = way;
        this.trail = trail;
    }

    /** The way from where the body stands now, or null where it cannot get onto it. */
    List<Leg> from(final double x, final double y, final double z) {
        if (!way.isEmpty() && way.get(0).way() instanceof Ways.Under) return way; // under water its follower finds the way onto that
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

    /** Straight over to the way, the farthest point of it first; then the rest of it. Out of deep water that way is no detour: the nearest first. */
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
        for (int n = 0; n < spots.size(); n++) {
            final int k = sweep.adrift ? n : spots.size() - 1 - n;
            final Leg l = way.get((int) spots.get(k)[0]);
            final double s = spots.get(k)[1];
            if (Math.hypot(l.x(s) - px, l.z(s) - pz) > NEAR || !goes(px, py, pz, l.x(s), l.z(s)) || sweep.y != l.ground(s)) continue;
            sweep.legs(px, pz, l.x(s), l.z(s), out);
            final Leg rest = l.from(s);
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
            if (sweep.wants < 0) return !Double.isNaN(t);
            give.accept(new int[] {sweep.land.cubeX(sweep.wants), sweep.land.cubeY(sweep.wants), sweep.land.cubeZ(sweep.wants)});
        }
        return false;
    }
}
