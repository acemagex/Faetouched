package dev.acemagex.knack.api.client;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;
import org.jetbrains.annotations.ApiStatus;

/** Posted on the mod bus on the physical client only, once, during client setup: where a behaviour's client half is
 *  registered, under the same ID as its server half. Since 0.1.0. */
public class RegisterKnackClientEvent extends Event implements IModBusEvent {

    private final Registrar registrar;

    @ApiStatus.Internal
    public RegisterKnackClientEvent(final Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar, "registrar");
    }

    /** Under the same ID as the behaviour's server half; S must be the same settings type. A second one throws. */
    public <S> void behaviour(final ResourceLocation id, final KnackClientBehaviour<S> behaviour) {
        registrar.behaviour(Objects.requireNonNull(id, "id"), Objects.requireNonNull(behaviour, "behaviour"));
    }

    @ApiStatus.Internal
    public interface Registrar {
        void behaviour(ResourceLocation id, KnackClientBehaviour<?> behaviour);
    }
}
