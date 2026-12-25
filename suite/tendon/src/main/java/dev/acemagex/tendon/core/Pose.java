package dev.acemagex.tendon.core;

import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The few bones of a creature that matter here, with one moment's pose, in the model's own space below its top bone: blocks,
 * Y up, the front toward -Z. Positions are in pixels and turns in radians, with the signs GeckoLib keeps them in at run time
 * ({@code GeoBone}), and the order of its transforms ({@code RenderUtil.prepMatrixForBone}): shift, then turn (X, Y, Z) and
 * scale about the pivot. Parents come before children.
 *
 * <p>Worked out for every creature in every frame, so it does nothing twice: a turned bone takes only those that hang from it
 * along, sines are taken once a moment, and a turned bone's angles are read off once, at the end ({@link #settle}). Internal.
 */
public final class Pose {

    /** What a scale of 0 is read as: a bone with no size at all has no turn to be read, and what is not a number stays in all that follows it. */
    private static final double NOTHING = 1e-6;

    /** One bone. {@code parent} is an index into the pose, or -1 for a bone right under the top bone. */
    public static final class Joint {
        public final int parent;
        public final Vector3d pivot;
        public final Vector3d pos = new Vector3d();
        public final Vector3d rot = new Vector3d();
        public final Vector3d scale = new Vector3d(1);
        /** Its turn and scale under its parent, row by row; and its place in the model: the same, then the shift. */
        private final double[] own = new double[9];
        private final double[] at = new double[12];
        private final Quaterniond turned = new Quaterniond();
        private boolean open;

        public Joint(final int parent, final Vector3d pivot) {
            this.parent = parent;
            this.pivot = new Vector3d(pivot);
        }
    }

    public final Joint[] joints;
    /** For each bone, all that hang from it, parents first. */
    private final int[][] under;

    public Pose(final Joint... joints) {
        for (int i = 0; i < joints.length; i++) {
            if (joints[i].parent >= i) throw new IllegalArgumentException("joint " + i + " comes before its parent " + joints[i].parent);
        }
        this.joints = joints;
        this.under = new int[joints.length][];
        for (int i = 0; i < joints.length; i++) {
            final boolean[] hangs = new boolean[joints.length];
            int n = 0;
            for (int k = i + 1; k < joints.length; k++) {
                if (joints[k].parent != i && (joints[k].parent < 0 || !hangs[joints[k].parent])) continue;
                hangs[k] = true;
                n++;
            }
            under[i] = new int[n];
            for (int k = i + 1, at = 0; k < joints.length; k++) if (hangs[k]) under[i][at++] = k;
        }
    }

    /** Works out every bone's place from the pose as it stands: its angles, shifts and scales. */
    public void place() {
        for (int i = 0; i < joints.length; i++) {
            final Joint j = joints[i];
            j.open = false;
            for (int k = 0; k < 3; k++) if (j.scale.get(k) == 0) j.scale.setComponent(k, NOTHING);
            final double sx = Math.sin(j.rot.x);
            final double cx = Math.cos(j.rot.x);
            final double sy = Math.sin(j.rot.y);
            final double cy = Math.cos(j.rot.y);
            final double sz = Math.sin(j.rot.z);
            final double cz = Math.cos(j.rot.z);
            final double[] o = j.own;
            o[0] = cz * cy * j.scale.x;
            o[1] = (cz * sy * sx - sz * cx) * j.scale.y;
            o[2] = (cz * sy * cx + sz * sx) * j.scale.z;
            o[3] = sz * cy * j.scale.x;
            o[4] = (sz * sy * sx + cz * cx) * j.scale.y;
            o[5] = (sz * sy * cx - cz * sx) * j.scale.z;
            o[6] = -sy * j.scale.x;
            o[7] = cy * sx * j.scale.y;
            o[8] = cy * cx * j.scale.z;
            place(j);
        }
    }

