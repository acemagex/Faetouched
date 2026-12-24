package dev.acemagex.tendon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.tendon.core.Ground;
import dev.acemagex.tendon.core.Walker;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntToDoubleFunction;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * The biped on its later model ({@code beast.json}), which runs on all fours: moved over blocks as {@link WalkTest} moves the
 * giant, at the speed each clip was made for, its soles and palms measured where GeckoLib draws them. Off means more than a
 * tenth of a block over or in the ground while the clip has that limb down and the creature stands on something. The lines are
 * set just above what this code gives; one is raised only for a change that gains more than it costs, with the reason here.
 * Down stairs of a block for each block even the jog is in free fall two thirds of the time, and its feet hang half of the rest
 * (95% without Tendon). In the shortest change of gait, 3 ticks, the clips alone move a hand at 22 blocks a second; on a steep
 * slope down, where the ground is a block and more under where the clip has it, it is twice that for two frames.
 */
class RunTest {

    private static final double YAW = -90;
    private static final String[] BONES = {"left_foot", "right_foot", "left_hand", "right_hand"};
    private static final String[] UPPER = {"left_leg", "right_leg", "left_arm", "right_arm"};
    private static final Vector3d[] UNDER = {new Vector3d(-7, 0, 0), new Vector3d(7, 0, 0), new Vector3d(-14, 23.5, -4), new Vector3d(14, 23.5, -4)};
    private static final Map<String, DoubleUnaryOperator> TRACKS = new LinkedHashMap<>();

    static {
        TRACKS.put("flat", x -> 0);
        TRACKS.put("one block", x -> Math.floorMod((int) Math.floor(x), 24) < 12 ? 0 : 1);
        TRACKS.put("hill up", x -> Math.floor(x / 4));
        TRACKS.put("hill down", x -> -Math.floor(x / 4));
        TRACKS.put("slope up", x -> Math.floor(x) / 2);
        TRACKS.put("slope down", x -> -Math.floor(x) / 2);
        TRACKS.put("stairs up", x -> Math.floor(x * 2) / 2);
        TRACKS.put("stairs down", x -> -Math.floor(x * 2) / 2);
    }

    static String file(final boolean palms) {
        final StringBuilder s = new StringBuilder("{\"entity\": \"test:beast\", \"top\": \"leshy\", \"lower\": [\"body\", \"left_leg\", \"right_leg\"], \"limbs\": {");
        for (final String side : new String[] {"left", "right"}) {
            final String x = side.equals("left") ? "-" : "";
            s.append(side.equals("right") ? ", " : "").append("\"").append(side).append("\": {\"kind\": \"leg\", \"upper\": \"").append(side).append("_leg\", \"bend\": \"").append(side).append("_shin\", \"end\": \"").append(side)
                .append("_foot\", \"points\": \"forward\", \"sole\": [-8, 8], \"width\": 8}, \"").append(side).append(" arm\": {\"kind\": \"arm\", \"upper\": \"").append(side).append("_arm\", \"bend\": \"").append(side).append("_forearm\", \"end\": \"").append(side)
                .append("_hand\", \"points\": \"back\", \"tips\": [[").append(x).append("19, 10, -6.5], [").append(x).append("19, 10, -1.5], [").append(x).append("12, 13, -6.5]]")
                .append(palms ? ", \"palm\": [[" + x + "14, 21, -7], [" + x + "14, 26, -1]]" : "").append("}");
        }
        return s.append("}}").toString();
    }

    private static Ground ground(final DoubleUnaryOperator h) {
        return (x, z, highest, lowest) -> {
            final double t = h.applyAsDouble(x);
            return t <= highest && t >= lowest ? t : Double.NaN;
        };
    }

    private static double box(final DoubleUnaryOperator h, final double x) {
        double top = Double.NEGATIVE_INFINITY;
        for (double k = -0.95; k <= 0.9501; k += 0.05) top = Math.max(top, h.applyAsDouble(x + k));
        return top;
    }

    /** The creature as a server moves it, falls included, and as a client is told of it, a third at a time. */
    private static final class Body {
        final DoubleUnaryOperator h;
        final double speed;
        double server;
        double client;
        double was;
        double fall;
        boolean stands = true;
        int tick;

        Body(final DoubleUnaryOperator h, final double speed) {
            this.h = h;
            this.speed = speed;
            server = box(h, 0);
            client = server;
            was = server;
        }

