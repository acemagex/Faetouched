package dev.acemagex.tendon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.tendon.core.Follow;
import dev.acemagex.tendon.core.Pose;
import dev.acemagex.tendon.core.TwoBone;
import java.util.Random;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The limb solver and the smoothing on their own. */
class SolverTest {

    private static Pose limb(final Random r, final boolean foot) {
        final Pose.Joint up = new Pose.Joint(-1, new Vector3d(7, 38, 0));
        final Pose.Joint low = new Pose.Joint(0, new Vector3d(7, 22, r.nextDouble() * 2 - 1));
        final Pose.Joint end = new Pose.Joint(1, new Vector3d(7, 6, 1));
        for (final Pose.Joint j : new Pose.Joint[] {up, low, end}) {
            j.rot.set(r.nextGaussian() * 0.4, r.nextGaussian() * 0.15, r.nextGaussian() * 0.15);
            j.pos.set(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
        }
        final Pose p = foot ? new Pose(up, low, end) : new Pose(up, low);
        p.place();
        return p;
    }

    private static TwoBone.Limb of(final boolean foot, final boolean forward) {
        return new TwoBone.Limb(0, 1, foot ? 2 : -1, new Vector3d(7, 0, 0), forward);
    }

    @Test
    void anEndLandsOnItsTargetAndBonesKeepTheirLength() {
        final Random r = new Random(214);
        for (int n = 0; n < 20_000; n++) {
            final boolean foot = r.nextBoolean();
            final boolean forward = r.nextBoolean();
            final Pose p = limb(r, foot);
            final TwoBone.Limb l = of(foot, forward);
            final Vector3d a = p.pivot(0, new Vector3d());
            final Vector3d b = p.pivot(1, new Vector3d());
            final Vector3d end = foot ? p.pivot(2, new Vector3d()) : p.point(1, l.tip(), new Vector3d());
            final double upper = a.distance(b);
            final double lower = b.distance(end);
            final Quaterniond footTurn = p.turn(foot ? 2 : 1, new Quaterniond());
            final Vector3d target = new Vector3d(a).add(r.nextGaussian() * 0.5, -0.5 - 1.6 * r.nextDouble(), r.nextGaussian() * 0.8);
            final double asked = target.distance(a);
            final double shortBy = TwoBone.solve(p, l, target, footTurn);
            final Vector3d now = foot ? p.pivot(2, new Vector3d()) : p.point(1, l.tip(), new Vector3d());
            final Vector3d knee = p.pivot(1, new Vector3d());
            assertEquals(upper, p.pivot(0, new Vector3d()).distance(knee), 1e-9, "the upper bone's length");
            assertEquals(lower, knee.distance(now), 1e-9, "the lower bone's length");
            final double most = (upper + lower) * 0.999;
            if (asked <= most && asked >= 0.75) assertTrue(now.distance(target) < 1e-9, "run " + n + ": off by " + now.distance(target) + " (asked " + asked + " of " + upper + " and " + lower + ", foot " + foot + ", a " + a + ", now " + p.pivot(0, new Vector3d()) + ")");
            assertEquals(Math.max(0, asked - most), shortBy, 1e-9);
            // the joint is on the side the file names: in front of (or behind) the line from hip to end
            final Vector3d line = new Vector3d(now).sub(a).normalize();
            final Vector3d out = new Vector3d(knee).sub(a).fma(-new Vector3d(knee).sub(a).dot(line), line);
            final Vector3d hinge = p.turn(0, new Quaterniond()).transform(new Vector3d(1, 0, 0));
            final double side = new Vector3d(hinge).cross(line).dot(out);
            assertTrue(forward ? side > -1e-9 : side < 1e-9, "run " + n + ": the joint bends to the wrong side (" + side + ")");
            if (foot) assertTrue(Math.abs(footTurn.dot(p.turn(2, new Quaterniond()))) > 1 - 1e-9, "the foot keeps its turn");
        }
    }

    @Test
    void aLimbOfAShortAndALongBoneThatHardlyFoldsIsSolvedToo() {
        // hung straight, it is longer than a limb may be drawn, and folded all it may it still is
        final Pose p = new Pose(new Pose.Joint(-1, new Vector3d(0, 64, 0)), new Pose.Joint(0, new Vector3d(0, 60, 0)), new Pose.Joint(1, new Vector3d(0, 0, 0)));
        p.place();
        TwoBone.solve(p, new TwoBone.Limb(0, 1, 2, new Vector3d(), false, Math.toRadians(10), true), new Vector3d(0, 1, 0.2), new Quaterniond());
        assertEquals(4 * 0.999, p.pivot(0, new Vector3d()).distance(p.pivot(2, new Vector3d())), 1e-9);
    }

    @Test
    void anArmAskedToStayStays() {
        final Random r = new Random(163);
        int seen = 0;
        for (int n = 0; n < 5000; n++) {
            final Pose p = limb(r, true);
            p.joints[1].rot.x = 0.2 + r.nextDouble();
            p.place();
            final Vector3d elbow = p.pivot(1, new Vector3d());
            final Vector3d hand = p.pivot(2, new Vector3d());
            final Vector3d upper = new Vector3d(elbow).sub(p.pivot(0, new Vector3d())).normalize();
            final Vector3d lower = new Vector3d(hand).sub(elbow).normalize();
            // the promise is for an arm bent, by more than a hair, to the side its elbow points to: a straighter one has no plane
            // of its own, and one bent the other way is put right
            final Vector3d across = new Vector3d(upper).cross(lower);
            final double side = across.dot(p.turn(0, new Quaterniond()).transform(new Vector3d(1, 0, 0)));
            if (across.length() < 0.1 || side <= 0 || upper.angle(lower) > Math.toRadians(120)) continue;
            seen++;
            final TwoBone.Limb arm = new TwoBone.Limb(0, 1, 2, new Vector3d(), false, Math.toRadians(125), true);
            TwoBone.solve(p, arm, new Vector3d(hand), p.turn(2, new Quaterniond()));
            assertTrue(elbow.distance(p.pivot(1, new Vector3d())) < 1e-6, "run " + n + ": the elbow moved " + elbow.distance(p.pivot(1, new Vector3d())));
            TwoBone.solve(p, arm, new Vector3d(hand).add(0, 0.002, 0), p.turn(2, new Quaterniond()));
            assertTrue(elbow.distance(p.pivot(1, new Vector3d())) < 0.04, "run " + n + ": for two thousandths of a block the elbow moved " + elbow.distance(p.pivot(1, new Vector3d())));
        }
        assertTrue(seen > 4000, "most of the arms tried are bent the right way: " + seen);
    }

    @Test
    void aSmoothTargetNeverMakesTheKneeJump() {
        // straight down past the full length and back up, and from front to back through straight under the hip
        final Pose p = limb(new Random(1), false);
        for (final Pose.Joint j : p.joints) {
            j.rot.zero();
            j.pos.zero();
        }
        final TwoBone.Limb l = of(false, true);
        Vector3d last = null;
        for (int i = 0; i <= 4000; i++) {
            final double t = i / 4000.0;
            for (final Pose.Joint j : p.joints) j.rot.zero();
            p.place();
            final Vector3d a = p.pivot(0, new Vector3d());
            TwoBone.solve(p, l, new Vector3d(a).add(0.3 * Math.sin(9 * t), -2.1 - 0.6 * Math.sin(Math.PI * 2 * t), 1.2 * Math.cos(Math.PI * 3 * t)), new Quaterniond());
            final Vector3d knee = p.pivot(1, new Vector3d());
            if (last != null) assertTrue(last.distance(knee) < 0.04, "step " + i + ": the knee jumped " + last.distance(knee));
            last = knee;
        }
    }

    @Test
    void smoothingIsTheSameHoweverOftenItIsAsked() {
        final double[] ends = new double[3];
        final int[] rates = {20, 60, 240};
        for (int k = 0; k < rates.length; k++) {
            final Follow f = new Follow();
            f.reset(0);
            for (int i = 1; i <= rates[k]; i++) f.ramp(3.0 * i / rates[k], 1.0 / rates[k], 10);
            for (int i = 1; i <= rates[k] / 5; i++) f.jump(5, 1.0 / rates[k], 10);
            ends[k] = f.value();
        }
        assertEquals(ends[0], ends[1], 1e-9);
        assertEquals(ends[0], ends[2], 1e-9);
        assertTrue(ends[0] > 2.5 && ends[0] < 5);
        final Follow still = new Follow();
        still.reset(1);
        double top = 0;
        for (int i = 0; i < 400; i++) top = Math.max(top, still.jump(2, 0.01, 12));
        assertTrue(top <= 2 && top > 1.9999, "it arrives and never overshoots: " + top);
    }
}
