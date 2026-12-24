package dev.acemagex.haftandhelm.data;

import dev.acemagex.heddle.api.RuleReader;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * What the readers ask of the game, handed in so plain tests need none of it.
 *
 * @param itemWears whether an item is of one of the mod's own item classes, so that it can wear at all
 * @param itemIsWorn whether it is of the class that is worn on a body
 */
public record ReadEnv(RuleReader rules, Predicate<ResourceLocation> itemExists, Predicate<ResourceLocation> itemWears, Predicate<ResourceLocation> itemIsWorn,
        Predicate<String> abilityExists, Predicate<ResourceLocation> attributeExists, Predicate<ResourceLocation> damageExists) { }
