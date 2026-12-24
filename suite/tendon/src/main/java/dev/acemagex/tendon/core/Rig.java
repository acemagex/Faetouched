package dev.acemagex.tendon.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3d;

/**
 * A creature's file fitted to its model: which bones are read, which are lowered, and each limb as indices into a
 * {@link Pose}. {@link #fit} names everything that does not fit, and gives no rig then. Internal.
 */
public final class Rig {

    /** The model as the rig sees it. Bone names are as in the model file; pivots as GeckoLib keeps them at run time. */
    public interface Skeleton {
        /** The bones with no parent. */
        List<String> tops();

        boolean has(String bone);

        /** The parent's name, or null for a top bone. */
        String parent(String bone);

        boolean hasBoxes(String bone);

        Vector3d pivot(String bone);
    }

    /** One leg: its solver limb, and its sole in pixels: from toe to heel along the model's Z, and its width. */
    public record Leg(String name, TwoBone.Limb limb, double toe, double heel, double width) {}

    /**
     * One arm: its solver limb, and the points of its hand kept out of the ground, in pixels. A hand that can carry weight also has
     * its palm as a sole, and the way that palm faces at rest; both null for one that cannot.
     */
    public record Arm(String name, TwoBone.Limb limb, List<Vector3d> tips, Leg palm, Vector3d faces) {}

    public final CreatureFile file;
    /** The names of the pose's bones, in its order. */
    public final List<String> bones;
    private final int[] parents;
    private final Vector3d[] pivots;
    public final int[] lowered;
    public final List<Leg> legs;
    public final List<Arm> arms;

    private Rig(final CreatureFile file, final List<String> bones, final int[] parents, final Vector3d[] pivots, final int[] lowered, final List<Leg> legs, final List<Arm> arms) {
        this.file = file;
        this.bones = List.copyOf(bones);
        this.parents = parents;
        this.pivots = pivots;
        this.lowered = lowered;
        this.legs = List.copyOf(legs);
        this.arms = List.copyOf(arms);
    }

    /** A pose with every bone at rest. */
    public Pose newPose() {
        final Pose.Joint[] joints = new Pose.Joint[parents.length];
        for (int i = 0; i < joints.length; i++) joints[i] = new Pose.Joint(parents[i], pivots[i]);
        return new Pose(joints);
    }

    /** Fits {@code file} to {@code model}; null, with the reasons in {@code problems}, when it does not fit. */
    public static Rig fit(final CreatureFile file, final Skeleton model, final List<String> problems) {
        final int before = problems.size();
        if (model.tops().size() != 1 || !model.tops().getFirst().equals(file.top())) {
            problems.add("\"top\" is \"" + file.top() + "\", and the model's bones with no parent are " + model.tops() + ": it needs exactly that one");
            return null;
        }
        if (model.hasBoxes(file.top())) problems.add("the top bone \"" + file.top() + "\" has boxes of its own: they are drawn before the legs can be moved, so it must be empty");
        final List<String> bones = new ArrayList<>();
        final int[] lowered = new int[file.lower().size()];
        for (int i = 0; i < lowered.length; i++) lowered[i] = add(file.lower().get(i), "\"lower\"", file.top(), model, bones, problems);
        for (int i = 0; i < lowered.length; i++) {
            if (file.lower().indexOf(file.lower().get(i)) < i) problems.add("\"lower\" names \"" + file.lower().get(i) + "\" more than once: it would be lowered twice");
            for (int k = 0; k < lowered.length; k++) {
                if (i != k && lowered[i] >= 0 && lowered[k] >= 0 && isUnder(file.lower().get(i), file.lower().get(k), model)) {
                    problems.add("\"lower\" names \"" + file.lower().get(i) + "\" and \"" + file.lower().get(k) + "\", which carries it: it would be lowered twice");
                }
            }
        }
        final List<Leg> legs = new ArrayList<>();
        final List<Arm> arms = new ArrayList<>();
        for (final CreatureFile.Limb l : file.limbs()) {
            final String where = "limb \"" + l.name() + "\"";
            final int upper = add(l.upper(), where + " \"upper\"", file.top(), model, bones, problems);
            final int lower = add(l.lower(), where + " \"bend\"", file.top(), model, bones, problems);
            final int end = l.end() == null ? -1 : add(l.end(), where + " \"end\"", file.top(), model, bones, problems);
            if (upper < 0 || lower < 0 || l.end() != null && end < 0) continue;
            if (!isUnder(l.lower(), l.upper(), model)) problems.add(where + ": \"" + l.lower() + "\" is not under \"" + l.upper() + "\" in the model");
            if (end >= 0 && !isUnder(l.end(), l.lower(), model)) problems.add(where + ": \"" + l.end() + "\" is not under \"" + l.lower() + "\" in the model");
            if (file.lower().stream().noneMatch(b -> b.equals(l.upper()) || isUnder(l.upper(), b, model))) {
                problems.add(where + ": neither \"" + l.upper() + "\" nor a bone that carries it is in \"lower\", so the limb would stay up while the body sinks");
            }
            final Vector3d foot = model.pivot(end >= 0 ? l.end() : l.lower());
            final Vector3d tip = new Vector3d(foot.x, 0, foot.z);
            final double first = model.pivot(l.upper()).distance(model.pivot(l.lower()));
            final double second = model.pivot(l.lower()).distance(end >= 0 ? foot : tip);
            if (first < 0.5 || second < 0.5) problems.add(where + ": one of its two bones is less than half a pixel long");
            if (l.arm()) {
                final Arm arm = arm(l, upper, lower, end, foot, tip);
                if (arm == null) problems.add(where + ": the face of \"palm\" goes through the pivot of \"" + l.end() + "\", so which way it faces cannot be told");
                else arms.add(arm);
                continue;
            }
            // with no sole in the file toe and heel are both 0, the model's middle: they are under the foot
            final boolean sole = l.toe() < l.heel();
            legs.add(new Leg(l.name(), new TwoBone.Limb(upper, lower, end, tip, l.forward()), sole ? l.toe() : tip.z, sole ? l.heel() : tip.z, l.width()));
        }
        if (legs.isEmpty() && problems.size() == before) problems.add("\"limbs\" has no leg, and the body sinks for its legs");
        if (problems.size() > before) return null;
        final int[] parents = new int[bones.size()];
        final Vector3d[] pivots = new Vector3d[bones.size()];
        for (int i = 0; i < parents.length; i++) {
            final String parent = model.parent(bones.get(i));
            parents[i] = parent.equals(file.top()) ? -1 : bones.indexOf(parent);
            pivots[i] = new Vector3d(model.pivot(bones.get(i)));
        }
        return new Rig(file, bones, parents, pivots, lowered, legs, arms);
    }

