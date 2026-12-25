package dev.acemagex.tendon.core;

import java.util.List;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * One creature's legs over time. {@link #step} takes the animation's pose at one moment and changes it: the climb of a step
 * is eased, the body is lowered until the lower foot reaches, and each leg is bent so its foot stands on the ground under it
 * (the plan, knowledge/archive/proposals/ik-mod.md, section 4; prototypes/ik-mod/walk.js is its sketch). A hand with its palm turned down is
 * a foot too, and then the body is held to the {@link Slope} of the ground. Asked again for the same
 * moment it gives the same answer and nothing moves on, since a creature is drawn more than once a frame with shaders. Time
 * is the game's, so a paused game stands still. Client thread. Internal.
 */
public final class Walker {

    static final double EASE = 10;
    private static final double EASE_IN_AIR = 40;
    /** The eased body never trails further than this: one block, the tallest step a creature of its normal size walks up. */
    static final double MOST_EASE = 1;
    /** The body sinks in time for a foot to land and comes up again slowly: late down leaves the foot hanging, quick up is a hop. */
    private static final double SINK = 16;
    private static final double LIFT = 8;
    /** The share of the crouch the body goes down freely; the rest it nears ever more slowly. */
    private static final double FREELY = 0.6;
    private static final double STANDING = 30;
    private static final double SWINGING = 14;
    static final double REACH = 0.985;
    /** How far ahead a hand looks, in seconds, and how close over the ground it is kept, in blocks. */
    private static final double AHEAD = 0.15;
    static final double CLEAR = 0.05;
    private static final double ARM_UP = 20;
    private static final double ARM_DOWN = 8;
    /** Seconds off the ground before a creature counts as in the air: dropping off a stair takes less. */
    static final double AIRBORNE = 0.3;
    private static final double FADE = 4;
    /** On four feet: how stiffly a foot's height and the body's are followed, and how far the body may be drawn under the creature. */
    private static final double STANDING_ON_FOUR = 50;
    private static final double SWINGING_ON_FOUR = 20;
    private static final double SINK_ON_FOUR = 10;
    private static final double UNDER = 1.75;
    /** How fast the body goes over between two feet and four, a second: slower than the hands, or it drops onto a slope. */
    private static final double CHANGE = 3;
    /** And how fast a hand becomes a foot or stops being one, however short the blend between two clips. */
    private static final double HAND_CHANGE = 8;
    /** A limb off the ground is held to it in full below this many times the height at which it counts as down, and is the animation's own above this share of its last stride's height (until there was one, above this many times the first). */
    private static final double LANDS = 1.25;
    private static final double FREE = 0.9;
    private static final double FREE_AT_FIRST = 4;
    /** How far down a palm must be turned to be a foot at all, and in full (1 is flat down); and its height, as a share of the arm, above which it is none, and over how much it becomes one. */
    private static final double TURNED = 0.5;
    private static final double TURNED_DOWN = 0.85;
    private static final double TOO_HIGH = 0.95;
    private static final double HIGH = 0.35;
    private static final double GAP = 0.5;
    private static final double JUMP = 4;
    /** How far above and below the creature's feet the ground is looked for, at its normal size. */
    static final double UP = 1.25;
    static final double DOWN = 1.75;

    /**
     * What one moment looks like.
     *
     * @param time     seconds on the game's clock
     * @param position where the creature stands in the world
     * @param frame    from the model's space to the world, around {@code position}: the turn and the size
     * @param active   whether its legs should be fitted at all just now
     * @param grounded whether the game says it stands on something
     * @param ridden   whether something rides it (the climb is not eased then)
     * @param fine     whether the sole's corners are read, or its middle only
     */
    public record Moment(double time, Vector3d position, Matrix4d frame, boolean active, boolean grounded, boolean ridden, boolean fine) {}

    /** One foot, as the debug drawing and the tests see it; world blocks. */
    public static final class Foot {
        public boolean planted;
        /** Where the sole was wanted, and the ground it was fitted to (NaN when none was found). */
        public final Vector3d target = new Vector3d();
        public double ground = Double.NaN;
        /** How far short of its place the leg stayed. */
        public double shortBy;
        /** Where the sole is drawn, and how high the animation lifts it over the floor. */
        public final Vector3d drawn = new Vector3d();
        public double lift;
        private final Vector3d last = new Vector3d();
        private final Vector3d lock = new Vector3d();
        private final Vector3d drift = new Vector3d();
        private final Vector3d landing = new Vector3d();
        private boolean landed;
        private final Follow height = new Follow();
        private double sure;
        private boolean known;
        private final Vector3d wrist = new Vector3d();
        private final Vector3d sole = new Vector3d();
        private final Quaterniond turn = new Quaterniond();
        /** The limb's length as animated, in the model; the height of the ground line where the sole was; and how it stood last. */
        private double length;
        private double line;
        /** The highest it went in this stride, and in the last. */
        private double peak;
        private double high;
        private final Stance stance = new Stance();
    }

