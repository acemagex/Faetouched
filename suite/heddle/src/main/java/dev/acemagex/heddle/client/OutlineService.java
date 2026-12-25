package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.client.BlockOutline;
import dev.acemagex.heddle.api.client.BlockOutlines;
import dev.acemagex.heddle.api.client.FaceOutline;
import dev.acemagex.heddle.api.client.FaceOutlineHandle;
import dev.acemagex.heddle.api.client.OutlineHandle;
import dev.acemagex.heddle.api.client.OutlineWidth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * Heddle's block outlines (0.12.0; B-171, suite/stint/docs/api-sketch-0.5.md, section 3), and since 0.15.0 its face-set
 * outlines ({@link FaceEdges}: each shared edge once, flat joins left out unless asked), drawn before them since 0.18.2 (a
 * flash's outline belongs on top of a vein's) and never over a prop, drawing or body ({@link FaceNearPass}): each block outline's 12 edges
 * ({@link OutlineGeometry}) drawn as lines with the game's line shader, in a pass of their own at
 * {@code AFTER_TRANSLUCENT_BLOCKS}, on a buffer source of Heddle's own whose batch is ended at once. Cues and scenes draw
 * at {@code AFTER_BLOCK_ENTITIES}, where under Iris whatever is held back for its flush (mobs, block entities, the
 * shared path's quads) and the water would be drawn over a line drawn on an own buffer; at this later stage they have
 * all been drawn, so a line with the depth test off ({@link SeenThrough}) lies over them. Particles, weather and the hand come after it.
 *
 * <p>The depth test each outline gets is {@link #depth(boolean, boolean)}: its own wish and the player's setting
 * {@code outline_through}. As for cues, the model-view stack holds the camera's rotation and the stage's pose stack
 * is fresh, so vertices are written relative to the camera's position, each block's offset taken in double. A failure
 * while writing or drawing stops outlines for the session rather than break the frame. Client thread only. Internal.
 */
public final class OutlineService implements BlockOutlines {

    private static final Logger LOG = LogUtils.getLogger();

    /** How an outline is tested against depth. */
    enum Depth { THROUGH, TESTED }

    /** The pass and depth an outline is drawn with: through only when it asks and the player's setting allows. */
    static Depth depth(final boolean through, final boolean settingAllows) {
        return through && settingAllows ? Depth.THROUGH : Depth.TESTED;
    }

    /** The render types, made when first drawn (a holder, so a plain test of {@link #depth} loads no game class). */
    private static final class Types {
        static final Map<OutlineWidth, RenderType> THROUGH = new EnumMap<>(OutlineWidth.class);
        static final Map<OutlineWidth, RenderType> TESTED = new EnumMap<>(OutlineWidth.class);

        static {
            for (final OutlineWidth w : OutlineWidth.values()) {
                THROUGH.put(w, lines("heddle_outline_through_" + w.name().toLowerCase(java.util.Locale.ROOT), w, SeenThrough.STATE));
                TESTED.put(w, lines("heddle_outline_" + w.name().toLowerCase(java.util.Locale.ROOT), w, RenderStateShard.LEQUAL_DEPTH_TEST));
            }
        }
    }

    /** Translucent lines of one width, view-offset as the game's own lines are, writing colour only. */
    private static RenderType lines(final String name, final OutlineWidth width, final RenderStateShard.DepthTestStateShard depth) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                        .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(width.lineWidth())))
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setDepthTestState(depth)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .createCompositeState(false));
    }

    private final List<Shown> shown = new ArrayList<>();
    /** 0.15.0: the face-set outlines, the first part of the see-through pass since 0.18.2 (after the block outlines before). */
    private final List<FacesShown> faces = new ArrayList<>();
    /** 0.17.0: the picture the face outlines are drawn in (since 0.18.2 all of them, not only the frontmost edges seen through blocks). */
    private final FaceNearPass nearPass = new FaceNearPass();
    /** 0.18.2: writes the frame's props, drawings and bodies, to be cut out of that picture (set once at start-up). */
    java.util.function.BiConsumer<RenderLevelStageEvent, MultiBufferSource> scenes;
    private boolean failed;
    private MultiBufferSource.BufferSource buffers;

    @Override
    public OutlineHandle show(final BlockOutline outline) {
        Objects.requireNonNull(outline, "outline");
        final Shown s = new Shown(outline);
        shown.add(s);
        return s;
    }

    @Override
    public FaceOutlineHandle showFaces(final FaceOutline outline) {
        Objects.requireNonNull(outline, "outline");
        final FacesShown s = new FacesShown(outline);
        faces.add(s);
        return s;
    }

    /** Every outline goes: the level changed (respawn, travel) or the player left the world. */
    void clear() {
        for (final Shown s : shown) s.live = false;
        shown.clear();
        for (final FacesShown s : faces) s.live = false;
        nearPass.close();
        faces.clear();
    }

    int count() {
        return shown.size() + faces.size();
    }

    /**
     * The line render type of a width, drawn through everything or depth tested (0.13.0: the chip outlines of
     * {@link SeeThroughPass} draw with the same six types).
     */
    static RenderType lineType(final OutlineWidth width, final boolean through) {
        return (through ? Types.THROUGH : Types.TESTED).get(width);
    }

    /** 0.18.2 (B-207): before the frame's first prop: the world's depth kept for the face outlines, when any is shown. */
    void captureWorld() {
        if (Picker.elsewhere()) return;   // the copy of the player's own level is still to be used
        if (faces.isEmpty() || failed) nearPass.dropWorld();
        else nearPass.captureWorld();
    }

    /**
     * Draws every block outline (0.13.0: called by {@link SeeThroughPass} at {@code AFTER_TRANSLUCENT_BLOCKS}, after the
     * face outlines; 0.12.0 listened for the stage itself).
     */
    void drawBlocks(final RenderLevelStageEvent event) {
        if (shown.isEmpty() || failed || Picker.elsewhere()) return;   // an outline names blocks of the player's own level
        if (buffers == null) buffers = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
        final boolean allows = ClientConfig.outlineThrough();
        final PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            final Vec3 cam = event.getCamera().getPosition();
            final PoseStack.Pose last = pose.last();
            final Matrix4f m = last.pose();
            final List<float[]> edges = OutlineGeometry.edges();
            for (final Shown s : List.copyOf(shown)) {
                final BlockOutline o = s.outline;
                final RenderType type = (depth(o.through(), allows) == Depth.THROUGH ? Types.THROUGH : Types.TESTED).get(o.width());
                final VertexConsumer out = buffers.getBuffer(type);
                final float dx = (float) (o.pos().getX() - cam.x);
                final float dy = (float) (o.pos().getY() - cam.y);
                final float dz = (float) (o.pos().getZ() - cam.z);
                for (final float[] e : edges) {
                    final float nx = e[3] - e[0];
                    final float ny = e[4] - e[1];
                    final float nz = e[5] - e[2];
                    final float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    out.addVertex(m, dx + e[0], dy + e[1], dz + e[2]).setColor(o.argb()).setNormal(last, nx / len, ny / len, nz / len);
                    out.addVertex(m, dx + e[3], dy + e[4], dz + e[5]).setColor(o.argb()).setNormal(last, nx / len, ny / len, nz / len);
                }
            }
            buffers.endBatch();
        } catch (final RuntimeException e) {
            failed = true;
            LOG.error("Heddle: drawing block outlines failed; no more outlines are drawn this session", e);
        } finally {
            pose.popPose();
        }
    }

    /**
     * Draws every face outline, each edge once, its ends relative to the camera in double (0.15.0): first of Heddle's
     * see-through drawings since 0.18.2. All go to {@link FaceNearPass}'s picture, out of which the frame's props, drawings
     * and bodies are cut; when the picture cannot be used, they are written to the frame directly, over everything.
     */
    void drawFaces(final RenderLevelStageEvent event) {
        if (faces.isEmpty() || failed || Picker.elsewhere()) return;
        final boolean allows = ClientConfig.outlineThrough();
        final PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            final Vec3 cam = event.getCamera().getPosition();
            final PoseStack.Pose last = pose.last();
            final List<FacesShown> now = List.copyOf(faces);
            if (!nearPass.failed()) {
                final List<FaceNearPass.Piece> pieces = new ArrayList<>();
                for (final FacesShown s : now) {
                    final Depth d = depth(s.outline.through(), allows);
                    final Drawn how = drawn(s.outline.edges(), d, false);
                    final List<FaceEdges.Edge> edges = how != Drawn.FACING ? s.edges
                            : s.edges.stream().filter(e -> FaceEdges.facing(e, cam.x, cam.y, cam.z)).toList();
                    pieces.add(new FaceNearPass.Piece(s.faceList, edges, s.outline.argb(), s.outline.width().lineWidth(), hide(how, d)));
                }
                CutShapes over = null;
                if (scenes != null && nearPass.cuts()) {
                    over = new CutShapes();
                    scenes.accept(event, over);
                    if (over.isEmpty()) over = null;
                }
                if (nearPass.draw(last, cam, pieces, over)) return;
            }
            // the picture could not be used this frame (or failed)
            if (buffers == null) buffers = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
            for (final FacesShown s : now) {
                final Depth d = depth(s.outline.through(), allows);
                writeFaceEdges(buffers.getBuffer(lineType(s.outline.width(), d == Depth.THROUGH)), last.pose(), last, cam, s,
                        drawn(s.outline.edges(), d, true) == Drawn.FACING);
            }
            buffers.endBatch();
        } catch (final RuntimeException e) {
            failed = true;
            LOG.error("Heddle: drawing face outlines failed; no more outlines are drawn this session", e);
        } finally {
            nearPass.dropWorld();
            pose.popPose();
        }
    }

    /** What hides a face outline's lines in the picture (0.18.2): the world when depth tested; its own faces for the frontmost edges; else nothing. */
    static FaceNearPass.Hide hide(final Drawn how, final Depth depth) {
        if (depth == Depth.TESTED) return FaceNearPass.Hide.WORLD;
        return how == Drawn.NEAR_PASS ? FaceNearPass.Hide.OWN_FACES : FaceNearPass.Hide.NOTHING;
    }

    /** How a face outline's edges are drawn this frame (0.17.0). */
    enum Drawn { ALL, FACING, NEAR_PASS }

    /**
     * The rule (0.17.0, B-196): {@code ALL} every edge; {@code FACING} the edges of faces turned to the camera; {@code NEAR}
     * seen through blocks goes to the near pass (frontmost only, the set hiding itself), and depth tested (or with the near
     * pass failed) draws its facing edges, the world's own depth (the vein's blocks are there) hiding the rest.
     */
    static Drawn drawn(final FaceOutline.Edges edges, final Depth depth, final boolean nearPassFailed) {
        return switch (edges) {
            case ALL -> Drawn.ALL;
            case FACING -> Drawn.FACING;
            case NEAR -> depth == Depth.THROUGH && !nearPassFailed ? Drawn.NEAR_PASS : Drawn.FACING;
        };
    }

    /** A face outline's edges written as lines, all of them or only those of faces turned to the camera. */
    private static void writeFaceEdges(final VertexConsumer out, final Matrix4f m, final PoseStack.Pose last, final Vec3 cam, final FacesShown s,
                                       final boolean facingOnly) {
        final int argb = s.outline.argb();
        for (final FaceEdges.Edge e : s.edges) {
            if (facingOnly && !FaceEdges.facing(e, cam.x, cam.y, cam.z)) continue;
            final float nx = e.axis() == 0 ? 1F : 0F;
            final float ny = e.axis() == 1 ? 1F : 0F;
            final float nz = e.axis() == 2 ? 1F : 0F;
            out.addVertex(m, (float) (e.x() - cam.x) + e.lx(), (float) (e.y() - cam.y) + e.ly(), (float) (e.z() - cam.z) + e.lz())
                    .setColor(argb).setNormal(last, nx, ny, nz);
            out.addVertex(m, (float) (e.x1() - cam.x) + e.lx(), (float) (e.y1() - cam.y) + e.ly(), (float) (e.z1() - cam.z) + e.lz())
                    .setColor(argb).setNormal(last, nx, ny, nz);
        }
    }

    /** A shown face-set outline, its edges worked out when its faces are set (0.15.0). */
    private final class FacesShown implements FaceOutlineHandle {
        private FaceOutline outline;
        private List<FaceEdges.Edge> edges;
        /** 0.17.0: the faces as a list, for the near pass's depth. */
        private List<BlockFace> faceList;
        private boolean live = true;

        FacesShown(final FaceOutline outline) {
            this.outline = outline;
            this.edges = FaceEdges.edges(outline.faces(), outline.flatJoins());
            this.faceList = List.copyOf(outline.faces());
        }

        @Override
        public void faces(final java.util.Set<BlockFace> newFaces) {
            if (!live) return;
            final FaceOutline next = outline.withFaces(newFaces);
            edges = FaceEdges.edges(next.faces(), next.flatJoins());
            faceList = List.copyOf(next.faces());
            outline = next;
        }

        @Override
        public FaceOutline outline() {
            return outline;
        }

        @Override
        public void remove() {
            if (!live) return;
            live = false;
            faces.remove(this);
        }

        @Override
        public boolean shown() {
            return live;
        }
    }

    private final class Shown implements OutlineHandle {
        private BlockOutline outline;
        private boolean live = true;

        Shown(final BlockOutline outline) {
            this.outline = outline;
        }

        @Override
        public void move(final BlockPos pos) {
            if (!live) return;
            outline = new BlockOutline(pos, outline.argb(), outline.width(), outline.through());
        }

        @Override
        public void remove() {
            if (!live) return;
            live = false;
            shown.remove(this);
        }

        @Override
        public boolean shown() {
            return live;
        }
    }
}
