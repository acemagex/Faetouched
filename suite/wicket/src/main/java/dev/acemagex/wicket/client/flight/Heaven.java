package dev.acemagex.wicket.client.flight;

import dev.acemagex.wicket.client.doorway.ShaderPacks;
import dev.acemagex.wicket.flight.Moonlight;
import dev.acemagex.wicket.flight.Plan;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * What lies over and under a castle that says so itself ({@link Plan.Sky}): the game asks it instead of the overworld's own. A shader
 * pack paints its own sky, and takes from here the height of its clouds, the colour of the night and the least light ({@link Air}).
 */
public final class Heaven extends DimensionSpecialEffects {

    /** Paints the sky of the castle's picture all around, if it brings one. */
    public interface Painter {

        /** @return false if there is nothing to paint, and the game's own sky has its place */
        boolean paint(Matrix4f view, Matrix4f projection, Vec3 eye);
    }

    private static ShaderPacks packs;

    private final Plan.Sky sky;
    private final Painter painter;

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
        return !packInUse() && camera.getFluidInCamera() == FogType.NONE && painter.paint(view, projection, camera.getPosition());
    }

    /** They are painted on the sky. */
    @Override
    public boolean renderClouds(final ClientLevel level, final int ticks, final float part, final PoseStack pose, final double x, final double y, final double z, final Matrix4f view, final Matrix4f projection) {
        return !packInUse();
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
