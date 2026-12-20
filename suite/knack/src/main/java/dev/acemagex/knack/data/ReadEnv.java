package dev.acemagex.knack.data;

import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.KnackBehaviour;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;

/**
 * What the readers need from the game, passed in so plain tests need none of it: the side reading (a client reads the
 * definitions the server sent, without cost amounts and {@code on_activate}), Heddle's rule reader for this load, the
 * behaviours and the specs stored when they were registered, whether a sound event exists and whether a rule type (of
 * any kind) is registered.
 */
public record ReadEnv(LogicalSide side, RuleReader rules, Function<ResourceLocation, Optional<KnackBehaviour<?>>> behaviours,
                      Function<ResourceLocation, Optional<BehaviourSpec>> specs, Collection<ResourceLocation> behaviourIds, Predicate<ResourceLocation> soundExists,
                      Predicate<ResourceLocation> ruleTypeKnown) {

    public ReadEnv {
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(behaviours, "behaviours");
        Objects.requireNonNull(specs, "specs");
        Objects.requireNonNull(behaviourIds, "behaviourIds");
        Objects.requireNonNull(soundExists, "soundExists");
        Objects.requireNonNull(ruleTypeKnown, "ruleTypeKnown");
    }

    public boolean client() {
        return side == LogicalSide.CLIENT;
    }
}
