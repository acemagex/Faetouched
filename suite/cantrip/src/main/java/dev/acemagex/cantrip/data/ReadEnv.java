package dev.acemagex.cantrip.data;

import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import dev.acemagex.heddle.api.RuleReader;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * What the reader needs from the game, passed in so plain tests need none of it (sketch 7): Heddle's rule reader, the
 * registered pieces and behaviours, whether an item, a block, an entity type and a mob effect exist (never looked up in {@code BuiltInRegistries}
 * by the reader), and the generation the resulting definitions carry (the pipeline's cache keys on it).
 */
public record ReadEnv(RuleReader rules, Map<ResourceLocation, EffectPiece<?>> pieces, Map<ResourceLocation, SpeciesBehaviour<?>> behaviours, Predicate<ResourceLocation> itemExists,
        Predicate<ResourceLocation> blockExists, Predicate<ResourceLocation> entityExists, Predicate<ResourceLocation> mobEffectExists,
        Predicate<ResourceLocation> damageTypeExists, long generation) {

    public ReadEnv {
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(pieces, "pieces");
        Objects.requireNonNull(itemExists, "itemExists");
        Objects.requireNonNull(blockExists, "blockExists");
        Objects.requireNonNull(entityExists, "entityExists");
        Objects.requireNonNull(mobEffectExists, "mobEffectExists");
        Objects.requireNonNull(damageTypeExists, "damageTypeExists");
        pieces = Map.copyOf(pieces);
        behaviours = Map.copyOf(behaviours);
    }
}