        Vector3d at(final double time) {
            while (tick < time * 20) {
                tick++;
                final double to = box(h, speed * tick / 20);
                stands = true;
                if (to < server - 1e-9) {
                    fall = (fall - 0.08) * 0.98;
                    server = Math.max(to, server + fall);
                    stands = server <= to;
                } else server = to;
                if (stands) fall = 0;
                was = client;
                client += (server - client) / 3;
            }
            return new Vector3d(speed * time, was + (client - was) * (time * 20 - (tick - 1)), 0.5);
        }
    }

    /** For feet and for hands, in percent of the time they should be down: hanging, sunk; their slide in blocks a second; and the fastest the body moves up or down, and the share of time nothing carries the creature. */
    record Seen(double[] hangs, double[] sunk, double[] slide, double body, double air, double leant, double folded) {
        double off(final int limbs) {
            return hangs[limbs] + sunk[limbs];
        }
    }

    private static Seen run(final String clip, final double speed, final DoubleUnaryOperator h, final boolean fitted, final int fps) {
        final Giant g = Giant.beast(clip, file(true));
        final Ground ground = ground(h);
        final Body mover = new Body(h, speed);
        final double[] n = new double[2];
        final double[] hangs = new double[2];
        final double[] sunk = new double[2];
        final double[] slide = new double[2];
        final Vector3d[] last = new Vector3d[4];
        final double[] ahead = new double[4];
        final boolean[] was = new boolean[4];
        double all = 0;
        double air = 0;
        double body = Double.NaN;
        double fastest = 0;
        double leant = 0;
        double folded = 0;
        for (int i = 0; i < fps * 40; i++) {
            final double time = (double) i / fps;
            final Vector3d at = mover.at(time);
            g.animate(time);
            final double[] lift = new double[4];
            final double[] plain = new double[4];
            final boolean[] down = new boolean[4];
            for (int k = 0; k < 4; k++) {
                final Vector3d p = g.drawn(BONES[k], UNDER[k], at, YAW);
                lift[k] = p.y - at.y;
                plain[k] = p.distance(g.drawn(UPPER[k], pivot(g, UPPER[k]), at, YAW));
                down[k] = i > 0 && p.x - at.x < ahead[k] && lift[k] < 0.12;
                ahead[k] = p.x - at.x;
            }
            if (fitted) g.fit(time, at, YAW, true, mover.stands, ground);
            final double now = at.y - (fitted ? g.walker.lowered() : 0);
            if (time > 3) {
                all++;
                if (!mover.stands) air++;
                fastest = Math.max(fastest, Math.abs(now - body) * fps);
                if (fitted) leant = Math.max(leant, Math.abs(Math.toDegrees(g.walker.leaned())));
            }
            body = now;
            for (int k = 0; k < 4; k++) {
                final Vector3d p = g.drawn(BONES[k], UNDER[k], at, YAW);
                final int s = k / 2;
                // high in the stride: how much shorter the limb is drawn than its clip has it
                if (time > 3 && lift[k] > 0.6) folded = Math.max(folded, plain[k] - p.distance(g.drawn(UPPER[k], pivot(g, UPPER[k]), at, YAW)));
                if (time > 3 && down[k] && mover.stands) {
                    double top = h.applyAsDouble(p.x);
                    for (final double along : k < 2 ? new double[] {-0.5, 0.5} : new double[] {-0.1875, 0.1875}) top = Math.max(top, h.applyAsDouble(p.x + along));
                    final double off = p.y - lift[k] - top;
                    n[s]++;
                    if (off > 0.1) hangs[s]++;
                    if (off < -0.1) sunk[s]++;
                    if (was[k]) slide[s] += Math.abs(p.x - last[k].x) * fps;
                }
                last[k] = p;
                was[k] = down[k];
            }
        }
        for (int s = 0; s < 2; s++) {
            final double times = Math.max(n[s], 1);
            hangs[s] *= 100 / times;
            sunk[s] *= 100 / times;
            slide[s] /= times;
        }
        return new Seen(hangs, sunk, slide, fastest, 100 * air / all, leant, folded);
    }

    private static Vector3d pivot(final Giant g, final String bone) {
        return new Vector3d(g.bone(bone).getPivotX(), g.bone(bone).getPivotY(), g.bone(bone).getPivotZ());
    }

    private static void print(final String clip, final String track, final String how, final Seen s) {
        System.out.printf("run: %-6s %-11s %-14s feet hang %3.0f%% sunk %3.0f%% slide %.1f | hands hang %3.0f%% sunk %3.0f%% slide %.1f | body %.1f, leans %2.0f | in the air limbs shorter by %.2f | creature in the air %2.0f%%%n",
            clip, track, how, s.hangs[0], s.sunk[0], s.slide[0], s.hangs[1], s.sunk[1], s.slide[1], s.body, s.leant, s.folded, s.air);
    }

