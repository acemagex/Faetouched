package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What {@link WeaveDraw} keeps of one weave shown on this client (0.35.0). Client thread only. Internal. */
final class WeaveState {

    /** The form the buffers were built from. */
    Drawing.Weave cloth;
    final WeaveRows rows = new WeaveRows();
    /** Every row but {@link WeaveRows#own}'s. */
    VertexBuffer rest;
    VertexBuffer row;
    /** What else is baked in: the light, and how often every buffer was to be built anew. */
    long baked;
    int light;
    long lastLightTick = Long.MIN_VALUE;
    /** Where it lies this frame. */
    AnchorFrame.Frame posed;
    AABB bounds;
    /** Drawing it threw: it is left out until its scene is removed. */
    boolean failed;
    boolean seen;

    /** Lays it at its place this frame. */
    void lay(final Drawing.Weave w, final AnchorFrame.Frame anchor) {
        final PropPose p = w.pose();
        posed = AnchorFrames.posed(anchor, p.offset(), p.rotation());
        // a model may stick out by a place on each side, and stand up by one
        final Vec3 a = AnchorFrames.modelToWorld(posed, p.scale(), p.pivot(), new Vec3(-1, 0, -1));
        final Vec3 b = AnchorFrames.modelToWorld(posed, p.scale(), p.pivot(), new Vec3(w.columns() + 1, 1, w.rows() + 1));
        final Vec3 c = AnchorFrames.modelToWorld(posed, p.scale(), p.pivot(), new Vec3(-1, 0, w.rows() + 1));
        final Vec3 d = AnchorFrames.modelToWorld(posed, p.scale(), p.pivot(), new Vec3(w.columns() + 1, 1, -1));
        bounds = new AABB(a, b).minmax(new AABB(c, d));
    }

    /** Its outline as one plain quad, for the face outlines' picture to cut out. */
    void picture(final PoseStack pose, final VertexConsumer out, final Vec3 cam) {
        if (failed || !seen || cloth == null || posed == null) return;
        final PropPose p = cloth.pose();
        final double[][] corners = {{0, 0}, {0, cloth.rows()}, {cloth.columns(), cloth.rows()}, {cloth.columns(), 0}};
        for (final double[] c : corners) {
            final Vec3 w = AnchorFrames.modelToWorld(posed, p.scale(), p.pivot(), new Vec3(c[0], 0, c[1])).subtract(cam);
            out.addVertex(pose.last(), (float) w.x, (float) w.y, (float) w.z).setColor(0xFFFFFFFF);
        }
    }

    void close() {
        if (rest != null) rest.close();
        if (row != null) row.close();
        rest = null;
        row = null;
        cloth = null;
        rows.forget();
    }
}
