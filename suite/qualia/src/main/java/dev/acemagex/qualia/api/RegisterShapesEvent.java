package dev.acemagex.qualia.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Where a mod registers a shape type. A mod-bus event, posted once on the main thread during common setup, to each mod
 * in turn with its container active.
 *
 * <pre>{@code
 * modBus.addListener(RegisterShapesEvent.class, e ->
 *         e.register(ResourceLocation.fromNamespaceAndPath("mymod", "origin"), OriginShape::parse));
 * }</pre>
 *
 * <p>An ID must be in the namespace of the mod registering it, and a second registration of an ID throws. After the
 * event the shape types are fixed. Register on both sides: clients read the synced definitions with the same types.
 */
public class RegisterShapesEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    /** Made by Qualia; the registrar is Qualia's own. */
    public RegisterShapesEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    public void register(final ResourceLocation id, final ShapeType type) {
        registrar.register(id, type);
    }

    /** What the event hands registrations to. Implemented by Qualia. */
    public interface Registrar {
        void register(ResourceLocation id, ShapeType type);
    }
}
