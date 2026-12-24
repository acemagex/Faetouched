package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * One way to mend a part, from {@code data/<namespace>/haftandhelm/mend/<path>.json}.
 *
 * @param parts the part files it mends
 * @param with what is used on the tool; empty: bare hands, which only a mend in the hand can be
 * @param to the state it brings the part back to the beginning of
 * @param atLeast the state the part must be in or past; empty: anything worse than {@code to}
 * @param takes how long: ticks held in the hand, strokes at a bench
 * @param uses how many of {@code with} it uses up
 * @param dulls how much durability it takes from {@code with}
 * @param grinds the share of the part's metal it costs for good, 0 to 1
 * @param mark what stays to be seen on the part
 * @param sound at each stroke
 */
public record Mend(ResourceLocation id, String name, Where where, Set<ResourceLocation> parts, Optional<ItemMatch> with, String to, Optional<String> atLeast,
        int takes, int uses, int dulls, double grinds, Optional<Mark> mark, Optional<ResourceLocation> sound, JsonObject source) {

    /** Where it is done. */
    public enum Where {
        /** The tool in the main hand, what mends it in the other, use held. */
        HAND,
        /** The tool lying on a mending bench, and a use of the bench for each stroke. */
        BENCH;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A trace of a repair: its name in stacks and models, and its words. */
    public record Mark(String id, String name) { }

    public Mend {
        parts = Set.copyOf(parts);
    }
}
