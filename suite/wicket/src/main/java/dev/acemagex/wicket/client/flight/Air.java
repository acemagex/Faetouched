package dev.acemagex.wicket.client.flight;

import java.util.function.BooleanSupplier;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * How the castle's land is seen, whatever the player's settings are for a world: all of it, and in the colours of the picture's
 * night. A shader pack makes an air of its own and doesn't ask for these colours. The world beyond the doorway keeps its own.
 */
public final class Air {

    /** In chunks: from the eye of the picture to the hills behind the castle. There is nothing behind them, so it costs no more than they do. */
    private static final int RANGE = 25;
    /** Where the haze begins and where nothing would be left, in blocks: the moon stands in it, and is still clear. */
    private static final float NEAR = 170, FAR = 900;
    /** The picture's horizon. */
    private static final float RED = 60 / 255F, GREEN = 60 / 255F, BLUE = 118 / 255F;

    private static BooleanSupplier inside = () -> false;

    private Air() {
    }

    /**
     * @param castle whether the player stands in it. Not whether they are on the way there or just gone: how far the game draws must be
     *               a world's own from its first picture on, or all of its land is built twice
     */
    public static void listen(final BooleanSupplier castle) {
        inside = castle;
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFogColor.class, e -> {
            if (!isHere() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
            e.setRed(RED);
            e.setGreen(GREEN);
            e.setBlue(BLUE);
        });
        NeoForge.EVENT_BUS.addListener(ViewportEvent.RenderFog.class, e -> {
            // the sky's own stays: it runs from the horizon's colour up into the dark
            if (!isHere() || e.getType() != FogType.NONE || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
            e.setNearPlaneDistance(NEAR);
            e.setFarPlaneDistance(FAR);
            // only a cancelled one counts
            e.setCanceled(true);
        });
    }

    /**
     * What is drawn or asked for just now is the castle, also where it is looked into from a world: with another distance or another
     * air the game would build all of its land anew.
     */
    public static boolean isHere() {
        return inside.getAsBoolean();
    }

    /** How far the game draws, in chunks, if its own answer is {@code own}. */
    public static int range(final int own) {
        return isHere() ? RANGE : own;
    }
}
