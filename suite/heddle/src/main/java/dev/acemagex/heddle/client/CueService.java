package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.BlockCue;
import dev.acemagex.heddle.api.client.BlockCues;
import dev.acemagex.heddle.api.client.CueColour;
import dev.acemagex.heddle.api.client.CueFaces;
import dev.acemagex.heddle.api.client.CueHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * Heddle's cues on block faces (suite/heddle/docs/client-cues-and-hud.md): each face a translucent quad lifted
 * {@link CueGeometry#LIFT} off the face, depth-tested and not written to depth, drawn at {@code AFTER_BLOCK_ENTITIES}.
 * That stage comes before the translucent terrain layer, as vanilla's breaking overlay and hit outline do, so water and
 * stained glass are drawn over a cue and tint it. NeoForge's {@code LevelRenderer.renderLevel} fires the stage itself,
 * once, on the Fabulous and the other path alike, with the main target bound; Sodium replaces only the section layers
 * (whose stages it fires itself) and adds its block entities just before.
 *
 * <p><b>Two draw paths</b>, chosen by the client setting {@code cue_draw} ({@link ClientConfig#cueDraw()}, read at
 * each draw, so a change to the file takes effect at once). While a level renders, Iris (installed in the pack, shaders
 * on or off) hands out its own fully buffered source from {@code Minecraft.renderBuffers().bufferSource()}: its
 * {@code endBatch(RenderType)} does nothing, and entities and the block entities drawn by their renderers wait there
 * too, until the full flush just before the translucent terrain. {@link DrawPath#SHARED} (the default since 0.7.2, the
 * author's call) writes to the game's source: without Iris it draws at the stage, after the game has flushed them; under
 * Iris it waits for that flush, which draws it after the opaque types and before the water. {@link DrawPath#OWN} writes
 * to a buffer source of Heddle's own and draws at the stage itself, before the water but, under Iris, also before
 * everything held back; the cue writes no depth, so anything held back that is drawn where the cue shows covers it,
 * from inside the cued block or from behind it (a chest, a mob walking past). It is the fallback for a shader pack that
 * sets Iris's {@code separateEntityDraws}, under which the shared path would draw the cue after the water. Blocks drawn
 * as terrain lie under the cue on both paths, including things that look like block entities but are meshed as block
 * models (Amendments' pixel-consistent signs, on in this pack). 0.7.0 drew at {@code AFTER_PARTICLES} through the shared
 * source, and a cue under water was not seen from above the water (the author's check); the likely cause is the
 * translucent layer's depth, which it writes, though where Iris's buffering then put the draw was not worked out.
 *
 * <p>The model-view stack already holds the camera's rotation and the stage's pose stack is fresh, so vertices are
 * written relative to the camera's position, each block's offset from the camera taken in double. The pose stack is
 * popped in a finally, and a failure while writing or drawing stops cues for the session rather than break the frame
 * (on the shared path under Iris the real draw is in Iris's flush, outside this catch). Client thread only. Internal.
 */
public final class CueService implements BlockCues {

    private static final Logger LOG = LogUtils.getLogger();

    /** Which buffer source a cue's quads are written to; see the class comment. */
    enum DrawPath {
        SHARED("shared"), OWN("own");

        final String word;

        DrawPath(final String word) {
            this.word = word;
        }

        /** The setting's word: {@code own} is {@link #OWN}; anything else, the default {@link #SHARED}. */
        static DrawPath of(final String word) {
            return OWN.word.equals(word) ? OWN : SHARED;
        }
    }

    /** Translucent coloured quads, both sides drawn, tested against depth but not written to it. */
    static final RenderType CUE = RenderType.create("heddle_cue", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    private final List<Shown> shown = new ArrayList<>();
    private boolean failed;
    /** Heddle's own buffer source for cues on the own path, made at its first draw and kept (see the class comment). */
    private MultiBufferSource.BufferSource buffers;
    /** Whether the session's first cue has logged the path it was drawn through. */
    private boolean drawPathLogged;

    @Override
    public CueHandle show(final BlockCue cue) {
        Objects.requireNonNull(cue, "cue");
        final Shown s = new Shown(cue.pos(), cue.faces(), cue.colour());
        shown.add(s);
        return s;
    }

    /** Every cue goes: the level changed (respawn, travel) or the player left the world. */
    void clear() {
        for (final Shown s : shown) s.live = false;
        shown.clear();
    }

    int count() {
        return shown.size();
    }

    void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || shown.isEmpty() || failed) return;
        if (Picker.elsewhere()) return;   // a cue names a block of the player's own level
        final float opacity = ClientConfig.cueOpacity();
        if (opacity <= 0) return;
        final Minecraft mc = Minecraft.getInstance();
        final DrawPath drawPath = ClientConfig.cueDraw();
        final MultiBufferSource.BufferSource buffers;
        if (drawPath == DrawPath.SHARED) {
            buffers = mc.renderBuffers().bufferSource();
        } else {
            if (this.buffers == null) this.buffers = MultiBufferSource.immediate(new ByteBufferBuilder(CUE.bufferSize()));
            buffers = this.buffers;
        }
        if (!drawPathLogged) {
            drawPathLogged = true;
            LOG.info("Heddle: cues drawn through {} (the session's first cue)", drawPath.word);
        }
        final PoseStack pose = event.getPoseStack();
        pose.pushPose();
        try {
            final float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            final Vec3 cam = event.getCamera().getPosition();
            // Each block's place relative to the camera is worked out in double first, as vanilla's outline does
            // (LevelRenderer.renderHitOutline), so far from the origin the 0.002 lift is not lost to float steps.
            final Matrix4f m = pose.last().pose();
            final VertexConsumer out = buffers.getBuffer(CUE);
            final HitResult hit = mc.hitResult;
            // a copy: a colour that shows or removes a cue while it is asked must not break the walk
            for (final Shown s : List.copyOf(shown)) {
                final int argb = s.colour.argb(partial);
                final int alpha = Math.round((argb >>> 24) * opacity);
                if (alpha <= 0) continue;
                final int colour = (alpha << 24) | (argb & 0x00FFFFFF);
                final float dx = (float) (s.pos.getX() - cam.x);
                final float dy = (float) (s.pos.getY() - cam.y);
                final float dz = (float) (s.pos.getZ() - cam.z);
                for (final Direction face : faces(s, hit)) quad(out, m, dx, dy, dz, face, colour);
            }
            buffers.endBatch(CUE);   // own: drawn here, at the stage; shared: here without Iris, at Iris's flush under it
            // (so on the shared path under Iris a failure in the real draw happens in Iris's flush, outside this catch)
        } catch (final RuntimeException e) {
            failed = true;
            LOG.error("Heddle: drawing block cues failed; no more cues are drawn this session", e);
        } finally {
            pose.popPose();
        }
    }

    private static Set<Direction> faces(final Shown s, final HitResult hit) {
        if (s.faces instanceof CueFaces.Fixed fixed) return fixed.faces();
        if (hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(s.pos)) return Set.of(b.getDirection());
        return Set.of();
    }

    /** One face of a block whose corner sits at (x, y, z) from the camera, as a quad lifted off the face (CueGeometry). */
    private static void quad(final VertexConsumer out, final Matrix4f m, final float x, final float y, final float z, final Direction face, final int argb) {
        for (final float[] v : CueGeometry.corners(face)) out.addVertex(m, x + v[0], y + v[1], z + v[2]).setColor(argb);
    }

    private final class Shown implements CueHandle {
        private BlockPos pos;
        private CueFaces faces;
        private final CueColour colour;
        private boolean live = true;

        Shown(final BlockPos pos, final CueFaces faces, final CueColour colour) {
            this.pos = pos;
            this.faces = faces;
            this.colour = colour;
        }

        @Override
        public void move(final BlockPos pos, final CueFaces faces) {
            if (!live) return;
            this.pos = Objects.requireNonNull(pos, "pos").immutable();
            this.faces = Objects.requireNonNull(faces, "faces");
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