    /** An arm of the file; null when its palm faces no way. */
    private static Arm arm(final CreatureFile.Limb l, final int upper, final int lower, final int end, final Vector3d wrist, final Vector3d under) {
        final double fold = Math.toRadians(l.fold());
        if (l.palm().isEmpty()) return new Arm(l.name(), new TwoBone.Limb(upper, lower, end, under, l.forward(), fold, true), l.tips(), null, null);
        final Vector3d one = l.palm().get(0);
        final Vector3d two = l.palm().get(1);
        final Vector3d middle = new Vector3d(one).lerp(two, 0.5);
        final Vector3d faces = new Vector3d();
        double side = 0;
        for (int i = 0; i < 3; i++) {
            final double apart = Math.abs(one.get(i) - two.get(i));
            // away from the wrist
            if (apart == 0) faces.setComponent(i, Math.signum(middle.get(i) - wrist.get(i)));
            side = Math.max(side, apart);
        }
        if (faces.lengthSquared() == 0) return null;
        final TwoBone.Limb limb = new TwoBone.Limb(upper, lower, end, middle, l.forward(), fold, true);
        // turned down, which of its sides lies along the creature depends on the hand: the ground is read for a square of the longer
        return new Arm(l.name(), limb, l.tips(), new Leg(l.name(), limb, middle.z - side / 2, middle.z + side / 2, side), faces);
    }

    /** Adds a bone and everything between it and the top bone, parents first; its index, or -1 with a problem. */
    private static int add(final String bone, final String where, final String top, final Skeleton model, final List<String> bones, final List<String> problems) {
        if (!model.has(bone)) {
            problems.add(where + " names the bone \"" + bone + "\", which the model does not have");
            return -1;
        }
        if (bone.equals(top)) {
            problems.add(where + " names the top bone \"" + top + "\", which is already drawn when the legs are moved");
            return -1;
        }
        final List<String> up = new ArrayList<>();
        final Set<String> seen = new HashSet<>();
        for (String b = bone; b != null && !b.equals(top) && seen.add(b); b = model.parent(b)) up.add(b);
        for (int i = up.size() - 1; i >= 0; i--) if (!bones.contains(up.get(i))) bones.add(up.get(i));
        return bones.indexOf(bone);
    }

    private static boolean isUnder(final String bone, final String above, final Skeleton model) {
        final Set<String> seen = new HashSet<>();
        for (String b = model.parent(bone); b != null && seen.add(b); b = model.parent(b)) if (b.equals(above)) return true;
        return false;
    }
}