    /** One hand, as the debug drawing and the tests see it; world blocks, and degrees for the elbow. */
    public static final class Hand {
        /** How far it is lifted over where the animation has it. */
        public double lifted;
        /** How deep its lowest point is still in the ground (less than 0: how far over it); NaN with no ground near. */
        public double in = Double.NaN;
        public double elbow;
        /** How much of a foot it is: 0 hangs free, 1 carries weight; and where it then stands. */
        public double bears;
        public final Foot palm = new Foot();
        private final Follow push = new Follow();
        private final Vector3d last = new Vector3d();
        private boolean known;
    }

    private final Rig rig;
    private final Follow rise = new Follow();
    private final Follow sink = new Follow();
    private final Slope slope = new Slope();
    /** How much this is a gait on four feet, and how far the body is leant with the ground for it. */
    private double four;
    private double leaned;
    private double size = 1;
    private final Vector3d moved = new Vector3d();
    public final Foot[] feet;
    public final Hand[] hands;
    /** Whether the hands' depth and the elbows' bend are worked out, for a record or a test: the drawing needs neither. */
    public boolean measured;
    private final Vector3d lastPosition = new Vector3d();
    private double lastTime = Double.NaN;
    private double airborne;
    private double weight;
    private double easing;
    private Pose answer;
    private double lowered;

    public Walker(final Rig rig) {
        this.rig = rig;
        this.feet = new Foot[rig.legs.size()];
        for (int i = 0; i < feet.length; i++) feet[i] = new Foot();
        this.hands = new Hand[rig.arms.size()];
        for (int i = 0; i < hands.length; i++) hands[i] = new Hand();
    }

    /** How far the body is drawn below (or, negative, above) the creature's real height, in blocks. */
    public double lowered() {
        return lowered;
    }

    /** How far the body is leant with the slope of the ground, its front up for more than 0, in radians. */
    public double leaned() {
        return leaned;
    }

    /** Whether the last answer differs from the animation at all. */
    public boolean working() {
        return weight > 0;
    }

    /**
     * Fits {@code pose}, the animation's pose at {@code now}, and returns the fitted one: the same object, changed, or the
     * one kept from before when this moment was already answered.
     */
    public Pose step(final Pose pose, final Moment now, final Ground ground) {
        if (now.time == lastTime && answer != null) return answer;
        size = now.frame.transformDirection(new Vector3d(0, 1, 0)).length();
        if (size < 1e-4) {
            // scaled to nothing by its clip there is nothing to fit, and it starts afresh when there is
            lastTime = Double.NaN;
            weight = 0;
            return pose;
        }
        final double passed = now.time - lastTime;
        final boolean fresh = !(passed > 0 && passed <= GAP) || lastPosition.distance(now.position) > JUMP;
        final double dt = fresh ? 0 : passed;
        airborne = now.grounded ? 0 : airborne + dt;
        // running down a slope on four feet it falls from edge to edge, and is still over the same ground
        final boolean on = now.active && (airborne < AIRBORNE || !fresh && four > 0.5 && slope.found() && now.position.y - slope.level() < UNDER * size);
        final double y = now.position.y;
        if (fresh) {
            for (final Hand h : hands) h.known = false;
            weight = on ? 1 : 0;
            easing = now.ridden ? 0 : 1;
            rise.reset(y);
            sink.reset(0);
        }
        weight = Math.clamp(weight + (on ? FADE : -FADE) * dt, 0, 1);
        easing = Math.clamp(easing + (now.ridden ? -FADE : FADE) * dt, 0, 1);
        // stiffer the longer it falls, so a long drop is not trailed a block behind and then caught up with at a jerk
        rise.ramp(y, dt, EASE + (EASE_IN_AIR - EASE) * Math.min(1, airborne / AIRBORNE));
        rise.hold(y, MOST_EASE * size);
        if (fresh) moved.zero();
        else moved.set(now.position).sub(lastPosition);
        lastTime = now.time;
        lastPosition.set(now.position);
        answer = pose;
        pose.place();
        final double w = smooth(weight);
        fit(pose, now, ground, fresh, dt, w, (rise.value() - y) * smooth(easing) * w);
        pose.settle();
        return pose;
    }

