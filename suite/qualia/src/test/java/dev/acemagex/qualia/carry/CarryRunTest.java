package dev.acemagex.qualia.carry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.Test;

/** Running a carry rule on stand-in stacks: each aggregate over several inputs, through, value, and what is left alone. */
class CarryRunTest {

    /** A stand-in stack: its kind, ID, tags, amount and stored values. */
    static final class Fake {
        final Carrier kind;
        final String id;
        final Set<String> tags;
        final long amount;
        final Map<ResourceLocation, Integer> values = new HashMap<>();

        Fake(final Carrier kind, final String id, final long amount, final String... tags) {
            this.kind = kind;
            this.id = id;
            this.amount = amount;
            this.tags = Set.of(tags);
        }

        Fake with(final String quale, final int v) {
            values.put(ResourceLocation.parse(quale), v);
            return this;
        }

        Integer get(final String quale) {
            return values.get(ResourceLocation.parse(quale));
        }
    }

    static final CarryRule.Units<Fake> UNITS = new CarryRule.Units<>() {
        @Override
        public Carrier kind(final Fake s) {
            return s.kind;
        }

        @Override
        public boolean isEmpty(final Fake s) {
            return s.amount == 0;
        }

        @Override
        public boolean matches(final Selector sel, final Fake s) {
            return switch (sel.match()) {
                case ANY -> true;
                case ID -> sel.id().toString().equals(s.id);
                case TAG -> s.tags.contains(sel.id().toString());
                case SLOT -> false;   // slot selectors are matched by the rule through slotOf, never here
            };
        }

        @Override
        public long amount(final Fake s) {
            return s.amount;
        }

        @Override
        public int read(final Fake s, final Quale q) {
            return s.values.getOrDefault(q.id(), q.defaultValue());
        }

        @Override
        public DataResult<Unit> write(final Fake s, final Quale q, final int v) {
            if (v == q.defaultValue()) s.values.remove(q.id());
            else s.values.put(q.id(), v);
            return DataResult.success(Unit.INSTANCE);
        }
    };

    static Fake ore(final int purity) {
        return new Fake(Carrier.ITEM, "minecraft:raw_iron", 1, "c:raw_materials/iron").with("p:purity", purity);
    }

    static Fake ingot() {
        return new Fake(Carrier.ITEM, "minecraft:iron_ingot", 1);
    }

    private static final List<String> WARNED = new ArrayList<>();

    static int run(final CarryRule rule, final List<Fake> in, final List<Fake> out) {
        WARNED.clear();
        return rule.run(in, out, UNITS, (e, why) -> WARNED.add(why));
    }

    static CarryRule purity(final String aggregate, final String extra) {
        return CarryReaderTest.rule("{\"quale\":\"p:purity\",\"from\":[\"#c:raw_materials/iron\"]" + (aggregate == null ? "" : ",\"aggregate\":\"" + aggregate + "\"")
                + extra + ",\"to\":[\"minecraft:iron_ingot\"]}");
    }

    @Test
    void eachAggregateOverThreeInputs() {
        final List<Fake> in = List.of(ore(80), ore(40), ore(31));
        final Fake out = ingot();
        assertEquals(1, run(purity("lowest", ""), in, List.of(out)));
        assertEquals(31, out.get("p:purity"));
        run(purity("highest", ""), in, List.of(out));
        assertEquals(80, out.get("p:purity"));
        // weighted rounds once: (80 + 40 + 31) / 3 = 50.33, floored to 50
        run(purity(null, ""), in, List.of(out));
        assertEquals(50, out.get("p:purity"));
    }

    @Test
    void weightedCountsAmountsAndMeanDoesNot() {
        final Fake many = new Fake(Carrier.ITEM, "minecraft:raw_iron", 3, "c:raw_materials/iron").with("p:purity", 90);
        final Fake one = ore(30);
        final Fake out = ingot();
        run(purity(null, ""), List.of(many, one), List.of(out));
        assertEquals(75, out.get("p:purity"));   // (3*90 + 30) / 4
        run(purity("mean", ""), List.of(many, one), List.of(out));
        assertEquals(60, out.get("p:purity"));   // (90 + 30) / 2: each stack once
    }

