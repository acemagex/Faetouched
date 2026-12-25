package dev.acemagex.qualia.carry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.Test;

/** 0.4.0's carry additions with no game: named inputs, a number entry, the pick aggregates and the slot selector. */
class CarryFormulaTest {

    static final QualeSet QUALIA = new QualeSet(List.of(
            TestQualia.quale("p:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\"}"),
            TestQualia.quale("p:grit", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":0,\"max\":10,\"decimals\":1},\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\"}"),
            TestQualia.quale("p:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\"]},\"carriers\":[\"item\"],\"combine\":\"union\"}")));

    /** A stand-in quantity: the number the test hands back from evaluate. */
    record Fixed(double v) implements Quantity {
        @Override
        public double value(final RuleContext ctx) {
            return v;
        }

        @Override
        public JsonElement source() {
            return new com.google.gson.JsonPrimitive(v);
        }
    }

    static final CarryReader READER = new CarryReader(QUALIA.lookup(), s -> true,
            json -> json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber() ? DataResult.success(new Fixed(json.getAsDouble())) : DataResult.error(() -> "not a quantity"));
    static final ResourceLocation ID = TestQualia.id("pack:alembic");

    static DataResult<CarryRule> read(final String json) {
        return READER.read(ID, CarryReader.fileOf(ID), JsonParser.parseString(json));
    }

    private static void refused(final String json, final String expect) {
        final DataResult<CarryRule> r = read(json);
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        assertTrue(r.error().get().message().contains(expect), "says why (" + expect + "): " + r.error().get().message());
    }

    private static String file(final String inputs, final String entries) {
        return "{\"format\":1,\"target\":\"pack:alembic_run\"" + (inputs == null ? "" : ",\"inputs\":" + inputs) + ",\"carry\":[" + entries + "]}";
    }

    // ---- reading

    @Test
    void readsInputsNumberPickAndSlot() {
        final CarryRule r = read(file("{\"gas_a\":{\"fluid\":\"pack:vapour\"},\"ore\":\"#c:raw_materials/iron\"}",
                "{\"quale\":\"p:grit\",\"number\":12.7,\"through\":{\"offset\":-1},\"to\":[{\"slot\":\"product\"}]},"
                        + "{\"quale\":\"p:marks\",\"from\":[{\"item\":\"*\"}],\"aggregate\":\"pick\",\"to\":[{\"item\":\"*\"}]},"
                        + "{\"quale\":\"p:purity\",\"from\":[{\"item\":\"*\"}],\"aggregate\":\"pick_each\",\"to\":[{\"item\":\"*\"}]}")).getOrThrow();
        assertEquals(List.of("gas_a", "ore"), List.copyOf(r.inputs().keySet()), "names in file order");
        assertEquals(Carrier.FLUID, r.inputs().get("gas_a").kind());
        assertTrue(r.entries().get(0).number().isPresent());
        assertEquals(Selector.Match.SLOT, r.entries().get(0).to().get(0).match());
        assertEquals(CarryRule.Pick.BY_AMOUNT, r.entries().get(1).pick(), "pick works on labels");
        assertEquals(CarryRule.Pick.EACH, r.entries().get(2).pick());
        assertTrue(read(file(null, "{\"quale\":\"p:purity\",\"from\":[{\"item\":\"*\"}],\"to\":[{\"item\":\"*\"}]}")).getOrThrow().inputs().isEmpty(),
                "a rule without inputs reads as in 0.3.0");
    }

    @Test
    void refusals() {
        refused(file("{\"Bad Name\":\"minecraft:raw_iron\"}", "{\"quale\":\"p:purity\",\"value\":5,\"to\":[{\"item\":\"*\"}]}"), "is not a name");
        refused(file("{\"a\":{\"slot\":\"x\"}}", "{\"quale\":\"p:purity\",\"value\":5,\"to\":[{\"item\":\"*\"}]}"), "names an output, not an input");
        refused(file("{}", "{\"quale\":\"p:purity\",\"value\":5,\"to\":[{\"item\":\"*\"}]}"), "at least one name");
        refused(file(null, "{\"quale\":\"p:purity\",\"number\":5,\"value\":5,\"to\":[{\"item\":\"*\"}]}"), "not several");
        refused(file(null, "{\"quale\":\"p:purity\",\"number\":5,\"from\":[{\"item\":\"*\"}],\"to\":[{\"item\":\"*\"}]}"), "not several");
        refused(file(null, "{\"quale\":\"p:purity\",\"number\":5,\"aggregate\":\"lowest\",\"to\":[{\"item\":\"*\"}]}"), "not with \"number\"");
        refused(file(null, "{\"quale\":\"p:marks\",\"number\":1,\"to\":[{\"item\":\"*\"}]}"), "no way back from a number");
        refused(file(null, "{\"quale\":\"p:purity\",\"number\":\"x\",\"to\":[{\"item\":\"*\"}]}"), "\"number\": not a quantity");
        refused(file(null, "{\"quale\":\"p:purity\",\"from\":[{\"item\":\"*\"}],\"aggregate\":{\"rule\":\"pick\",\"min_share\":10},\"to\":[{\"item\":\"*\"}]}"), "takes no \"min_share\"");
        refused(file(null, "{\"quale\":\"p:purity\",\"from\":[{\"slot\":\"x\"}],\"to\":[{\"item\":\"*\"}]}"), "goes in \"to\"");
    }

