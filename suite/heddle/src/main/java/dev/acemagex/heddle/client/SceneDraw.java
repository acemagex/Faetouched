package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.scene.Darkening;
import dev.acemagex.heddle.scene.Grain;
import dev.acemagex.heddle.scene.RibbonGeometry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/**
 * Drawing the shown scenes (H5's props, H6's drawings; suite/heddle/docs/scenes-props-and-drawings.md): once a frame at
 * {@code AFTER_BLOCK_ENTITIES}, props and bodies through the cue's buffer path ({@code cue_draw}), then
 * every scene's drawings from the lowest layer up (since 0.19.0, see {@link Ordered}), the texts from the farthest to the nearest (0.25.0), then the hover outline. A prop that throws is left out by itself; a scene that
 * throws otherwise stops at its target until it is removed (0.24.1). The props and texts of a scene in front of the world are
 * left to {@link FrontDraw} (0.27.0). Client thread only.
 * Internal.
 */
final class SceneDraw {

    /** The extra lift a meter's fill takes above its own layer. */
    private static final double STEP = 0.002;

    /**
     * Ribbons, marks and meters laid over a surface (0.19.0, B-219): the cue's type without its sorting. The game sorts a
     * sorted type's quads by their distance from the camera at every draw, and these write no depth, so of two strips on
     * one line the one on top changed with the place they were seen from. Unsorted, the one written later is on top.
     */
    private static final RenderType TINT = RenderType.create("heddle_drawing", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    /** Decals laid over a surface (0.19.0): the game's see-through entity type without its sorting and its depth write, for the same reason. */
    private static final Function<ResourceLocation, RenderType> DECAL = Util.memoize(texture ->
            RenderType.create("heddle_decal", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .setOverlayState(RenderStateShard.OVERLAY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)));

    /**
     * Drawings that darken their surface (0.19.0, B-219): the game's type for block-breaking cracks, its shader, blend,
     * depth offset and masks, so Iris and a shader pack treat it as they treat a crack. Not culled, as a ribbon's quad in
     * a sharp bend may have a half facing away.
     */
    private static final Function<ResourceLocation, RenderType> DARKEN = Util.memoize(texture -> darken(texture, false));

    /** {@code small}: the texture has smaller versions of itself for what is far off. */
    private static RenderType darken(final ResourceLocation texture, final boolean small) {
        return RenderType.create("heddle_darken", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1536, false, false, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_CRUMBLING_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, false, small))
                    .setTransparencyState(RenderStateShard.CRUMBLING_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                    .createCompositeState(false));
    }

    /** The texture a darkened ribbon is drawn with: the game's own all-white one. */
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** A quad's corners over the whole of a texture, u and v in turn. */
    private static final float[] WHOLE = {0, 0, 1, 0, 1, 1, 0, 1};

    private final SceneService scenes;
    private final ClientEntities entities;
    private final Picker picker;
    private final Hooks hooks;
    private MultiBufferSource.BufferSource own;
    /** 0.27.0: what a frame's scenes among the blocks took, for the test command. */
    final FrameCost cost = new FrameCost();
    /** 0.20.0 (B-223): the textures of unevenly darkened marks. */
    private final GrainTextures grains = new GrainTextures(texture -> darken(texture, true));
    /** 0.33.0: the tinted faces of a frame. */
    private final TintDraw.Faces tinted = new TintDraw.Faces();
    /** 0.13.0: bodies of cells. */
    final BodyDraw bodies = new BodyDraw();
    /** 0.35.0: small models in rows. */
    final WeaveDraw weaves = new WeaveDraw();
    /** 0.16.1: the x-ray guides, whose depth copy is taken here before any body is drawn (set once at start-up). */
    GuideDraw guides;
    /** 0.18.2 (B-207): the face outlines, whose own copy of the world's depth is taken here too (set once at start-up). */
    OutlineService outlines;

    SceneDraw(final SceneService scenes, final ClientEntities entities, final Picker picker, final Hooks hooks) {
        this.scenes = scenes;
        this.entities = entities;
        this.picker = picker;
        this.hooks = hooks;
    }

