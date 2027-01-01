package dev.acemagex.wicket.client.flight;

import dev.acemagex.wicket.flight.Way;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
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
    /** What the picture drawn last showed from its top to its bottom, in degrees, and what it would have shown in the castle without all this. */
    private static double shown, theirs;
    private static boolean asked;

    private View() {
    }

    public static void listen() {
        // last, so that what other mods make of it counts too
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ViewportEvent.ComputeFov.class, e -> {
            // the other kind is the hand's, which isn't drawn
            if (!e.usedConfiguredFov()) return;
            if (isSet()) theirs = e.getFOV();
            // the world beyond the door is drawn before the hall about it, and has to show as much
            if (eye != null) e.setFOV(field + ((theirs == 0 ? e.getFOV() : theirs) - field) * own);
            shown = e.getFOV();
        });
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, e -> {
            if (isSet()) e.setCanceled(true);
        });
        // the water or the wall that the body is in isn't before the eye
        NeoForge.EVENT_BUS.addListener(RenderBlockScreenEffectEvent.class, e -> {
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

    /** How much the picture drawn last showed from its top to its bottom, in degrees. 0 before the first. */
    public static double shown() {
        return shown;
    }

    public static void free() {
        eye = null;
        theirs = 0;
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