    /** A bone's place from its parent's and its own turn. */
    private void place(final Joint j) {
        final double[] o = j.own;
        final double[] m = j.at;
        // where the pivot goes under the parent, then the turn about it
        final double x = (j.pivot.x - j.pos.x) / 16;
        final double y = (j.pivot.y + j.pos.y) / 16;
        final double z = (j.pivot.z + j.pos.z) / 16;
        if (j.parent < 0) {
            System.arraycopy(o, 0, m, 0, 9);
            m[9] = x;
            m[10] = y;
            m[11] = z;
        } else {
            final double[] p = joints[j.parent].at;
            for (int r = 0; r < 9; r += 3) {
                final double a = p[r];
                final double b = p[r + 1];
                final double c = p[r + 2];
                m[r] = a * o[0] + b * o[3] + c * o[6];
                m[r + 1] = a * o[1] + b * o[4] + c * o[7];
                m[r + 2] = a * o[2] + b * o[5] + c * o[8];
                m[9 + r / 3] = a * x + b * y + c * z + p[9 + r / 3];
            }
        }
        final double px = j.pivot.x / 16;
        final double py = j.pivot.y / 16;
        final double pz = j.pivot.z / 16;
        m[9] -= m[0] * px + m[1] * py + m[2] * pz;
        m[10] -= m[3] * px + m[4] * py + m[5] * pz;
        m[11] -= m[6] * px + m[7] * py + m[8] * pz;
    }

    /** Works out again the place of one bone and all that hang from it: no other has moved when that one has. */
    private void placeFrom(final int i) {
        place(joints[i]);
        for (final int k : under[i]) place(joints[k]);
    }

    /** Brings bones down by {@code y} blocks of the model's space, and all that hang from them; the pose must be placed, and stays so. */
    void sink(final int[] bones, final double y) {
        for (final int i : bones) {
            shift(joints[i], 0, -y, 0);
            joints[i].at[10] -= y;
            for (final int k : under[i]) joints[k].at[10] -= y;
        }
    }

    /** {@link #turnTo}, with the bone's pivot moved by {@code by} in the model, in blocks, too. */
    void moveTo(final int i, final Vector3d by, final Quaterniond wanted) {
        shift(joints[i], by.x, by.y, by.z);
        turnTo(i, wanted);
    }

    /** Adds to a bone's own shift what moves it so far in the model. */
    private void shift(final Joint j, final double x, final double y, final double z) {
        if (j.parent < 0) j.pos.add(-x * 16, y * 16, z * 16);
        else {
            // the shift is counted along the parent's axes, scale and all
            final double[] p = joints[j.parent].at;
            final Vector3d by = new Matrix3d(p[0], p[3], p[6], p[1], p[4], p[7], p[2], p[5], p[8]).invert().transform(new Vector3d(x, y, z));
            j.pos.add(-by.x * 16, by.y * 16, by.z * 16);
        }
    }

    /** Where a point of a bone is; the point in pixels, in the bone's own rest place. */
    public Vector3d point(final int i, final Vector3d px, final Vector3d to) {
        final double[] m = joints[i].at;
        final double x = px.x / 16;
        final double y = px.y / 16;
        final double z = px.z / 16;
        return to.set(m[0] * x + m[1] * y + m[2] * z + m[9], m[3] * x + m[4] * y + m[5] * z + m[10], m[6] * x + m[7] * y + m[8] * z + m[11]);
    }

    /** Where a bone's pivot is. */
    public Vector3d pivot(final int i, final Vector3d to) {
        return point(i, joints[i].pivot, to);
    }

    /** How a bone is turned in the model, without any scale. */
    public Quaterniond turn(final int i, final Quaterniond to) {
        if (i < 0) return to.identity();
        final double[] m = joints[i].at;
        final double x = 1 / Math.sqrt(m[0] * m[0] + m[3] * m[3] + m[6] * m[6]);
        final double y = 1 / Math.sqrt(m[1] * m[1] + m[4] * m[4] + m[7] * m[7]);
        final double z = 1 / Math.sqrt(m[2] * m[2] + m[5] * m[5] + m[8] * m[8]);
        return rotation(m[0] * x, m[1] * y, m[2] * z, m[3] * x, m[4] * y, m[5] * z, m[6] * x, m[7] * y, m[8] * z, to);
    }

