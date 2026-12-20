package dev.acemagex.stint.run;

import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.api.RegisterStintEvent;
import dev.acemagex.stint.api.StepType;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * The step types and live mechanics registered in {@link RegisterStintEvent}; fixed after it. An ID must be in the
 * namespace of the mod registering it (the event is posted per mod container, as Knack's is), so no other mod can
 * register under {@code stint:} or under a third mod's namespace.
 */
public final class Registry implements RegisterStintEvent.Registrar {

    private final Map<ResourceLocation, StepType<?, ?, ?>> types = new TreeMap<>();
    private final Map<ResourceLocation, LiveMechanic<?, ?, ?, ?>> mechanics = new TreeMap<>();
    private final Supplier<String> activeNamespace;
    private volatile boolean fixed;

    /** {@code activeNamespace}: the namespace of the mod whose listener runs now (null in tests: no check). */
    public Registry(final Supplier<String> activeNamespace) {
        this.activeNamespace = activeNamespace;
    }

    private void check(final ResourceLocation id, final String what) {
        if (fixed) throw new IllegalStateException("Stint's " + what + "s are fixed after RegisterStintEvent: " + id);
        final String ns = activeNamespace.get();
        if (ns != null && !ns.equals(id.getNamespace())) throw new IllegalStateException("the mod " + ns + " registered the " + what + " " + id + " outside its own namespace");
    }

    @Override
    public synchronized void stepType(final ResourceLocation id, final StepType<?, ?, ?> type) {
        check(id, "step type");
        if (types.putIfAbsent(id, type) != null) throw new IllegalStateException("a second step type under " + id);
    }

    @Override
    public synchronized void liveMechanic(final ResourceLocation id, final LiveMechanic<?, ?, ?, ?> mechanic) {
        check(id, "live mechanic");
        if (mechanics.putIfAbsent(id, mechanic) != null) throw new IllegalStateException("a second live mechanic under " + id);
    }

    /** 0.7.0: a path source for stint:trace. */
    @Override
    public synchronized void tracePath(final ResourceLocation id, final dev.acemagex.stint.api.TracePathSource source) {
        check(id, "trace path source");
        if (paths.putIfAbsent(id, source) != null) throw new IllegalStateException("a second trace path source under " + id);
    }

    public Optional<dev.acemagex.stint.api.TracePathSource> path(final ResourceLocation id) {
        return Optional.ofNullable(paths.get(id));
    }

    private final Map<ResourceLocation, dev.acemagex.stint.api.TracePathSource> paths = new TreeMap<>();

    public void fix() {
        fixed = true;
    }

    public Optional<StepType<?, ?, ?>> type(final ResourceLocation id) {
        return Optional.ofNullable(types.get(id));
    }

    public Optional<LiveMechanic<?, ?, ?, ?>> mechanic(final ResourceLocation id) {
        return Optional.ofNullable(mechanics.get(id));
    }

    public Map<ResourceLocation, StepType<?, ?, ?>> types() {
        return Map.copyOf(types);
    }
}
