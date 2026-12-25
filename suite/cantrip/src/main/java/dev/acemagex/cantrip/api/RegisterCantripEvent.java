package dev.acemagex.cantrip.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Posted once on the mod bus during common setup, before any data loads; registrations are fixed after it. A Java mod
 * adds effect pieces and species behaviours here. In 0.1.x a piece from another namespace must be an {@link PieceKind#EFFECT}: deliveries reach
 * the world through Cantrip's engine, which is not public.
 */
public final class RegisterCantripEvent extends Event implements IModBusEvent {

    /** Cantrip's side of the event. Implemented by Cantrip only. */
    public interface Registrar {
        void piece(ResourceLocation id, EffectPiece<?> piece);

        void behaviour(ResourceLocation id, SpeciesBehaviour<?> behaviour);
    }

    private final Registrar registrar;

    public RegisterCantripEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    /** Registers a piece; a second under one ID throws, as does a delivery from a namespace other than cantrip. */
    public void piece(final ResourceLocation id, final EffectPiece<?> piece) {
        registrar.piece(id, piece);
    }

    /** Registers a way a Species may answer spells and blows; a second under one ID throws. */
    public void behaviour(final ResourceLocation id, final SpeciesBehaviour<?> behaviour) {
        registrar.behaviour(id, behaviour);
    }
}
