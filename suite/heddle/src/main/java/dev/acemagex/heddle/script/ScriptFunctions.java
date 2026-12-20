package dev.acemagex.heddle.script;

import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The shapes of the functions a script hands Heddle. Each returns {@code Object} so that Heddle, not the script engine's
 * conversion, decides what a wrong answer is (a script's {@code a && b} is often not a boolean). Rhino turns a script
 * function into any of these. They name no script engine type, so plain Java tests use them too.
 */
public final class ScriptFunctions {

    private ScriptFunctions() {
    }

    /** A condition: true or false. */
    @FunctionalInterface
    public interface Condition {
        Object test(RuleContext ctx, Map<String, Object> settings);
    }

    /** A quantity: a finite number. */
    @FunctionalInterface
    public interface Quantity {
        Object value(RuleContext ctx, Map<String, Object> settings);
    }

    /** An outcome: changes the outputs in place; its return is ignored. */
    @FunctionalInterface
    public interface Outcome {
        Object apply(RuleContext ctx, Outputs outputs, Map<String, Object> settings);
    }

    /** A medium engine's emit: the amount accepted, a whole number from 0 to the stack's amount. */
    @FunctionalInterface
    public interface Emit {
        Object emit(ServerLevel level, BlockPos pos, FluidStack stack, boolean simulate);
    }

    /** A medium engine's read: a fluid stack, a list of them, or nothing. */
    @FunctionalInterface
    public interface Read {
        Object read(ServerLevel level, BlockPos pos);
    }

    /** A medium engine's "is anything simulating here?": true or false. */
    @FunctionalInterface
    public interface Simulating {
        Object simulating(ServerLevel level, BlockPos pos);
    }
}
