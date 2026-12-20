package dev.acemagex.stint.api.client;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/** Registers step types' client halves, on the mod bus of a physical client, once; fixed after it. */
public final class RegisterStintClientEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    public RegisterStintClientEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    public <A> void stepClient(final ResourceLocation stepType, final StepClient<A> client) {
        registrar.stepClient(Objects.requireNonNull(stepType, "stepType"), Objects.requireNonNull(client, "client"));
    }

    /** A live mechanic's client half, by the mechanic's ID (Stint 0.9.0). */
    public <L> void live(final ResourceLocation mechanic, final LiveClient<L> client) {
        registrar.live(Objects.requireNonNull(mechanic, "mechanic"), Objects.requireNonNull(client, "client"));
    }

    /** Stint's side of the event. Only Stint implements it. */
    public interface Registrar {
        void stepClient(ResourceLocation stepType, StepClient<?> client);

        void live(ResourceLocation mechanic, LiveClient<?> client);
    }
}
