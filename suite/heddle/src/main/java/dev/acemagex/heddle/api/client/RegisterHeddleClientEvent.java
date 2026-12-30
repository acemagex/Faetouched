package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Where a mod registers what it gives Heddle's client side. A mod-bus event, posted once on a physical client only,
 * during client setup, to each mod in turn with its container active. An ID is in the registering mod's namespace; a
 * second registration under one ID throws.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/client-cues-and-hud.md). */
public class RegisterHeddleClientEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    /** Made by Heddle; the registrar is Heddle's own. */
    public RegisterHeddleClientEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    /** A note sent with every unused right-click this client reports. */
    public void unusedUse(final ResourceLocation id, final UnusedUseClientHandler handler) {
        registrar.unusedUse(id, handler);
    }

    /** A timed input's client half, under the same ID as its server half ({@code RegisterHeddleEvent.timedInput}). */
    public void timedInput(final ResourceLocation id, final TimedInputClientHandler handler) {
        registrar.timedInput(id, handler);
    }

    /** A piece on the HUD, laid out in Heddle's row near the crosshair in registration order. */
    public void hudPiece(final ResourceLocation id, final HudPiece piece) {
        registrar.hudPiece(id, piece);
    }

    /**
     * A scene ID (since 0.10.0): the ID a mod puts its scenes under ({@code HeddleClientApi.scenes().put}) and its picks
     * are sent under (to the server's pick handler of the same ID), with what hears its pick volumes on this client.
     */
    public void scene(final ResourceLocation id, final SceneListener listener) {
        registrar.scene(id, listener);
    }

    /** What the event hands registrations to. Implemented by Heddle only. */
    public interface Registrar {
        /** Since 0.10.0. */
        void scene(ResourceLocation id, SceneListener listener);

        void unusedUse(ResourceLocation id, UnusedUseClientHandler handler);

        void timedInput(ResourceLocation id, TimedInputClientHandler handler);

        void hudPiece(ResourceLocation id, HudPiece piece);
    }
}
