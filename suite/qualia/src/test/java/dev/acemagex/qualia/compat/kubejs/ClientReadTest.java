package dev.acemagex.qualia.compat.kubejs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.look.Recolouring;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * The read-only script object's reads (suite/qualia/docs/scripts.md), on stand-in carriers (a real stack needs a
 * bootstrapped game): reads and tests, the test cache's reuse and clearing, and the quiet answers.
 */
class ClientReadTest {

    static final Quale COAT = TestQualia.quale("m:coat", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"silver\",\"moonlit\"]},\"carriers\":[\"item\",\"entity\"]}");
    static final Quale PURITY = TestQualia.quale("m:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"default\":20}");

    /** A stand-in carrier: its kind and its values. */
    record Fake(Carrier kind, QualiaValues values) {
    }

    final AtomicReference<QualeSet> defs = new AtomicReference<>(new QualeSet(List.of(COAT, PURITY)));
    final QualiaReadScript reads = new QualiaReadScript(() -> Optional.of(new QualiaReadScript.Source(
            c -> c instanceof Fake f ? Optional.of(f.kind()) : Optional.empty(), c -> defs.get(), c -> ((Fake) c).values())));

    static final Fake SILVER_STACK = new Fake(Carrier.ITEM, QualiaValues.of(Map.of(COAT.id(), 1, PURITY.id(), 95)));
    static final Fake BARE_STACK = new Fake(Carrier.ITEM, null);
    static final Fake SILVER_MOB = new Fake(Carrier.ENTITY, QualiaValues.of(Map.of(COAT.id(), 1)));

    @Test
    void readsOnAStackAndAnEntity() {
        assertEquals(95.0, reads.read(SILVER_STACK, "m:purity"));
        assertEquals("95", reads.written(SILVER_STACK, "m:purity"));
        assertTrue(reads.isStored(SILVER_STACK, "m:purity"));
        assertTrue(reads.test(SILVER_STACK, "m:coat", "has", "silver"));
        assertFalse(reads.test(SILVER_STACK, "m:coat", "has", "moonlit"));
        assertTrue(reads.test(SILVER_STACK, "m:purity", "at_least", 90));
        assertTrue(reads.test(SILVER_MOB, "m:coat", "has", "silver"));
        // the default when none is stored
        assertEquals(20.0, reads.read(BARE_STACK, "m:purity"));
        assertFalse(reads.isStored(BARE_STACK, "m:purity"));
    }

    @Test
    void theTestCacheIsReusedAndClearedWhenDefinitionsChange() {
        reads.test(SILVER_STACK, "m:coat", "has", "silver");
        reads.test(SILVER_MOB, "m:coat", "has", "silver");
        assertEquals(1, reads.cached(), "one parse for the same quale, test and value");
        reads.test(SILVER_STACK, "m:coat", "has", "moonlit");
        assertEquals(2, reads.cached());
        defs.set(new QualeSet(List.of(COAT, PURITY)));
        reads.test(SILVER_STACK, "m:coat", "has", "silver");
        assertEquals(1, reads.cached(), "a new definitions object clears the cache");
        for (int i = 0; i < QualiaReadScript.CACHE + 5; i++) reads.test(SILVER_STACK, "m:purity", "at_least", i % 101 + (i / 101) * 0.5);
        assertTrue(reads.cached() <= QualiaReadScript.CACHE);
    }

