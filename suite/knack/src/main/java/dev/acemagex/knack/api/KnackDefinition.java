package dev.acemagex.knack.api;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Outcome;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

/**
 * One knack, read from a knack file ({@code data/<namespace>/knack/knack/<path>.json}). Immutable; replaced whole at
 * each reload. Two sets live in one game in single player, the server's and the client's: on a client a cost's amount
 * is a constant 0 and {@link #onActivate()} is empty. Made by Knack only. Since 0.1.0.
 */
public final class KnackDefinition<S> {

    private final ResourceLocation id;
    private final ResourceLocation behaviourId;
    private final KnackBehaviour<S> behaviour;
    private final S settings;
    private final Component name;
    private final List<CostSpec> costs;
    private final Map<String, KnackSound> sounds;
    private final Map<String, Integer> cues;
    private final Optional<Outcome> onActivate;
    private final JsonObject source;

    /** Knack's readers make these; a mod never does. */
    @ApiStatus.Internal
    public KnackDefinition(final ResourceLocation id, final ResourceLocation behaviourId, final KnackBehaviour<S> behaviour, final S settings,
            final Component name, final List<CostSpec> costs, final Map<String, KnackSound> sounds, final Map<String, Integer> cues,
            final Optional<Outcome> onActivate, final JsonObject source) {
        this.id = Objects.requireNonNull(id, "id");
        this.behaviourId = Objects.requireNonNull(behaviourId, "behaviourId");
        this.behaviour = Objects.requireNonNull(behaviour, "behaviour");
        this.settings = settings;
        this.name = Objects.requireNonNull(name, "name");
        this.costs = List.copyOf(costs);
        this.sounds = Map.copyOf(sounds);
        this.cues = Map.copyOf(cues);
        this.onActivate = Objects.requireNonNull(onActivate, "onActivate");
        this.source = source.deepCopy();
    }

    public ResourceLocation id() {
        return id;
    }

    public ResourceLocation behaviourId() {
        return behaviourId;
    }

    public KnackBehaviour<S> behaviour() {
        return behaviour;
    }

    public S settings() {
        return settings;
    }

    /** The file's {@code "name"}, else the key {@code knack.<namespace>.<path>}. */
    public Component name() {
        return name;
    }

    /** At most one per {@link CostWhen}; empty for no cost. */
    public List<CostSpec> costs() {
        return costs;
    }

    public Optional<CostSpec> cost(final CostWhen when) {
        for (final CostSpec c : costs) if (c.when() == when) return Optional.of(c);
        return Optional.empty();
    }

    public Map<String, KnackSound> sounds() {
        return sounds;
    }

    /** ARGB colours by key. */
    public Map<String, Integer> cues() {
        return cues;
    }

    /** Server only: empty on a client. */
    public Optional<Outcome> onActivate() {
        return onActivate;
    }

    /** A copy of the file: on the server as accepted, on a client as sent (without cost amounts and on_activate). */
    public JsonObject source() {
        return source.deepCopy();
    }

    @Override
    public String toString() {
        return "KnackDefinition[" + id + ", " + behaviourId + "]";
    }
}