    private void fit(final Pose pose, final Moment now, final Ground ground, final boolean fresh, final double dt, final double w, final double eased) {
        final double y = now.position.y;
        final double base = onFour(pose, now, ground, fresh, dt, w, eased);
        final List<Rig.Leg> legs = rig.legs;
        double need = 0;
        double higher = Double.NEGATIVE_INFINITY;
        boolean any = false;
        for (int i = 0; i < feet.length; i++) {
            final Rig.Leg leg = legs.get(i);
            final Foot f = feet[i];
            aim(pose, leg, f, now, ground, fresh, dt, w, base);
        }
        lean(pose, w);
        final boolean standing = standing();
        for (int i = 0; i < feet.length; i++) {
            final Foot f = feet[i];
            if (f.sure <= 0) continue;
            any = true;
            // how far the hip must come down for this foot to reach, with the knee left a little bent
            final Vector3d a = world(now, pose.pivot(legs.get(i).limb().upper(), new Vector3d()));
            final Vector3d c = world(now, f.wrist);
            final double length = f.length * size * REACH;
            final Vector3d to = new Vector3d(f.target).add(c).sub(world(now, f.sole));
            final double out = (to.x - a.x) * (to.x - a.x) + (to.z - a.z) * (to.z - a.z);
            final double reach = Math.sqrt(Math.max(0.01 * length * length, length * length - out));
            need = Math.max(need, (a.y + base - reach - to.y) * (f.planted ? 1 : soon(f.lift / size, standing)) * f.sure);
            if (f.planted) higher = Math.max(higher, f.height.value());
        }
        // counted from the higher planted foot, since the game stands a creature on whatever is under any part of its box
        final double over = higher > Double.NEGATIVE_INFINITY ? y + base - higher : 0;
        need = over + soft(need - over, rig.file.crouch() * size);
        if (four > 0) need += (runs(fresh, dt) - need) * four;
        if (fresh) sink.reset(need);
        else {
            final double to = any ? need : 0;
            sink.jump(to, dt, to > sink.value() ? SINK + (SINK_ON_FOUR - SINK) * four : LIFT);
        }
        lowered = sink.value() * w - base;
        if (w <= 0) {
            for (final Hand h : hands) h.known = false;
            return;
        }
        pose.sink(rig.lowered, lowered / size);
        final Matrix4d back = new Matrix4d(now.frame).invert();
        for (int i = 0; i < feet.length; i++) {
            final Foot f = feet[i];
            stand(pose, legs.get(i), f, now, ground, 1 - four * (1 - lands(f)), back);
        }
        for (int i = 0; i < hands.length; i++) {
            final Hand h = hands[i];
            if (h.bears > 0) stand(pose, rig.arms.get(i).palm(), h.palm, now, ground, h.bears * (1 - four * (1 - lands(h.palm))), back);
        }
        for (int i = 0; i < hands.length; i++) give(pose, rig.arms.get(i), hands[i], now, ground, dt, w, back);
    }

    /**
     * On four feet: which hands carry, where they go, and the ground line. Gives what the body is drawn at over the creature's own
     * height, before it sinks for anything: the eased climb on two feet, and the line on four.
     */
    private double onFour(final Pose pose, final Moment now, final Ground ground, final boolean fresh, final double dt, final double w, final double eased) {
        final double had = four;
        four = 0;
        for (int i = 0; i < hands.length; i++) {
            final Hand h = hands[i];
            final double was = h.bears;
            h.bears = bears(pose, rig.arms.get(i));
            if (!fresh) h.bears = Math.clamp(h.bears, was - HAND_CHANGE * dt, was + HAND_CHANGE * dt);
            h.palm.known = was > 0 && h.bears > 0;
            if (h.bears <= 0) h.palm.planted = false;
            four += h.bears / hands.length;
        }
        if (!fresh) four = Math.clamp(four, had - CHANGE * dt, had + CHANGE * dt);
        if (four <= 0) return eased;
        slope.follow(rig, pose, now, ground, fresh || had <= 0, dt, size, moved);
        final double base = eased + (Math.clamp(slope.level() - now.position.y, -UNDER * size, MOST_EASE * size) * w - eased) * four;
        for (int i = 0; i < hands.length; i++) {
            final Hand h = hands[i];
            if (h.bears > 0) aim(pose, rig.arms.get(i).palm(), h.palm, now, ground, fresh || !h.palm.known, dt, w, base);
        }
        return base;
    }

