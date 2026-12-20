package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.client.BodyHandle;
import dev.acemagex.heddle.api.client.CellAim;
import dev.acemagex.heddle.api.client.ChipOutline;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Objects;
import java.util.Optional;

/**
 * One shown body on this client (0.13.0, api-sketch-0.13.md, section 3): its form as last put, its cells (the server's
 * grid and this client's predictions, {@link BodyCells}), where the crosshair aims on it, and what {@link BodyDraw} keeps
 * to draw it (the mesh, the buffer, the light it was baked with). A failure drawing it stops this body alone. Client
 * thread only. Internal.
 */
final class BodyState implements BodyHandle {

    Drawing.Body body;
    final BodyCells cells;
    boolean live = true;
    boolean failed;
    CellAim aim;
    /** The chip's outline a mod asked for, or null. */
    ChipOutline outline;
    /** 0.16.1: the x-ray guide's wireframe, its edges kept for the mesh they were worked out for (one per body). */
    final GuideWireframe wireframe = new GuideWireframe();

    // what BodyDraw keeps
    CellMesher.Mesh mesh;
    int meshStamp = -1;
    VertexBuffer buffer;
    /** The format the buffer was built in, against the latest probe (a shader pack switched on or off rebuilds it). */
    VertexFormat bufferFormat;
    /** What the buffer was built from: the mesh's stamp, the light and shade key, the tint. -1: rebuild. */
    int bufferStamp = -1;
    long bufferLightKey;
    long lastLightTick = Long.MIN_VALUE;
    long lightKey;
    /** The blocks in front of the mesh's faces, for reading the light (worked out per mesh and place). */
    long[] lightBlocks;
    int lightBlocksStamp = -1;
    net.minecraft.world.phys.Vec3 lightBlocksOrigin;

    BodyState(final Drawing.Body body) {
        this.body = body;
        this.cells = new BodyCells(body.cells(), body.guide(), PREDICT_MILLIS);
    }

    /** A put of the same key: the new form, keeping this client's cells when the snapshot is the one it holds. */
    static BodyState carry(final BodyState old, final Drawing.Body now) {
        if (old != null && !old.failed && old.cells.same(now.cells()) && Objects.equals(old.body.guide(), now.guide())) {
            old.body = now;
            old.bufferStamp = -1;     // the look or the pose may have changed
            old.lightBlocks = null;   // a new pose about the same origin faces other blocks (a review of 6c5b7912, finding 4)
            return old;
        }
        final BodyState fresh = new BodyState(now);
        if (old != null) {
            fresh.outline = old.outline;   // the outline is kept across a put of the same key (section 3.3)
            old.close();
        }
        return fresh;
    }

    private dev.acemagex.heddle.api.PickShape.Cells shape;
    private int shapeStamp = -1;

    /** The body's pick shape: its cells as drawn, predicted chips gone (cached until they change). */
    dev.acemagex.heddle.api.PickShape.Cells pickShape() {
        if (shape == null || shapeStamp != cells.stamp()) {
            final CellSnapshot c = cells.confirmed();
            shape = new dev.acemagex.heddle.api.PickShape.Cells(new CellSnapshot(c.id(), c.version(), cells.drawn()));
            shapeStamp = cells.stamp();
        }
        return shape;
    }

    /** Frees the graphics card's copy (the body, its scene or the level went). */
    void close() {
        live = false;
        if (buffer != null) {
            buffer.close();
            buffer = null;
        }
    }

    @Override
    public CellSnapshot confirmed() {
        return cells.confirmed();
    }

    @Override
    public CellMask drawn() {
        return cells.drawn();
    }

    @Override
    public boolean apply(final CellChanges changes) {
        if (!live) return false;
        return cells.apply(Objects.requireNonNull(changes, "changes"));
    }

    @Override
    public void predict(final IntList predicted) {
        if (!live) return;
        cells.predict(Objects.requireNonNull(predicted, "cells"), System.nanoTime());
    }

    @Override
    public Optional<CellAim> aimed() {
        return live ? Optional.ofNullable(aim) : Optional.empty();
    }

    @Override
    public void outline(final Optional<ChipOutline> o) {
        if (live) outline = Objects.requireNonNull(o, "outline").orElse(null);
    }

    @Override
    public boolean shown() {
        return live;
    }
}
