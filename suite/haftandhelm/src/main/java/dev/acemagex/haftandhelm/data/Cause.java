package dev.acemagex.haftandhelm.data;

import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * Something that wears a tool or a garment, from {@code data/<namespace>/haftandhelm/cause/<path>.json}. Every cause that fits an event
 * counts, and what they add to a part sums. Read on the server only.
 *
 * @param tools the tool files it is about; empty: every tool
 * @param by the kinds of damage it is about, for a blow; none: every blow that armour has a say in
 * @param when a further condition, or none
 * @param wear how much each place on the tool wears; a place the tool lacks is passed over
 */
public record Cause(ResourceLocation id, On on, Set<ResourceLocation> tools, Optional<DamageMatch> by, Optional<Condition> when, Map<String, Quantity> wear) {

    /** What happened to the tool. */
    public enum On {
        /** It broke a block that does not break at a touch. */
        BREAK_BLOCK,
        /** It hit a living thing. */
        HIT,
        /** It changed a block it was used on (a log stripped). */
        USE_ON_BLOCK,
        /** Its wearer took a blow that armour has a say in: the wear is for each point of it, before armour. */
        STRUCK,
        /** A player wore it for a second. */
        WORN,
        /** Anything else that took durability: the wear is for each point taken. */
        DAMAGE;

        /** Whether it is a use, at which a part rattles and may slip. */
        public boolean isUse() {
            return this != WORN && this != DAMAGE;
        }

        /** Whether only a garment has it happen. */
        public boolean isWorn() {
            return this == STRUCK || this == WORN;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public Cause {
        tools = Set.copyOf(tools);
        wear = Collections.unmodifiableMap(new LinkedHashMap<>(wear));
    }

    public boolean about(final Tool tool) {
        return tools.isEmpty() || tools.contains(tool.id());
    }

    /** How much these causes together wear each part of the tool, that many times over. */
    public static Map<String, Double> amounts(final List<Cause> causes, final Tool tool, final double times, final RuleContext ctx) {
        final Map<String, Double> sum = new HashMap<>();
        for (final Cause cause : causes) {
            if (!cause.about(tool) || cause.when().isPresent() && !cause.when().get().test(ctx).passed()) continue;
            for (final Map.Entry<String, Quantity> e : cause.wear().entrySet()) sum.merge(e.getKey(), times * e.getValue().value(ctx), Double::sum);
        }
        return sum;
    }

    /**
     * The same amounts on parts that last so many times as long as plain ones: as much less wear.
     *
     * @param lasts by place; a place that is not in it is plain. What mends, an amount below 0, mends as it would
     */
    public static Map<String, Double> lasting(final Map<String, Double> amounts, final Map<String, Double> lasts) {
        if (lasts.isEmpty()) return amounts;
        final Map<String, Double> out = new HashMap<>(amounts);
        out.replaceAll((place, amount) -> amount > 0 ? amount / lasts.getOrDefault(place, 1.0) : amount);
        return out;
    }
}
