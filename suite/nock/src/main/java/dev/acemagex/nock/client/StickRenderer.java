package dev.acemagex.nock.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.nock.rules.BowMesh;
import dev.acemagex.nock.rules.BowMesh.Skin;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickFrame;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/**
 * Draws the bow on a stick, bent as far as its string is down, and passes on the word that stands beside it. The faces are worked out
 * anew only while something moves; a bow at rest is drawn from the faces of the last time.
 */
final class StickRenderer implements BlockEntityRenderer<StickEntity> {

    private record Face(float[] p, float nx, float ny, float nz, float from, float length) { }

    private record Mesh(Limbs limbs, double draw, boolean strung, Map<Skin, List<Face>> faces) { }

    private static long made;
    private final StickWords words;
    private final Map<StickEntity, Mesh> meshes = new WeakHashMap<>();

    StickRenderer(final StickWords words) {
        this.words = words;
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
        stick.word().ifPresent(w -> words.say(stick, w, time));
    }

    private Mesh mesh(final StickEntity stick, final double time) {
        final Limbs limbs = stick.shownLimbs(time);
        final double draw = stick.shownDraw(time);
        final boolean strung = stick.stringing().isPresent();
        final Mesh old = meshes.get(stick);
        if (old != null && old.draw() == draw && old.strung() == strung && old.limbs().equals(limbs)) return old;
        final Map<Skin, List<Face>> faces = new EnumMap<>(Skin.class);
        final BowMesh.Sink sink = (skin, p, nx, ny, nz, from, length) -> {
            final float[] at = new float[p.length];
            for (int i = 0; i < p.length; i++) at[i] = (float) p[i];
            faces.computeIfAbsent(skin, s -> new ArrayList<>()).add(new Face(at, (float) nx, (float) ny, (float) nz, (float) from, (float) length));
        };
        if (strung) BowMesh.strung(limbs, draw, Figures.PLACEHOLDER.brace(), sink);
        else BowMesh.draw(limbs, draw, sink);
        final Mesh mesh = new Mesh(limbs, draw, strung, faces);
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

    /** The bow reaches past the block it stands in. */
    @Override
    public AABB getRenderBoundingBox(final StickEntity stick) {
        return new AABB(stick.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }
}