    // ---- running

    /** Units over CarryRunTest's stand-ins, with a fixed draw, the formula's answer, and slot names. */
    static final class Units implements CarryRule.Units<CarryRunTest.Fake> {
        double draw;
        double number;
        Map<String, CarryRunTest.Fake> named;
        final Map<CarryRunTest.Fake, String> slots = new java.util.IdentityHashMap<>();

        @Override
        public Carrier kind(final CarryRunTest.Fake s) {
            return CarryRunTest.UNITS.kind(s);
        }

        @Override
        public boolean isEmpty(final CarryRunTest.Fake s) {
            return CarryRunTest.UNITS.isEmpty(s);
        }

        @Override
        public boolean matches(final Selector sel, final CarryRunTest.Fake s) {
            return CarryRunTest.UNITS.matches(sel, s);
        }

        @Override
        public long amount(final CarryRunTest.Fake s) {
            return CarryRunTest.UNITS.amount(s);
        }

        @Override
        public int read(final CarryRunTest.Fake s, final Quale q) {
            return CarryRunTest.UNITS.read(s, q);
        }

        @Override
        public DataResult<Unit> write(final CarryRunTest.Fake s, final Quale q, final int v) {
            return CarryRunTest.UNITS.write(s, q, v);
        }

        @Override
        public Optional<String> slotOf(final CarryRunTest.Fake s) {
            return Optional.ofNullable(slots.get(s));
        }

        @Override
        public double draw() {
            return draw;
        }

        @Override
        public OptionalDouble evaluate(final Quantity q, final Map<String, CarryRunTest.Fake> named) {
            this.named = new LinkedHashMap<>(named);
            return OptionalDouble.of(number);
        }
    }

    private static CarryRunTest.Fake item(final String id, final long amount) {
        return new CarryRunTest.Fake(Carrier.ITEM, id, amount);
    }

    @Test
    void numberLandsByTheShape() {
        final CarryRule r = read(file(null, "{\"quale\":\"p:grit\",\"number\":0,\"to\":[{\"item\":\"*\"}]}")).getOrThrow();
        final Units u = new Units();
        final CarryRunTest.Fake out = item("x:out", 1);
        u.number = 12.7;
        r.run(List.of(), List.of(out), u, (e, w) -> { });
        assertEquals(100, out.get("p:grit"), "12.7 on 0 to 10 with one decimal lands at the top, 10.0 (stored 100)");
        u.number = 3.79;
        r.run(List.of(), List.of(out), u, (e, w) -> { });
        assertEquals(37, out.get("p:grit"), "3.79 rounds down to 3.7");
        u.number = 0;
        r.run(List.of(), List.of(out), u, (e, w) -> { });
        assertNull(out.get("p:grit"), "the default is not stored");
        // landed first, then through: 3.79 lands at 3.7 (37), and an offset of -1.5 gives 2.2 (22)
        final CarryRule through = read(file(null, "{\"quale\":\"p:grit\",\"number\":0,\"through\":{\"offset\":-1.5},\"to\":[{\"item\":\"*\"}]}")).getOrThrow();
        u.number = 3.79;
        through.run(List.of(), List.of(out), u, (e, w) -> { });
        assertEquals(22, out.get("p:grit"), "the number is landed, then put through \"through\"");
    }

