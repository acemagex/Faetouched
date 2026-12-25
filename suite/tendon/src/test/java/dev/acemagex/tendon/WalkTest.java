package dev.acemagex.tendon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.acemagex.tendon.core.Ground;
import dev.acemagex.tendon.core.Tally;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * The giant walked over blocks as a server and a client would move it (a box 1.9 wide that stands on the highest thing under
 * it and steps up one block at once, falls by the game's gravity, and reaches the client a third at a time), its feet
 * measured where GeckoLib draws them. The lines each ground must keep are set just above the first run of this code, which came
 * out near the sketch's numbers (prototypes/ik-mod/walk.js) and were tightened since. A line is raised only for a change that gains
 * more than it costs, and the reason is written here: on 2026-12-16 the body was made to sink in time for a foot to land,
 * which took hanging on stairs up from 33% to 14%, and cost a foot moving at 6.1 in place of 5.5 going down stairs (line 6 to
 * 6.5) and, after a drop, a body caught up with faster (4.2 to 5.5) and dipping deeper (0.35 to 0.47).
 * The same day the crouch was freed to go as deep as the ground asks (hanging on stairs down from 34% to 23%, on the fall from
 * 17% to 9%), which raised: on the fall a foot's speed 5 to 5.6 and the body's 4 to 4.9, going up stairs the sunk share 8.5 to
 * 9.3 and a foot's speed 9 to 11.8, on the rise the body's 0.5 to 0.6, and going down stairs the sunk share 1 to 1.2. Every
 * other line came down.
 */
class WalkTest {

    private static final double YAW = -90;
    private static final double SPEED = 1.17;

    private static int mod(final double x, final int n) {
        return Math.floorMod((int) Math.floor(x), n);
    }

    private static final Map<String, DoubleUnaryOperator> TRACKS = new LinkedHashMap<>();

    static {
        final double[] broken = {0, 0, 0, 1, 1, 0.5, 0, 0, 0.5, 1, 1, 0, 0, 0.125, 0.5, 0};
        TRACKS.put("flat", x -> 0);
        TRACKS.put("slabs", x -> mod(x, 4) < 2 ? 0 : 0.5);
        TRACKS.put("one block", x -> mod(x, 12) < 6 ? 0 : 1);
        TRACKS.put("broken", x -> broken[mod(x, 16)]);
        TRACKS.put("rise", x -> Math.floor(x) / 2);
        TRACKS.put("fall", x -> -Math.floor(x) / 2);
        TRACKS.put("stairs up", x -> Math.floor(x * 2) / 2);
        TRACKS.put("stairs down", x -> -Math.floor(x * 2) / 2);
    }

    /** Percent of planted time hanging and sunk, the planted feet's slide, the fastest the body rises, a foot moves up or down, and the body sinks; and the mod's own tally. */
    record Seen(double hangs, double sunk, double slide, double rise, double jerk, double drop, JsonObject tally) {}

    private static Seen walk(final Giant g, final DoubleUnaryOperator h, final boolean fitted, final int fps, final double speed) {
        final Ground ground = (x, z, highest, lowest) -> {
            final double t = h.applyAsDouble(x);
            return t <= highest && t >= lowest ? t : Double.NaN;
        };
        double server = box(h, 0);
        double fall = 0;
        double client = server;
        double was = server;
        boolean stands = true;
        int tick = 0;
        double n = 0;
        double hangs = 0;
        double sunk = 0;
        double slide = 0;
        double rise = 0;
        double jerk = 0;
        double drop = 0;
        final Tally tally = new Tally();
        double bodyWas = Double.NaN;
        final String[] sides = {"left", "right"};
        final Vector3d[] soleWas = new Vector3d[2];
        final boolean[] plantedWas = new boolean[2];
        final Vector3d[] plainWas = new Vector3d[2];
        for (int i = 0; i < fps * 40; i++) {
            final double time = (double) i / fps;
            while (tick < time * 20) {
                tick++;
                final double to = box(h, speed * tick / 20);
                if (to < server - 1e-9) {
                    fall = (fall - 0.08) * 0.98;
                    server = Math.max(to, server + fall);
                    stands = server <= to;
                    if (stands) fall = 0;
                } else {
                    server = to;
                    fall = 0;
                    stands = true;
                }
                was = client;
                client += (server - client) / 3;
            }
            final Vector3d at = new Vector3d(speed * time, was + (client - was) * (time * 20 - (tick - 1)), 0.5);
            g.animate(time);
            // what the animation alone does: which feet it has down, and how high
            final Vector3d[] plain = {g.sole("left", at, YAW), g.sole("right", at, YAW)};
            final boolean[] planted = new boolean[2];
            for (int s = 0; s < 2; s++) {
                final double model = plain[s].x - at.x;
                planted[s] = plainWas[s] != null && model < plainWas[s].x && plain[s].y - at.y < 0.26;
                plainWas[s] = new Vector3d(model, 0, 0);
            }
            if (fitted) g.fit(time, at, YAW, true, stands, ground);
            final double body = at.y - (fitted ? g.walker.lowered() : 0);
            if (fitted && time > 3) tally.add(g.walker, time, at.y);
            if (time > 3) {
                rise = Math.max(rise, (body - bodyWas) * fps);
                drop = Math.max(drop, (bodyWas - body) * fps);
                for (int s = 0; s < 2; s++) {
                    final Vector3d sole = g.sole(sides[s], at, YAW);
                    jerk = Math.max(jerk, Math.abs(sole.y - soleWas[s].y) * fps);
                    if (planted[s]) {
                        n++;
                        double top = h.applyAsDouble(sole.x);
                        for (final double along : new double[] {-0.5, 0.5}) top = Math.max(top, h.applyAsDouble(sole.x + along));
                        final double off = sole.y - (plain[s].y - at.y) - top;
                        if (off > 0.1) hangs++;
                        if (off < -0.1) sunk++;
                        if (plantedWas[s]) slide += Math.abs(sole.x - soleWas[s].x) * fps;
                    }
                }
            }
            for (int s = 0; s < 2; s++) {
                soleWas[s] = g.sole(sides[s], at, YAW);
                plantedWas[s] = planted[s];
            }
            bodyWas = body;
        }
        return new Seen(100 * hangs / n, 100 * sunk / n, slide / n, rise, jerk, drop, tally.report());
    }

    private static double box(final DoubleUnaryOperator h, final double x) {
        double top = Double.NEGATIVE_INFINITY;
        for (double k = -0.95; k <= 0.9501; k += 0.05) top = Math.max(top, h.applyAsDouble(x + k));
        return top;
    }

    @Test
    void feetStandOnTheGround() {
        // hangs, sunk, slide, rise, jerk, drop
        final Map<String, double[]> lines = new LinkedHashMap<>();
        lines.put("flat", new double[] {0, 0, 0.1, 0.4, 1.5, 0.5});
        lines.put("slabs", new double[] {3.6, 1, 0.12, 1.4, 4.5, 3.2});
        lines.put("one block", new double[] {5.2, 1, 0.1, 2.4, 6.5, 4.4});
        lines.put("broken", new double[] {5.5, 1.5, 0.12, 2.7, 12, 5.8});
        lines.put("rise", new double[] {4.5, 3, 0.14, 2.8, 6.5, 0.6});
        lines.put("fall", new double[] {9.5, 1, 0.12, 0.5, 5.6, 4.9});
        lines.put("stairs up", new double[] {17, 9.3, 0.2, 4, 11.8, 1});
        lines.put("stairs down", new double[] {25, 1.2, 0.16, 0.5, 6.3, 5.6});
        final List<String> broken = new ArrayList<>();
        for (final double ankle : new double[] {0, 10}) {
            for (final Map.Entry<String, DoubleUnaryOperator> t : TRACKS.entrySet()) {
                final Seen with = walk(new Giant(ankle, 1.25), t.getValue(), true, 60, SPEED);
                final Seen without = walk(new Giant(ankle, 1.25), t.getValue(), false, 60, SPEED);
                final double[] line = lines.get(t.getKey());
                final double[] got = {with.hangs, with.sunk, with.slide, with.rise, with.jerk, with.drop};
                System.out.printf("ankle %2.0f %-12s with: hangs %4.1f%% sunk %4.1f%% slides %.2f rises %.1f foot %4.1f sinks %.1f | without: hangs %4.1f%% sunk %4.1f%% slides %.2f rises %.1f sinks %.1f | tally: hangs %s sunk %s%n",
                    ankle, t.getKey(), with.hangs, with.sunk, with.slide, with.rise, with.jerk, with.drop, without.hangs, without.sunk, without.slide, without.rise, without.drop, with.tally.get("hangs_percent"), with.tally.get("sunk_percent"));
                for (final String k : new String[] {"hangs_percent", "sunk_percent"}) {
                    final double mine = k.startsWith("hangs") ? with.hangs : with.sunk;
                    if (Math.abs(with.tally.get(k).getAsDouble() - mine) > 10) broken.add("ankle " + ankle + " " + t.getKey() + ": the tally's " + k + " " + with.tally.get(k) + ", the test's " + mine);
                }
                // each is counted at all: a track where it is plainly there
                if (t.getKey().equals("stairs down") && with.tally.get("hangs_percent").getAsDouble() < 10) broken.add("the tally counts no hanging");
                if (t.getKey().equals("stairs up") && with.tally.get("sunk_percent").getAsDouble() < 1) broken.add("the tally counts no sinking");
                for (int i = 0; i < line.length; i++) if (got[i] > line[i]) broken.add("ankle " + ankle + " " + t.getKey() + ": " + new String[] {"hangs", "sunk", "slide", "rise", "jerk", "drop"}[i] + " " + got[i] + " > " + line[i]);
            }
        }
        assertTrue(broken.isEmpty(), String.join("\n", broken));
    }

    @Test
    void handsGiveWayToTheGroundAndNoFurtherThanTheyMayFold() {
        final List<String> wrong = new ArrayList<>();
        try {
            for (final double fold : new double[] {125, 80}) {
                Giant.FOLD = fold;
                for (final double ankle : new double[] {0, 10}) {
                    for (final Map.Entry<String, DoubleUnaryOperator> t : TRACKS.entrySet()) {
                        final JsonObject r = walk(new Giant(ankle, 1.25), t.getValue(), true, 60, SPEED).tally;
                        final double in = r.get("hands_in_the_ground_percent").getAsDouble();
                        final double elbow = r.get("tightest_elbow").getAsDouble();
                        System.out.printf("hands: fold %.0f ankle %2.0f %-12s in the ground %4.1f%%, at most %.2f deep; elbow %.0f at most%n", fold, ankle, t.getKey(), in, r.get("deepest_hand").getAsDouble(), elbow);
                        if (elbow > fold + 0.5) wrong.add(t.getKey() + ": an elbow folds " + elbow + " of " + fold);
                        if (fold == 125 && in > 0.6) wrong.add("ankle " + ankle + " " + t.getKey() + ": the hands are in the ground " + in + "% of the time");
                    }
                }
            }
        } finally {
            Giant.FOLD = 125;
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void anElbowNeverSnapsAsItsArmStartsOrStopsGivingWay() {
        final List<String> wrong = new ArrayList<>();
        for (final String track : new String[] {"one block", "broken", "stairs up", "stairs down"}) {
            final DoubleUnaryOperator h = TRACKS.get(track);
            final Ground ground = (x, z, highest, lowest) -> {
                final double t = h.applyAsDouble(x);
                return t <= highest && t >= lowest ? t : Double.NaN;
            };
            final Giant g = new Giant(0, 1.25);
            int started = 0;
            double worst = 0;
            double before = 0;
            for (int i = 0; i < 60 * 40; i++) {
                final double time = i / 60.0;
                final Vector3d at = new Vector3d(SPEED * time, box(h, SPEED * time), 0.5);
                g.animate(time);
                final Quaternionf arm = turn(g, "left_arm");
                final Quaternionf fore = turn(g, "left_forearm");
                g.fit(time, at, YAW, true, true, ground);
                final double lifted = g.walker.hands[0].lifted;
                if (lifted > 1e-4 && before <= 1e-4) started++;
                before = lifted;
                if (lifted > 0.004) continue;
                worst = Math.max(worst, Math.max(apart(arm, turn(g, "left_arm")), apart(fore, turn(g, "left_forearm"))));
            }
            System.out.printf("elbow: %-12s gives way %d times; lifted next to nothing, its bones are turned at most %.2f degrees%n", track, started, worst);
            if (started == 0) wrong.add(track + ": the arm never gives way, so this shows nothing");
            if (worst > 1.5) wrong.add(track + ": " + worst + " degrees");
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    private static Quaternionf turn(final Giant g, final String bone) {
        return new Quaternionf().rotationZYX(g.bone(bone).getRotZ(), g.bone(bone).getRotY(), g.bone(bone).getRotX());
    }

    private static double apart(final Quaternionf a, final Quaternionf b) {
        return Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(a.dot(b)))));
    }

    @Test
    void aCreatureSeenAgainElsewhereHasItsArmsDown() {
        // up a long stair, then at once on flat ground far away; and on the stair again after a while unseen
        final Ground stairs = (x, z, highest, lowest) -> Math.floor(x * 2) / 2;
        final Giant g = new Giant(0, 1.25);
        double lifted = 0;
        int i = 0;
        for (; i < 600 && !(i > 300 && lifted > 0.5); i++) {
            final Vector3d at = new Vector3d(SPEED * i / 60.0, box(x -> Math.floor(x * 2) / 2, SPEED * i / 60.0), 0.5);
            g.animate(i / 60.0);
            g.fit(i / 60.0, at, YAW, true, true, stairs);
            lifted = g.walker.hands[0].lifted;
        }
        assertTrue(lifted > 0.5, "the arm gives way on the stair: " + lifted);
        g.animate(i / 60.0);
        g.fit(i / 60.0, new Vector3d(1000, 0, 0.5), YAW, true, true, (x, z, highest, lowest) -> 0);
        assertEquals(0, g.walker.hands[0].lifted, 1e-9, "on flat ground far away");
        final double later = i / 60.0 + 0.7;
        g.animate(later);
        g.fit(later, new Vector3d(1000 + SPEED * 0.7, box(x -> Math.floor(x * 2) / 2, 1000 + SPEED * 0.7), 0.5), YAW, true, true, stairs);
        assertTrue(g.walker.hands[0].in < 0.4, "seen again, its hand is " + g.walker.hands[0].in + " in the stair");
    }

    @Test
    void onFlatGroundTheArmsAreLeftAsTheyAreAnimated() {
        final Giant g = new Giant(0, 1.25);
        final Vector3d at = new Vector3d(0, 0, 0.5);
        for (int i = 0; i < 300; i++) {
            final double time = i / 60.0;
            at.x = SPEED * time;
            g.animate(time);
            final double bend = g.bone("left_forearm").getRotX();
            g.fit(time, at, YAW, true, true, (x, z, highest, lowest) -> 0);
            assertEquals(0, g.walker.hands[0].lifted, 1e-9, "frame " + i);
            assertEquals(bend, g.bone("left_forearm").getRotX(), 1e-6, "frame " + i);
        }
    }

    @Test
    void standingWithAFootOnEachOfTwoHeights() {
        for (final double ankle : new double[] {0, 10}) {
            final Giant g = new Giant(ankle, 1.25);
            // standing still across a half step that runs along its walk: the right foot's side is half a block lower
            final Ground ground = (x, z, highest, lowest) -> z > 0.5 ? 0 : 0.5;
            final Vector3d at = new Vector3d(0, 0.5, 0.5);
            for (int i = 0; i < 180; i++) {
                g.animate(0);
                for (final String b : new String[] {"left_leg", "right_leg", "left_shin", "right_shin", "body"}) {
                    g.bone(b).updateRotation(0, 0, 0);
                    g.bone(b).updatePosition(0, 0, 0);
                }
                if (ankle > 0) for (final String b : new String[] {"left_foot", "right_foot"}) g.bone(b).updateRotation(0, 0, 0);
                g.fit(i / 60.0, at, YAW, true, true, ground);
            }
            for (final String side : new String[] {"left", "right"}) {
                final Vector3d sole = g.sole(side, at, YAW);
                assertEquals(ground.top(sole.x, sole.z, 9, -9) + 0.01, sole.y, 0.02, side + " sole, ankle " + ankle);
            }
            assertTrue(g.walker.lowered() > 0.4 && g.walker.lowered() < 0.6, "the body sank " + g.walker.lowered());
        }
    }

    /** The giant's walk playing while its body moves and turns as given; what the mod's own tally says of it. */
    private static JsonObject moved(final double speed, final double turn, final boolean fitted, final Ground ground) {
        final Giant g = new Giant(0, 1.25);
        final Tally tally = new Tally();
        final Vector3d at = new Vector3d(0, 0, 0);
        double farthest = 0;
        double slid = 0;
        double down = 0;
        boolean was = false;
        Vector3d last = null;
        for (int i = 0; i < 60 * 20; i++) {
            final double time = i / 60.0;
            final double yaw = turn * time;
            at.add(-Math.sin(Math.toRadians(yaw)) * speed / 60, 0, Math.cos(Math.toRadians(yaw)) * speed / 60);
            g.animate(time);
            g.fit(time, at, yaw, fitted, true, ground);
            tally.add(g.walker, time, at.y);
            final Vector3d sole = g.sole("left", at, yaw);
            if (last != null) farthest = Math.max(farthest, last.distance(sole) * 60);
            final boolean planted = g.walker.feet[0].planted;
            if (planted && was) {
                down++;
                slid += last.distance(sole) * 60;
            }
            was = planted;
            last = sole;
        }
        final JsonObject o = tally.report();
        o.addProperty("left_slides", slid / down);
        o.addProperty("fastest", farthest);
        return o;
    }

    @Test
    void slowOrTurningOrBackwardItSlidesLessAndNothingTears() {
        final Ground flat = (x, z, highest, lowest) -> 0;
        final List<String> wrong = new ArrayList<>();
        final double[][] ways = {{SPEED, 0}, {SPEED / 2, 0}, {0, 0}, {0, 60}, {0, 120}, {SPEED, 45}, {-SPEED, 0}};
        final double[] slides = {0.02, 0.3, 0.9, 0.85, 1.2, 0.2, 2.1};
        for (int i = 0; i < ways.length; i++) {
            final JsonObject r = moved(ways[i][0], ways[i][1], true, flat);
            final String way = "speed " + ways[i][0] + ", turning " + ways[i][1];
            System.out.println("moved: " + way + ": " + r);
            final double without = moved(ways[i][0], ways[i][1], false, flat).get("left_slides").getAsDouble();
            System.out.printf("moved: the left foot slides %.2f, without Tendon %.2f%n", r.get("left_slides").getAsDouble(), without);
            if (r.get("left_slides").getAsDouble() >= without) wrong.add(way + ": slides " + r.get("left_slides") + ", no less than the " + without + " without");
            if (r.get("slide_blocks_a_second").getAsDouble() > slides[i]) wrong.add(way + ": slides " + r.get("slide_blocks_a_second"));
            if (r.get("hangs_percent").getAsDouble() > 1 || r.get("sunk_percent").getAsDouble() > 1) wrong.add(way + ": " + r);
            if (r.get("fastest").getAsDouble() > 12) wrong.add(way + ": a foot moves at " + r.get("fastest"));
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void aBootBesideALedgeStandsOnItAndNotInIt() {
        // the ledge's edge runs along the walk, a little inside the right boot's width (its middle is 7 pixels out)
        final Giant g = new Giant(0, 1.25);
        final Ground ground = (x, z, highest, lowest) -> z > 0.5 + 10.0 / 16 ? 0.5 : 0;
        final Vector3d at = new Vector3d(0, 0.5, 0.5);
        for (int i = 0; i < 180; i++) {
            g.animate(0.5);
            g.fit(i / 60.0, at, YAW, true, true, ground);
        }
        double high = 0;
        for (final String side : new String[] {"left", "right"}) if (g.sole(side, at, YAW).z > 0.5) high = g.sole(side, at, YAW).y;
        assertTrue(high > 0.45, "the boot over the edge stands at " + high);
    }

    @Test
    void aDropEndsWhereItLandsWithoutAJerkOrAThrow() {
        final List<String> wrong = new ArrayList<>();
        for (final int blocks : new int[] {1, 2, 3, 6, 10, 20, 30}) {
            final Giant g = new Giant(0, 1.25);
            // after a second the floor is gone from under it; the one below is out of reach at first on a long drop
            final int[] tick = {0};
            final Ground ground = (x, z, highest, lowest) -> {
                final double floor = tick[0] <= 20 ? 0 : -blocks;
                return floor >= lowest && floor <= highest ? floor : Double.NaN;
            };
            double server = 0;
            double fall = 0;
            double client = 0;
            double was = 0;
            double bodyWas = 0;
            double fastest = 0;
            double above = 0;
            double plain = 0;
            double atWas = 0;
            double lowest = 0;
            double throwUp = 0;
            double below = 0;
            for (int i = 0; i < 240; i++) {
                final double time = i / 60.0;
                while (tick[0] < time * 20) {
                    tick[0]++;
                    if (tick[0] > 20) {
                        fall = (fall - 0.08) * 0.98;
                        server = Math.max(-blocks, server + fall);
                    }
                    was = client;
                    client += (server - client) / 3;
                }
                final Vector3d at = new Vector3d(0, was + (client - was) * (time * 20 - (tick[0] - 1)), 0.5);
                g.animate(0.5);
                g.fit(time, at, YAW, true, tick[0] <= 20 || server <= -blocks, ground);
                final double body = at.y - g.walker.lowered();
                if (i > 0) fastest = Math.max(fastest, (bodyWas - body) * 60);
                above = Math.max(above, -g.walker.lowered());
                if (i > 0) plain = Math.max(plain, (atWas - at.y) * 60);
                atWas = at.y;
                lowest = Math.min(lowest, body);
                throwUp = Math.max(throwUp, body - lowest);
                below = Math.max(below, g.walker.lowered());
                bodyWas = body;
            }
            System.out.printf("drop of %d: the body falls at most %.1f blocks a second (%.1f without), is drawn at most %.2f above and %.2f below its place, and rises %.2f after landing%n", blocks, fastest, plain, above, below, throwUp);
            if (fastest > plain + 5.5) wrong.add(blocks + " blocks: the body falls at " + fastest + ", without Tendon at " + plain);
            if (above > 1 || throwUp > 0.47) wrong.add(blocks + " blocks: the body is drawn " + above + " too high, and rises by " + throwUp + " after it landed");
            if (below > 0.6) wrong.add(blocks + " blocks: the body is drawn " + below + " too low");
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void aMomentIsAnsweredOnceHoweverOftenItIsDrawn() {
        final Giant once = new Giant(0, 1.25);
        final Giant often = new Giant(0, 1.25);
        final Ground ground = (x, z, highest, lowest) -> Math.floor(x * 2) / 2;
        for (int i = 0; i < 300; i++) {
            final double time = i / 60.0;
            final Vector3d at = new Vector3d(SPEED * time, Math.floor(SPEED * time * 2) / 2 + 0.5, 0.5);
            once.animate(time);
            once.fit(time, at, YAW, true, true, ground);
            for (int k = 0; k < 3; k++) {
                // the second drawing finds fresh bones (another creature of the model came between), the third its own
                if (k < 2) often.animate(time);
                final double[] kept = {often.walker.lowered()};
                often.fitAgain(time, at, YAW, ground);
                if (k > 0) assertEquals(kept[0], often.walker.lowered(), 0);
                for (final String side : new String[] {"left", "right"}) assertEquals(0, once.sole(side, at, YAW).distance(often.sole(side, at, YAW)), 1e-6, "frame " + i + " drawing " + k);
            }
        }
    }

    @Test
    void theSizeOfTheModelAndOfTheCreatureBothCount() {
        for (final double[] sizes : new double[][] {{1, 1}, {2, 1}, {1, 2}, {0.5, 3}}) {
            final Giant g = new Giant(0, 1.25);
            g.modelSize = sizes[0];
            g.ownSize = sizes[1];
            final double size = sizes[0] * sizes[1];
            final Ground ground = (x, z, highest, lowest) -> z > 0.5 ? 0 : 0.5;
            final Vector3d at = new Vector3d(0, 0.5, 0.5);
            for (int i = 0; i < 180; i++) {
                g.animate(0.5);
                g.fit(i / 60.0, at, YAW, true, true, ground);
            }
            g.animate(0.5);
            final Vector3d[] plain = {g.sole("left", at, YAW), g.sole("right", at, YAW)};
            g.fitAgain(179 / 60.0, at, YAW, ground);
            int down = 0;
            for (int s = 0; s < 2; s++) {
                final Vector3d sole = g.sole(s == 0 ? "left" : "right", at, YAW);
                if (plain[s].y - at.y > 0.26 * size) continue;
                down++;
                assertEquals(ground.top(sole.x, sole.z, 9, -9) + plain[s].y - at.y, sole.y, 0.02 * size, "size " + size + ", foot " + s);
            }
            assertTrue(down > 0, "a foot is down");
        }
    }

    @Test
    void theGroundIsLookedForAsFarAsItsSizeReaches() {
        // size, how far the ground on its left lies from the floor it stands on, and how far from the floor that sole is wanted
        for (final double[] c : new double[][] {{0.25, 1, 0}, {0.25, 0.25, 0.25}, {1, 1, 1}, {1, -1, -1}, {4, -4, -4}, {4, 2, 2}}) {
            final Giant g = new Giant(0, 1.25);
            g.ownSize = c[0];
            final Ground ground = (x, z, highest, lowest) -> {
                final double t = z > 0.5 ? 0 : c[1];
                return t <= highest && t >= lowest ? t : Double.NaN;
            };
            final Vector3d at = new Vector3d(0, 0, 0.5);
            for (int i = 0; i < 180; i++) {
                g.animate(0);
                for (final String b : new String[] {"left_leg", "right_leg", "left_shin", "right_shin", "body"}) {
                    g.bone(b).updateRotation(0, 0, 0);
                    g.bone(b).updatePosition(0, 0, 0);
                }
                g.fit(i / 60.0, at, YAW, true, true, ground);
            }
            final Vector3d left = g.sole("left", at, YAW);
            final Vector3d right = g.sole("right", at, YAW);
            assertEquals(c[2], (left.z < right.z ? left : right).y, 0.05 * c[0], "size " + c[0] + ", " + c[1] + " blocks up from its floor");
            assertEquals(0, (left.z < right.z ? right : left).y, 0.05 * c[0], "size " + c[0] + ", on its floor");
        }
    }

    @Test
    void aSmallOneIsNotDrawnDeepInAStepItHasTaken() {
        // up half a block at once, which is two of its own: its body trails no further than a big one's would, for its size
        final double[] most = new double[2];
        for (int k = 0; k < 2; k++) {
            final double size = k == 0 ? 0.25 : 1;
            final Giant g = new Giant(0, 1.25);
            g.ownSize = size;
            for (int i = 0; i < 120; i++) {
                final double floor = i < 60 ? 0 : 2 * size;
                g.animate(0.5);
                g.fit(i / 60.0, new Vector3d(0, floor, 0.5), YAW, true, true, (x, z, highest, lowest) -> floor);
                most[k] = Math.max(most[k], g.walker.lowered() / size);
            }
        }
        assertEquals(most[1], most[0], 0.02, "how far too low it is drawn, in its own blocks");
    }

    @Test
    void theViewADrawingIsMadeFromDoesNotMatter() {
        final Giant g = new Giant(0, 1.25);
        g.modelSize = 1.5;
        g.ownSize = 0.7;
        g.animate(0.3);
        final Matrix4d plain = g.frame(40, new Matrix4f());
        final Matrix4d sun = g.frame(40, new Matrix4f().rotateXYZ(1.1f, 0.4f, -2f).translate(13, -70, 4));
        assertTrue(plain.equals(sun, 1e-4), plain + " and " + sun);
        assertEquals(1.05, plain.transformDirection(new Vector3d(0, 1, 0)).length(), 1e-5);
    }

    @Test
    void rateOfDrawingChangesNothingToSpeakOf() {
        final double[] hangs = new double[3];
        final int[] rates = {20, 60, 240};
        for (int k = 0; k < 3; k++) {
            final Seen s = walk(new Giant(0, 1.25), TRACKS.get("broken"), true, rates[k], SPEED);
            hangs[k] = s.hangs;
            assertTrue(s.slide < 0.15, rates[k] + " a second: slides " + s.slide);
        }
        assertEquals(hangs[1], hangs[2], 3);
        assertEquals(hangs[1], hangs[0], 6);
    }

    @Test
    void offItLeavesTheAnimationAlone() {
        final Giant g = new Giant(0, 1.25);
        final Ground ground = (x, z, highest, lowest) -> z > 0.5 ? 0 : 0.5;
        final Vector3d at = new Vector3d(0, 0.5, 0.5);
        g.animate(0.7);
        final Vector3d plain = g.sole("left", at, YAW);
        for (int i = 0; i < 60; i++) {
            g.animate(0.7);
            g.fit(i / 60.0, at, YAW, false, true, ground);
        }
        assertEquals(0, plain.distance(g.sole("left", at, YAW)), 0);
        // and switched off on the way, it fades and ends there
        for (int i = 60; i < 120; i++) {
            g.animate(0.7);
            g.fit(i / 60.0, at, YAW, true, true, ground);
        }
        for (int i = 120; i < 150; i++) {
            g.animate(0.7);
            g.fit(i / 60.0, at, YAW, false, true, ground);
        }
        assertEquals(0, plain.distance(g.sole("left", at, YAW)), 0);
        assertTrue(!g.walker.working());
    }
}
