package dev.acemagex.tendon.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.tendon.core.Rig;
import dev.acemagex.tendon.core.TwoBone;
import dev.acemagex.tendon.core.Walker;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3d;

/**
 * The debug drawing ({@code /tendon show on}): each fitted creature's leg and arm bones as white lines (an arm giving way blue), a cross on the ground each
 * foot was fitted to (green planted, yellow in the swing), a hand that carries weight too, and a red line from a foot to a place it could not reach. Seen
 * through the body, so drawn last of the world, into a buffer of its own, with the depth test off and no depth written.
 * Internal.
 */
final class DebugDraw {

    /**
     * The depth test switched off. The game's own {@code NO_DEPTH_TEST} sets nothing and keeps what the last drawing left.
     * {@link #render} puts it back.
     */
    private static final class Through extends RenderStateShard.DepthTestStateShard {
        Through() {
            super("tendon_through", 519);
        }

        @Override
        public void setupRenderState() {
            RenderSystem.disableDepthTest();
        }
    }

    private static final RenderType LINES = RenderType.create("tendon_debug_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES, 1536, false, false,
        RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
            .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setDepthTestState(new Through())
            .setOutputState(RenderStateShard.MAIN_TARGET)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .setCullState(RenderStateShard.NO_CULL)
            .createCompositeState(false));

    /** {@code GL_DEPTH_TEST}, named without LWJGL. */
    private static final int GL_DEPTH_TEST = 0x0B71;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREEN = 0xFF33FF55;
    private static final int YELLOW = 0xFFFFDD33;
    private static final int RED = 0xFFFF3333;
    private static final int BLUE = 0xFF55AAFF;

    private static MultiBufferSource.BufferSource own;

    private DebugDraw() {}

    static void render(final RenderLevelStageEvent event, final Creatures creatures) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        final List<Creatures.Shown> shown = creatures.shown();
        if (shown.isEmpty()) return;
        if (own == null) own = MultiBufferSource.immediate(new ByteBufferBuilder(1536));
        final VertexConsumer to = own.getBuffer(LINES);
        final PoseStack.Pose at = event.getPoseStack().last();
        final Vec3 eye = event.getCamera().getPosition();
        for (final Creatures.Shown s : shown) if (s.walker.working()) {
            creature(to, at, eye, s);
            hands(to, at, eye, s);
        }
        // the depth test goes back to what it was: the particles drawn before leave it on, and nothing after need set it
        final boolean tested = GlStateManager._getInteger(GL_DEPTH_TEST) != 0;
        try {
            own.endBatch(LINES);
        } finally {
            if (tested) RenderSystem.enableDepthTest();
            else RenderSystem.disableDepthTest();
        }
    }

    private static void creature(final VertexConsumer to, final PoseStack.Pose at, final Vec3 eye, final Creatures.Shown s) {
        for (int i = 0; i < s.rig.legs.size(); i++) {
            final Rig.Leg leg = s.rig.legs.get(i);
            final TwoBone.Limb l = leg.limb();
            final Walker.Foot foot = s.walker.feet[i];
            final Vector3d hip = world(s, s.pose.pivot(l.upper(), new Vector3d()));
            final Vector3d knee = world(s, s.pose.pivot(l.lower(), new Vector3d()));
            final Vector3d sole = world(s, s.pose.point(l.end() >= 0 ? l.end() : l.lower(), l.tip(), new Vector3d()));
            line(to, at, eye, hip, knee, WHITE);
            if (l.end() >= 0) {
                final Vector3d ankle = world(s, s.pose.pivot(l.end(), new Vector3d()));
                line(to, at, eye, knee, ankle, WHITE);
                line(to, at, eye, ankle, sole, WHITE);
            } else line(to, at, eye, knee, sole, WHITE);
            stands(to, at, eye, foot, sole);
        }
    }

    private static void stands(final VertexConsumer to, final PoseStack.Pose at, final Vec3 eye, final Walker.Foot foot, final Vector3d sole) {
        if (foot.shortBy > 0.02) line(to, at, eye, sole, foot.target, RED);
        if (Double.isNaN(foot.ground)) return;
        final int colour = foot.planted ? GREEN : YELLOW;
        final Vector3d g = new Vector3d(foot.target.x, foot.ground + 0.01, foot.target.z);
        line(to, at, eye, new Vector3d(g).add(-0.4, 0, 0), new Vector3d(g).add(0.4, 0, 0), colour);
        line(to, at, eye, new Vector3d(g).add(0, 0, -0.4), new Vector3d(g).add(0, 0, 0.4), colour);
    }

    private static void hands(final VertexConsumer to, final PoseStack.Pose at, final Vec3 eye, final Creatures.Shown s) {
        for (int i = 0; i < s.rig.arms.size(); i++) {
            final TwoBone.Limb l = s.rig.arms.get(i).limb();
            final int colour = s.walker.hands[i].lifted > 0.01 ? BLUE : WHITE;
            final Vector3d elbow = world(s, s.pose.pivot(l.lower(), new Vector3d()));
            final Vector3d wrist = world(s, s.pose.pivot(l.end(), new Vector3d()));
            line(to, at, eye, world(s, s.pose.pivot(l.upper(), new Vector3d())), elbow, colour);
            line(to, at, eye, elbow, wrist, colour);
            if (s.walker.hands[i].bears > 0.5) stands(to, at, eye, s.walker.hands[i].palm, s.walker.hands[i].palm.drawn);
            for (final Vector3d tip : s.rig.arms.get(i).tips()) line(to, at, eye, wrist, world(s, s.pose.point(l.end(), tip, new Vector3d())), colour);
        }
    }

    private static Vector3d world(final Creatures.Shown s, final Vector3d model) {
        return s.place.transformPosition(model).add(s.position);
    }

    private static void line(final VertexConsumer to, final PoseStack.Pose at, final Vec3 eye, final Vector3d a, final Vector3d b, final int colour) {
        final Vector3d d = new Vector3d(b).sub(a);
        if (d.lengthSquared() < 1e-8) return;
        d.normalize();
        for (final Vector3d p : new Vector3d[] {a, b}) {
            to.addVertex(at, (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)).setColor(colour).setNormal(at, (float) d.x, (float) d.y, (float) d.z);
        }
    }
}