    /** Every stored value of a number through a step down, both ways a file writes one, is exactly that step lower. */
    @Test
    void aStepDownLandsOnTheStepBelow() {
        final Shape grit = QUALIA.get(TestQualia.id("p:grit")).orElseThrow().shape();
        final Shape fine = TestQualia.quale("p:fine", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":0,\"max\":100,\"decimals\":2},\"carriers\":[\"item\"]}").shape();
        for (int down = 1; down < 10; down++) {
            final Through offset = Through.read(JsonParser.parseString("{\"offset\":-" + down + "}")).getOrThrow();
            final Through line = Through.read(JsonParser.parseString("{\"points\":[[" + down + ",0],[100," + (100 - down) + "]]}")).getOrThrow();
            for (int v = down * 10; v <= grit.max(); v++) assertEquals(v - down * 10, offset.apply(grit, v), grit.read(v) + " less " + down);
            for (int v = down * 100; v <= fine.max(); v++) {
                assertEquals(v - down * 100, offset.apply(fine, v), fine.read(v) + " less " + down);
                assertEquals(v - down * 100, line.apply(fine, v), fine.read(v) + " on a line " + down + " lower");
            }
        }
    }

    @Test
    void namesBindToTheFirstUnboundMatchInFileOrder() {
        final CarryRule r = read(file("{\"first\":\"x:ore\",\"second\":\"x:ore\",\"other\":\"x:dust\"}", "{\"quale\":\"p:purity\",\"number\":0,\"to\":[{\"item\":\"*\"}]}")).getOrThrow();
        final Units u = new Units();
        final CarryRunTest.Fake a = item("x:ore", 1);
        final CarryRunTest.Fake b = item("x:ore", 1);
        r.run(List.of(a, b), List.of(item("x:out", 1)), u, (e, w) -> { });
        assertTrue(u.named.get("first") == a && u.named.get("second") == b, "two names on one selector take two inputs, in order");
        assertTrue(!u.named.containsKey("other"), "a name matching nothing is left unbound (a missing subject: Heddle's stand-ins)");
    }

    @Test
    void pickTakesOneInputWhole() {
        final List<Portion> p = List.of(new Portion(10, 1), new Portion(20, 3));
        assertEquals(10, CarryRule.pick(p, false, 0.2), "by amount: the first quarter is the first input's");
        assertEquals(20, CarryRule.pick(p, false, 0.3));
        assertEquals(10, CarryRule.pick(p, true, 0.49), "each: half and half, whatever the amounts");
        assertEquals(20, CarryRule.pick(p, true, 0.5));
        assertEquals(20, CarryRule.pick(List.of(new Portion(10, 0), new Portion(20, 0)), false, 0.7), "every amount 0: each equally");
        assertEquals(20, CarryRule.pick(p, false, 0.9999999999), "the top of the draw");
        final CarryRule r = read(file(null, "{\"quale\":\"p:purity\",\"from\":[{\"item\":\"*\"}],\"aggregate\":\"pick\",\"to\":[\"x:out\"]}")).getOrThrow();
        final Units u = new Units();
        u.draw = 0.6;
        final CarryRunTest.Fake out = item("x:out", 1);
        r.run(List.of(item("x:a", 1).with("p:purity", 30), item("x:b", 1).with("p:purity", 90)), List.of(out), u, (e, w) -> { });
        assertEquals(90, out.get("p:purity"), "a value taken whole, not blended (60 would be the blend)");
    }

    @Test
    void slotSelectorReachesOnlyThatNamedOutput() {
        final CarryRule r = read(file(null, "{\"quale\":\"p:purity\",\"value\":70,\"to\":[{\"slot\":\"product\"}]}")).getOrThrow();
        final Units u = new Units();
        final CarryRunTest.Fake positional = item("x:out", 1);
        final CarryRunTest.Fake product = item("x:out", 1);
        u.slots.put(product, "product");
        final List<String> warned = new ArrayList<>();
        assertEquals(1, r.run(List.of(), List.of(positional, product), u, (e, w) -> warned.add(w)));
        assertEquals(70, product.get("p:purity"));
        assertNull(positional.get("p:purity"));
        // a selector of a kind (the only kind 0.3.0 had) reaches the positional output and never a named slot
        final CarryRule any = read(file(null, "{\"quale\":\"p:purity\",\"value\":40,\"to\":[{\"item\":\"*\"}]}")).getOrThrow();
        final CarryRunTest.Fake slot2 = item("x:out", 1);
        u.slots.put(slot2, "other");
        final CarryRunTest.Fake plain = item("x:out", 1);
        assertEquals(1, any.run(List.of(), List.of(plain, slot2), u, (e, w) -> { }));
        assertEquals(40, plain.get("p:purity"));
        assertNull(slot2.get("p:purity"), "a named slot is reached only by a slot selector, so a 0.3.0 rule writes what it wrote then");
    }
}
