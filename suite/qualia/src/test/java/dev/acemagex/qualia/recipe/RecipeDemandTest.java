package dev.acemagex.qualia.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.display.Lines;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Qualia 0.8.0's recipe ingredient, the parts that need no game: a requirement's reading and refusals, the marker's
 * codecs, the test against stand-in stacks, the labels shape's {@code lacks}, the demand lines, and a quale's
 * {@code description}. The item and fluid lists read the game's registries, so they are tested in the test world (H12).
 */
class RecipeDemandTest {

    static final Quale PURITY = TestQualia.quale("p:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\","
            + "\"name\":\"Purity\",\"bands\":[{\"to\":19,\"band\":\"bad\"},{\"from\":20,\"to\":79,\"band\":\"middle\"},{\"from\":80,\"band\":\"good\"}]}");
    static final Quale CUT = TestQualia.quale("p:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],\"name\":\"Cut\"}");
    static final Quale MARKS = TestQualia.quale("p:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"silver\",\"gold\"]},\"carriers\":[\"item\"],\"name\":\"Marks\"}");
    static final Map<ResourceLocation, Quale> SET = Map.of(PURITY.id(), PURITY, CUT.id(), CUT, MARKS.id(), MARKS);

    static Demand demand(final String json) {
        return Demand.read(JsonParser.parseString(json)).getOrThrow();
    }

    static String refusal(final String json) {
        final DataResult<Demand> r = Demand.read(JsonParser.parseString(json));
        assertTrue(r.error().isPresent(), "refused: " + json);
        return r.error().get().message();
    }

    /** A stand-in stack: the stored values it carries, by quale; a quale it does not store reads its default. */
    static boolean passes(final Demands d, final Map<Quale, Integer> stored) {
        return new DemandCheck(d).passes(id -> Optional.ofNullable(SET.get(id)), q -> stored.getOrDefault(q, q.defaultValue()), stored::containsKey, 1);
    }

    static Demands of(final String... json) {
        return new Demands(java.util.Arrays.stream(json).map(RecipeDemandTest::demand).toList());
    }

