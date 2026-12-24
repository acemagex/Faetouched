package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.heddle.api.PropLine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/**
 * The scenes drawn in front of the world (0.27.0, {@link dev.acemagex.heddle.api.client.SceneLook#front}): once the level is
 * finished ({@code AFTER_LEVEL}), a shader pack's last pass included, the depth is cleared and their props and texts are
 * drawn into the finished picture. First what is solid, then what is see-through from the farthest to the nearest, then the
 * texts likewise. All of it goes through a buffer source of its own. The game clears the depth right afterwards for the hand
 * too; other mods that read it at this stage are heard first. Client thread only. Internal.
 */
final class FrontDraw {

    private final SceneService scenes;
    private final ClientEntities entities;
    private final SceneDraw draw;
    /** What the scenes in front took of each frame. */
    final FrameCost cost = new FrameCost();
    private MultiBufferSource.BufferSource source;

    FrontDraw(final SceneService scenes, final ClientEntities entities, final SceneDraw draw) {
        this.scenes = scenes;
        this.entities = entities;
        this.draw = draw;
    }

    void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        final List<SceneService.Shown> front = scenes.front();
        final Minecraft mc = Minecraft.getInstance();
        if (front.isEmpty() || mc.level == null || !own(mc, event)) return;
        final long start = System.nanoTime();
        try {
            inFront(mc, event, () -> drawAll(mc, event, front));
        } catch (final RuntimeException e) {
            // a buffer broke while it was drawn: whose vertices they were can't be told any more, and the next frame would break too
            source = null;
            for (final SceneService.Shown s : front) scenes.fail(s.id, s.scene.target(), "drawing in front", e);
        }
        cost.add(System.nanoTime() - start);
    }

    /** Whether this is the player's own view of their own level: a portal's view is a level drawn to its end too, in the middle of theirs. */
    private static boolean own(final Minecraft mc, final RenderLevelStageEvent event) {
        final Entity eye = mc.getCameraEntity();
        if (eye == null || eye.level() != mc.level) return false;
        final Camera camera = event.getCamera();
        return OwnView.is(eye.getEyePosition(event.getPartialTick().getGameTimeDeltaPartialTick(true)), camera.getPosition(), new Vec3(camera.getLookVector()), camera.isDetached());
    }

    /**
     * Runs {@code part} with the state it needs, and puts everything back. The level's model view is gone by now: the event's
     * holds the camera's turn, and under a shader pack the view's bobbing, which the projection holds otherwise.
     */
    private static void inFront(final Minecraft mc, final RenderLevelStageEvent event, final Runnable part) {
        final Matrix4f projection = RenderSystem.getProjectionMatrix();
        final VertexSorting sorting = RenderSystem.getVertexSorting();
        final Matrix4fStack view = RenderSystem.getModelViewStack();
        // "Fabulous!" has merged its layers by now, and what is drawn into the one for items is never seen. Everything that
        // would go there asks this first, so for as long as it says no, all is drawn into the picture itself
        final boolean fabulous = Minecraft.useShaderTransparency();
        view.pushMatrix();
        try {
            if (fabulous) mc.gameRenderer.setPanoramicMode(true);
            view.mul(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
            FogRenderer.setupNoFog();
            if (mc.level.effects().constantAmbientLight()) Lighting.setupNetherLevel();
            else Lighting.setupLevel();
            mc.getMainRenderTarget().bindWrite(false);
            RenderSystem.depthMask(true);
            RenderSystem.clear(256, Minecraft.ON_OSX);
            part.run();
        } finally {
            if (fabulous) mc.gameRenderer.setPanoramicMode(false);
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
        }
    }

    /** What of a prop is see-through, and how to draw it. */
    private record Later(SceneService.Shown scene, PropLine prop, FrontPass pass) { }

    private void drawAll(final Minecraft mc, final RenderLevelStageEvent event, final List<SceneService.Shown> front) {
        if (source == null) source = SceneDraw.source();
        final ClientFrames frames = new ClientFrames(mc.level, entities, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        final Vec3 cam = event.getCamera().getPosition();
        final PoseStack pose = event.getPoseStack();
        final double reach = mc.options.getEffectiveRenderDistance() * 16.0;
        final List<Later> later = new ArrayList<>();
        final List<SceneDraw.Words> words = new ArrayList<>();
        for (final SceneService.Shown s : front) {
            if (!frames.inLevel(s.scene.target())) continue;
            final SceneService.PropDraw props = draw.props(mc, pose, frames, s, cam, frames.now(), reach, true);
            s.drawProps(pose, source, new SceneService.PropDraw() {
                @Override
                public boolean draw(final PropLine p, final MultiBufferSource to) {
                    if (to == AlphaBuffers.NOWHERE) return props.draw(p, to);
                    final FrontPass pass = new FrontPass();
                    final boolean drawn = props.draw(p, type -> pass.first(kind(type), () -> to.getBuffer(type)));
                    if (pass.again()) later.add(new Later(s, p, pass));
                    return drawn;
                }

                @Override
                public boolean geo(final PropLine p) {
                    return props.geo(p);
                }

                @Override
                public boolean takes(final PropLine p) {
                    return props.takes(p);
                }
            });
            draw.words(mc, pose, frames, s, cam, words);
        }
        source.endBatch();
        later.sort(Comparator.comparingDouble((final Later l) -> l.pass.distance()).reversed());
        for (final Later l : later) {
            final SceneService.PropDraw props = draw.props(mc, pose, frames, l.scene, cam, frames.now(), reach, true);
            l.scene.drawProp(pose, source, (p, to) -> props.draw(p, type -> l.pass.second(kind(type), () -> to.getBuffer(type))), l.prop);
            source.endBatch();   // each by itself: nothing else keeps an order between types, and a glint goes on what is there
        }
        draw.drawWords(mc, pose, new SceneDraw.Ordered(source), words, cam);
        source.endBatch();
    }

    private static FrontPass.Kind kind(final RenderType type) {
        if (SceneDraw.glints().contains(type)) return FrontPass.Kind.GLINT;
        return type.sortOnUpload() ? FrontPass.Kind.SEE_THROUGH : FrontPass.Kind.SOLID;
    }
}