    @Test
    void quietAnswersNeverThrow() {
        // an undeclared quale, a quale this carrier does not carry, a carrier it cannot read, a refused test
        assertEquals(0.0, reads.read(SILVER_STACK, "m:none"));
        assertEquals("", reads.written(SILVER_MOB, "m:purity"));
        assertFalse(reads.isStored("minecraft:stick", "m:coat"));
        assertFalse(reads.test(null, "m:coat", "has", "silver"));
        assertFalse(reads.test(SILVER_STACK, "m:coat", "has", "golden"));
        assertFalse(reads.test(SILVER_STACK, "not an id", "has", "silver"));
        // a value no JSON number can hold (BigDecimal.valueOf throws on NaN and infinity): quiet, not a throw
        assertFalse(reads.test(SILVER_STACK, "m:purity", "at_least", Double.NaN));
        assertFalse(reads.test(SILVER_STACK, "m:purity", "at_least", Double.POSITIVE_INFINITY));
        // a shape or a values source that throws answers quietly too
        final QualiaReadScript throwing = new QualiaReadScript(() -> Optional.of(new QualiaReadScript.Source(
                c -> Optional.of(Carrier.ITEM), c -> defs.get(), c -> { throw new IllegalStateException("broken source"); })));
        assertEquals(0.0, throwing.read(SILVER_STACK, "m:purity"));
        assertEquals("", throwing.written(SILVER_STACK, "m:purity"));
        assertFalse(throwing.isStored(SILVER_STACK, "m:purity"));
        assertFalse(throwing.test(SILVER_STACK, "m:purity", "at_least", 10));
        // before the definitions arrive
        defs.set(QualeSet.EMPTY);
        assertEquals(0.0, reads.read(SILVER_STACK, "m:purity"));
        assertFalse(reads.test(SILVER_STACK, "m:coat", "has", "silver"));
        // before Qualia exists
        final QualiaReadScript early = new QualiaReadScript(Optional::empty);
        assertEquals("", early.written(SILVER_STACK, "m:coat"));
    }

    /** A render function that asks with a computed value a shape refuses (12.5% and so on) logs one line, not one a frame. */
    @Test
    void refusedValuesOfOneTestLogOneLine() {
        for (int frame = 0; frame < 1000; frame++) assertFalse(reads.test(SILVER_STACK, "m:purity", "at_least", frame + 0.5));
        assertEquals(1, reads.logged(), "one line for the quale and its test");
        assertFalse(reads.test(SILVER_STACK, "m:purity", "at_most", 12.5));
        assertFalse(reads.test(SILVER_STACK, "m:coat", "has", "golden"));
        assertEquals(3, reads.logged(), "another test or another quale is another problem");
    }

    @Test
    void recolouredGoesThroughTheHolderAndNeverThrows() {
        final String flyer = "kubejs:textures/entity/smoke_flyer.png";
        // no client has set the holder: the texture comes back unchanged (a server)
        assertEquals(flyer, reads.recoloured(flyer, "colourise", "#3A7BD5"));
        final List<Object> asked = new java.util.ArrayList<>();
        Recolouring.set((t, m, a) -> {
            asked.add(t + " " + m.id + " " + a);
            return "qualia:recoloured/x";
        });
        try {
            assertEquals("qualia:recoloured/x", reads.recoloured(flyer, "colourise", "#3A7BD5"));
            assertEquals("qualia:recoloured/x", reads.recoloured(flyer, "hue_shift", -170));
            assertEquals("qualia:recoloured/x", reads.recoloured(flyer, "multiply", "#E040C0"), "multiply is a mode since 0.7.0");
            assertEquals(List.of(flyer + " colourise " + 0x3A7BD5, flyer + " hue_shift 190", flyer + " multiply " + 0xE040C0), asked);
            assertEquals("qualia:recoloured/x", reads.recoloured(flyer, "colorize", "#3A7BD5"), "the American spelling, since 0.9.2");
            assertEquals(flyer + " colourise " + 0x3A7BD5, asked.remove(3));
            // bad arguments answer the texture unchanged, and never reach the holder
            assertEquals(flyer, reads.recoloured(flyer, "colour", "#3A7BD5"));
            assertEquals(flyer, reads.recoloured(flyer, "multiply", 190));
            assertEquals(flyer, reads.recoloured(flyer, "colourise", "3A7BD5"));
            assertEquals(flyer, reads.recoloured(flyer, "colourise", null));
            assertEquals(flyer, reads.recoloured(flyer, "hue_shift", 12.5));
            assertEquals(flyer, reads.recoloured(flyer, "hue_shift", 400));
            assertEquals(flyer, reads.recoloured(flyer, "hue_shift", Double.NaN));
            assertEquals(flyer, reads.recoloured(flyer, "hue_shift", "90"));
            assertEquals(3, asked.size());
            // a holder that throws: quiet, the texture unchanged
            Recolouring.set((t, m, a) -> {
                throw new IllegalStateException("boom");
            });
            assertEquals(flyer, reads.recoloured(flyer, "colourise", "#3A7BD5"));
        } finally {
            Recolouring.set((t, m, a) -> t);
        }
    }
}