    @Test
    void anInputStoringNoneTakesPartAtTheDefault() {
        final Fake plain = new Fake(Carrier.ITEM, "minecraft:raw_iron", 1, "c:raw_materials/iron");
        final Fake out = ingot();
        run(purity(null, ""), List.of(ore(80), plain), List.of(out));
        assertEquals(40, out.get("p:purity"));
        run(purity("lowest", ""), List.of(ore(80), plain), List.of(out));
        assertEquals(null, out.get("p:purity"));   // the default: never stored
    }

    @Test
    void noInputMatchedWritesNothingAndWarns() {
        final Fake out = ingot().with("p:purity", 12);
        assertEquals(0, run(purity(null, ""), List.of(new Fake(Carrier.ITEM, "minecraft:coal", 1)), List.of(out)));
        assertEquals(12, out.get("p:purity"));
        assertEquals(1, WARNED.size());
        assertTrue(WARNED.get(0).contains("no input matches"));
    }

    @Test
    void anInputMatchingTwoSelectorsCountsOnce() {
        final CarryRule r = CarryReaderTest.rule("{\"quale\":\"p:purity\",\"from\":[\"#c:raw_materials/iron\",\"minecraft:raw_iron\",{\"item\":\"*\"}],\"to\":[\"minecraft:iron_ingot\"]}");
        final Fake out = ingot();
        run(r, List.of(ore(80), ore(40)), List.of(out));
        assertEquals(60, out.get("p:purity"));
    }

    @Test
    void throughOffsetAndPoints() {
        final Fake out = ingot();
        run(purity("lowest", ",\"through\":{\"offset\":-5}"), List.of(ore(80), ore(40)), List.of(out));
        assertEquals(35, out.get("p:purity"));
        run(purity("lowest", ",\"through\":{\"offset\":-50}"), List.of(ore(40)), List.of(out));
        assertEquals(null, out.get("p:purity"));   // landed at 0, the default
        run(purity("lowest", ",\"through\":{\"offset\":500}"), List.of(ore(40)), List.of(out));
        assertEquals(100, out.get("p:purity"));    // landed at the top
        final String points = ",\"through\":{\"points\":[[20,0],[60,80],[100,100]]}";
        run(purity("lowest", points), List.of(ore(40)), List.of(out));
        assertEquals(40, out.get("p:purity"));     // halfway between (20,0) and (60,80)
        run(purity("lowest", points), List.of(ore(41)), List.of(out));
        assertEquals(42, out.get("p:purity"));     // 42 exactly
        run(purity("lowest", points), List.of(ore(43)), List.of(out));
        assertEquals(46, out.get("p:purity"));     // 46.0
        run(purity("lowest", points), List.of(ore(10)), List.of(out));
        assertEquals(null, out.get("p:purity"));   // flat before the first point: 0
        run(purity("lowest", points), List.of(ore(70)), List.of(out));
        assertEquals(85, out.get("p:purity"));     // 80 + 10/40 * 20
    }

    @Test
    void throughRoundsDown() {
        final Fake out = ingot();
        run(purity("lowest", ",\"through\":{\"offset\":-0.5}"), List.of(ore(40)), List.of(out));
        assertEquals(39, out.get("p:purity"));
    }

    @Test
    void labelsUnionAndShared() {
        final CarryRule union = CarryReaderTest.rule("{\"quale\":\"p:marks\",\"from\":[\"minecraft:raw_iron\"],\"to\":[\"minecraft:iron_ingot\"]}");
        final Fake a = new Fake(Carrier.ITEM, "minecraft:raw_iron", 1).with("p:marks", 1 | 4);   // a, weak
        final Fake b = new Fake(Carrier.ITEM, "minecraft:raw_iron", 1).with("p:marks", 2 | 8);   // b, strong
        final Fake out = ingot();
        run(union, List.of(a, b), List.of(out));
        assertEquals(1 | 2 | 8, out.get("p:marks"));   // weak gives way to strong (landed)
        final CarryRule shared = CarryReaderTest.rule("{\"quale\":\"p:marks\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":\"shared\",\"to\":[\"minecraft:iron_ingot\"]}");
        final Fake c = new Fake(Carrier.ITEM, "minecraft:raw_iron", 1).with("p:marks", 1 | 2);
        run(shared, List.of(a, c), List.of(out));
        assertEquals(1, out.get("p:marks"));
    }

