package dev.acemagex.heddle.api;

import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What is registered now, from every source of types. Read-only.
 *
 * <p>Implemented by Heddle only: a mod calls it and never implements it (it may gain methods in any release).
 */
public interface RuleTypes {

    Optional<ConditionType> condition(ResourceLocation id);

    Optional<QuantityType> quantity(ResourceLocation id);

    Optional<OutcomeType> outcome(ResourceLocation id);

    Set<ResourceLocation> conditionIds();

    Set<ResourceLocation> quantityIds();

    Set<ResourceLocation> outcomeIds();

    /** Goes up whenever a source of types changes. Bound rules resolve again when it moves. */
    int generation();
}
