package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.Wicket;
import dev.acemagex.wicket.client.flight.Heaven;
import dev.acemagex.wicket.flight.Plan;
import dev.acemagex.wicket.picture.Scene;
import dev.acemagex.wicket.room.Building;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

/**
 * The night of a castle's painted picture, all around its real land: the same sheets, stars and clouds, by a shader that knows them in
 * every direction ({@code heaven.fsh}). One draw: before the land, or after a shader pack is done with it.
 */
final class Vault implements Heaven.Painter {

    private static final Logger LOG = LogUtils.getLogger();
    private static final float HALF = 50;
    private static final float[][] CORNERS = {{-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1}, {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}};
    private static final int[] FACES = {0, 1, 2, 3, 5, 4, 7, 6, 4, 0, 3, 7, 1, 5, 6, 2, 3, 2, 6, 7, 4, 5, 1, 0};

    /** One for all: it holds nothing of a castle. */
    private static ShaderInstance shader;
    private static boolean broken;
    /** The sheets of a castle that is built on and whose picture isn't the one behind the menus, and what that castle says of itself. */
    private static Sheets others;
    private static String othersAre = "";

    private final Plan.Moon moon;
    /** Null for the castle that the player is a guest of. */
    private final Path world;
    private final String words;

    private Vault(final Plan castle, final Path world, final String words) {
        moon = castle.moon();
        this.world = world;
        this.words = words;
    }

    /** Over the castle whose picture the player has just seen. Null if that is Wicket's own, which has no sheets for it. */
    static Vault ofTheGuest(final Plan castle) {
        return Backdrop.get().sheets() == null ? null : new Vault(castle, null, "");
    }

    /**
     * @param world the folder of a world that was made of a castle's file, which has the castle's picture too
     * @return null if it has none
     */
    static Vault ofTheBuilder(final Plan castle, final Path world) throws IOException {
        return Building.hasPicture(world) ? new Vault(castle, world, Building.words(world)) : null;
    }

    /** Nobody builds any more: the next one's picture is read anew. Any thread. */
    static void builtOn() {
        RenderSystem.recordRenderCall(() -> {
            if (others != null) others.free();
            others = null;
            othersAre = "";
        });
    }

    /** Asked on the thread that draws. Null if this castle has no picture of its own. */
    private Sheets sheets() {
        final Backdrop b = Backdrop.get();
        if (world == null || b.sheets() != null && b.isOf(words)) return b.sheets();
        if (othersAre.equals(words)) return others;
        if (others != null) others.free();
        others = null;
        othersAre = words;
        try {
            final var files = Building.pictureIn(world);
            if (!files.isEmpty()) others = new Sheets(files);
        } catch (final IOException | RuntimeException x) {
            LOG.error("Wicket: the picture of this castle can't be shown, so its sky is the game's", x);
        }
        return others;
    }

    private static boolean isReady() {
        if (shader != null || broken) return !broken;
        try {
            shader = new ShaderInstance(Minecraft.getInstance().getResourceManager(), ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "heaven"), DefaultVertexFormat.POSITION);
        } catch (final IOException | RuntimeException x) {
            broken = true;
            LOG.error("Wicket: the castle's sky can't be painted, so it is the game's", x);
        }
        return !broken;
    }

    @Override
    public boolean paint(final Matrix4f view, final Matrix4f projection, final Vec3 eye, final boolean behind) {
        final Sheets s = sheets();
        if (s == null || !isReady()) return false;
        final Scene scene = s.scene();
        for (final String n : new String[] {"Sky", "Far", "Middle", "Near"}) shader.setSampler(n, s.sheet(n));
        shader.safeGetUniform("Seconds").set((float) Backdrop.get().now());
        shader.safeGetUniform("Focal").set((float) scene.focal());
        shader.safeGetUniform("Dip").set((float) scene.dip().x(), (float) scene.dip().wide(), (float) scene.dip().deep());
        shader.safeGetUniform("Speeds").set((float) scene.strips().get(0).speed(), (float) scene.strips().get(1).speed(), (float) scene.strips().get(2).speed());
        shader.safeGetUniform("Eye").set((float) eye.x, (float) eye.z);
        final Vec3 to = moon == null ? Vec3.ZERO : new Vec3(moon.x(), moon.y(), moon.z()).subtract(eye);
        final double far = to.length();
        if (moon == null || far <= moon.radius()) shader.safeGetUniform("Moon").set(0F, 1F, 0F, 0F);
        else shader.safeGetUniform("Moon").set((float) (to.x / far), (float) (to.y / far), (float) (to.z / far), (float) Math.asin(moon.radius() / far));

        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (final int i : FACES) b.addVertex(CORNERS[i][0] * HALF, CORNERS[i][1] * HALF, CORNERS[i][2] * HALF);
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        if (behind) {
            // its shader puts every point of it as far away as anything can be
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GlConst.GL_LEQUAL);
        } else {
            RenderSystem.disableDepthTest();
        }
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShader(() -> shader);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        return true;
    }
}