    @Test
    void aShareLeavesASmallSideOut() {
        final CarryRule r = CarryReaderTest.rule("{\"quale\":\"p:marks\",\"from\":[{\"fluid\":\"*\"}],\"aggregate\":{\"rule\":\"union\",\"min_share\":10},\"to\":[{\"fluid\":\"*\"}]}");
        final Fake big = new Fake(Carrier.FLUID, "minecraft:water", 1000).with("p:marks", 1);
        final Fake small = new Fake(Carrier.FLUID, "minecraft:water", 50).with("p:marks", 2);
        final Fake out = new Fake(Carrier.FLUID, "minecraft:water", 1050);
        run(r, List.of(big, small), List.of(out));
        assertEquals(1, out.get("p:marks"));
    }

    @Test
    void valueSetsAndItsDefaultClears() {
        final Fake out = ingot().with("p:cut", 3);
        run(CarryReaderTest.rule("{\"quale\":\"p:cut\",\"value\":\"fair\",\"to\":[\"minecraft:iron_ingot\"]}"), List.of(), List.of(out));
        assertEquals(2, out.get("p:cut"));
        run(CarryReaderTest.rule("{\"quale\":\"p:cut\",\"value\":\"rough\",\"to\":[\"minecraft:iron_ingot\"]}"), List.of(), List.of(out));
        assertFalse(out.values.containsKey(ResourceLocation.parse("p:cut")));
    }

    @Test
    void outputsNoEntryNamesAreLeftAsTheyAre() {
        final Fake ingot = ingot();
        final Fake water = new Fake(Carrier.FLUID, "minecraft:water", 100);
        final Fake slag = new Fake(Carrier.ITEM, "minecraft:coal", 1).with("p:cut", 2);
        assertEquals(1, run(purity(null, ""), List.of(ore(80)), List.of(ingot, water, slag)));
        assertEquals(80, ingot.get("p:purity"));
        assertTrue(water.values.isEmpty());
        assertEquals(Map.of(ResourceLocation.parse("p:cut"), 2), slag.values);
    }

    @Test
    void aValueGoesOnEveryMatchingOutputAndOtherQualiaStay() {
        final Fake one = ingot().with("p:cut", 3);
        final Fake two = ingot();
        assertEquals(2, run(purity(null, ""), List.of(ore(70)), List.of(one, two)));
        assertEquals(70, one.get("p:purity"));
        assertEquals(3, one.get("p:cut"));
        assertEquals(70, two.get("p:purity"));
    }

    @Test
    void emptyStacksAreSkipped() {
        final Fake empty = new Fake(Carrier.ITEM, "minecraft:iron_ingot", 0);
        assertEquals(0, run(purity(null, ""), List.of(ore(70), new Fake(Carrier.ITEM, "minecraft:raw_iron", 0).with("p:purity", 1)), List.of(empty)));
        assertTrue(empty.values.isEmpty());
    }

    /** "Each makes one draw" (carry-rules.md): a pick entry asks the random source exactly once, whatever the inputs (B-114, S4). */
    @Test
    void aPickEntryDrawsExactlyOnce() {
        for (final String aggregate : List.of("pick", "pick_each")) {
            final int[] draws = {0};
            final CarryRule.Units<Fake> counting = new CarryRule.Units<>() {
                @Override
                public Carrier kind(final Fake s) {
                    return UNITS.kind(s);
                }

                @Override
                public boolean isEmpty(final Fake s) {
                    return UNITS.isEmpty(s);
                }

                @Override
                public boolean matches(final Selector sel, final Fake s) {
                    return UNITS.matches(sel, s);
                }

                @Override
                public long amount(final Fake s) {
                    return UNITS.amount(s);
                }

                @Override
                public int read(final Fake s, final Quale q) {
                    return UNITS.read(s, q);
                }

                @Override
                public DataResult<Unit> write(final Fake s, final Quale q, final int v) {
                    return UNITS.write(s, q, v);
                }

                @Override
                public double draw() {
                    draws[0]++;
                    return 0.6;
                }
            };
            final Fake out = ingot();
            purity(aggregate, "").run(List.of(ore(80), ore(40), ore(31)), List.of(out), counting, (e, why) -> WARNED.add(why));
            assertEquals(1, draws[0], aggregate + " draws once");
            assertTrue(out.get("p:purity") != null, aggregate + " wrote a value");
        }
    }
}
