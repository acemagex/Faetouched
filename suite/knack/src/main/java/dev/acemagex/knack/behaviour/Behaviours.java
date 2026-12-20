package dev.acemagex.knack.behaviour;

import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.KnackBehaviour;
import dev.acemagex.knack.api.RegisterKnackEvent;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * The registered behaviours: filled by {@link RegisterKnackEvent}, fixed after it. Each ID in the namespace of the mod
 * registering it (the active namespace, given by the caller so plain tests need no mod loader); a second one under one
 * ID throws.
 */
public final class Behaviours implements RegisterKnackEvent.Registrar {

    private final Map<ResourceLocation, KnackBehaviour<?>> byId = new TreeMap<>();
    /** Each behaviour's spec, read once at registration (it is fixed then; a behaviour may make a new one per call). */
    private final Map<ResourceLocation, BehaviourSpec> specs = new TreeMap<>();
    private final Supplier<String> activeNamespace;
    private volatile boolean frozen;

    /** @param activeNamespace the namespace of the mod registering now ({@code ModLoadingContext.get().getActiveNamespace()}) */
    public Behaviours(final Supplier<String> activeNamespace) {
        this.activeNamespace = Objects.requireNonNull(activeNamespace, "activeNamespace");
    }

    @Override
    public synchronized void behaviour(final ResourceLocation id, final KnackBehaviour<?> behaviour) {
        if (frozen) throw new IllegalStateException("Knack: behaviour " + id + " registered after RegisterKnackEvent: behaviours are fixed after it");
        final String active = activeNamespace.get();
        if (active != null && !active.equals(id.getNamespace())) {
            throw new IllegalArgumentException("Knack: behaviour " + id + " must be in the namespace of the mod registering it (" + active + ")");
        }
        if (byId.containsKey(id)) throw new IllegalArgumentException("Knack: a second behaviour under " + id);
        final BehaviourSpec spec = Objects.requireNonNull(behaviour.spec(), "Knack: behaviour " + id + " has no spec");
        byId.put(id, behaviour);
        specs.put(id, spec);
    }

    /** Fixes the set: later registrations throw. */
    public synchronized void freeze() {
        frozen = true;
    }

    public Optional<KnackBehaviour<?>> get(final ResourceLocation id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** The spec read when it was registered. */
    public Optional<BehaviourSpec> spec(final ResourceLocation id) {
        return Optional.ofNullable(specs.get(id));
    }

    /** In ID order. */
    public Set<ResourceLocation> ids() {
        return Collections.unmodifiableSet(byId.keySet());
    }
}