    void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || scenes.count() == 0) return;
        final long start = System.nanoTime();
        grains.trim();
        // 0.16.1 (B-192): first, before any prop, drawing or body: the world's depth for the x-ray guides, which a wall then
        // hides and their own body (not yet drawn, so not in the copy) does not; it catches its own failures
        if (guides != null) guides.capture(scenes, new ClientFrames(mc.level, entities, 1F));
        if (outlines != null) outlines.captureWorld();
        final MultiBufferSource.BufferSource source;
        if (ClientConfig.cueDraw() == CueService.DrawPath.SHARED) {
            source = mc.renderBuffers().bufferSource();
        } else {
            source = own();
        }
        // every type written is ended below: without Iris drawn here, under Iris at its flush (the trial's way)
        final java.util.Set<RenderType> used = new java.util.LinkedHashSet<>();
        final MultiBufferSource base = type -> {
            used.add(type);
            return source.getBuffer(type);
        };
        final float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        final ClientFrames frames = new ClientFrames(mc.level, entities, partial);
        final Vec3 cam = event.getCamera().getPosition();
        final double now = frames.now();
        final double reach = ClientConfig.drawingDistance();
        final double propReach = mc.options.getEffectiveRenderDistance() * 16.0;
        final PoseStack pose = event.getPoseStack();
        final List<SceneService.Shown> here = new ArrayList<>();
        for (final SceneService.Shown s : scenes.live()) if (frames.inLevel(s.scene.target())) here.add(s);
        final List<Laid> laid = new ArrayList<>();
        final List<Words> words = new ArrayList<>();
        final SceneService.FontBasis font = scenes.fontBasis();
        for (final SceneService.Shown s : here) {
            s.drawProps(pose, tinted.around(base), props(mc, pose, frames, s, cam, now, propReach, false));
            for (final Drawing d : s.drawingsNow()) if (!(d instanceof Drawing.Text)) laid.add(new Laid(s, d));
            if (!s.look.front()) words(font, pose, frames, s, cam, words);
        }
        tinted.drawTo(base);
        // 0.13.0: bodies of cells, solid, drawn as far as props are; a body's failure stops that body alone. Before the
        // drawings (0.19.0): a ribbon may lie on a body, and writes no depth to keep the body off it
        for (final SceneService.Shown s : here) {
            guarded(pose, s, () -> bodies.draw(mc, pose, event.getModelViewMatrix(), event.getProjectionMatrix(), base, frames, s, cam, propReach));
        }
        // 0.35.0: weaves, solid too, all of the frame's in one go
        weaves.draw(mc, event, frames, here, cam);
        end(source, used);
        // 0.19.0 (B-219): by layer over all the scenes, each drawn as it comes, so the later lies on top
        final Ordered ordered = new Ordered(own());
        // body_draw = immediate writes bodies into the game's buffers: the drawings then wait there with them
        final boolean bodiesWait = !ClientConfig.bodyBuffered() && here.stream().anyMatch(s -> !s.bodies.isEmpty());
        for (final Laid l : Darkening.byLayer(laid, x -> x.drawing.layer())) {
            // cue_draw = own asks for everything at once: what would wait is drawn in its place too (an entity then covers it under Iris)
            final MultiBufferSource to = source != own && (bodiesWait || waits(l)) ? base : ordered;
            guarded(pose, l.scene, () -> drawDrawing(pose, to, frames, l.scene, l.drawing, cam, now, reach));
        }
        drawWords(mc, pose, ordered, words, RenderType.textBackground(), cam);
        own().endBatch();
        pose.pushPose();
        try {
            picker.drawOutline(pose, base, cam);
        } catch (final RuntimeException e) {
            picker.failOutline(e);
        } finally {
            pose.popPose();
        }
        end(source, used);
        cost.add(System.nanoTime() - start);
    }

    /** The texts of a scene to draw now, added to {@code out}. */
    void words(final SceneService.FontBasis font, final PoseStack pose, final ClientFrames frames, final SceneService.Shown s, final Vec3 cam, final List<Words> out) {
        final double reach = ClientConfig.drawingDistance();
        for (final Drawing d : s.drawingsNow()) if (d instanceof Drawing.Text t) guarded(pose, s, () -> words(font, frames, s, t, cam, reach).ifPresent(out::add));
    }

    /**
     * Draws texts over all layers, and the far ones first, since a sheet may be seen through (0.25.0). One that throws stops
     * its scene and may leave half a letter behind, for which the next would be blamed: the rest wait for the next frame.
     *
     * @param backing the type of the sheets behind the texts
     * @return whether all were drawn
     */
    boolean drawWords(final Minecraft mc, final PoseStack pose, final Ordered to, final List<Words> words, final RenderType backing, final Vec3 cam) {
        words.sort(Comparator.comparingDouble(Words::far).reversed());
        for (final Words w : words) {
            if (w.scene.failed) continue;
            guarded(pose, w.scene, () -> TextDraw.draw(mc.font, pose, to, w.at, w.text, w.laid, backing, cam));
            if (w.scene.failed) return false;
        }
        return true;
    }

    /**
     * Draws what is waiting: all of Heddle's own source, or the types used of the game's (under Iris they go on waiting for
     * its flush). The glints last, as the game's own flush has them: a glint is drawn only on its item's depth, but an item
     * asks for its glint's buffer before its own (0.25.0).
     */
    private void end(final MultiBufferSource.BufferSource source, final java.util.Set<RenderType> used) {
        if (source == own) {
            source.endBatch();
        } else {
            for (final RenderType type : DrawOrder.last(used, glints())) source.endBatch(type);
        }
        used.clear();
    }

    /** One drawing of a shown scene. */
    private record Laid(SceneService.Shown scene, Drawing drawing) { }

    /** One text of a shown scene, where it is, its rows, and how far its middle is, squared (0.25.0). */
    record Words(SceneService.Shown scene, Drawing.Text text, AnchorFrame.Frame at, TextLayout<FormattedCharSequence> laid, double far) { }

    /** A text and its place, unless its anchor is gone, it is too far off or it is seen from behind. */
    private static Optional<Words> words(final SceneService.FontBasis font, final ClientFrames frames, final SceneService.Shown s, final Drawing.Text t, final Vec3 cam, final double reach) {
        return frames.frame(s.scene.target(), t.at()).map(f -> TextDraw.posed(f, t))
                .filter(at -> at.origin().distanceToSqr(cam) <= reach * reach && TextDraw.faces(at, cam)).map(at -> {
                    final TextLayout<FormattedCharSequence> laid = s.laid(t, font);
                    return new Words(s, t, at, laid, TextDraw.middle(at, t, laid).distanceToSqr(cam));
                });
    }

    /**
     * Draws in the order written (0.19.0, B-219): what is waiting is drawn whenever the type changes. Nothing else keeps
     * an order between types: under Iris the game's buffers wait for a flush that groups them by kind of blend, and
     * ImmediatelyFast holds every source of the game's making until it is ended, sorted types last.
     */
    record Ordered(MultiBufferSource.BufferSource to, RenderType[] last) implements MultiBufferSource {
        Ordered(final MultiBufferSource.BufferSource to) {
            this(to, new RenderType[1]);
        }

        @Override
        public VertexConsumer getBuffer(final RenderType type) {
            if (last[0] != null && last[0] != type) to.endBatch();
            last[0] = type;
            return to.getBuffer(type);
        }
    }

    /**
     * Whether a drawing waits in the game's buffers. One on an entity does: under Iris the entity itself is drawn later,
     * and would be drawn over it. So does a tinted decal at a free point: it may reach past its block's edge (a recall's
     * flash), and a mob or a prop farther off, drawn later, would cover it there. Iris draws what is see-through after
     * what is solid, so both lie right; it orders them among themselves by kind, not by layer.
     */
    private static boolean waits(final Laid l) {
        return switch (l.drawing) {
            case Drawing.Decal d -> d.at() instanceof Anchor.EntityPoint || d.at() instanceof Anchor.Point && !darkens(d.blend());
            case Drawing.Meter m -> m.at() instanceof Anchor.EntityPoint;
            case Drawing.Ribbon r -> {
                for (final RibbonPoint p : l.scene.state(r).points()) if (p.at() instanceof Anchor.EntityPoint) yield true;
                yield false;
            }
            case Drawing.Body b -> false;
            case Drawing.Text t -> false;
            case Drawing.Weave w -> false;
        };
    }

    /**
     * Heddle's own source. The glints have buffers of their own in it, as in the game's (0.25.0): an enchanted item writes
     * into its glint's and its own type's at once, and of two types in the shared buffer the second asked for ends the first.
     */
    private MultiBufferSource.BufferSource own() {
        if (own == null) own = MultiBufferSource.immediateWithBuffers(glintBuffers(), new ByteBufferBuilder(1 << 16));
        return own;
    }

    /** A new buffer for each glint. */
    static SequencedMap<RenderType, ByteBufferBuilder> glintBuffers() {
        final SequencedMap<RenderType, ByteBufferBuilder> glints = new LinkedHashMap<>();
        for (final RenderType type : glints()) glints.put(type, new ByteBufferBuilder(type.bufferSize()));
        return glints;
    }

    /** The game's glints, which it gives buffers of their own in {@code RenderBuffers}. */
    static List<RenderType> glints() {
        return List.of(RenderType.armorEntityGlint(), RenderType.glint(), RenderType.glintTranslucent(), RenderType.entityGlint(), RenderType.entityGlintDirect());
    }

    /** Runs a part of a scene's drawing, unless the scene has failed; a failure stops the scene at its target. */
    private void guarded(final PoseStack pose, final SceneService.Shown s, final Runnable part) {
        if (s.failed) return;
        final PoseStack.Pose outside = pose.last();
        pose.pushPose();
        try {
            part.run();
        } catch (final RuntimeException e) {
            scenes.fail(s.id, s.scene.target(), "drawing", e);
        } finally {
            SceneService.back(pose, outside);
        }
    }

    /**
     * 0.18.2 (B-207): writes every prop, drawing and body drawn this frame into {@code out} as {@link #render} draws
     * them, for the face outlines' picture to cut out. The pick's outline is left out: it is lines, not a thing. So is what is
     * drawn in front of the world (0.27.0): it covers the outlines by itself.
     */
    void record(final RenderLevelStageEvent event, final MultiBufferSource out) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || scenes.count() == 0) return;
        final float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        final ClientFrames frames = new ClientFrames(mc.level, entities, partial);
        final Vec3 cam = event.getCamera().getPosition();
        final double now = frames.now();
        final double reach = ClientConfig.drawingDistance();
        final double propReach = mc.options.getEffectiveRenderDistance() * 16.0;
        final PoseStack pose = event.getPoseStack();
        final SceneService.FontBasis font = scenes.fontBasis();
        for (final SceneService.Shown s : scenes.live()) {
            if (!frames.inLevel(s.scene.target())) continue;
            final PoseStack.Pose outside = pose.last();
            pose.pushPose();
            try {
                s.drawProps(pose, out, props(mc, pose, frames, s, cam, now, propReach, false));
                for (final Drawing d : s.drawingsNow()) {
                    drawDrawing(pose, out, frames, s, d, cam, now, reach);
                    if (d instanceof Drawing.Text t && !s.look.front()) {
                        words(font, frames, s, t, cam, reach).ifPresent(w -> TextDraw.picture(pose, out.getBuffer(CueService.CUE), w.at, t, w.laid, cam));
                    }
                }
                for (final WeaveState w : s.weaves.values()) w.picture(pose, out.getBuffer(CueService.CUE), cam);
                for (final BodyState b : s.bodies.values()) {
                    if (!b.live || b.failed || b.mesh == null) continue;
                    final BodyDraw.Placed placed = BodyDraw.placed(frames, s.scene.target(), b, cam, propReach);
                    if (placed == null) continue;
                    pose.pushPose();
                    placed.apply(pose, cam, b.cells.grid().resolution());
                    final VertexConsumer quads = out.getBuffer(CueService.CUE);   // plain quads: a body has no clear pixels
                    for (final int face : b.mesh.surface()) {
                        for (final float[] c : CellMesher.corners(face)) quads.addVertex(pose.last(), c[0], c[1], c[2]).setColor(0xFFFFFFFF);
                    }
                    pose.popPose();
                }
            } catch (final RuntimeException e) {
                scenes.fail(s.id, s.scene.target(), "drawing", e);
            } finally {
                SceneService.back(pose, outside);
            }
        }
    }

    // ---------------------------------------------------------------- props

    /** How a scene's props are drawn: those in {@code front} of the world, or those among the blocks. */
    SceneService.PropDraw props(final Minecraft mc, final PoseStack pose, final ClientFrames frames, final SceneService.Shown s, final Vec3 cam,
                                        final double now, final double reach, final boolean front) {
        return new SceneService.PropDraw() {
            @Override
            public boolean draw(final PropLine p, final MultiBufferSource to) {
                return drawProp(mc, pose, to, frames, s, p, cam, now, reach);
            }

            @Override
            public boolean geo(final PropLine p) {
                return p.geo().flatMap(hooks::geo).isPresent();
            }

            @Override
            public boolean takes(final PropLine p) {
                return front == FrontPass.takes(s.look, p.entity().isPresent(), geo(p));
            }
        };
    }

    /** Whether anything was drawn. */
    private boolean drawProp(final Minecraft mc, final PoseStack pose, final MultiBufferSource base, final ClientFrames frames, final SceneService.Shown s,
                          final PropLine p, final Vec3 cam, final double now, final double reach) {
        final float alpha = p.alpha() * s.look.alpha();
        if (p.entity().isPresent() || alpha <= 0) return false;   // a backing entity's renderer draws it; alpha 0 is picked only
        final Optional<AnchorFrame.Frame> anchor = frames.frame(s.scene.target(), p.at());
        if (anchor.isEmpty() || anchor.get().origin().distanceToSqr(cam) > reach * reach) return false;
        final PropPose.Between at = p.move().map(m -> m.at(p.pose(), now)).orElse(PropPose.Between.of(p.pose()));
        final AnchorFrame.Frame posed = AnchorFrames.posed(anchor.get(), at.offset(), at.rotation());
        final int light = s.look.bright() ? LightTexture.FULL_BRIGHT : light(frames, s.scene.target(), p.at(), anchor.get());
        final int tint = s.look.tint();
        final boolean tinted = tint >>> 24 != 0;
        final MultiBufferSource buffers = tinted ? AlphaBuffers.tinted(base, alpha, tint) : alpha < 1 ? AlphaBuffers.ghost(base, alpha) : base;
        pose.pushPose();
        try {
            final Vec3 o = posed.origin().subtract(cam);
            pose.translate(o.x, o.y, o.z);
            pose.mulPose(posed.rotation());
            pose.scale(at.scale(), at.scale(), at.scale());
            pose.translate(-at.pivot().x, -at.pivot().y, -at.pivot().z);
            final Optional<GeoHook> geo = p.geo().flatMap(hooks::geo);
            if (geo.isPresent()) {
                final RenderType own = tinted ? TintDraw.type(p.geo().get().texture()) : alpha < 1 ? RenderType.entityTranslucent(p.geo().get().texture()) : null;
                final GeoHook.Draw draw = new GeoHook.Draw(new GeoKey(s.id, s.scene.target(), p.key()), p.geo().get(), p.state(), light, alpha, own, frames.partial());
                pose.pushPose();
                try {
                    pose.translate(at.pivot().x, at.pivot().y, at.pivot().z);   // a GeckoLib model's origin, its floor centre, on the anchor
                    if (geo.get().draw(pose, tinted ? AlphaBuffers.named(base, tint) : base, draw)) return true;
                } catch (final RuntimeException | LinkageError e) {
                    hooks.geoFailed(p.geo().get(), e);
                    return false;   // its block model is drawn instead from the next frame on, once that has been tried
                } finally {
                    pose.popPose();
                }
            }
            switch (p.model()) {
                case PropModel.Block b -> mc.getBlockRenderer().renderSingleBlock(b.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY,
                        tinted || alpha < 1 ? Sheets.translucentCullBlockSheet() : null);
                case PropModel.Item i -> {
                    pose.translate(0.5, 0.5, 0.5);   // the item renderer centres its model on the origin; a block's centre sits at (0.5, 0.5, 0.5)
                    mc.getItemRenderer().renderStatic(i.stack(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, frames.level(), 0);
                }
                case PropModel.Model m -> {
                    final BakedModel model = mc.getModelManager().getModel(ModelResourceLocation.standalone(m.id()));
                    final RenderType type = tinted || alpha < 1 ? Sheets.translucentCullBlockSheet() : Sheets.cutoutBlockSheet();
                    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(type), null, model, 1F, 1F, 1F, light,
                            OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
                }
            }
            return true;
        } finally {
            pose.popPose();
        }
    }

    /** What keys a prop's GeckoLib state: the scene, its target and the prop. */
    record GeoKey(net.minecraft.resources.ResourceLocation scene, TargetIdentity target, String prop) { }

    /** The light at an anchor: in front of a face; at a zone point lifted half a block; an entity's own. */
    static int light(final ClientFrames frames, final TargetIdentity target, final Anchor a, final AnchorFrame.Frame f) {
        return switch (a) {
            case Anchor.Face face -> LevelRenderer.getLightColor(frames.level(), face.pos().relative(face.face()));
            case Anchor.ZonePoint z -> LevelRenderer.getLightColor(frames.level(), BlockPos.containing(f.origin().add(
                    z.normal().getStepX() * 0.5, z.normal().getStepY() * 0.5, z.normal().getStepZ() * 0.5)));
            case Anchor.EntityPoint e -> {
                final Entity entity = frames.entity(e.uuid());
                yield entity == null ? LevelRenderer.getLightColor(frames.level(), BlockPos.containing(f.origin()))
                        : Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(entity, frames.partial());
            }
            case Anchor.Point p -> LevelRenderer.getLightColor(frames.level(), BlockPos.containing(f.origin()));
        };
    }

    // ---------------------------------------------------------------- drawings

    private void drawDrawing(final PoseStack pose, final MultiBufferSource base, final ClientFrames frames, final SceneService.Shown s,
                             final Drawing d, final Vec3 cam, final double now, final double reach) {
        switch (d) {
            case Drawing.Decal x -> drawDecal(pose, base, frames, s.scene.target(), x, cam, reach);
            case Drawing.Ribbon x -> drawRibbon(pose, base, frames, s, x, cam, reach);
            case Drawing.Meter x -> drawMeter(pose, base, frames, s, x, cam, now, reach);
            case Drawing.Body x -> { }   // drawn by BodyDraw, before every scene's other drawings
            case Drawing.Text x -> { }   // drawn by TextDraw, after them
            case Drawing.Weave x -> { }   // drawn by WeaveDraw, before them
        }
    }

    private void drawDecal(final PoseStack pose, final MultiBufferSource base, final ClientFrames frames, final TargetIdentity target,
                           final Drawing.Decal d, final Vec3 cam, final double reach) {
        final boolean darkens = darkens(d.blend());
        if (darkens && d.argb() >>> 24 == 0) return;
        final RenderType type = (darkens ? DARKEN : DECAL).apply(d.texture());
        final int argb = darkens ? Darkening.source(d.argb()) : d.argb();
        final Optional<AnchorFrame.Frame> f = frames.frame(target, d.at());
        if (f.isEmpty() || f.get().origin().distanceToSqr(cam) > reach * reach) return;
        final double h = d.size() / 2;
        // the square in the frame's x and z, clipped to its face when on one; the texture turned by its spin inside it
        double x0 = -h;
        double x1 = h;
        double z0 = -h;
        double z1 = h;
        if (d.at() instanceof Anchor.Face face) {
            x0 = Math.max(x0, -face.u());
            x1 = Math.min(x1, 1 - face.u());
            z0 = Math.max(z0, -face.v());
            z1 = Math.min(z1, 1 - face.v());
            if (x1 <= x0 || z1 <= z0) return;
        }
        final int light = light(frames, target, d.at(), f.get());
        final double lift = d.layer().lift();
        final Vec3 n = AnchorFrames.directionToWorld(f.get(), new Vec3(0, 1, 0));
        final VertexConsumer out = base.getBuffer(type);
        final PoseStack.Pose last = pose.last();
        final double spin = Math.toRadians(d.spin());
        final double[][] corners = {{x0, z0}, {x0, z1}, {x1, z1}, {x1, z0}};
        for (final double[] c : corners) {
            final Vec3 w = AnchorFrames.toWorld(f.get(), new Vec3(c[0], lift, c[1])).subtract(cam);
            // the texture's u and v at this corner: the frame's x and z turned back by the spin, over the decal's size
            final double cu = Math.cos(-spin) * c[0] - Math.sin(-spin) * c[1];
            final double cv = Math.sin(-spin) * c[0] + Math.cos(-spin) * c[1];
            out.addVertex(last, (float) w.x, (float) w.y, (float) w.z).setColor(argb).setUv((float) (cu / d.size() + 0.5), (float) (cv / d.size() + 0.5))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(last, (float) n.x, (float) n.y, (float) n.z);
        }
    }

    private void drawRibbon(final PoseStack pose, final MultiBufferSource base, final ClientFrames frames, final SceneService.Shown s,
                            final Drawing.Ribbon r, final Vec3 cam, final double reach) {
        final SceneService.RibbonState state = s.state(r);
        final List<RibbonPoint> pts = state.points();
        if (pts.size() < 2) return;
        final List<RibbonGeometry.Point> world = new ArrayList<>(pts.size());
        for (final RibbonPoint p : pts) {
            final Optional<AnchorFrame.Frame> f = frames.frame(s.scene.target(), p.at());
            if (f.isEmpty()) return;
            world.add(new RibbonGeometry.Point(f.get().origin(), AnchorFrames.directionToWorld(f.get(), new Vec3(0, 1, 0))));
        }
        if (world.stream().noneMatch(p -> p.at().distanceToSqr(cam) <= reach * reach)) return;
        final List<RibbonGeometry.Quad> quads = RibbonGeometry.quads(world, r.width(), r.layer().lift());
        strip(pose.last(), base, quads, cam, r.argb(), r.blend(), 0);
        // at the ribbon's own height (0.19.0): drawn after it, so on it; lifted higher, the ribbon showed beside them at an angle
        for (final Drawing.Mark mark : state.currentMarks()) {
            strip(pose.last(), base, RibbonGeometry.stretch(quads, mark.at(), mark.at() + mark.length()), cam, mark.argb(), mark.blend(), mark.grain());
        }
    }

    /** Whether a drawing is multiplied onto its surface: asked for, and not turned to a tint by the player's setting. */
    private static boolean darkens(final Blend blend) {
        return blend == Blend.DARKEN && ClientConfig.drawingDarken();
    }

    /**
     * Writes a strip's quads in its colour; a darkened one (0.19.0, B-219) all white through {@link #DARKEN}, coloured by
     * {@link Darkening#source}. One with a grain (0.20.0, B-223) is white on a texture that holds the colours, laid by place
     * ({@link Grain#uv}).
     */
    private void strip(final PoseStack.Pose pose, final MultiBufferSource base, final List<RibbonGeometry.Quad> quads, final Vec3 cam,
                       final int argb, final Blend blend, final float grain) {
        if (quads.isEmpty() || argb >>> 24 == 0) return;
        if (grain > 0 && !darkens(blend)) {
            final VertexConsumer out = base.getBuffer(grains.type(argb, grain, false));
            for (final RibbonGeometry.Quad q : quads) {
                final float[] uv = Grain.uv(q);
                final Vec3[] corners = {q.a(), q.b(), q.c(), q.d()};
                for (int i = 0; i < 4; i++) {
                    final Vec3 w = corners[i].subtract(cam);
                    out.addVertex(pose, (float) w.x, (float) w.y, (float) w.z).setUv(uv[2 * i], uv[2 * i + 1]).setColor(0xFFFFFFFF);
                }
            }
            return;
        }
        if (!darkens(blend)) {
            final VertexConsumer out = base.getBuffer(TINT);
            for (final RibbonGeometry.Quad q : quads) quad(out, pose.pose(), q, cam, argb);
            return;
        }
        final int source = grain > 0 ? 0xFFFFFFFF : Darkening.source(argb);
        if (source == Darkening.NEUTRAL) return;
        final VertexConsumer out = base.getBuffer(grain > 0 ? grains.type(argb, grain, true) : DARKEN.apply(WHITE));
        for (final RibbonGeometry.Quad q : quads) {
            final Vec3 n = q.b().subtract(q.a()).cross(q.d().subtract(q.a())).normalize();
            final float[] uv = grain > 0 ? Grain.uv(q) : WHOLE;
            final Vec3[] corners = {q.a(), q.b(), q.c(), q.d()};
            for (int i = 0; i < 4; i++) {
                final Vec3 w = corners[i].subtract(cam);
                out.addVertex(pose, (float) w.x, (float) w.y, (float) w.z).setColor(source).setUv(uv[2 * i], uv[2 * i + 1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
            }
        }
    }

    private void drawMeter(final PoseStack pose, final MultiBufferSource base, final ClientFrames frames, final SceneService.Shown s,
                           final Drawing.Meter d, final Vec3 cam, final double now, final double reach) {
        final Optional<AnchorFrame.Frame> f = frames.frame(s.scene.target(), d.at());
        if (f.isEmpty() || f.get().origin().distanceToSqr(cam) > reach * reach) return;
        final Drawing.MeterFill fill = s.meters.getOrDefault(d.key(), d.fill());
        final float share = Math.max(0, Math.min(1, fill.at(now)));
        final double len = Math.sqrt(d.along().x * d.along().x + d.along().y * d.along().y);
        final double ax = d.along().x / len;
        final double az = d.along().y / len;
        final double hw = d.width() / 2;
        final double hh = d.height() / 2;
        final VertexConsumer out = base.getBuffer(TINT);
        final Matrix4f m = pose.last().pose();
        rect(out, m, f.get(), cam, ax, az, -hw, hw, hh, d.layer().lift(), d.back());
        if (share > 0) rect(out, m, f.get(), cam, ax, az, -hw, -hw + 2 * hw * share, hh * 0.7, d.layer().lift() + STEP, d.front());
    }

    /** A rectangle in a frame's x and z: along (ax, az) from a0 to a1, across it half-height hh, lifted. */
    private static void rect(final VertexConsumer out, final Matrix4f m, final AnchorFrame.Frame f, final Vec3 cam, final double ax, final double az,
                             final double a0, final double a1, final double hh, final double lift, final int argb) {
        final double cx = -az;
        final double cz = ax;
        final double[][] c = {{a0, -hh}, {a1, -hh}, {a1, hh}, {a0, hh}};
        for (final double[] p : c) {
            final Vec3 w = AnchorFrames.toWorld(f, new Vec3(ax * p[0] + cx * p[1], lift, az * p[0] + cz * p[1])).subtract(cam);
            out.addVertex(m, (float) w.x, (float) w.y, (float) w.z).setColor(argb);
        }
    }

    private static void quad(final VertexConsumer out, final Matrix4f m, final RibbonGeometry.Quad q, final Vec3 cam, final int argb) {
        for (final Vec3 v : new Vec3[] {q.a(), q.b(), q.c(), q.d()}) {
            final Vec3 w = v.subtract(cam);
            out.addVertex(m, (float) w.x, (float) w.y, (float) w.z).setColor(argb);
        }
    }

}
