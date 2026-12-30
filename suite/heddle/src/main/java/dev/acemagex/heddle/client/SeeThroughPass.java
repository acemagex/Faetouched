package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.client.ChipOutline;
import dev.acemagex.heddle.api.client.OutlineWidth;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.slf4j.Logger;

/**
 * Heddle's drawings seen through other things, in one pass with a fixed order (0.13.0, suite/heddle/docs/client-outlines.md):
 * at {@code AFTER_TRANSLUCENT_BLOCKS} (after the translucent terrain and, under Iris, after its flush of held-back
 * entities and block entities), first 0.15.0's face-set outlines, then 0.12.0's block outlines over them (0.18.2, B-207: a
 * flash's outline lies on top of a vein's; the other way round before), then
 * the chip outlines on bodies, then the x-ray guides,
 * each ending its own batch before the next starts, so the guide (the staff) lies over the chip's outline ("It also should
 * render over the chipping guide", the author). No caller draws: mods declare, Heddle orders. Each part is caught on its
 * own; a part that fails stops for the session. Client thread only. Internal.
 */
final class SeeThroughPass {

    private static final Logger LOG = LogUtils.getLogger();

    /** The order the parts are drawn in; a plain test holds it. */
    static final List<String> ORDER = List.of("face outlines", "block outlines", "chip outlines", "x-ray guides");

    /** The chip outline's colour: the cube's box, and each cell's at full alpha in {@code cells}, a third in {@code both}. */
    static final int CHIP_ARGB = 0xFFFFE8A0;

    private final OutlineService outlines;
    private final SceneService scenes;
    private final ClientEntities entities;
    private final GuideDraw guides;
    private MultiBufferSource.BufferSource own;
    private boolean chipsFailed;

    SeeThroughPass(final OutlineService outlines, final SceneService scenes, final ClientEntities entities, final GuideDraw guides) {
        this.outlines = outlines;
        this.scenes = scenes;
        this.entities = entities;
        this.guides = guides;
    }

    void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (outlines.count() == 0 && scenes.count() == 0) return;   // nothing of any part is shown
        SeenThrough.keeping(() -> parts(event));
    }

    /** Every part in order. None counts on the depth test the one before leaves: each sets its own (0.18.3, B-209). */
    private void parts(final RenderLevelStageEvent event) {
        for (final String part : ORDER) {
            switch (part) {
                case "face outlines" -> outlines.drawFaces(event);   // catches its own failures, as the next does
                case "block outlines" -> outlines.drawBlocks(event);
                case "chip outlines" -> chips(event);
                case "x-ray guides" -> guides.draw(event, scenes, entities);   // catches its own, and restores the framebuffer in a finally
                default -> throw new IllegalStateException("an unknown part " + part);
            }
        }
    }

    /** Every body's chip outline, through wood and blocks (or depth tested with the player's {@code outline_through} off). */
    private void chips(final RenderLevelStageEvent event) {
        if (chipsFailed) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || scenes.count() == 0) return;
        if (own == null) own = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 14));
        final PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            final float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            final ClientFrames frames = new ClientFrames(mc.level, entities, partial);
            final Vec3 cam = event.getCamera().getPosition();
            final double reach = mc.options.getEffectiveRenderDistance() * 16.0;
            final VertexConsumer lines = own.getBuffer(OutlineService.lineType(OutlineWidth.MEDIUM, ClientConfig.outlineThrough()));
            final String style = ClientConfig.chipOutline();
            for (final SceneService.Shown s : scenes.live()) {
                if (!frames.inLevel(s.scene.target())) continue;   // as SceneDraw and the picker skip it (a review of 715ea608, finding 4)
                for (final BodyState b : s.bodies.values()) {
                    final ChipOutline o = b.outline;
                    if (o == null || !b.live || b.failed) continue;
                    final BodyDraw.Placed placed = BodyDraw.placed(frames, s.scene.target(), b, cam, reach);
                    if (placed == null) continue;
                    pose.pushPose();
                    try {
                        placed.apply(pose, cam, b.cells.grid().resolution());
                        drawChip(pose, lines, o, b.cells.grid(), style);
                    } finally {
                        pose.popPose();
                    }
                }
            }
            own.endBatch();
        } catch (final RuntimeException e) {
            chipsFailed = true;
            LOG.error("Heddle: drawing chip outlines failed; no more are drawn this session", e);
        } finally {
            pose.popPose();
        }
    }

    /**
     * One chip's outline in the body's cell units, by the style: the cube, every cell, or both (the cells faint); an
     * outline with no cells (a plane's) is its box alone, whatever the style (0.14.0).
     */
    static void drawChip(final PoseStack pose, final VertexConsumer lines, final ChipOutline o, final CellGrid grid, final String style) {
        final boolean cube = drawsCube(o, style);
        final boolean cells = drawsCells(o, style);
        final int argb = CHIP_ARGB;
        final float r = (argb >> 16 & 255) / 255F;
        final float g = (argb >> 8 & 255) / 255F;
        final float b = (argb & 255) / 255F;
        if (cells) {
            final float a = cube ? 1F / 3F : 1F;
            for (int i = 0; i < o.cells().size(); i++) {
                final int c = o.cells().getInt(i);
                if (!grid.inside(c)) continue;
                LevelRenderer.renderLineBox(pose, lines, cellBox(grid.x(c), grid.y(c), grid.z(c)), r, g, b, a);
            }
        }
        if (cube) LevelRenderer.renderLineBox(pose, lines, grown(o.cube()), r, g, b, 1F);
    }

    /** Whether an outline's box is drawn: in the cube and both styles, and always for one with no cells (a plane's). */
    static boolean drawsCube(final ChipOutline o, final String style) {
        return !"cells".equals(style) || o.cells().isEmpty();
    }

    /** Whether a box round each of an outline's cells is drawn: in the cells and both styles. */
    static boolean drawsCells(final ChipOutline o, final String style) {
        return !"cube".equals(style) && !o.cells().isEmpty();
    }

    /** A cell's box, grown a hair (0.02 of a cell) so its lines sit off the faces. */
    static AABB cellBox(final int x, final int y, final int z) {
        return grown(new AABB(x, y, z, x + 1, y + 1, z + 1));
    }

    private static AABB grown(final AABB box) {
        return box.inflate(0.02);
    }
}
