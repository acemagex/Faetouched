package dev.acemagex.tendon.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** A pose places again only what moved, and reads its angles off at the end: that must come to the same as placing all of it from them. */
class PoseTest {

    private static Quaterniond turn(final Random r, final double most) {
        return new Quaterniond(r.nextGaussian(), r.nextGaussian(), r.nextGaussian(), r.nextGaussian() + 1 / most).normalize();
    }

    @Test
    void placingWhatMovedIsPlacingAllOfIt() {
        final Random r = new Random(31);
        for (int n = 0; n < 3000; n++) {
            final Pose.Joint[] joints = new Pose.Joint[9];
            for (int i = 0; i < joints.length; i++) {
                joints[i] = new Pose.Joint(i == 0 ? -1 : r.nextInt(i + 1) - 1, new Vector3d(r.nextGaussian() * 12, r.nextGaussian() * 12 + 30, r.nextGaussian() * 12));
                joints[i].rot.set(r.nextGaussian(), r.nextGaussian() * 0.5, r.nextGaussian());
                joints[i].pos.set(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
                if (n % 2 == 0) joints[i].scale.set(0.5 + r.nextDouble() * 1.5);
            }
            final Pose p = new Pose(joints);
            p.place();
            final int turned = r.nextInt(9);
            final Quaterniond wanted = turn(r, 1);
            p.turnTo(turned, wanted);
            assertEquals(1, Math.abs(wanted.dot(p.turn(turned, new Quaterniond()))), 1e-9, "run " + n + ": it stands as asked");
            // moved by so much in the model, whatever it hangs from
            final int moved = r.nextInt(9);
            final Vector3d was = p.pivot(moved, new Vector3d());
            final Vector3d by = new Vector3d(r.nextGaussian(), r.nextGaussian(), r.nextGaussian());
            p.moveTo(moved, by, turn(r, 2));
            assertEquals(0, p.pivot(moved, new Vector3d()).distance(was.add(by)), 1e-9, "run " + n + ": the pivot moves by what was asked");
            final int sunk = r.nextInt(9);
            final Vector3d before = p.pivot(sunk, new Vector3d());
            p.sink(new int[] {sunk}, 0.7);
            assertEquals(0, p.pivot(sunk, new Vector3d()).distance(before.add(0, -0.7, 0)), 1e-9, "run " + n + ": it sinks straight down");
            final Vector3d[] points = new Vector3d[9];
            for (int i = 0; i < 9; i++) points[i] = p.point(i, new Vector3d(5, -3, 8), new Vector3d());
            p.settle();
            p.place();
            for (int i = 0; i < 9; i++) assertEquals(0, p.point(i, new Vector3d(5, -3, 8), new Vector3d()).distance(points[i]), 1e-7, "run " + n + ", bone " + i + ": from the angles written down");
        }
    }
}
