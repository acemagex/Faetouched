package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Section;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The cut faces of {@link Section}, drawn into the picture of the world beyond. They lie before all else that is seen of it. */
final class Rock {

    /** At least so far from the eye, in blocks. Nearer ones would be lost before the lens, and nobody sees how far away they are. */
    private static final float FAR_ENOUGH = 1;

    private Rock() {
    }

    /**
     * Once the picture is finished, in the world beyond.
     *
     * @param lens     with which the picture was taken
     * @param view     turns places about the eye into the picture's
     * @param distance from the eye to the plane of the door
     */
    static void draw(final Matrix4f lens, final Matrix4f view, final Vec3 eye, final double distance, final Doorway door, final Doorway.Arrival to) {
        final Minecraft mc = Minecraft.getInstance();
        final ClientLevel level = mc.level;
        if (level == null) return;
        final List<Section.Face> faces = Section.of(door, to, p -> level.getBlockState(p).isSolidRender(level, p));
        if (faces.isEmpty()) return;
        // as bright as where one comes out: in the rock itself it is dark
        final BlockPos feet = BlockPos.containing(to.at().add(0, 0.5, 0)), head = feet.above();
        final int light = LightTexture.pack(Math.max(level.getBrightness(LightLayer.BLOCK, feet), level.getBrightness(LightLayer.BLOCK, head)),
                Math.max(level.getBrightness(LightLayer.SKY, feet), level.getBrightness(LightLayer.SKY, head)));
        final Vec3 right = Doorway.right(to.yaw()), ahead = Doorway.ahead(to.yaw());
        final float shade = level.getShade(Direction.getNearest(-ahead.x, 0, -ahead.z), true), off = (float) Math.max(1, FAR_ENOUGH / Math.max(distance, 1e-3));
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        for (final Section.Face f : faces) {
            final TextureAtlasSprite s = mc.getBlockRenderer().getBlockModel(level.getBlockState(f.block())).getParticleIcon(ModelData.EMPTY);
            final double[][] corners = {{f.left(), f.high(), f.u0(), f.v0()}, {f.left(), f.low(), f.u0(), f.v1()}, {f.right(), f.low(), f.u1(), f.v1()}, {f.right(), f.high(), f.u1(), f.v0()}};
            for (final double[] c : corners) {
                final Vector3f p = view.transformPosition(to.at().add(right.scale(c[0])).add(0, c[1], 0).subtract(eye).toVector3f()).mul(off);
                b.addVertex(p.x, p.y, p.z).setColor(shade, shade, shade, 1).setUv(s.getU((float) c[2]), s.getV((float) c[3])).setLight(light).setNormal(0, 1, 0);
            }
        }
        final MeshData mesh = b.buildOrThrow();
        Pane.plainly(lens, () -> {
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            Pane.inPlainLight(mesh);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
        });
    }
}
