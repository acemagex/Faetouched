package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.wicket.doorway.Doorway;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/** The opening of a door, drawn into the picture of the world it stands in: its own night of stars, mist, or what lies beyond. */
final class Pane {

    /** The walls of the opening, drawn a little before the stones they lie on. */
    static final float NEARER = -1, NEARER_STILL = -10;
    /**
     * With a shader pack, the share of the way to the eye by which they are nearer. A pack moves its picture by a part of a point
     * from frame to frame to smooth it, and the stones in the corners would come through as thin lines that flicker.
     */
    private static final float NEARER_IN_A_PACK = 0.02F;

    private final ShaderPacks packs;
    /** Null until the game has loaded it. */
    private ShaderInstance shader;

    Pane(final ShaderPacks packs) {
        this.packs = packs;
    }

    void shader(final ShaderInstance loaded) {
        shader = loaded;
    }

    /** With a shader pack the game's own picture is done only at the very end, and what is drawn before that is lost. */
    boolean isTheMoment(final RenderLevelStageEvent.Stage s) {
        return s == (packs.inUse() ? RenderLevelStageEvent.Stage.AFTER_LEVEL : RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES);
    }

    boolean inAPack() {
        return packs.inUse();
    }

    /** Whether a pack draws the land as its light sees it just now. */
    boolean inShadow() {
        return packs.inShadow();
    }

    /** How far from the eye stones are drawn that lie over those of a pack, as a share of their distance: before them, and behind the opening. */
    float stones() {
        return packs.inUse() ? 1 - NEARER_IN_A_PACK / 2 : 1;
    }

    /** Draws with nothing but the picture's own view and lens. */
    static void plainly(final Matrix4f lens, final Runnable drawing) {
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(lens, VertexSorting.DISTANCE_TO_ORIGIN);
        // the pack's last picture leaves it off
        RenderSystem.depthMask(true);
        drawing.run();
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** Blocks in the light that the game itself gives them, whatever a shader pack does. For {@link #plainly}. */
    static void inPlainLight(final MeshData mesh) {
        final Minecraft mc = Minecraft.getInstance();
        RenderSystem.setShader(GameRenderer::getRendertypeTranslucentShader);
        mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).setFilter(false, true);
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        BufferUploader.drawWithShader(mesh);
        mc.gameRenderer.lightTexture().turnOffLightLayer();
    }

    /** All of it, where it stands. */
    void draw(final Doorway door, final Matrix4f view, final Vec3 eye, @Nullable final RenderTarget picture, @Nullable final RenderTarget stars, final double cover) {
        draw(door, view, eye, picture, stars, cover, 1, 1, 1);
    }

    /** One that stands free: no night of its own. */
    void draw(final Doorway door, final Matrix4f view, final Vec3 eye, @Nullable final RenderTarget picture, final double there, final double size, final double bright) {
        draw(door, view, eye, picture, null, 0, there, size, bright);
    }

    /**
     * @param picture of what lies beyond, null for mist
     * @param stars   the door's own, null if there is none yet
     * @param cover   how much of that lies over what is beyond, 0 to 1
     * @param there   how much there is to be seen of all of it, 0 to 1
     * @param size    about the door's middle
     * @param bright  how much light falls on the mist, 0 for its own faint glow
     */
    private void draw(final Doorway door, final Matrix4f view, final Vec3 eye, @Nullable final RenderTarget picture, @Nullable final RenderTarget stars, final double cover, final double there, final double size, final double bright) {
        if (shader == null) return;
        final Doorway.Place from = door.place(eye);
        shader.safeGetUniform("Door").set((float) door.wide(), (float) door.high(), (float) door.deep());
        shader.safeGetUniform("Eye").set((float) from.right(), (float) from.up(), (float) from.ahead());
        shader.safeGetUniform("Cover").set(stars == null ? 0F : (float) cover);
        shader.safeGetUniform("Seen").set(picture == null ? 0F : 1F);
        shader.safeGetUniform("There").set((float) there);
        shader.safeGetUniform("Bright").set((float) bright);
        // a float counts seconds finely for some hours only
        shader.safeGetUniform("Seconds").set((float) (Util.getMillis() % 3_600_000 / 1000.0));

        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.depthMask(true);
        if (there == 1) {
            RenderSystem.disableBlend();
        } else {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(NEARER, NEARER_STILL);
        RenderSystem.setShader(() -> shader);
        // a texture must be there for the shader even where it isn't read
        RenderSystem.setShaderTexture(0, colours(picture));
        RenderSystem.setShaderTexture(1, colours(stars));
        BufferUploader.drawWithShader(walls(door, view, eye, size).buildOrThrow());
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
    }

    private static int colours(@Nullable final RenderTarget t) {
        return t == null ? Minecraft.getInstance().getTextureManager().getTexture(MissingTextureAtlasSprite.getLocation()).getId() : t.getColorTextureId();
    }

    /** The end, floor, ceiling and sides of the opening and not its plane, so that an eye right in the plane still sees it. */
    private BufferBuilder walls(final Doorway door, final Matrix4f view, final Vec3 eye, final double size) {
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        final double l = -door.wide() / 2, r = door.wide() / 2, u = door.high(), k = door.deep();
        final float nearer = packs.inUse() ? 1 - NEARER_IN_A_PACK : 1;
        final Vec3 middle = door.middle();
        final double[][] corners = {
                {l, 0, k}, {r, 0, k}, {r, u, k}, {l, u, k},
                {l, 0, 0}, {r, 0, 0}, {r, 0, k}, {l, 0, k},
                {l, u, 0}, {r, u, 0}, {r, u, k}, {l, u, k},
                {l, 0, 0}, {l, 0, k}, {l, u, k}, {l, u, 0},
                {r, 0, 0}, {r, 0, k}, {r, u, k}, {r, u, 0}};
        for (final double[] c : corners) {
            final Vec3 at = door.point(c[0], c[1], c[2]), sized = size == 1 ? at : middle.lerp(at, size);
            final Vector3f p = view.transformPosition(sized.subtract(eye).toVector3f()).mul(nearer);
            b.addVertex(p.x, p.y, p.z).setUv((float) (c[0] / door.wide() + 0.5), (float) (c[1] / u)).setColor(c[2] == 0 ? 0 : 255, 0, 0, 255);
        }
        return b;
    }
}
