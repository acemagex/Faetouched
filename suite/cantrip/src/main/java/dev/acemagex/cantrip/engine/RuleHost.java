package dev.acemagex.cantrip.engine;

import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * Heddle's rules, evaluated for the engine (sketch 5): the core over real contexts, the tests over Heddle's reader and an
 * allocated empty level (as Knack's tests do), or over stubs. The engine never builds a context itself.
 */
public interface RuleHost {

    double quantity(Quantity q, RuleContext ctx);

    boolean condition(Condition c, RuleContext ctx);

    void outcome(Outcome o, RuleContext ctx);

    /** The context with this combatant as its entity. */
    RuleContext of(Combatant c);

    /** The same with one named number beside it, for a display's outcome to read ({@code cantrip:break_step}). */
    RuleContext of(Combatant c, ResourceLocation number, double value);

    /** The context a trigger's {@code when} reads: the event's parties as named subjects (caster, target, staff, gem). */
    RuleContext event(Event e, UUID bearer);
}
