package dev.acemagex.knack.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Where a mod registers its behaviours: a mod-bus event, posted once on the main thread during common setup, to each
 * mod in turn with its container active (as Heddle posts {@code RegisterHeddleEvent}). Behaviours are fixed after it.
 *
 * <pre>{@code
 * modBus.addListener(RegisterKnackEvent.class, e ->
 *         e.behaviour(ResourceLocation.fromNamespaceAndPath("mymod", "pulse"), new PulseBehaviour()));
 * }</pre>
 *
 * <p>Since 0.1.0.
 */
public class RegisterKnackEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    /** Made by Knack; the registrar is Knack's own. */
    @ApiStatus.Internal
    public RegisterKnackEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    /** Registers a behaviour under an ID in the registering mod's namespace. A second one under one ID throws. */
    public <S> void behaviour(final ResourceLocation id, final KnackBehaviour<S> behaviour) {
        registrar.behaviour(Objects.requireNonNull(id, "id"), Objects.requireNonNull(behaviour, "behaviour"));
    }

    /** Knack's own: where the event's registrations go. */
    @ApiStatus.Internal
    public interface Registrar {
        void behaviour(ResourceLocation id, KnackBehaviour<?> behaviour);
    }
}
