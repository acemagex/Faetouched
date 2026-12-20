package dev.acemagex.heddle.medium;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.Medium;
import dev.acemagex.heddle.api.MediumEngine;
import dev.acemagex.heddle.api.MediumReading;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The medium interface behind {@link Medium}: one engine slot for Java (fixed after registration), one for scripts
 * (replaced whole at each load of the scripts), and the guards every engine call goes through.
 *
 * <p><b>Threads.</b> Calls run on the server thread only (checked). The script slot may be written from another thread
 * (KubeJS's first load of the integrated server's scripts runs on the client's thread): it is one volatile reference to
 * an immutable {@link Slot}, written under this object's lock, so a reader sees either the old slot or the new one
 * whole, never a mix.
 */
public final class MediumService implements Medium {

    private static final Logger LOG = LogUtils.getLogger();

    /** One engine with its ID, its kind ("java" or "script"), and the faults already logged for it. */
    public record Slot(ResourceLocation id, MediumEngine engine, String kind, Set<String> faults) {
    }

    private final Predicate<ServerLevel> onServerThread;
    private final ToIntFunction<FluidStack> amountOf;
    private final UnaryOperator<FluidStack> copyOf;
    @Nullable private volatile Slot java;
    @Nullable private volatile Slot script;
    private boolean javaFixed;

    /** The game's service: the server's own thread check, the stack's own amount and copy. */
    public MediumService() {
        this(l -> l.getServer().isSameThread(), FluidStack::getAmount, FluidStack::copy);
    }

    /** For tests, which run with no game: stacks and levels may be stand-ins. */
    public MediumService(final Predicate<ServerLevel> onServerThread, final ToIntFunction<FluidStack> amountOf, final UnaryOperator<FluidStack> copyOf) {
        this.onServerThread = onServerThread;
        this.amountOf = amountOf;
        this.copyOf = copyOf;
    }

    public ToIntFunction<FluidStack> amountOf() {
        return amountOf;
    }

    // ---------- the slots ----------

    /**
     * The Java engine. Throws if one is already registered (one engine answers at a time), and after {@link #fix()}
     * (a Java engine is registered in RegisterHeddleEvent only).
     */
    public synchronized void registerJava(final ResourceLocation id, final MediumEngine engine) {
        if (javaFixed) throw new IllegalStateException("Heddle: medium engine " + id + " registered after RegisterHeddleEvent: the Java engine is fixed after it");
        final Slot j = java;
        if (j != null) throw new IllegalStateException("Heddle: medium engine " + id + " refused: " + j.id() + " is already registered, and one engine answers at a time");
        java = new Slot(id, engine, "java", ConcurrentHashMap.newKeySet());
        if (script != null) {
            LOG.warn("Heddle: Java medium engine {} replaces script engine {}", id, script.id());
            script = null;
        }
    }

    /** Fixes the Java slot (after RegisterHeddleEvent): a later {@link #registerJava} throws. */
    public synchronized void fix() {
        javaFixed = true;
    }

    /** Puts in the script engine, replacing the one before whole. Refused, with a log line, while a Java engine answers. */
    public synchronized boolean putScript(final ResourceLocation id, final MediumEngine engine) {
        final Slot j = java;
        if (j != null) {
            LOG.warn("Heddle: script medium engine {} refused: the Java engine {} answers, and one engine answers at a time", id, j.id());
            script = null;
            return false;
        }
        script = new Slot(id, engine, "script", ConcurrentHashMap.newKeySet());
        return true;
    }

    /** Empties the script slot (a load of the scripts with no engine, or the server stopping). */
    public synchronized void clearScript() {
        script = null;
    }

    /** The slot that answers now, or null. */
    @Nullable
    public Slot active() {
        final Slot j = java;
        return j != null ? j : script;
    }

    @Override
    public Optional<ResourceLocation> engine() {
        final Slot s = active();
        return s == null ? Optional.empty() : Optional.of(s.id());
    }

    // ---------- the service ----------

    @Override
    public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final IFluidHandler.FluidAction action) {
        checkThread(level, "emit");
        final int amount = amountOf.applyAsInt(stack);
        if (amount <= 0) return Emission.NONE;
        final Slot s = active();
        if (s == null) return Emission.ventedAll(amount);
        try {
            final Emission e = s.engine().emit(level, cell, copyOf.apply(stack), action);
            if (e == null) return fault(s, "emit", "replied null", Emission.NONE);
            if (e.accepted() > amount) return fault(s, "emit", "accepted " + e.accepted() + " of an offer of " + amount, Emission.NONE);
            return e;
        } catch (final VirtualMachineError e) {
            throw e;
        } catch (final Throwable t) {
            return fault(s, "emit", "threw " + t, Emission.NONE);
        }
    }

    @Override
    public MediumReading read(final ServerLevel level, final BlockPos cell) {
        checkThread(level, "read");
        final Slot s = active();
        if (s == null) return MediumReading.EMPTY;
        try {
            final MediumReading r = s.engine().read(level, cell);
            return r == null ? fault(s, "read", "replied null", MediumReading.EMPTY) : r;
        } catch (final VirtualMachineError e) {
            throw e;
        } catch (final Throwable t) {
            return fault(s, "read", "threw " + t, MediumReading.EMPTY);
        }
    }

    @Override
    public boolean simulating(final ServerLevel level, final BlockPos cell) {
        checkThread(level, "simulating");
        final Slot s = active();
        if (s == null) return false;
        try {
            return s.engine().simulating(level, cell);
        } catch (final VirtualMachineError e) {
            throw e;
        } catch (final Throwable t) {
            return fault(s, "simulating", "threw " + t, false);
        }
    }

    private void checkThread(final ServerLevel level, final String method) {
        if (!onServerThread.test(level)) {
            throw new IllegalStateException("Heddle: the medium's " + method + " is called on the server thread only, not on " + Thread.currentThread().getName());
        }
    }

    /** Logs an engine's fault once per engine and method (for a script engine: per load of the scripts) and gives the stand-in. */
    private static <T> T fault(final Slot s, final String method, final String what, final T standIn) {
        if (s.faults().add(method)) {
            LOG.error("Heddle: {} medium engine {} failed in {}: {}; the caller gets {} (logged once per engine and method{})", s.kind(), s.id(), method, what, standIn,
                    "script".equals(s.kind()) ? " until the scripts reload" : "");
        }
        return standIn;
    }
}