    /** How much a hand is a foot: its palm turned down, and no higher than a stride lifts it. From the pose alone, so it comes and goes as one gait is blended into another, whatever their clips are called. */
    private static double bears(final Pose pose, final Rig.Arm arm) {
        if (arm.palm() == null) return 0;
        final TwoBone.Limb l = arm.limb();
        final double down = -pose.turn(l.end(), new Quaterniond()).transform(new Vector3d(arm.faces())).y;
        if (down <= TURNED) return 0;
        final double high = pose.point(l.end(), l.tip(), new Vector3d()).y / length(pose, l);
        return smooth(Math.clamp((down - TURNED) / (TURNED_DOWN - TURNED), 0, 1)) * smooth(Math.clamp((TOO_HIGH - high) / HIGH, 0, 1));
    }

    private static double length(final Pose pose, final TwoBone.Limb l) {
        final Vector3d joint = pose.pivot(l.lower(), new Vector3d());
        return pose.pivot(l.upper(), new Vector3d()).distance(joint) + joint.distance(TwoBone.wrist(pose, l, new Vector3d()));
    }

    private boolean standing() {
        for (final Foot f : feet) if (f.planted) return true;
        for (final Hand h : hands) if (h.palm.planted) return true;
        return false;
    }

    /** Leans the body with the ground line, once every limb has been read as it is animated. */
    private void lean(final Pose pose, final double w) {
        leaned = 0;
        if (four <= 0) return;
        final Vector3d about = Slope.about(rig, pose);
        for (int i = 0; i < feet.length; i++) learn(pose, rig.legs.get(i), feet[i], about);
        for (int i = 0; i < hands.length; i++) if (hands[i].bears > 0) learn(pose, rig.arms.get(i).palm(), hands[i].palm, about);
        leaned = slope.lean() * four * w;
        Slope.lean(rig, pose, leaned, slope.dip() * four * w);
    }

    private static void learn(final Pose pose, final Rig.Leg leg, final Foot f, final Vector3d about) {
        f.stance.add(f.planted, about, pose.pivot(leg.limb().upper(), new Vector3d()), f.wrist, f.sole);
    }

    /** How far under the ground line the body runs on four feet, in blocks. */
    private double runs(final boolean fresh, final double dt) {
        final Stance[] under = new Stance[feet.length];
        final double[] legs = new double[feet.length];
        for (int i = 0; i < feet.length; i++) {
            under[i] = feet[i].stance;
            legs[i] = feet[i].length;
        }
        final Stance[] palms = new Stance[hands.length];
        final double[] arms = new double[hands.length];
        for (int i = 0; i < hands.length; i++) {
            if (hands[i].bears > 0) palms[i] = hands[i].palm.stance;
            arms[i] = hands[i].palm.length;
        }
        return slope.height(rig, under, legs, palms, arms, fresh, dt) * size;
    }

    /** How much a limb is held to the ground: in full on it and just over it, not at all high in a stride. */
    private double lands(final Foot f) {
        final double lands = LANDS * rig.file.plant() * size;
        final double free = Math.max(FREE * f.high, (f.high > 0 ? LANDS + 0.5 : FREE_AT_FIRST) * rig.file.plant() * size);
        return f.planted ? 1 : smooth(Math.clamp((free - f.lift) / (free - lands), 0, 1));
    }

