package dev.acemagex.heddle.compat.kubejs;

import dev.acemagex.heddle.script.ScriptFunctions;
import dev.acemagex.heddle.script.ScriptTypes;
import dev.latvian.mods.kubejs.event.KubeEvent;

/**
 * {@code HeddleEvents.registerTypes}: a script registers condition, quantity and outcome types in its own namespace
 * (documented in suite/heddle/docs/scripts-rules.md). A thin wrapper over the core's {@link ScriptTypes}.
 */
public final class RegisterTypesKubeEvent implements KubeEvent {

    private final ScriptTypes types;

    RegisterTypesKubeEvent(final ScriptTypes types) {
        this.types = types;
    }

    /** {@code event.condition('mypack:roofed', (ctx, settings) => true or false)} */
    public void condition(final Object id, final ScriptFunctions.Condition fn) {
        types.condition(id, fn);
    }

    /** {@code event.quantity('mypack:depth', (ctx, settings) => a number)} */
    public void quantity(final Object id, final ScriptFunctions.Quantity fn) {
        types.quantity(id, fn);
    }

    /** {@code event.outcome('mypack:double', (ctx, outputs, settings) => { ... })} */
    public void outcome(final Object id, final ScriptFunctions.Outcome fn) {
        types.outcome(id, fn);
    }
}
