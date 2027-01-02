package dev.acemagex.wicket.client.flight;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.wicket.client.doorway.ShaderPacks;
import dev.acemagex.wicket.flight.Moonlight;
import dev.acemagex.wicket.flight.Plan;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What lies over and under a castle that says so itself ({@link Plan.Sky}): the game asks it instead of the overworld's own. A shader
 * pack paints its own sky first, and takes from here the height of its clouds, the colour of its haze and the least light
 * ({@link Air}). Once its picture is done, the castle's sky is painted over that one ({@link #over}).
 */
public final class Heaven extends DimensionSpecialEffects {

    /** Paints the sky of the castle's picture all around, if it brings one. */
    public interface Painter {

        /**
         * @param behind the land is there already, and hides what lies behind it
         * @return false if there is nothing to paint, and the game's own sky has its place
         */
        boolean paint(Matrix4f view, Matrix4f projection, Vec3 eye, boolean behind);
    }

    /** A pack that wasn't seen to tell land from sky is asked again after so many pictures: the land may not be there yet. */
    private static final int ASKED_EVERY = 8;

    private static ShaderPacks packs;
    /** The pack that is known to leave behind how far away everything is, by its name. */
    private static String tells;
    private static int rests;

    private final Plan.Sky sky;
    private final Painter painter;
    final Plates plates = new Plates();
    /** Whether its clouds stand in the sky, so that the game's own have no place there. */
    private boolean painted;

    Heaven(final Plan.Sky sky, final Painter painter) {
        super((float) sky.clouds(), true, SkyType.NORMAL, false, false);
        this.sky = sky;
        this.painter = painter;
    }

    /** With one the sky is the pack's. */
    private static boolean packInUse() {
        if (packs == null) packs = ShaderPacks.find();
        return packs.inUse();
    }

    @Override
    public boolean renderSky(final ClientLevel level, final int ticks, final float part, final Matrix4f view, final Camera camera, final Matrix4f projection, final boolean foggy, final Runnable fog) {
        if (packInUse()) {
            painted = false;
            return false;
        }
        if (isHidden(camera)) return false;
        painted = painter.paint(view, projection, camera.getPosition(), false);
        return painted;
    }

    /** As in the game's own. */
    private static boolean isHidden(final Camera camera) {
        return camera.getFluidInCamera() != FogType.NONE || camera.getEntity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS));
    }

    /**
     * On a shader pack's finished picture, wherever nothing stands before the sky. What leaves no distance behind can't be told from
     * the sky, so it must be drawn after this: the door, the orbs and the moon's light are, and names get their plates back ({@link Plates}).
     */
    void over(final Matrix4f view, final Matrix4f projection, final Camera camera) {
        if (packInUse() && !isHidden(camera) && tellsLandFromSky() && painter.paint(view, projection, camera.getPosition(), true)) plates.lay(view, projection);
        plates.drop();
    }

    /** Whether the plates behind names will be painted over in this picture. Not asked for the shadows, which see the land from elsewhere. */
    boolean keepsPlates() {
        return packInUse() && !packs.inShadow();
    }

    /** Until one point of the picture's middle row is known to be land, the pack keeps its own sky: with one that leaves no distances the castle would be gone. */
    private static boolean tellsLandFromSky() {
        final String pack = packs.name();
        if (pack.equals(tells)) return true;
        if (rests-- > 0) return false;
        rests = ASKED_EVERY;
        final RenderTarget t = Minecraft.getInstance().getMainRenderTarget();
        final ByteBuffer row = ByteBuffer.allocateDirect(t.width * Float.BYTES).order(ByteOrder.nativeOrder());
        RenderSystem.readPixels(0, t.height / 2, t.width, 1, GlConst.GL_DEPTH_COMPONENT, GlConst.GL_FLOAT, row);
        for (int x = 0; x < t.width; x++) {
            final float far = row.getFloat(x * Float.BYTES);
            if (far > 0 && far < 1) {
                tells = pack;
                return true;
            }
        }
        return false;
    }

    /** They are painted on the sky. */
    @Override
    public boolean renderClouds(final ClientLevel level, final int ticks, final float part, final PoseStack pose, final double x, final double y, final double z, final Matrix4f view, final Matrix4f projection) {
        return painted;
    }

    @Override
    public void adjustLightmapColors(final ClientLevel level, final float part, final float skyDarken, final float flicker, final float skyLight, final int block, final int sky, final Vector3f colours) {
        for (int c = 0; c < 3; c++) colours.setComponent(c, (float) Moonlight.with(colours.get(c), c, this.sky.light(), sky));
    }

    @Override
    public float[] getSunriseColor(final float time, final float part) {
        return null;
    }

    /** As in the overworld. */
    @Override
    public Vec3 getBrightnessDependentFogColor(final Vec3 fog, final float bright) {
        return fog.multiply(bright * 0.94F + 0.06F, bright * 0.94F + 0.06F, bright * 0.91F + 0.09F);
    }

    @Override
    public boolean isFoggyAt(final int x, final int z) {
        return false;
    }
}
