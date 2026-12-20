package dev.acemagex.tendon.core;

import com.google.gson.JsonObject;
import org.joml.Vector3d;

/**
 * How well one creature's feet stood over a stretch of time, counted from where they were drawn: the figures a walk in the
 * game is judged by without watching it. It takes the walker's own word for which foot is planted and which ground it was
 * fitted to, so its percentages come out some points from those of {@code WalkTest}, which judges both for itself: compare
 * a record with another record. Internal.
 */
public final class Tally {

    private static final double OFF = 0.1;

    private double seconds;
    private double planted;
    private double hanging;
    private double sunk;
    private double slid;
    private double worstHang;
    private double worstSink;
    private double fastestFoot;
    private double fastestRise;
    private double fastestSink;
    private double lowest;
    private double handSeconds;
    private double handIn;
    private double worstIn;
    private double tightest;
    private double palmSeconds;
    private double palmHanging;
    private double palmSunk;
    private double leaned;
    private double lastTime = Double.NaN;
    private double lastBody;
    private Vector3d[] last = {};
    private boolean[] was = {};

    /** Takes in one moment, just fitted; a gap of more than a tenth of a second starts the speeds afresh. */
    public void add(final Walker walker, final double time, final double y) {
        final double dt = time - lastTime;
        final boolean follows = dt > 0 && dt <= 0.1 && last.length == walker.feet.length;
        if (dt == 0) return;
        final double body = y - walker.lowered();
        final Vector3d[] now = new Vector3d[walker.feet.length];
        final boolean[] down = new boolean[now.length];
        for (int i = 0; i < now.length; i++) {
            final Walker.Foot f = walker.feet[i];
            now[i] = new Vector3d(f.drawn);
            down[i] = f.planted;
            if (!follows) continue;
            fastestFoot = Math.max(fastestFoot, Math.abs(now[i].y - last[i].y) / dt);
            if (!f.planted || Double.isNaN(f.ground)) continue;
            planted += dt;
            final double off = f.drawn.y - f.lift - f.ground;
            if (off > OFF) hanging += dt;
            if (off < -OFF) sunk += dt;
            worstHang = Math.max(worstHang, off);
            worstSink = Math.max(worstSink, -off);
            if (was[i]) slid += Math.hypot(now[i].x - last[i].x, now[i].z - last[i].z);
        }
        if (follows) {
            seconds += dt;
            fastestRise = Math.max(fastestRise, (body - lastBody) / dt);
            fastestSink = Math.max(fastestSink, (lastBody - body) / dt);
            lowest = Math.max(lowest, walker.lowered());
            leaned = Math.max(leaned, Math.abs(Math.toDegrees(walker.leaned())));
            for (final Walker.Hand h : walker.hands) {
                handSeconds += dt;
                tightest = Math.max(tightest, h.elbow);
                if (h.bears > 0.5 && h.palm.planted && !Double.isNaN(h.palm.ground)) {
                    palmSeconds += dt;
                    final double off = h.palm.drawn.y - h.palm.lift - h.palm.ground;
                    if (off > OFF) palmHanging += dt;
                    if (off < -OFF) palmSunk += dt;
                }
                if (!(h.in > 0.02)) continue;
                handIn += dt;
                worstIn = Math.max(worstIn, h.in);
            }
        }
        lastTime = time;
        lastBody = body;
        last = now;
        was = down;
    }

    public JsonObject report() {
        final JsonObject o = new JsonObject();
        o.addProperty("seconds", round(seconds));
        o.addProperty("planted_foot_seconds", round(planted));
        o.addProperty("hangs_percent", round(100 * hanging / Math.max(planted, 1e-9)));
        o.addProperty("sunk_percent", round(100 * sunk / Math.max(planted, 1e-9)));
        o.addProperty("worst_hang", round(worstHang));
        o.addProperty("worst_sink", round(worstSink));
        o.addProperty("slide_blocks_a_second", round(slid / Math.max(planted, 1e-9)));
        o.addProperty("fastest_foot_up_or_down", round(fastestFoot));
        o.addProperty("fastest_body_rise", round(fastestRise));
        o.addProperty("fastest_body_sink", round(fastestSink));
        o.addProperty("body_lowered_at_most", round(lowest));
        if (handSeconds > 0) {
            o.addProperty("hands_in_the_ground_percent", round(100 * handIn / handSeconds));
            o.addProperty("deepest_hand", round(worstIn));
            o.addProperty("tightest_elbow", round(tightest));
        }
        if (palmSeconds > 0) {
            o.addProperty("planted_hand_seconds", round(palmSeconds));
            o.addProperty("hands_hang_percent", round(100 * palmHanging / palmSeconds));
            o.addProperty("hands_sunk_percent", round(100 * palmSunk / palmSeconds));
            o.addProperty("leans_at_most", round(leaned));
        }
        return o;
    }

    private static double round(final double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
