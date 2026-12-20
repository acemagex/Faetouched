package dev.acemagex.qualia.recipe;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import org.slf4j.Logger;

/**
 * Tests a stack against an ingredient's requirements (0.8.0). Each requirement is resolved against the definitions of
 * the calling side when first tested, and the resolved test is kept until that side's definitions change (a new
 * {@link Quale} instance), as {@code qualia:quale_is} does: a quale file may load after the recipes. An undeclared
 * quale or a test the shape refuses makes the requirement fail, with one log line per load. Reads only the stack and
 * the definitions: no level, no player, no position, so the server and a client agree at any time.
 */
public final class DemandCheck {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private final List<Demand> demands;
    /** One holder per side (server 0, client 1) and requirement, read and replaced whole: in single-player the two sides hold different definitions. */
    private final Resolved[][] resolved;

    private record Resolved(Quale quale, DataResult<IntPredicate> test) {
    }

    public DemandCheck(final Demands demands) {
        this.demands = demands.list();
        this.resolved = new Resolved[2][this.demands.size()];
    }

    /** Whether a stack (an item or a fluid stack) passes every requirement, read through Qualia's services. */
    public boolean passes(final QualiaCore core, final Object stack) {
        final var set = core.threadSet();
        return passes(set::get, q -> core.read(stack, q), q -> core.isStored(stack, q), core.definitions().serverGeneration(), core.threadIsClient() ? 1 : 0,
                dev.acemagex.qualia.value.StackValues.carrierOf(stack).orElse(null));
    }

    /**
     * The same as a pure function, for the plain tests: {@code lookup} gives a quale by ID on the calling side,
     * {@code read} a quale's value on the stack (its default when none is stored), {@code stored} whether one is stored.
     */
    public boolean passes(final java.util.function.Function<net.minecraft.resources.ResourceLocation, Optional<Quale>> lookup,
            final ToIntFunction<Quale> read, final Predicate<Quale> stored, final int generation) {
        return passes(lookup, read, stored, generation, 0);
    }

    /** The same, with the side whose cache to use (server 0, client 1). */
    public boolean passes(final java.util.function.Function<net.minecraft.resources.ResourceLocation, Optional<Quale>> lookup,
            final ToIntFunction<Quale> read, final Predicate<Quale> stored, final int generation, final int side) {
        return passes(lookup, read, stored, generation, side, null);
    }

    /** The same, with the kind of stack the ingredient takes (null: not checked). */
    public boolean passes(final java.util.function.Function<net.minecraft.resources.ResourceLocation, Optional<Quale>> lookup,
            final ToIntFunction<Quale> read, final Predicate<Quale> stored, final int generation, final int side, final Carrier carrier) {
        for (int i = 0; i < demands.size(); i++) {
            final Demand d = demands.get(i);
            final Optional<Quale> q = lookup.apply(d.quale());
            if (q.isEmpty()) {
                once(generation, "Qualia: a recipe ingredient requires " + d.quale() + ", which is not declared; the requirement fails until it is");
                return false;
            }
            if (carrier != null && !q.get().carries(carrier)) {
                // read there it is always the default, so at_most or stored: false would pass every stack (B-114)
                once(generation, "Qualia: a recipe ingredient requires " + d.quale() + ", which does not sit on " + carrier.id() + "; the requirement fails");
                return false;
            }
            if (Demand.STORED.equals(d.test())) {
                if (stored.test(q.get()) != d.written().getAsBoolean()) return false;
                continue;
            }
            final DataResult<IntPredicate> t = test(side, i, q.get(), d);
            if (t.error().isPresent()) {
                once(generation, "Qualia: a recipe ingredient's requirement is wrong for " + d.quale() + " as declared now: " + t.error().get().message());
                return false;
            }
            if (!t.getOrThrow().test(read.applyAsInt(q.get()))) return false;
        }
        return true;
    }

    private DataResult<IntPredicate> test(final int side, final int i, final Quale q, final Demand d) {
        final Resolved r = resolved[side][i];
        if (r != null && r.quale() == q) return r.test();
        final Resolved made = new Resolved(q, q.shape().test(d.test(), d.written()).mapError(m -> d.test() + ": " + m));
        resolved[side][i] = made;
        return made.test();
    }

    private static void once(final int generation, final String text) {
        if (LOGGED.add(generation + "|" + text)) LOG.error(text);
    }
}
