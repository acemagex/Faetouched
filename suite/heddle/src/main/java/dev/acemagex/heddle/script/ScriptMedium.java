package dev.acemagex.heddle.script;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.MediumEngine;
import dev.acemagex.heddle.api.MediumReading;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * One load of the scripts' medium engine: what {@code HeddleEvents.medium} collects. At most one engine per load; a
 * second is refused. The engine turns each script answer into Heddle's types and throws on a wrong one, which the
 * medium service catches, logs once and answers with its stand-in.
 */
public final class ScriptMedium {

    private static final Logger LOG = LogUtils.getLogger();

    private final Predicate<String> reservedNamespace;
    @Nullable private Builder builder;

    public ScriptMedium(final Predicate<String> reservedNamespace) {
        this.reservedNamespace = reservedNamespace;
    }

    /** Starts the engine of this load. A second call, or a refused ID, returns a builder that is never installed. */
    public Builder engine(final Object id) {
        final ResourceLocation rl = ScriptIds.parse("script medium engine", id, reservedNamespace);
        if (rl == null) return new Builder(null);
        if (builder != null) {
            LOG.warn("Heddle: script medium engine {} refused: the scripts already gave {}, and one engine answers at a time", rl, builder.id);
            return new Builder(null);
        }
        builder = new Builder(rl);
        return builder;
    }

    /** The engine this load gave, or null. */
    @Nullable
    public Builder given() {
        return builder;
    }

    /** A script engine's three functions, each optional. */
    public static final class Builder {
        @Nullable final ResourceLocation id;
        @Nullable private ScriptFunctions.Emit emit;
        @Nullable private ScriptFunctions.Read read;
        @Nullable private ScriptFunctions.Simulating simulating;

        Builder(@Nullable final ResourceLocation id) {
            this.id = id;
        }

        public Builder emit(final ScriptFunctions.Emit fn) {
            emit = fn;
            return this;
        }

        public Builder read(final ScriptFunctions.Read fn) {
            read = fn;
            return this;
        }

        public Builder simulating(final ScriptFunctions.Simulating fn) {
            simulating = fn;
            return this;
        }

        @Nullable
        public ResourceLocation id() {
            return id;
        }

        /** The engine, reading a stack's amount with {@code amountOf}. */
        public MediumEngine engine(final ToIntFunction<FluidStack> amountOf) {
            final ScriptFunctions.Emit e = emit;
            final ScriptFunctions.Read r = read;
            final ScriptFunctions.Simulating s = simulating;
            return new MediumEngine() {
                @Override
                public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final IFluidHandler.FluidAction action) {
                    if (e == null) return Emission.NONE;
                    final int amount = amountOf.applyAsInt(stack);
                    final Object got = e.emit(level, cell, stack, action.simulate());
                    if (got instanceof Number n) {
                        final double d = n.doubleValue();
                        if (d >= 0 && d <= amount && d == Math.rint(d)) return Emission.stored((int) d);
                    }
                    throw new IllegalArgumentException("emit returned " + ScriptTypes.describe(got) + ": return a whole number from 0 to the amount offered (" + amount + ")");
                }

                @Override
                public MediumReading read(final ServerLevel level, final BlockPos cell) {
                    if (r == null) return MediumReading.EMPTY;
                    return reading(r.read(level, cell), amountOf);
                }

                @Override
                public boolean simulating(final ServerLevel level, final BlockPos cell) {
                    if (s == null) return false;
                    final Object got = s.simulating(level, cell);
                    if (got instanceof Boolean b) return b;
                    throw new IllegalArgumentException("simulating returned " + ScriptTypes.describe(got) + ": return true or false");
                }
            };
        }
    }

    /** A script's read answer as a reading: nothing, a stack, or a list of stacks; never stored. */
    static MediumReading reading(@Nullable final Object got, final ToIntFunction<FluidStack> amountOf) {
        if (got == null || "Undefined".equals(got.getClass().getSimpleName())) return MediumReading.EMPTY;
        final List<FluidStack> out = new ArrayList<>();
        if (got instanceof FluidStack f) {
            if (amountOf.applyAsInt(f) > 0) out.add(f);
        } else if (got instanceof Iterable<?> list) {
            for (final Object o : list) {
                if (!(o instanceof FluidStack f)) throw new IllegalArgumentException("read returned a list holding " + ScriptTypes.describe(o) + ": return fluid stacks");
                if (amountOf.applyAsInt(f) > 0) out.add(f);
            }
        } else {
            throw new IllegalArgumentException("read returned " + ScriptTypes.describe(got) + ": return a fluid stack, a list of them, or null");
        }
        return out.isEmpty() ? MediumReading.EMPTY : new MediumReading(out, false);
    }
}
