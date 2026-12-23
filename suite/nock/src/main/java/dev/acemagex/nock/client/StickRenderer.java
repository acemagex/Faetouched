package dev.acemagex.nock.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.nock.rules.BowMesh;
import dev.acemagex.nock.rules.BowMesh.Skin;
import dev.acemagex.nock.rules.BowShape;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickFrame;
import dev.acemagex.nock.stick.Word;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the bow on a stick, bent as far as its string is down, and the word that stands beside it. The faces are worked out anew
 * only while something moves; a bow at rest is drawn from the faces of the last time.
 */
final class StickRenderer implements BlockEntityRenderer<StickEntity> {

    private static final double PIXEL = 1 / 16.0;

    private record Face(float[] p, float nx, float ny, float nz, float from, float length) { }

    private record Mesh(Limbs limbs, double draw, Map<Skin, List<Face>> faces) { }

    private static long made;
    private final Font font;
    private final EntityRenderDispatcher eyes;
    private final Map<StickEntity, Mesh> meshes = new WeakHashMap<>();

    StickRenderer(final BlockEntityRendererProvider.Context context) {
        font = context.getFont();
        eyes = context.getEntityRenderer();
    }

    /** How often a bow's faces were worked out: it stands still while nothing moves. */
    static long made() {
        return made;
    }

    @Override
    public void render(final StickEntity stick, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light, final int overlay) {
        if (stick.getLevel() == null) return;
        final double time = stick.getLevel().getGameTime() + (double) partial;
        if (stick.bow().isPresent()) {
            final int above = LevelRenderer.getLightColor(stick.getLevel(), stick.getBlockPos().above());
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(StickFrame.yaw(stick.facing())));
            pose.translate(0, StickFrame.TOP, -StickFrame.BEFORE);
            mesh(stick, time).faces().forEach((skin, faces) -> {
                final VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture(skin)));
                for (final Face f : faces) write(out, pose.last(), skin, f, above);
            });
            pose.popPose();
        }
        stick.word().ifPresent(w -> word(stick, w, time, pose, buffers));
    }

    private Mesh mesh(final StickEntity stick, final double time) {
        final Limbs limbs = stick.shownLimbs(time);
        final double draw = stick.shownDraw(time);
        final Mesh old = meshes.get(stick);
        if (old != null && old.draw() == draw && old.limbs().equals(limbs)) return old;
        final Map<Skin, List<Face>> faces = new EnumMap<>(Skin.class);
        BowMesh.draw(limbs, draw, (skin, p, nx, ny, nz, from, length) -> {
            final float[] at = new float[p.length];
            for (int i = 0; i < p.length; i++) at[i] = (float) p[i];
            faces.computeIfAbsent(skin, s -> new ArrayList<>()).add(new Face(at, (float) nx, (float) ny, (float) nz, (float) from, (float) length));
        });
        final Mesh mesh = new Mesh(limbs, draw, faces);
        meshes.put(stick, mesh);
        made++;
        return mesh;
    }

    private static void write(final VertexConsumer out, final PoseStack.Pose pose, final Skin skin, final Face f, final int light) {
        final int c = switch (skin) {
            case WOOD, STRING -> 0xFFFFFFFF;
            case DARKER_WOOD -> 0xFFD2C6B4;
            case GRIP -> 0xFFB08A60;
        };
        for (int i = 0; i < 4; i++) {
            final float u = i < 2 ? 6 / 16F : 9 / 16F;
            final float v = i == 1 || i == 2 ? f.from() + f.length() : f.from();
            out.addVertex(pose, f.p()[i * 3], f.p()[i * 3 + 1], f.p()[i * 3 + 2]).setColor(c).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, f.nx(), f.ny(), f.nz());
        }
    }

    /** Stand-ins: the game's own wood and wool. */
    private static ResourceLocation texture(final Skin skin) {
        return ResourceLocation.withDefaultNamespace("textures/block/" + switch (skin) {
            case WOOD, DARKER_WOOD -> "stripped_oak_log";
            case GRIP -> "brown_wool";
            case STRING -> "white_wool";
        } + ".png");
    }

    /** Beside the part or the string it is about, turned to the player and never hidden by anything. */
    private void word(final StickEntity stick, final Word word, final double time, final PoseStack pose, final MultiBufferSource buffers) {
        double x = 0;
        double y = 4 * PIXEL;
        if (word.ofPart() && stick.bow().isPresent()) {
            final StickFrame.Place p = StickFrame.part(stick.shownLimbs(time), stick.wordPart(), stick.shownDraw(time));
            x = p.x();
            y = p.y() + 4 * PIXEL;
        } else if (word != Word.CRACKED) {
            y = -BowShape.hook(stick.shownDraw(time)) - 2 * PIXEL;
        }
        final Vec3 at = StickFrame.offset(stick.facing(), x, y, -3 * PIXEL);
        final Component text = Component.translatable(word.key());
        pose.pushPose();
        pose.translate(0.5 + at.x, at.y, 0.5 + at.z);
        pose.mulPose(eyes.cameraOrientation());
        pose.scale(0.0125F, -0.0125F, 0.0125F);
        // the backing first and by itself, then the letters a little nearer: drawn in one go, or at one depth under a shader pack, the backing covers them
        final float half = font.width(text) / 2F;
        final VertexConsumer back = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        for (int i = 0; i < 4; i++) back.addVertex(pose.last().pose(), i < 2 ? -half - 1 : half + 1, i == 1 || i == 2 ? 5 : -5, 0).setColor(0x90000000).setLight(LightTexture.FULL_BRIGHT);
        pose.translate(0, 0, 0.5F);
        font.drawInBatch(text, -half, -4, word.warns ? 0xFFFF6A5A : 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** The bow reaches past the block it stands in. */
    @Override
    public AABB getRenderBoundingBox(final StickEntity stick) {
        return new AABB(stick.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }
}
