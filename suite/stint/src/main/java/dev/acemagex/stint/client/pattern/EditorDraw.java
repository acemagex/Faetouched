package dev.acemagex.stint.client.pattern;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.stint.client.OwnView;
import dev.acemagex.stint.pattern.Floating;
import dev.acemagex.stint.pattern.PatternAim;
import dev.acemagex.stint.pattern.PatternEditor;
import dev.acemagex.stint.pattern.Size;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.slf4j.Logger;

/**
 * The pattern editor's own drawing (knowledge/archive/suite-api-sketches/stint/api-sketch-patterns.md, section 4.6): the log's frame, the layer, the
 * first point and what a press would do, as lines in the log's pose; and the status on the screen. The log and the floating piece are
 * Heddle's. A failure stops the lines for the session, said once in the log. Client thread only.
 */
final class EditorDraw {

    static final EditorDraw INSTANCE = new EditorDraw();
    private static final Logger LOG = LogUtils.getLogger();
    private static final int FRAME = 0x60FFFFFF;
    private static final int LAYER = 0xB040D8E0;

    /** Lines as the game's own, and lines seen through the wood. Made at the first frame drawn, never while mods load. */
    private static final class Types {
        static final RenderType TESTED = lines("stint_pattern_lines", RenderStateShard.LEQUAL_DEPTH_TEST);
        static final RenderType THROUGH = lines("stint_pattern_lines_through", RenderStateShard.NO_DEPTH_TEST);
        /** A patch's light: lies on the wood, and is hidden behind what stands before it. */
        static final RenderType LIGHT = RenderType.create("stint_pattern_light", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .createCompositeState(false));
    }

    private MultiBufferSource.BufferSource own;
    private boolean failed;

    private EditorDraw() {
    }

