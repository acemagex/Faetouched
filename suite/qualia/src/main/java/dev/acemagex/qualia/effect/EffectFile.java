package dev.acemagex.qualia.effect;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.qualia.carry.Through;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * One effect file ({@code data/<namespace>/qualia/effect/<path>.json}, suite/qualia/docs/effects-attributes.md): what one quale
 * does to the entities or the items that carry it. Read by {@link EffectReader}; immutable.
 *
 * @param id the file's ID (its namespace and path), which every modifier id it makes starts from
 * @param quale the quale every entry's {@code when} tests and the file's carrier is checked against
 * @param onItems true for an item file ({@code on.items}), false for an entity file ({@code on.entities})
 * @param types entity type or item IDs named
 * @param tags entity type or item tags named (without the {@code #})
 * @param slots an item file's slot group; empty for an entity file
 * @param source the file as written, sent to clients for an item file
 */
public record EffectFile(ResourceLocation id, ResourceLocation quale, boolean onItems, Set<ResourceLocation> types, Set<ResourceLocation> tags,
        Optional<EquipmentSlotGroup> slots, List<AttributeEntry> attributes, List<EffectEntry> effects, List<ParticleEntry> particles, JsonObject source) {

    public EffectFile {
        types = Set.copyOf(types);
        tags = Set.copyOf(tags);
        attributes = List.copyOf(attributes);
        effects = List.copyOf(effects);
        particles = List.copyOf(particles);
    }

    /** Whether any entry's amount is a formula, which a change of any quale on the carrier may move (E5). */
    public boolean hasNumber() {
        for (final AttributeEntry a : attributes) if (a.number().isPresent()) return true;
        for (final EffectEntry e : effects) if (e.amplifier().number().isPresent()) return true;
        return false;
    }

    /** A {@code when}: one of the quale's tests, as {@code qualia:quale_is} writes it, read once against its shape. */
    public record When(String test, JsonElement written, IntPredicate predicate) {
        public boolean test(final int stored) {
            return predicate.test(stored);
        }
    }

    /** An attribute entry: one modifier while it applies, its amount the reading through {@code through}, or a formula. */
    public record AttributeEntry(int index, ResourceLocation attribute, AttributeModifier.Operation operation, Optional<Through> through,
            Optional<Quantity> number, Optional<When> when) {
    }

    /** An effect's amplifier: a whole number, the reading through a curve, or a formula; rounded down and held at 0 to 255. */
    public record Amplifier(int fixed, Optional<Through> through, Optional<Quantity> number) {
        public static final Amplifier ZERO = new Amplifier(0, Optional.empty(), Optional.empty());
    }

    /** A mob effect entry: an infinite effect while it applies. {@code cures} are NeoForge cure names; none by default. */
    public record EffectEntry(int index, ResourceLocation effect, Amplifier amplifier, Optional<When> when, boolean particles, boolean icon, List<String> cures) {
        public EffectEntry {
            cures = List.copyOf(cures);
        }
    }

    /** A particle entry: a burst every {@code every} ticks while it applies, sent from the server. */
    public record ParticleEntry(int index, ParticleOptions particle, Optional<When> when, int every, int count, double spreadX, double spreadY,
            double spreadZ, double speed, boolean onGain) {
    }
}