    /**
     * Puts a foot, or a hand that is one, where {@link #aim} found: {@code held} of the way there from where the body now carries
     * it, so that on four feet a limb in the air keeps the shape its animation gives it, and is only kept out of the ground.
     */
    private void stand(final Pose pose, final Rig.Leg leg, final Foot f, final Moment now, final Ground ground, final double held, final Matrix4d back) {
        final TwoBone.Limb l = leg.limb();
        final int last = TwoBone.last(l);
        final Vector3d to = new Vector3d(f.target).add(world(now, f.wrist)).sub(world(now, f.sole));
        final Quaterniond turn = new Quaterniond(f.turn);
        if (held < 1) {
            final Vector3d end = world(now, TwoBone.wrist(pose, l, new Vector3d()));
            final Vector3d under = world(now, pose.point(last, l.tip(), new Vector3d()));
            to.sub(end).mul(held).add(end);
            turn.set(pose.turn(last, new Quaterniond()).slerp(f.turn, held));
            final double x = under.x + to.x - end.x;
            final double z = under.z + to.z - end.z;
            // kept out of the ground on its way, the more the freer it is, so that nothing jumps as it lifts
            final double in = under(leg, now, ground, x, z) + CLEAR * size - (under.y + to.y - end.y);
            if (in > 0) to.y += in * Math.min(1, 4 * (1 - held)) * four;
        }
        f.shortBy = TwoBone.solve(pose, l, back.transformPosition(to.sub(now.position)), turn) * size;
        f.drawn.set(world(now, pose.point(last, l.tip(), new Vector3d())));
    }

    /**
     * Lifts a hand that is in the ground, or about to be, until its lowest point is over it: the elbow folds, and the hand keeps
     * the turn its animation gave it. After the body and the legs, since the body carries the shoulders.
     */
    private void give(final Pose pose, final Rig.Arm arm, final Hand h, final Moment now, final Ground ground, final double dt, final double w, final Matrix4d back) {
        final TwoBone.Limb l = arm.limb();
        final Vector3d hand = world(now, pose.pivot(l.end(), new Vector3d()));
        final boolean moves = h.known && dt > 0;
        final Vector3d go = moves ? new Vector3d(hand).sub(h.last).mul(AHEAD / dt) : new Vector3d();
        h.last.set(hand);
        double need = 0;
        // far away the hands are left as they are animated; and one that is wholly a foot stands on the ground already
        if (now.fine && h.bears < 1) {
            for (final Vector3d tip : arm.tips()) {
                final Vector3d p = world(now, pose.point(l.end(), tip, new Vector3d()));
                for (int part = 0; part <= (moves ? 2 : 0); part++) {
                    final double top = under(ground, now, p.x + go.x * part / 2, p.z + go.z * part / 2);
                    if (!Double.isNaN(top)) need = Math.max(need, top + CLEAR * size - (p.y + Math.min(0, go.y) * part / 2));
                }
            }
        }
        need *= 1 - h.bears;
        if (!h.known) h.push.reset(need);
        else h.push.jump(need, dt, need > h.push.value() ? ARM_UP : ARM_DOWN);
        h.known = true;
        h.lifted = h.push.value() * w;
        if (h.lifted > 1e-4) {
            TwoBone.solve(pose, l, back.transformPosition(new Vector3d(hand).add(0, h.lifted, 0).sub(now.position)), pose.turn(l.end(), new Quaterniond()));
        }
        if (!measured) return;
        h.in = Double.NaN;
        for (final Vector3d tip : arm.tips()) {
            final Vector3d p = world(now, pose.point(l.end(), tip, new Vector3d()));
            final double top = under(ground, now, p.x, p.z);
            if (!Double.isNaN(top) && !(h.in >= top - p.y)) h.in = top - p.y;
        }
        final Vector3d elbow = pose.pivot(l.lower(), new Vector3d());
        h.elbow = Math.toDegrees(new Vector3d(elbow).sub(pose.pivot(l.upper(), new Vector3d())).angle(pose.pivot(l.end(), new Vector3d()).sub(elbow)));
    }

    private double under(final Ground ground, final Moment now, final double x, final double z) {
        return ground.top(x, z, now.position.y + UP * size, now.position.y - DOWN * size);
    }

    /** {@code asked}, as long as it is well within {@code most}; nearer to it, ever less of it, and never all. */
    static double soft(final double asked, final double most) {
        final double free = most * FREELY;
        if (asked <= free || most <= 0) return Math.min(asked, most);
        return free + (most - free) * (1 - Math.exp(-(asked - free) / (most - free)));
    }

