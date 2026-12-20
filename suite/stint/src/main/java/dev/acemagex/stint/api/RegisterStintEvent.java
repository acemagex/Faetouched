package dev.acemagex.stint.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Registers step types and live mechanics, on the mod bus, once at common setup; the registries are fixed after it. A
 * sequence file names a type by its ID, so Stint never names the class: an unknown ID refuses the sequence at load.
 */
public final class RegisterStintEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    public RegisterStintEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    /** A second type under one ID throws. */
    public <S, T, A> void stepType(final ResourceLocation id, final StepType<S, T, A> type) {
        registrar.stepType(Objects.requireNonNull(id, "id"), Objects.requireNonNull(type, "type"));
    }

    /** A second mechanic under one ID throws. */
    public <M, C, A, L> void liveMechanic(final ResourceLocation id, final LiveMechanic<M, C, A, L> mechanic) {
        registrar.liveMechanic(Objects.requireNonNull(id, "id"), Objects.requireNonNull(mechanic, "mechanic"));
    }

    /** A path source for {@code stint:trace} (since 0.7.0). A second source under one ID throws. */
    public void tracePath(final ResourceLocation id, final TracePathSource source) {
        registrar.tracePath(Objects.requireNonNull(id, "id"), Objects.requireNonNull(source, "source"));
    }

    /** Stint's side of the event. Only Stint implements it, so it may gain methods. */
    public interface Registrar {
        void stepType(ResourceLocation id, StepType<?, ?, ?> type);

        void liveMechanic(ResourceLocation id, LiveMechanic<?, ?, ?, ?> mechanic);

        /** Since 0.7.0. */
        void tracePath(ResourceLocation id, TracePathSource source);
    }
}
