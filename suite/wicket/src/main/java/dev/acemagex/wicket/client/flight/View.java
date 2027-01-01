package dev.acemagex.wicket.client.flight;

import dev.acemagex.wicket.flight.Way;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Where the game's camera stands during the flight, while the player's own body already waits in the hall. Without a flight
 * nothing here does more than one look at a field.
 */
public final class View {

    private static Way.Eye eye;
    /** Upwards, in degrees, and how much of the player's own is in it already, 0 to 1. */
    private static double field, own;
    private static boolean asked;

    private View() {
    }

    public static void listen() {
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, e -> {
            // the other kind is the hand's, which isn't drawn
            if (isSet() && e.usedConfiguredFov()) e.setFOV(field + (e.getFOV() - field) * own);
        });
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, e -> {
            if (isSet()) e.setCanceled(true);
        });
    }

    /**
     * @param field how much the picture shows from its top to its bottom, in degrees
     * @param own   how much of the player's own setting counts instead, 0 to 1
     */
    public static void set(final Way.Eye at, final double field, final double own) {
        eye = at;
        View.field = field;
        View.own = own;
        // the hand waits below and comes up once the eye is the player's. Told at every picture: the game draws it between two
        // ticks, and told at the end alone it would stand there whole for one picture
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
    }

    public static void free() {
        eye = null;
        asked = false;
    }

    /** The camera has gone where it was told to. It doesn't if another mod or version left no place for the hook. */
    public static boolean isObeyed() {
        return asked;
    }

    private static boolean isSet() {
        return eye != null && Air.isHere();
    }

    /** For the hook: null leaves the camera with the player. */
    public static Way.Eye eye() {
        if (!isSet()) return null;
        asked = true;
        return eye;
    }
}