    @Test
    void onAllFoursHandsAndFeetStandOnTheGround() {
        // the most the hands and the feet may be off, the most the feet slide, and the fastest the body moves; steep stairs down are not run at this speed
        final Map<String, double[]> lines = new LinkedHashMap<>();
        lines.put("flat", new double[] {0, 0, 0.1, 0.1});
        lines.put("one block", new double[] {9, 5, 0.4, 4.5});
        lines.put("hill up", new double[] {14, 12, 1.5, 4});
        lines.put("hill down", new double[] {12, 15, 1, 4});
        lines.put("slope up", new double[] {2, 18, 1.5, 4.5});
        lines.put("slope down", new double[] {3, 28, 1, 4.5});
        lines.put("stairs up", new double[] {10, 40, 4.3, 8.5});
        final List<String> wrong = new ArrayList<>();
        for (final Map.Entry<String, double[]> e : lines.entrySet()) {
            final DoubleUnaryOperator h = TRACKS.get(e.getKey());
            // the stride is 48 frames at 60 a second, so those always fall on the same moments of it: other rates see the rest
            for (final int fps : new int[] {60, 144, 240}) {
                final Seen with = run("sprint", 7.005, h, true, fps);
                final Seen without = run("sprint", 7.005, h, false, fps);
                print("sprint", e.getKey(), fps + " with Tendon", with);
                print("sprint", e.getKey(), fps + " without", without);
                final double[] got = {with.off(1), with.off(0), with.slide[0], with.body};
                for (int i = 0; i < got.length; i++) if (got[i] > e.getValue()[i]) wrong.add(e.getKey() + ": " + new String[] {"hands off", "feet off", "feet slide", "body"}[i] + " " + got[i] + " > " + e.getValue()[i]);
                if (!e.getKey().equals("flat") && with.off(1) >= without.off(1) / 2) wrong.add(e.getKey() + ": the hands are off " + with.off(1) + ", without Tendon " + without.off(1));
                if (with.folded > 0.65) wrong.add(e.getKey() + ": in the air a limb is drawn in by " + with.folded);
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void theJogStandsOnItsFeetDownSteepStairsToo() {
        final List<String> wrong = new ArrayList<>();
        for (final Map.Entry<String, DoubleUnaryOperator> t : TRACKS.entrySet()) {
            final Seen with = run("jog", 3.186, t.getValue(), true, 60);
            print("jog", t.getKey(), "with Tendon", with);
            print("jog", t.getKey(), "without", run("jog", 3.186, t.getValue(), false, 60));
            if (with.leant > 0) wrong.add(t.getKey() + ": the body leans by " + with.leant);
            if (with.off(0) > (t.getKey().equals("stairs down") ? 52 : 8)) wrong.add(t.getKey() + ": the feet are off " + with.off(0));
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void onTheFlatTheRunIsDrawnAsItWasMade() {
        final Giant g = Giant.beast("sprint", file(true));
        final double speed = 7.005;
        for (int i = 0; i < 600; i++) {
            final double time = i / 60.0;
            final Vector3d at = new Vector3d(speed * time, 0, 0.5);
            g.animate(time);
            final Vector3d[] plain = new Vector3d[4];
            for (int k = 0; k < 4; k++) plain[k] = g.drawn(BONES[k], UNDER[k], at, YAW);
            g.fit(time, at, YAW, true, true, (x, z, highest, lowest) -> 0);
            // the first bound is how it learns where each limb stands
            if (time < g.seconds) continue;
            assertEquals(0, g.walker.lowered(), 0.02, "frame " + i);
            assertEquals(0, g.walker.leaned(), 1e-6, "frame " + i);
            for (int k = 0; k < 4; k++) assertEquals(plain[k].y, g.drawn(BONES[k], UNDER[k], at, YAW).y, 0.03, BONES[k] + ", frame " + i);
        }
    }

    @Test
    void aHandBearsOnlyWhereItHasAPalmAndTheClipTurnsItDown() {
        for (final String clip : new String[] {"walk", "jog", "sprint"}) {
            for (final boolean palms : new boolean[] {true, false}) {
                final Giant g = Giant.beast(clip, file(palms));
                double least = 1;
                double most = 0;
                for (int i = 0; i < 300; i++) {
                    g.animate(i / 60.0);
                    g.fit(i / 60.0, new Vector3d(i / 60.0, 0, 0.5), YAW, true, true, (x, z, highest, lowest) -> 0);
                    for (final Walker.Hand h : g.walker.hands) {
                        least = Math.min(least, h.bears);
                        most = Math.max(most, h.bears);
                    }
                }
                final double wanted = clip.equals("sprint") && palms ? 1 : 0;
                assertEquals(wanted, least, 1e-6, clip + (palms ? "" : " with no palm"));
                assertEquals(wanted, most, 1e-6, clip + (palms ? "" : " with no palm"));
            }
        }
    }

    @Test
    void offACliffOnAllFoursItIsLeftToFall() {
        final List<String> wrong = new ArrayList<>();
        for (final int blocks : new int[] {6, 10, 20, 30}) {
            final DoubleUnaryOperator h = x -> x < 28 ? 0 : -blocks;
            final Giant g = Giant.beast("sprint", file(true));
            final Body mover = new Body(h, 7.005);
            double landing = Double.NaN;
            double above = 0;
            double under = 0;
            double hop = 0;
            double lowest = 0;
            double was = 0;
            for (int i = 0; i < 60 * 10; i++) {
                final double time = i / 60.0;
                final boolean fell = !mover.stands;
                final Vector3d at = mover.at(time);
                g.animate(time);
                g.fit(time, at, YAW, true, mover.stands, ground(h));
                // how far from its own height it is drawn just as it lands
                if (fell && mover.stands && Double.isNaN(landing)) landing = was;
                if (!mover.stands) was = Math.abs(g.walker.lowered());
                if (Double.isNaN(landing)) continue;
                final double body = at.y - g.walker.lowered();
                above = Math.max(above, -g.walker.lowered());
                under = Math.max(under, -blocks - body);
                lowest = Math.min(lowest, body);
                hop = Math.max(hop, body - lowest);
            }
            System.out.printf("cliff: %d blocks: drawn %.2f from its place as it lands; after that at most %.2f too high, %.2f below its place on the ground, and it rises by %.2f%n", blocks, landing, above, under, hop);
            if (!(landing < (blocks < 10 ? 0.5 : 0.1))) wrong.add(blocks + " blocks: drawn " + landing + " from its place as it lands");
            // it trails the end of a fast fall by up to a block, as in WalkTest, and comes down from there
            if (above > 1 || under > 0.5 || hop > 0.5) wrong.add(blocks + " blocks: after it landed " + above + " too high, " + under + " below its place, rises by " + hop);
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void putSomewhereElseInTheAirItDoesNotGoByTheGroundItLeft() {
        final Giant g = Giant.beast("sprint", file(true));
        for (int i = 0; i < 120; i++) {
            g.animate(i / 60.0);
            g.fit(i / 60.0, new Vector3d(7.005 * i / 60, 0, 0.5), YAW, true, i < 90, (x, z, highest, lowest) -> 0 <= highest && 0 >= lowest ? 0 : Double.NaN);
        }
        assertTrue(g.walker.working(), "running, a little off the ground");
        g.animate(2);
        g.fit(2, new Vector3d(1000, -50, 0.5), YAW, true, false, (x, z, highest, lowest) -> Double.NaN);
        assertTrue(!g.walker.working(), "50 blocks lower, in the air, it is drawn as it is animated");
    }

    /** {@code g} and one never hidden, side by side on flat ground, {@code bone} of the first scaled as given; every moment must be a place to draw at, and in the end both stand alike. */
    private static void hidden(final String bone, final IntToDoubleFunction scale) {
        final Giant g = Giant.beast("sprint", file(true));
        final Giant never = Giant.beast("sprint", file(true));
        for (int i = 0; i < 240; i++) {
            final double time = i / 60.0;
            final Vector3d at = new Vector3d(7.005 * time, 0, 0.5);
            g.animate(time);
            never.animate(time);
            final float s = (float) scale.applyAsDouble(i);
            g.bone(bone).updateScale(s, s, s);
            g.fit(time, at, YAW, true, true, (x, z, highest, lowest) -> 0);
            never.fit(time, at, YAW, true, true, (x, z, highest, lowest) -> 0);
            for (final String name : g.rig.bones) {
                final GeoBone b = g.bone(name);
                assertTrue(Double.isFinite(b.getPosX() + b.getPosY() + b.getPosZ() + b.getRotX() + b.getRotY() + b.getRotZ()), bone + " scaled to nothing: in frame " + i + " " + name + " is drawn nowhere");
            }
        }
        for (final String name : g.rig.bones) assertEquals(1, Math.abs(turn(g, name).dot(turn(never, name))), 1e-4, bone + " scaled to nothing once: " + name + " stands as if it never was");
    }

    @Test
    void aBoneScaledToNothingHarmsNothingAfterIt() {
        // a clip hides a part by scaling it to nothing; the next moment it is back
        for (final String bone : new String[] {"left_hand", "left_forearm", "left_arm", "left_foot", "body", "leshy"}) hidden(bone, i -> i == 60 ? 0 : 1);
        // and one that grows out of nothing is first seen with no size at all
        hidden("leshy", i -> Math.min(1, i / 30.0));
    }

    @Test
    void aSmallOneOnAllFoursDoesNotLeanUpABlockItCannotClimb() {
        // a block's side right in front of it, four of its own blocks high: no slope to lean with
        final Giant g = Giant.beast("sprint", file(true));
        g.ownSize = 0.25;
        double most = 0;
        for (int i = 0; i < 180; i++) {
            g.animate(i / 60.0);
            g.fit(i / 60.0, new Vector3d(0, 0, 0.5), YAW, true, true, ground(x -> x < 0.15 ? 0 : 1));
            most = Math.max(most, Math.toDegrees(Math.abs(g.walker.leaned())));
        }
        assertTrue(most < 5, "it leans " + most + " degrees");
    }

    private static Quaternionf turn(final Giant g, final String bone) {
        return new Quaternionf().rotationZYX(g.bone(bone).getRotZ(), g.bone(bone).getRotY(), g.bone(bone).getRotX());
    }

    /** As the pack changes pace: in 3 to 8 ticks, into the first frame of the next clip, held meanwhile; that clip may start at any eighth of the stride. */
    @Test
    void aChangeOfGaitTearsNothing() {
        final Map<String, double[]> clips = Map.of("walk", new double[] {2.4, 0.917}, "jog", new double[] {1.0667, 3.186}, "sprint", new double[] {0.8, 7.005});
        final List<String> wrong = new ArrayList<>();
        for (final String[] way : new String[][] {{"jog", "sprint"}, {"sprint", "jog"}, {"walk", "sprint"}}) {
            final double[] from = clips.get(way[0]);
            final double[] to = clips.get(way[1]);
            for (final String track : new String[] {"flat", "hill up", "slope down"}) {
                final DoubleUnaryOperator h = TRACKS.get(track);
                double hand = 0;
                double turned = 0;
                double body = 0;
                for (int moment = 0; moment < 96; moment++) {
                    final double blend = moment % 2 == 0 ? 0.15 : 0.4;
                    final double enters = moment % 8 / 8.0 * to[0];
                    final Giant g = Giant.beast(way[0], file(true));
                    final double start = 2 + moment / 96.0 * from[0];
                    final Ground ground = ground(h);
                    double x = 0;
                    double y = box(h, 0);
                    double was = y;
                    boolean changed = false;
                    final Vector3d[] last = new Vector3d[2];
                    final Quaternionf[] arm = new Quaternionf[2];
                    for (int i = 0; i < 60 * 5; i++) {
                        final double time = i / 60.0;
                        final double u = Math.clamp((time - start) / blend, 0, 1);
                        x += (from[1] + (to[1] - from[1]) * u) / 60;
                        y += (box(h, x) - y) * 0.25;
                        if (time >= start && !changed) {
                            g.animate(time);
                            g.change(way[1]);
                            changed = true;
                        }
                        if (changed) g.blend(enters + Math.max(0, time - start - blend), u);
                        else g.animate(time);
                        final Vector3d at = new Vector3d(x, y, 0.5);
                        g.fit(time, at, YAW, true, true, ground);
                        final boolean counts = time > start - 0.1 && time < start + 0.8;
                        for (int s = 0; s < 2; s++) {
                            final Vector3d p = g.drawn(BONES[2 + s], UNDER[2 + s], at, YAW).sub(at);
                            final Quaternionf q = turn(g, UPPER[2 + s]);
                            if (counts) {
                                hand = Math.max(hand, p.distance(last[s]) * 60);
                                turned = Math.max(turned, Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(q.dot(arm[s]))))));
                            }
                            last[s] = p;
                            arm[s] = q;
                        }
                        final double now = y - g.walker.lowered();
                        if (counts) body = Math.max(body, Math.abs(now - was) * 60);
                        was = now;
                    }
                }
                System.out.printf("change: %s to %s, %-10s a hand moves at most %.1f blocks a second, an upper arm turns %.0f degrees a frame, the body %.1f up or down%n", way[0], way[1], track, hand, turned, body);
                if (hand > (track.equals("slope down") ? 50 : 28) || turned > (track.equals("slope down") ? 37 : 28) || body > 11) wrong.add(way[0] + " to " + way[1] + ", " + track + ": hand " + hand + ", arm " + turned + ", body " + body);
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
}
