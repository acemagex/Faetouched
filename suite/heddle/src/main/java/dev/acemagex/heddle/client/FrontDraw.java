package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PropLine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

/**
 * The scenes drawn in front of the world (0.27.0, {@link dev.acemagex.heddle.api.client.SceneLook#front}): once the level is
 * finished ({@code AFTER_LEVEL}), a shader pack's last pass included, the depth is cleared and their props and texts are
 * drawn into the finished picture. First what is solid, then what is see-through from the farthest to the nearest, then the
 * texts likewise. All of it goes through a buffer source of its own. The game clears the depth right afterwards for the hand
 * too; other mods that read it at this stage are heard first. Client thread only. Internal.
 */
final class FrontDraw {

    private static final Logger LOG = LogUtils.getLogger();
    private final SceneService scenes;
    private final ClientEntities entities;
    private final SceneDraw draw;
    /** What the scenes in front took of each frame. */
    final FrameCost cost = new FrameCost();
    private FrontSource source;
    /** The player's own camera, as the frame began. */
    private Camera own;
    /** Whether a prop or a text threw in the middle of its vertices in this frame, so that what the buffers hold is lost. */
    private boolean broken;
    private final Strikes strikes = new Strikes();
    private boolean told;

    FrontDraw(final SceneService scenes, final ClientEntities entities, final SceneDraw draw) {
        this.scenes = scenes;
        this.entities = entities;
        this.draw = draw;
    }

    /**
     * As each frame begins: remembers whose camera is the player's own. Immersive Portals draws what is behind a portal as a
     * whole level, to its end, in the middle of theirs, and gives the game another camera for as long. So this holds in any
     * view, first person or not, and wherever the portal leads.
     */
    void frame() {
        own = Minecraft.getInstance().gameRenderer.getMainCamera();
    }

    void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        final List<SceneService.Shown> front = scenes.front();
        final Minecraft mc = Minecraft.getInstance();
        if (front.isEmpty() || mc.level == null || own == null || event.getCamera() != own) return;
        final long start = System.nanoTime();
        try {
            broken = false;
            inFront(mc, event, () -> drawAll(mc, event, front));
            if (broken) drop();   // the prop, or the text's scene, is left out from now on: the next frame is whole again
            else strikes.clear();
        } catch (final RuntimeException e) {
            // something broke that no prop or text can be blamed for
            drop();
            if (!told) LOG.error("Heddle: drawing the scenes in front of the world failed; it is tried again, and they stop after {} frames in a row (said once)", Strikes.MOST, e);
            told = true;
            if (strikes.out()) for (final SceneService.Shown s : front) scenes.fail(s.id, s.scene.target(), "drawing in front", e);
        }
        cost.add(System.nanoTime() - start);
    }

    /** Lets go of a source whose buffers hold half a corner; the next frame makes a new one. */
    private void drop() {
        if (source != null) source.close();
        source = null;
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
        if (source == null) source = new FrontSource(SceneDraw.glintBuffers());
        final ClientFrames frames = new ClientFrames(mc.level, entities, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        final Vec3 cam = event.getCamera().getPosition();
        final PoseStack pose = event.getPoseStack();
        final double reach = mc.options.getEffectiveRenderDistance() * 16.0;
        final List<Later> later = new ArrayList<>();
        final List<SceneDraw.Words> words = new ArrayList<>();
        final SceneService.FontBasis font = scenes.fontBasis();   // asks the game's options: once a frame
        for (final SceneService.Shown s : front) {
            if (!frames.inLevel(s.scene.target())) continue;
            final SceneService.PropDraw props = draw.props(mc, pose, frames, s, cam, frames.now(), reach, true);
            s.drawProps(pose, source, new SceneService.PropDraw() {
                @Override
                public boolean draw(final PropLine p, final MultiBufferSource to) {
                    if (to == AlphaBuffers.NOWHERE) return props.draw(p, to);
                    final FrontPass pass = new FrontPass();
                    final boolean drawn = whole(props, p, type -> pass.first(kind(type), () -> to.getBuffer(type)));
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
            draw.words(font, pose, frames, s, cam, words);
        }
        if (broken) return;
        source.endBatch();
        later.sort(Comparator.comparingDouble((final Later l) -> l.pass.distance()).reversed());
        for (final Later l : later) {
            final SceneService.PropDraw props = draw.props(mc, pose, frames, l.scene, cam, frames.now(), reach, true);
            l.scene.drawProp(pose, source, (p, to) -> whole(props, p, type -> l.pass.second(kind(type), () -> to.getBuffer(type))), l.prop);
            if (broken) return;
            source.endBatch();   // each by itself: nothing else keeps an order between types, and a glint goes on what is there
        }
        // the screen's plain sheet: Iris gives the text background a shader pack's own shader even now that the level is done,
        // and what that draws is lost
        broken = !draw.drawWords(mc, pose, new SceneDraw.Ordered(source), words, RenderType.gui(), cam);
        if (!broken) source.endBatch();
    }

    /**
     * Draws a prop into the frame. One that throws may leave half a corner behind, and whoever wrote next would be blamed for
     * it: nothing more is written in this frame then.
     */
    private boolean whole(final SceneService.PropDraw props, final PropLine p, final MultiBufferSource to) {
        if (broken) return false;
        try {
            return props.draw(p, to);
        } catch (final RuntimeException | LinkageError e) {
            broken = true;
            throw e;
        }
    }

    private static FrontPass.Kind kind(final RenderType type) {
        return FrontPass.Kind.of(SceneDraw.glints().contains(type), type.sortOnUpload());
    }

    /** Counts the frames in a row that broke with nobody to blame: a few may pass, but not all of them for ever. */
    static final class Strikes {
        static final int MOST = 5;
        private int inARow;

        /** One more; true if it is one too many, and the count begins anew. */
        boolean out() {
            if (++inARow < MOST) return false;
            inARow = 0;
            return true;
        }

        void clear() {
            inARow = 0;
        }
    }
}
