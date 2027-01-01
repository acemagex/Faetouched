package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Opening;
import dev.acemagex.wicket.doorway.Whirl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The night, the stars and the gold of the castle's door, and what of it lies on the stones about the opening. All of it is one
 * small picture, as coarse as the game's own and painted twenty times a second, so it costs the same however large the window is
 * and however near the player stands. {@link Pane} shows its middle in the opening; the rest is laid over the stones here.
 */
final class Stars {

    /** Points to a block, and how many of them the picture has. The shader knows the same numbers. */
    private static final int FINE = 16, WIDE = 96, HIGH = 106;
    /** So many blocks of the picture lie left of the door's middle and under its sill. */
    private static final double LEFT = 3, UNDER = 5.0 / FINE;

    private final Pane pane;
    /** Null until the game has loaded them: what paints the picture, and what lays it over stones. */
    private ShaderInstance paint, leaf;
    private RenderTarget picture;
    private Whirl whirl = new Whirl();
    /** How far the door was open in the last one. */
    private double painted;

    Stars(final Pane pane) {
        this.pane = pane;
    }

    void paint(final ShaderInstance loaded) {
        paint = loaded;
    }

    void leaf(final ShaderInstance loaded) {
        leaf = loaded;
    }

    /** A new night, with the stars where they were at first. */
    void forget() {
        whirl = new Whirl();
    }

    /** Where a point of the door's plane lies in the picture. */
    static float across(final double right) {
        return (float) ((right + LEFT) * FINE / WIDE);
    }

    static float up(final double up) {
        return (float) ((up + UNDER) * FINE / HIGH);
    }

    /** Null before the first one is painted. */
    RenderTarget picture() {
        return picture;
    }

    /** Before the game's own picture. Leaves the small one as the target that is drawn into. */
    void frame(final Opening o, final double seconds) {
        final boolean due = whirl.step(o.level(), o.open(), seconds);
        // what closes is never behind: with the last of its hole the world behind it is let go
        if (paint == null || !due && o.open() >= painted) return;
        painted = o.open();
        if (picture == null) picture = new TextureTarget(WIDE, HIGH, false, Minecraft.ON_OSX);
        picture.bindWrite(true);
        paint.safeGetUniform("Seconds").set((float) whirl.seconds());
        paint.safeGetUniform("Level").set((float) o.level());
        paint.safeGetUniform("Turned").set((float) whirl.turned());
        paint.safeGetUniform("Fallen").set((float) whirl.fallen());
        paint.safeGetUniform("Open").set((float) o.open());
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.setShader(() -> paint);
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.addVertex(-1, -1, 0);
        b.addVertex(1, -1, 0);
        b.addVertex(1, 1, 0);
        b.addVertex(-1, 1, 0);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /** Over the stones about the opening, wherever a whole one shows its face to the hall. For {@link Pane#plainly}. */
    void onTheStones(final Doorway door, final Level level, final Matrix4f view, final Vec3 eye) {
        if (leaf == null || picture == null) return;
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        final double half = door.wide() / 2, right = (double) WIDE / FINE - LEFT, top = (double) HIGH / FINE - UNDER;
        // the blocks' edges lie half a block beside the door's middle
        for (double x = -half - 2; x < right; x++) {
            for (double y = 0; y < top; y++) {
                if (Math.abs(x + 0.5) < half && y < door.high()) continue;
                if (bare(door, level, x + 0.5, y + 0.5)) lay(b, door, view, eye, Math.max(x, -LEFT), y, Math.min(x + 1, right), Math.min(y + 1, top));
            }
        }
        final MeshData mesh = b.build();
        if (mesh == null) return;
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        // the picture's colours are multiplied already
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(Pane.NEARER, Pane.NEARER_STILL);
        RenderSystem.setShader(() -> leaf);
        RenderSystem.setShaderTexture(0, picture.getColorTextureId());
        BufferUploader.drawWithShader(mesh);
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    /** Whether a whole face of stone lies there. In somebody's own castle there may be none. */
    private static boolean bare(final Doorway door, final Level level, final double x, final double y) {
        final BlockPos stone = BlockPos.containing(door.point(x, y, 0)), before = BlockPos.containing(door.point(x, y, -1));
        return level.getBlockState(stone).isFaceSturdy(level, stone, Direction.fromYRot(door.yaw()).getOpposite()) && !level.getBlockState(before).isSolidRender(level, before);
    }

    private void lay(final BufferBuilder b, final Doorway door, final Matrix4f view, final Vec3 eye, final double l, final double d, final double r, final double u) {
        for (final double[] c : new double[][] {{l, d}, {r, d}, {r, u}, {l, u}}) {
            final Vector3f p = view.transformPosition(door.point(c[0], c[1], -Feel.STONES).subtract(eye).toVector3f()).mul(pane.stones());
            b.addVertex(p.x, p.y, p.z).setUv(across(c[0]), up(c[1]));
        }
    }
}
