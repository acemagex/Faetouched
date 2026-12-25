package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.data.Defs;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What the pipeline makes of a staff's face (or a free cast's spell) [contract 2.8]: the tags and damage types after the
 * pair's stage, every stat resolved, the cast tree with the pair's settings and children merged in, and the pair's
 * triggers bound to the spell.
 */
public record ResolvedSpell(ResourceLocation spell, int slot, List<ResourceLocation> tags, List<ResourceLocation> damageTypes,
        Map<ResourceLocation, BigDecimal> stats, Model.PieceCall cast, List<Model.Trigger> pairTriggers, Design design,
        ResourceLocation recharge, Defs.Channel channel) {

    /** Whether the face's glyph has a design with this spell [contract 2.6]; with none the glyph sleeps. */
    public enum Design { NO_GLYPH, DESIGNED, NOTHING_DESIGNED }

    public ResolvedSpell {
        tags = List.copyOf(tags);
        damageTypes = List.copyOf(damageTypes);
        stats = Map.copyOf(stats);
        pairTriggers = List.copyOf(pairTriggers);
    }

    /** How it is held, if it is: a spell with a {@code cast_time}, whoever gave it one. */
    public Optional<Defs.Channel> held() {
        return stats.containsKey(StatDef.CAST_TIME) ? Optional.of(channel) : Optional.empty();
    }

    public Set<ResourceLocation> tagSet() {
        return Set.copyOf(tags);
    }

    public OptionalDouble stat(final ResourceLocation id) {
        final BigDecimal v = stats.get(id);
        return v == null ? OptionalDouble.empty() : OptionalDouble.of(v.doubleValue());
    }

    /** A whole stat; one past what an int holds stops at its end, since neither a file nor a bonus has an upper limit. */
    public int whole(final ResourceLocation id, final int fallback) {
        final BigDecimal v = stats.get(id);
        return v == null ? fallback : (int) v.doubleValue();
    }

    public Optional<BigDecimal> exact(final ResourceLocation id) {
        return Optional.ofNullable(stats.get(id));
    }
}
