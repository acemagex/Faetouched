package dev.acemagex.heddle.rule;

import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.QuantityType;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * One source of rule types. The lookup consults the Java source first, then the others in the order they were
 * added. Internal for now: segment 2b's script binding is a second source, replaced whole when scripts reload.
 *
 * @param name for logs and {@code /heddle types} ("java", "kubejs")
 */
public record TypeSource(String name, Map<ResourceLocation, ConditionType> conditions, Map<ResourceLocation, QuantityType> quantities,
        Map<ResourceLocation, OutcomeType> outcomes) {

    public TypeSource {
        conditions = Map.copyOf(conditions);
        quantities = Map.copyOf(quantities);
        outcomes = Map.copyOf(outcomes);
    }

    public static TypeSource empty(final String name) {
        return new TypeSource(name, Map.of(), Map.of(), Map.of());
    }

    Map<ResourceLocation, ?> of(final RuleKind kind) {
        return switch (kind) {
            case CONDITION -> conditions;
            case QUANTITY -> quantities;
            case OUTCOME -> outcomes;
        };
    }
}