    @Test
    void aRequirementIsAQualeAndOneTest() {
        final Demand d = demand("{\"quale\":\"p:purity\",\"at_least\":90}");
        assertEquals(PURITY.id(), d.quale());
        assertEquals("at_least", d.test());
        assertEquals("90", d.written().toString());
        assertTrue(refusal("{\"at_least\":90}").contains("needs \"quale\""));
        assertTrue(refusal("{\"quale\":\"p:purity\"}").contains("needs one test"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"at_least\":90,\"at_most\":95}").contains("one test, not two"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"carrier\":\"item\",\"at_least\":90}").contains("no \"carrier\""));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"stored\":\"yes\"}").contains("true or false"));
        assertTrue(refusal("[1]").contains("an object"));
    }

    @Test
    void theMarkersCodecsGiveBackWhatTheyTook() {
        final Demands d = of("{\"quale\":\"p:purity\",\"at_least\":90}", "{\"quale\":\"p:marks\",\"has\":[\"silver\",\"gold\"]}", "{\"quale\":\"p:cut\",\"stored\":false}");
        final var json = Demands.CODEC.encodeStart(JsonOps.INSTANCE, d).getOrThrow();
        assertEquals(d, Demands.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        final ByteBuf buf = Unpooled.buffer();
        Demands.STREAM_CODEC.encode(buf, d);
        assertEquals(d, Demands.STREAM_CODEC.decode(buf));
        // one requirement may be written without a list
        assertEquals(of("{\"quale\":\"p:purity\",\"at_least\":90}"), Demands.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"quale\":\"p:purity\",\"at_least\":90}")).getOrThrow());
        assertTrue(Demands.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("[]")).error().isPresent(), "at least one requirement");
    }

    @Test
    void throughNbtStoredComesBackABoolean() {
        // NBT has no booleans: "stored": true goes out as a byte and must still read back (the review of 698c9e9e)
        final Demands d = of("{\"quale\":\"p:purity\",\"at_least\":90}", "{\"quale\":\"p:cut\",\"stored\":true}", "{\"quale\":\"p:cut\",\"stored\":false}");
        final var nbt = Demands.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, d).getOrThrow();
        final Demands back = Demands.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow();
        assertEquals(d, back);
        assertEquals(d.hashCode(), back.hashCode(), "equal requirements hash alike, whatever number class they came back as");
        // and a number from a script (a BigDecimal) hashes as one from a file
        final Demand script = new Demand(PURITY.id(), "at_least", new com.google.gson.JsonPrimitive(new java.math.BigDecimal(90)));
        assertEquals(demand("{\"quale\":\"p:purity\",\"at_least\":90}").hashCode(), script.hashCode());
    }

    @Test
    void everyRequirementMustHold() {
        final Demands d = of("{\"quale\":\"p:purity\",\"at_least\":90}", "{\"quale\":\"p:cut\",\"exactly\":\"clean\"}");
        assertTrue(passes(d, Map.of(PURITY, 95, CUT, 3)));
        assertFalse(passes(d, Map.of(PURITY, 95, CUT, 2)));
        assertFalse(passes(d, Map.of(PURITY, 89, CUT, 3)));
        assertFalse(passes(d, Map.of()), "a plain stack reads every default");
    }

    @Test
    void aTwinsOppositeTestsCoverEveryStackOnce() {
        final Demands graded = of("{\"quale\":\"p:purity\",\"at_least\":90}");
        final Demands twin = of("{\"quale\":\"p:purity\",\"at_most\":89}");
        for (final int v : new int[] {0, 1, 50, 89, 90, 95, 100}) {
            final Map<Quale, Integer> s = v == 0 ? Map.of() : Map.of(PURITY, v);
            assertTrue(passes(graded, s) ^ passes(twin, s), "exactly one matches purity " + v);
        }
        final Demands has = of("{\"quale\":\"p:marks\",\"has\":\"silver\"}");
        final Demands lacks = of("{\"quale\":\"p:marks\",\"lacks\":\"silver\"}");
        for (final int v : new int[] {0, 1, 2, 3}) {
            final Map<Quale, Integer> s = v == 0 ? Map.of() : Map.of(MARKS, v);
            assertTrue(passes(has, s) ^ passes(lacks, s), "exactly one matches marks " + v);
        }
    }

    @Test
    void storedAsksWhetherAnyValueIsStored() {
        final Demands any = of("{\"quale\":\"p:purity\",\"stored\":true}");
        final Demands plain = of("{\"quale\":\"p:purity\",\"stored\":false}");
        assertTrue(passes(any, Map.of(PURITY, 40)));
        assertFalse(passes(plain, Map.of(PURITY, 40)));
        assertTrue(passes(plain, Map.of()), "at the default, nothing is stored");
        assertTrue(Shape.RESERVED.contains("stored"), "no shape may name a test stored");
    }

    /**
     * Proves a recipe requirement refuses {@code type}, {@code reason}, {@code subject} and any {@code heddle_} key as
     * non-tests, while keeping {@code stored} as its own test (B-114, H2).
     */
    @Test
    void reservedKeysAreRefusedWhileStoredStays() {
        assertTrue(refusal("{\"quale\":\"p:purity\",\"heddle_note\":1,\"at_least\":50}").contains("not a test"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"subject\":\"x\",\"at_least\":50}").contains("not a test"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"heddle_note\":1}").contains("not a test"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"subject\":\"x\"}").contains("not a test"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"type\":\"x\"}").contains("not a test"));
        assertTrue(refusal("{\"quale\":\"p:purity\",\"reason\":\"x\"}").contains("not a test"));
        assertEquals("stored", demand("{\"quale\":\"p:purity\",\"stored\":true}").test());
        assertEquals("stored", demand("{\"quale\":\"p:purity\",\"stored\":false}").test());
    }

    /** A quale written with no namespace would read as minecraft:purity and never match (B-114, Q8): refused, saying why. */
    @Test
    void aQualeInARefusedNamespaceIsRefused() {
        assertTrue(refusal("{\"quale\":\"purity\",\"at_least\":90}").contains("namespace"), "no namespace");
        assertTrue(refusal("{\"quale\":\"minecraft:purity\",\"at_least\":90}").contains("namespace"));
        assertTrue(refusal("{\"quale\":\"qualia:purity\",\"at_least\":90}").contains("namespace"));
        demand("{\"quale\":\"mypack:purity\",\"at_least\":90}");
    }

    /**
     * A requirement on a quale that does not sit on the ingredient's kind fails, as an undeclared quale does (B-114, Q2):
     * before, at_most and stored: false on an entity-only quale passed every stack, since it reads its default there.
     */
    @Test
    void aQualeNotOnTheIngredientsKindFails() {
        final Quale temper = TestQualia.quale("p:temper", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"name\":\"Temper\"}");
        final Map<ResourceLocation, Quale> set = Map.of(temper.id(), temper, PURITY.id(), PURITY);
        for (final String json : new String[] {"{\"quale\":\"p:temper\",\"at_most\":50}", "{\"quale\":\"p:temper\",\"stored\":false}"}) {
            final DemandCheck c = new DemandCheck(of(json));
            assertFalse(c.passes(id -> Optional.ofNullable(set.get(id)), q -> q.defaultValue(), q -> false, 1, 0, dev.acemagex.qualia.api.Carrier.ITEM), json);
            assertFalse(c.passes(id -> Optional.ofNullable(set.get(id)), q -> q.defaultValue(), q -> false, 1, 0, dev.acemagex.qualia.api.Carrier.FLUID), json);
        }
        assertTrue(new DemandCheck(of("{\"quale\":\"p:purity\",\"at_most\":50}")).passes(id -> Optional.ofNullable(set.get(id)), q -> 0, q -> false, 1, 0,
                dev.acemagex.qualia.api.Carrier.FLUID), "purity sits on fluids: the control");
    }

    /**
     * Only an ingredient is counted as one (B-114, Q7): Heddle's qualia:quale quantity, written inside a recipe's rule,
     * shares the type name and has no require and no items or fluids.
     */
    @Test
    void aHeddleQuantityInARecipeIsNotAnIngredient() {
        final String recipe = "{\"type\":\"mypack:machine\",\"chance\":{\"type\":\"qualia:quale\",\"quale\":\"p:purity\",\"subject\":\"ore\"},"
                + "\"input\":{\"type\":\"qualia:quale\",\"items\":\"minecraft:raw_iron\",\"require\":{\"quale\":\"p:purity\",\"at_least\":90}}}";
        final List<DemandWalker.Found> found = DemandWalker.find(JsonParser.parseString(recipe));
        assertEquals(1, found.size(), "the quantity is not an ingredient");
        assertTrue(found.get(0).json().has("items"));
        assertEquals(0, DemandWalker.find(JsonParser.parseString("{\"type\":\"qualia:fluid_quale\",\"require\":{\"quale\":\"p:purity\",\"at_least\":1}}")).size(),
                "require without fluids");
    }

    @Test
    void anUndeclaredQualeOrARefusedTestFails() {
        assertFalse(passes(of("{\"quale\":\"p:nothing\",\"at_least\":1}"), Map.of()));
        assertFalse(passes(of("{\"quale\":\"p:marks\",\"at_least\":1}"), Map.of(MARKS, 1)), "labels are unordered");
        assertFalse(passes(of("{\"quale\":\"p:marks\",\"lacks\":[\"silver\",\"gold\"]}"), Map.of()), "lacks takes one label");
        assertTrue(MARKS.shape().test("lacks", JsonParser.parseString("[\"silver\"]")).error().isPresent());
    }

    @Test
    void demandLinesSayTheTestInWords() {
        assertEquals("Purity: 90% or more ▲", Lines.demand(Optional.of(PURITY), PURITY.id(), "at_least", JsonParser.parseString("90")).getString());
        assertEquals("Purity: 50% or less", Lines.demand(Optional.of(PURITY), PURITY.id(), "at_most", JsonParser.parseString("50")).getString());
        assertEquals("Cut: exactly clean", Lines.demand(Optional.of(CUT), CUT.id(), "exactly", JsonParser.parseString("\"clean\"")).getString());
        assertEquals("Marks: without silver", Lines.demand(Optional.of(MARKS), MARKS.id(), "lacks", JsonParser.parseString("\"silver\"")).getString());
        assertEquals("Purity: any grade", Lines.demand(Optional.of(PURITY), PURITY.id(), "stored", JsonParser.parseString("true")).getString());
        assertEquals("Purity: plain", Lines.demand(Optional.of(PURITY), PURITY.id(), "stored", JsonParser.parseString("false")).getString());
        assertEquals("p:gone: at_least 5", Lines.demand(Optional.empty(), TestQualia.id("p:gone"), "at_least", JsonParser.parseString("5")).getString());
    }

    @Test
    void aShapeInWords() {
        assertEquals("rough, fair, clean", Lines.shapeSummary(CUT).getString());
        assertEquals("from 0% to 100%", Lines.shapeSummary(PURITY).getString());
        assertEquals("silver, gold", Lines.shapeSummary(MARKS).getString());
    }

    @Test
    void aQualeMayCarryADescription() {
        final Quale q = TestQualia.quale("p:d", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"description\":\"quale.p.d.desc\"}");
        assertEquals("quale.p.d.desc", q.description().orElseThrow().getString());
        assertTrue(TestQualia.quale("p:e", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}").description().isEmpty());
        assertTrue(TestQualia.read("p:f", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"description\":5}").error().orElseThrow().message().contains("\"description\""));
    }
}
