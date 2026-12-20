package dev.acemagex.cantrip.data;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What a creature is [contract 2.13]: one Kind or none, any number of Types, at most one Species. {@link
 * Definitions#nature} works it out from the files for an entity type.
 *
 * @param types in ID order, each once
 */
public record Nature(Optional<ResourceLocation> kind, List<ResourceLocation> types, Optional<ResourceLocation> species) {

    /** A player's, a player's summon's, and that of a creature no file names. */
    public static final Nature NONE = new Nature(Optional.empty(), List.of(), Optional.empty());

    public Nature {
        types = types.stream().distinct().sorted().toList();
    }

    /** A Species is the whole answer for its entity types: its Kind and its Types, whatever other files' lists say. */
    public static Nature of(final Defs.Species s) {
        return new Nature(Optional.of(s.kind()), s.types(), Optional.of(s.id()));
    }
}
