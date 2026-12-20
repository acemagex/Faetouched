package dev.acemagex.cantrip.engine;

import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.function.Supplier;

/**
 * A number in a bonus or a resistance: a constant, or a Heddle quantity evaluated where it is used [contract 2.3].
 * The raw value is returned, a non-finite one included: the caller counts it (sketch 6.1) and reads it as 0.
 */
public sealed interface Amount {

    Amount ZERO = new Const(0);

    double raw(RuleHost host, Supplier<RuleContext> ctx);

    boolean constant();

    record Const(double value) implements Amount {
        @Override
        public double raw(final RuleHost host, final Supplier<RuleContext> ctx) {
            return value;
        }

        @Override
        public boolean constant() {
            return true;
        }
    }

    record Rule(Quantity quantity) implements Amount {
        @Override
        public double raw(final RuleHost host, final Supplier<RuleContext> ctx) {
            return host.quantity(quantity, ctx.get());
        }

        @Override
        public boolean constant() {
            return false;
        }
    }

    static Amount of(final double v) {
        return v == 0 ? ZERO : new Const(v);
    }
}