    private static RenderType lines(final String name, final RenderStateShard.DepthTestStateShard depth) {
        return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                        .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(2)))
                        .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setDepthTestState(depth)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .createCompositeState(false));
    }

    void lines(final RenderLevelStageEvent e) {
        final EditorClient ed = EditorClient.INSTANCE;
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || failed || !ed.editing() || !OwnView.drawn()) return;
        final PoseStack pose = e.getPoseStack();
        pose.pushPose();
        try {
            if (own == null) own = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 14));
            final AnchorFrame.Frame f = ed.frame(EditorClient.now());
            final Vec3 o = f.origin().subtract(e.getCamera().getPosition());
            final Vec3 pivot = EditorClient.pivot();
            pose.translate(o.x, o.y, o.z);
            pose.mulPose(f.rotation());
            pose.translate(-pivot.x, -pivot.y, -pivot.z);
            pose.scale(1F / Size.RESOLUTION, 1F / Size.RESOLUTION, 1F / Size.RESOLUTION);
            final VertexConsumer solid = own.getBuffer(Types.TESTED);
            box(pose, solid, new AABB(0, 0, 0, Size.LOG.nx(), Size.LOG.ny(), Size.LOG.nz()), FRAME);
            ed.layer().ifPresent(l -> box(pose, solid, layer(l), LAYER));
            own.endBatch(Types.TESTED);
            final float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
            final Optional<EditorClient.Lit> lit = ed.lit(partial);
            if (lit.isPresent()) {
                light(pose, own.getBuffer(Types.LIGHT), lit.get());
                own.endBatch(Types.LIGHT);
            }
            final VertexConsumer through = own.getBuffer(Types.THROUGH);
            lit.ifPresent(l -> edge(pose, through, l));
            for (final EditorClient.Box b : ed.preview(partial)) box(pose, through, b.box().inflate(0.04), b.argb());
            own.endBatch(Types.THROUGH);
        } catch (final RuntimeException ex) {
            failed = true;
            LOG.error("Stint: drawing the pattern editor's lines failed; none are drawn again this session", ex);
        } finally {
            pose.popPose();
        }
    }

    /** How far off the wood a patch's light and edge lie, in cells. */
    private static final float OFF = 0.03F;

    /** The four corners of a cell's side, in order round it: one unit along one axis across the side, then along the other. */
    private static float[][] corners(final Vec3i c, final Direction face) {
        final int a = face.getAxis().ordinal();
        final int u = (a + 1) % 3;
        final int v = (a + 2) % 3;
        final float[][] out = new float[4][3];
        for (int i = 0; i < 4; i++) {
            final float[] p = {c.getX(), c.getY(), c.getZ()};
            p[a] += face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 + OFF : -OFF;
            if (i == 1 || i == 2) p[u] += 1;
            if (i >= 2) p[v] += 1;
            out[i] = p;
        }
        return out;
    }

    private static void light(final PoseStack pose, final VertexConsumer out, final EditorClient.Lit lit) {
        for (int i = 0; i < lit.cells().size(); i++) {
            for (final float[] p : corners(Size.LOG.at(lit.cells().getInt(i)), lit.face())) out.addVertex(pose.last(), p[0], p[1], p[2]).setColor(lit.argb() & 0xFFFFFF | 0x50000000);
        }
    }

    /** The lines round a patch: each side of a cell with no cell of the patch, level with it, beyond. */
    private static void edge(final PoseStack pose, final VertexConsumer out, final EditorClient.Lit lit) {
        final IntOpenHashSet in = new IntOpenHashSet(lit.cells());
        final int a = lit.face().getAxis().ordinal();
        // the side from corner i to the next, and the way out of the cell across it
        final int[][] ways = new int[4][3];
        ways[0][(a + 2) % 3] = -1;
        ways[1][(a + 1) % 3] = 1;
        ways[2][(a + 2) % 3] = 1;
        ways[3][(a + 1) % 3] = -1;
        for (int i = 0; i < lit.cells().size(); i++) {
            final Vec3i c = Size.LOG.at(lit.cells().getInt(i));
            final float[][] p = corners(c, lit.face());
            for (int s = 0; s < 4; s++) {
                final int beyond = Size.LOG.index(c.offset(ways[s][0], ways[s][1], ways[s][2]));
                if (beyond >= 0 && in.contains(beyond)) continue;
                final float[] from = p[s];
                final float[] to = p[(s + 1) % 4];
                for (final float[] at : new float[][] {from, to}) {
                    out.addVertex(pose.last(), at[0], at[1], at[2]).setColor(lit.argb()).setNormal(pose.last(), to[0] - from[0], to[1] - from[1], to[2] - from[2]);
                }
            }
        }
    }

    private static AABB layer(final PatternAim.Layer l) {
        final double at = l.at();
        return switch (l.axis()) {
            case X -> new AABB(at, 0, 0, at + 1, Size.LOG.ny(), Size.LOG.nz());
            case Y -> new AABB(0, at, 0, Size.LOG.nx(), at + 1, Size.LOG.nz());
            case Z -> new AABB(0, 0, at, Size.LOG.nx(), Size.LOG.ny(), at + 1);
        };
    }

    private static void box(final PoseStack pose, final VertexConsumer out, final AABB b, final int argb) {
        LevelRenderer.renderLineBox(pose, out, b, (argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
    }

    // ---- the status ------------------------------------------------------------------------------------------------

    void status(final GuiGraphics g, final DeltaTracker delta) {
        final EditorClient ed = EditorClient.INSTANCE;
        final Minecraft mc = Minecraft.getInstance();
        if (!ed.editing() || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
        final List<Component> out = new ArrayList<>();
        final Optional<PatternEditor.Entity> e = ed.entity();
        final Component name = e.flatMap(PatternEditor.Entity::name).map(ResourceLocation::toString).<Component>map(Component::literal).orElse(Component.translatable("stint.pattern.status.unnamed"));
        out.add(e.map(PatternEditor.Entity::unsaved).orElse(false) ? Component.translatable("stint.pattern.status.unsaved", name) : name);
        out.add(Component.translatable("stint.pattern.status.tool", Component.translatable("stint.pattern.shape." + ed.shape().name().toLowerCase(Locale.ROOT)),
                Component.translatable(ed.selecting() ? "stint.pattern.mode.select" : "stint.pattern.mode.edit")));
        out.add(Component.translatable("stint.pattern.status.cells", ed.cells().count(), ed.selection().size()));
        ed.layer().ifPresent(l -> out.add(Component.translatable("stint.pattern.status.layer", l.at() + 1, Size.LOG.along(l.axis().ordinal()))));
        if (EditorInput.INSTANCE.zoom() > 0) out.add(Component.translatable("stint.pattern.status.zoom", (int) EditorInput.INSTANCE.zoom()));
        if (ed.first().isPresent()) out.add(Component.translatable("stint.pattern.status.span", ed.spanned()));
        ed.layered().ifPresent(n -> out.add(Component.translatable("stint.pattern.status.layers", n[0], n[1])));
        final Optional<Floating> f = ed.floating();
        if (f.isPresent()) {
            out.add(Component.translatable("stint.pattern.status.piece"));
            if (f.get().outside() > 0) out.add(Component.translatable("stint.pattern.piece.outside", f.get().outside()));
        }
        int y = g.guiHeight() / 2 - out.size() * 5;
        for (final Component c : out) {
            g.drawString(mc.font, c, 6, y, 0xFFFFFFFF);
            y += 10;
        }
    }
}
