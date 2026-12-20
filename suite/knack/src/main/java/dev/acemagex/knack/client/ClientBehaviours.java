package dev.acemagex.knack.client;

import dev.acemagex.knack.api.client.KnackClientBehaviour;
import dev.acemagex.knack.api.client.RegisterKnackClientEvent;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** The registered client halves of behaviours, fixed after RegisterKnackClientEvent. */
public final class ClientBehaviours implements RegisterKnackClientEvent.Registrar {

    private final Map<ResourceLocation, KnackClientBehaviour<?>> byId = new TreeMap<>();
    private volatile boolean frozen;

    @Override
    public synchronized void behaviour(final ResourceLocation id, final KnackClientBehaviour<?> behaviour) {
        if (frozen) throw new IllegalStateException("Knack: client behaviour " + id + " registered after RegisterKnackClientEvent");
        if (byId.containsKey(id)) throw new IllegalArgumentException("Knack: a second client behaviour under " + id);
        byId.put(id, behaviour);
    }

    public synchronized void freeze() {
        frozen = true;
    }

    public Optional<KnackClientBehaviour<?>> get(final ResourceLocation id) {
        return Optional.ofNullable(byId.get(id));
    }

    public int size() {
        return byId.size();
    }
}