    /** The turn a matrix makes: its nine numbers row by row, its columns one long and square to each other. */
    static Quaterniond rotation(final double xx, final double xy, final double xz, final double yx, final double yy, final double yz, final double zx, final double zy, final double zz, final Quaterniond to) {
        final double trace = xx + yy + zz;
        if (trace >= 0) {
            final double s = Math.sqrt(trace + 1);
            final double t = 0.5 / s;
            return to.set((zy - yz) * t, (xz - zx) * t, (yx - xy) * t, 0.5 * s);
        }
        if (xx >= yy && xx >= zz) {
            final double s = Math.sqrt(1 + xx - yy - zz);
            final double t = 0.5 / s;
            return to.set(0.5 * s, (xy + yx) * t, (zx + xz) * t, (zy - yz) * t);
        }
        if (yy > zz) {
            final double s = Math.sqrt(1 + yy - xx - zz);
            final double t = 0.5 / s;
            return to.set((xy + yx) * t, 0.5 * s, (yz + zy) * t, (xz - zx) * t);
        }
        final double s = Math.sqrt(1 + zz - xx - yy);
        final double t = 0.5 / s;
        return to.set((zx + xz) * t, (yz + zy) * t, 0.5 * s, (yx - xy) * t);
    }

    /** Turns a bone so that it stands at {@code wanted} in the model, under its parent as the parent stands now, and places it and all that hang from it again. Its angles wait for {@link #settle}. */
    void turnTo(final int i, final Quaterniond wanted) {
        final Joint j = joints[i];
        final Quaterniond q = turn(j.parent, j.turned).conjugate().mul(wanted);
        final double n = 1 / Math.sqrt(q.x * q.x + q.y * q.y + q.z * q.z + q.w * q.w);
        q.set(q.x * n, q.y * n, q.z * n, q.w * n);
        j.open = true;
        final double[] o = j.own;
        o[0] = (1 - 2 * (q.y * q.y + q.z * q.z)) * j.scale.x;
        o[1] = 2 * (q.x * q.y - q.w * q.z) * j.scale.y;
        o[2] = 2 * (q.x * q.z + q.w * q.y) * j.scale.z;
        o[3] = 2 * (q.x * q.y + q.w * q.z) * j.scale.x;
        o[4] = (1 - 2 * (q.x * q.x + q.z * q.z)) * j.scale.y;
        o[5] = 2 * (q.y * q.z - q.w * q.x) * j.scale.z;
        o[6] = 2 * (q.x * q.z - q.w * q.y) * j.scale.x;
        o[7] = 2 * (q.y * q.z + q.w * q.x) * j.scale.y;
        o[8] = (1 - 2 * (q.x * q.x + q.y * q.y)) * j.scale.z;
        placeFrom(i);
    }

    /** Reads off the angles of every bone turned since {@link #place}: only then do {@link Joint#rot} say how they stand. */
    void settle() {
        for (final Joint j : joints) {
            if (!j.open) continue;
            angles(j.turned, j.rot);
            j.open = false;
        }
    }

    /**
     * The X, Y and Z turns that make up {@code q} in GeckoLib's order. Not JOML's {@code getEulerAnglesZYX}: the 1.10.5 the
     * game ships has a wrong sign in its X (it adds y*y where it must take it away), so a limb turned sideways came out bent.
     */
    static Vector3d angles(final Quaterniond q, final Vector3d to) {
        return to.set(
            Math.atan2(q.y * q.z + q.w * q.x, 0.5 - q.x * q.x - q.y * q.y),
            Math.asin(Math.clamp(-2 * (q.x * q.z - q.w * q.y), -1, 1)),
            Math.atan2(q.x * q.y + q.w * q.z, 0.5 - q.y * q.y - q.z * q.z));
    }
}
