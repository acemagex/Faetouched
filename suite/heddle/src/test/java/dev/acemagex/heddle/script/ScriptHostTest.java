package dev.acemagex.heddle.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.medium.MediumService;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.TypeLookup;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Handing loads over to the core: replacing, clearing, and loads made on one thread while rules run on another. */
class ScriptHostTest {

    private TypeLookup lookup;
    private MediumService medium;
    private Reader reader;
    private final RuleContext ctx = TestContexts.empty();

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        medium = new MediumService(l -> true, s -> 300, s -> s);
        ScriptHost.init(lookup, medium, ns -> ns.equals("minecraft"));
        reader = new Reader(lookup, null);
    }

    private static ScriptTypes load(final double value) {
        final ScriptTypes t = ScriptHost.newTypes();
        t.quantity("pack:n", (c, s) -> value);
        return t;
    }

    @Test
    void aLoadReplacesTypesAndEngineAndClearTakesThemOut() {
        final Quantity q = reader.quantity(JsonParser.parseString("{\"type\":\"pack:n\"}")).getOrThrow();
        ScriptHost.install(load(1));
        final ScriptMedium m = ScriptHost.newMedium();
        m.engine("pack:gases").emit((l, p, s, sim) -> 125);
        ScriptHost.install(m);
        assertEquals(1.0, q.value(ctx));
        assertEquals(Optional.of(ResourceLocation.fromNamespaceAndPath("pack", "gases")), medium.engine());
        assertEquals(125, medium.emit(null, null, null, FluidAction.EXECUTE).accepted());

        ScriptHost.install(ScriptHost.newMedium());
        assertEquals(Optional.empty(), medium.engine(), "a load with no engine empties the slot");

        ScriptHost.install(m);
        ScriptHost.clear();
        assertEquals(0.0, q.value(ctx), "the server stopped: the types are gone");
        assertEquals(Emission.ventedAll(300), medium.emit(null, null, null, FluidAction.EXECUTE), "and so is the engine");
    }

    /**
     * The worry this answers: KubeJS may hand a load over from a thread that is not the server's while rules run on the
     * server thread. Loads alternate between two functions on one thread while another evaluates the same rule: it never
     * fails, always answers with one of the two loads, and after the last load answers with that load's value.
     */
    @Test
    void loadsOnOneThreadWhileAnotherEvaluates() throws InterruptedException {
        final Quantity q = reader.quantity(JsonParser.parseString("{\"type\":\"pack:n\"}")).getOrThrow();
        ScriptHost.install(load(1));
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final int[] wrong = new int[1];
        final Thread evaluator = new Thread(() -> {
            try {
                for (int i = 0; i < 200_000; i++) {
                    final double v = q.value(ctx);
                    if (v != 1.0 && v != 2.0) wrong[0]++;
                }
            } catch (final Throwable t) {
                failure.set(t);
            }
        });
        evaluator.start();
        for (int i = 0; i < 400; i++) ScriptHost.install(load(i % 2 == 0 ? 2 : 1));
        evaluator.join();
        assertEquals(null, failure.get());
        assertEquals(0, wrong[0], "every answer came from one load or the other");
        ScriptHost.install(load(2));
        assertEquals(2.0, q.value(ctx));
        assertTrue(lookup.generation() > 400);
    }
}