    /** Where this foot goes: held where it landed, on the ground there, at the height the animation lifts it. */
    private void aim(final Pose pose, final Rig.Leg leg, final Foot f, final Moment now, final Ground ground, final boolean fresh, final double dt, final double w, final double base) {
        final TwoBone.Limb l = leg.limb();
        final int last = TwoBone.last(l);
        TwoBone.wrist(pose, l, f.wrist);
        pose.point(last, l.tip(), f.sole);
        pose.turn(last, f.turn);
        final double y = now.position.y;
        final Vector3d at = world(now, f.sole);
        final double lift = at.y - y;
        f.lift = lift;
        f.length = length(pose, l);
        final double back = dt > 0 ? (f.sole.z - f.last.z) * size / dt : 0;
        f.last.set(f.sole);
        final double low = rig.file.plant() * size;
        final boolean was = f.planted;
        f.planted = fresh || dt <= 0 ? lift < low : lift < (was ? low * 1.25 : low) && back > (was ? -0.2 : -0.05) * size;

        if (fresh) {
            f.drift.zero();
            f.peak = 0;
            f.high = 0;
        }
        f.peak = Math.max(f.peak, lift);
        if (f.planted) {
            if (!was && f.peak > low) f.high = f.peak;
            f.peak = 0;
            if (!was || fresh) {
                f.lock.set(at).add(f.drift);
                f.landing.set(f.sole);
                f.landed = true;
            }
            f.drift.set(f.lock).sub(at);
            f.drift.y = 0;
            final double far = f.drift.length();
            final double most = rig.file.hold() * size;
            if (far > most) f.drift.mul(most / far);
            f.lock.set(at).add(f.drift);
        } else f.drift.mul(Math.exp(-10 * dt));

        final double x = at.x + f.drift.x;
        final double z = at.z + f.drift.z;
        double under = under(leg, now, ground, x, z);
        // in the swing, once the foot is ahead of the hip, the ground it is about to land on counts too
        if (!f.planted && f.landed && f.sole.z < pose.pivot(l.upper(), new Vector3d()).z) {
            final Vector3d there = world(now, new Vector3d(f.landing));
            final double next = under(leg, now, ground, there.x, there.z);
            under = Double.isNaN(under) ? next : Double.isNaN(next) ? under : Math.max(under, next);
        }
        f.ground = under;
        // on four feet the height kept goes along with the ground line: it climbs a slope with the foot, and is not left behind
        final double line = four > 0 ? slope.at(x, z) : y;
        if (!fresh && four > 0) f.height.carry((line - f.line) * four);
        f.line = line;
        final boolean found = !Double.isNaN(under);
        if (fresh) f.sure = found ? 1 : 0;
        // ground found again after none at all (a long fall, a gap): the height remembered is of a place left behind
        if (fresh || found && f.sure <= 0) f.height.reset(found ? under : y);
        f.sure = Math.clamp(f.sure + (found ? FADE : -FADE) * dt, 0, 1);
        if (found) f.height.jump(under, dt, f.planted ? STANDING + (STANDING_ON_FOUR - STANDING) * four : SWINGING + (SWINGING_ON_FOUR - SWINGING) * four);
        final double s = smooth(f.sure) * w;
        final double plain = y + base + lift;
        f.target.set(at.x + f.drift.x * s, plain + (f.height.value() + lift - plain) * s, at.z + f.drift.z * s);
    }

    /** The highest ground under the sole's middle and its four corners. */
    private double under(final Rig.Leg leg, final Moment now, final Ground ground, final double x, final double z) {
        // around the creature's own height on two feet, and around the ground line on four, whose ends are far above and below it
        final double about = now.position.y + (four > 0 ? (slope.at(x, z) - now.position.y) * four : 0);
        final double highest = about + UP * size;
        final double lowest = about - DOWN * size;
        double best = ground.top(x, z, highest, lowest);
        if (!now.fine || leg.toe() == leg.heel() && leg.width() == 0) return best;
        final double middle = leg.limb().tip().z;
        for (int corner = 0; corner < 4; corner++) {
            final double along = (corner < 2 ? leg.toe() : leg.heel()) - middle;
            final Vector3d d = now.frame.transformDirection(new Vector3d((corner % 2 == 0 ? -0.5 : 0.5) * leg.width() / 16, 0, along / 16));
            final double h = ground.top(x + d.x, z + d.z, highest, lowest);
            if (Double.isNaN(best) || h > best) best = h;
        }
        return best;
    }

    private static Vector3d world(final Moment now, final Vector3d model) {
        return now.frame.transformPosition(new Vector3d(model)).add(now.position);
    }

    /** How much a foot in the swing already counts: little while it is high, nearly in full just before it lands; with nothing on the ground at all, only then. */
    private double soon(final double lift, final boolean standing) {
        final double near = Math.clamp(1 - lift / (2 * rig.file.plant()), 0, 1);
        return standing ? 0.3 + 0.7 * near : near;
    }

    private static double smooth(final double t) {
        return t * t * (3 - 2 * t);
    }
}
