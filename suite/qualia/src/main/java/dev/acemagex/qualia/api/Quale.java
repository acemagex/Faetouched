package dev.acemagex.qualia.api;

import com.google.gson.JsonObject;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.ApiStatus;

/**
 * One declared quale: a named property a thing can carry, as a pack's quale file declares it. Made by Qualia's loader
 * from the file (and, on a client, from the synced copy of it); immutable.
 *
 * <p><b>Made only by Qualia</b> (B-114). Its constructors are public because Qualia's internals need them; a mod
 * reads a quale through {@link QualiaApi#quale} and never constructs one: a quale made here skips every refusal the
 * loader makes (the gas rule, the fluid combine, the reserved names), and the constructors may change in any release.
 */
public final class Quale {

    private final ResourceLocation id;
    private final Shape shape;
    private final int defaultValue;
    private final Set<Carrier> carriers;
    private final Optional<Combining> combine;
    private final Component name;
    private final Optional<TextColor> colour;
    private final List<BandRange> bands;
    private final DeathRule onDeath;
    private final Optional<Component> description;
    private final JsonObject source;

    /**
     * Checks only what a definition can never break (bounds, non-null parts); the loader's refusals, with the file
     * named, come before this. The quale's {@link #onDeath()} is {@link DeathRule#CLEAR}.
     */
    @ApiStatus.Internal
    public Quale(final ResourceLocation id, final Shape shape, final int defaultValue, final Set<Carrier> carriers, final Optional<Combining> combine,
            final Component name, final Optional<TextColor> colour, final List<BandRange> bands, final JsonObject source) {
        this(id, shape, defaultValue, carriers, combine, name, colour, bands, DeathRule.CLEAR, source);
    }

    /**
     * As the constructor above, with what a player's death does to the value (since 0.4.0). A rule other than
     * {@link DeathRule#CLEAR} needs {@link Carrier#ENTITY} among the carriers.
     */
    @ApiStatus.Internal
    public Quale(final ResourceLocation id, final Shape shape, final int defaultValue, final Set<Carrier> carriers, final Optional<Combining> combine,
            final Component name, final Optional<TextColor> colour, final List<BandRange> bands, final DeathRule onDeath, final JsonObject source) {
        this(id, shape, defaultValue, carriers, combine, name, colour, bands, onDeath, Optional.empty(), source);
    }

    /** As the constructor above, with the quale's optional description, shown on a recipe viewer's info page (since 0.8.0). */
    @ApiStatus.Internal
    public Quale(final ResourceLocation id, final Shape shape, final int defaultValue, final Set<Carrier> carriers, final Optional<Combining> combine,
            final Component name, final Optional<TextColor> colour, final List<BandRange> bands, final DeathRule onDeath,
            final Optional<Component> description, final JsonObject source) {
        this.description = Objects.requireNonNull(description, "description");
        this.id = Objects.requireNonNull(id, "id");
        this.shape = Objects.requireNonNull(shape, "shape");
        if (defaultValue < shape.min() || defaultValue > shape.max()) throw new IllegalArgumentException(id + ": the default " + defaultValue + " is outside the shape's bounds");
        this.defaultValue = defaultValue;
        if (carriers.isEmpty()) throw new IllegalArgumentException(id + ": a quale sits on at least one kind of carrier");
        this.carriers = Set.copyOf(EnumSet.copyOf(carriers));
        this.combine = Objects.requireNonNull(combine, "combine");
        this.name = Objects.requireNonNull(name, "name");
        this.colour = Objects.requireNonNull(colour, "colour");
        this.bands = List.copyOf(bands);
        this.onDeath = Objects.requireNonNull(onDeath, "onDeath");
        if (!onDeath.equals(DeathRule.CLEAR) && !this.carriers.contains(Carrier.ENTITY)) {
            throw new IllegalArgumentException(id + ": a death rule needs the entity carrier");
        }
        this.source = Objects.requireNonNull(source, "source").deepCopy();
    }

    /** Its description ({@code description} in its file), for a recipe viewer's info page; empty when the file gives none. Since 0.8.0. */
    public Optional<Component> description() {
        return description;
    }

    /** What a player's death does to its value ({@code on_death}); {@link DeathRule#CLEAR} when the file gives none. Since 0.4.0. */
    public DeathRule onDeath() {
        return onDeath;
    }

    public ResourceLocation id() {
        return id;
    }

    public Shape shape() {
        return shape;
    }

    /** The stored value a carrier that stores none is taken to have. Never stored. */
    public int defaultValue() {
        return defaultValue;
    }

    /** The kinds of carrier it may sit on. */
    public Set<Carrier> carriers() {
        return carriers;
    }

    public boolean carries(final Carrier carrier) {
        return carriers.contains(carrier);
    }

    /** Its combine rule; required when it sits on fluids or gas. */
    public Optional<Combining> combine() {
        return combine;
    }

    /** Its name, as text to show. */
    public Component name() {
        return name;
    }

    /**
     * The colour its name is drawn in, when its file gives one; empty, and the name is drawn in the plain colour. Only
     * the name: a value is always coloured by its band (or plain), whatever this is.
     */
    public Optional<TextColor> colour() {
        return colour;
    }

    /** Its bands, in the order the file gave them; they never overlap. */
    public List<BandRange> bands() {
        return bands;
    }

    /** The band a stored value falls in, or empty (drawn plain). */
    public Optional<Band> band(final int stored) {
        for (final BandRange r : bands) {
            if (r.contains(stored)) return Optional.of(r.band());
        }
        return Optional.empty();
    }

    /** The quale file it was read from (a copy). */
    public JsonObject source() {
        return source.deepCopy();
    }

    @Override
    public String toString() {
        return "Quale[" + id + ", " + shape.type() + "]";
    }
}
