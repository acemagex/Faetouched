package dev.acemagex.qualia.quale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Band;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** A quale file: what is accepted, and every refusal, each naming the file. */
class QualeReaderTest {

    private static final String CUT = "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],\"colour\":\"#B08D57\"}";
    private static final String PURITY = "{\"format\":1,\"shape\":\"percentage\",\"default\":0,\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"#E0C060\","
            + "\"bands\":[{\"to\":19,\"band\":\"bad\"},{\"from\":20,\"to\":79,\"band\":\"middle\"},{\"from\":80,\"band\":\"good\"}]}";

    /** Asserts a refusal that names the file and says what. */
    private static void refused(final String id, final String json, final String says) {
        final DataResult<Quale> r = TestQualia.read(id, json);
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        final String m = r.error().get().message();
        final String file = QualeReader.fileOf(TestQualia.id(id)).toString();
        assertTrue(m.startsWith(file), "names the file " + file + ": " + m);
        assertTrue(m.contains(says), "says \"" + says + "\": " + m);
    }

    @Test
    void acceptsEachShape() {
        final Quale cut = TestQualia.quale("mypack:cut", CUT);
        assertEquals(1, cut.defaultValue(), "default left out: the shape's lowest");
        assertEquals(java.util.Set.of(Carrier.ITEM), cut.carriers());
        assertEquals(Optional.empty(), cut.combine());

        final Quale purity = TestQualia.quale("mypack:purity", PURITY);
        assertEquals(Optional.of(Combining.of("weighted")), purity.combine());
        assertEquals(Optional.of(Band.BAD), purity.band(0));
        assertEquals(Optional.of(Band.MIDDLE), purity.band(79));
        assertEquals(Optional.of(Band.GOOD), purity.band(100));

        final Quale grit = TestQualia.quale("mypack:grit", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":0,\"max\":10,\"decimals\":1},\"default\":0,"
                + "\"carriers\":[\"item\",\"fluid\",\"gas\"],\"combine\":\"weighted\",\"colour\":\"gray\"}");
        assertEquals(100, grit.shape().max());
        assertTrue(grit.carries(Carrier.GAS));
    }

    @Test
    void aMissingOrNewerFormat() {
        refused("mypack:a", "{\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\"}", "\"format\"");
        refused("mypack:a", "{\"format\":2,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\"}", "newer");
    }

    @Test
    void theNamespacesMinecraftAndQualia() {
        refused("minecraft:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\"}", "namespace");
        refused("qualia:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\"}", "namespace");
        assertTrue(TestQualia.read("heddle:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\"}").error().isEmpty(),
                "a loaded mod's namespace is allowed: a mod ships its qualia under its own");
    }

    @Test
    void anUnknownKey() {
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colur\":\"red\"}", "unknown key \"colur\"");
    }

    @Test
    void theShape() {
        refused("mypack:a", "{\"format\":1,\"carriers\":[\"item\"],\"colour\":\"red\"}", "\"shape\" is required");
        refused("mypack:a", "{\"format\":1,\"shape\":\"fraction\",\"carriers\":[\"item\"],\"colour\":\"red\"}", "no shape type qualia:fraction");
        refused("mypack:a", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"one\"]},\"carriers\":[\"item\"],\"colour\":\"red\"}", "at least 2 steps");
    }

    @Test
    void carriers() {
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[],\"colour\":\"red\"}", "\"carriers\"");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"item\"],\"colour\":\"red\"}", "named twice");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"block\"],\"colour\":\"red\"}", "not item, fluid, gas or entity");
    }

    @Test
    void combineRules() {
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"colour\":\"red\"}", "\"combine\" is required");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"gas\"],\"colour\":\"red\"}", "\"combine\" is required");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"gas\"],\"combine\":\"lowest\",\"colour\":\"red\"}", "\"weighted\" or by a rule with a \"min_share\"");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"combine\":\"average\",\"colour\":\"red\"}", "not \"average\"");
        refused("mypack:a", "{\"format\":1,\"shape\":\"test:origin\",\"carriers\":[\"item\"],\"combine\":\"lowest\",\"colour\":\"red\"}", "not \"lowest\"");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"combine\":\"union\",\"colour\":\"red\"}", "not \"union\"");
    }

    @Test
    void theMinimumShare() {
        final Quale q = TestQualia.quale("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"lowest\",\"min_share\":10},\"colour\":\"red\"}");
        assertEquals(Optional.of(new Combining("lowest", 10)), q.combine());
        assertEquals(Optional.of(Combining.of("highest")), TestQualia.quale("mypack:b", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"highest\"},\"colour\":\"red\"}").combine());
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"weighted\",\"min_share\":10},\"colour\":\"red\"}", "takes no \"min_share\"");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"lowest\",\"min_share\":0},\"colour\":\"red\"}", "1 to 50");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"lowest\",\"min_share\":51},\"colour\":\"red\"}", "1 to 50");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"lowest\",\"min_share\":2.5},\"colour\":\"red\"}", "1 to 50");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":{\"rule\":\"lowest\",\"share\":10},\"colour\":\"red\"}", "unknown key \"share\"");
    }

    @Test
    void bandsNeedAnOrderedShape() {
        refused("mypack:m", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\"]},\"carriers\":[\"item\"],\"colour\":\"red\",\"bands\":[{\"band\":\"good\"}]}", "ordered shape");
    }

    @Test
    void aShapeOfferingAReservedNameIsRefused() {
        final dev.acemagex.qualia.shape.Shapes shapes = dev.acemagex.qualia.shape.Shapes.withBuiltins();
        shapes.register(TestQualia.id("test:bad"), settings -> {
            final dev.acemagex.qualia.api.Shape inner = dev.acemagex.qualia.shape.PercentageShape.parse(new com.google.gson.JsonObject()).getOrThrow();
            return DataResult.success(new dev.acemagex.qualia.api.Shape() {
                @Override public net.minecraft.resources.ResourceLocation type() { return TestQualia.id("test:bad"); }
                @Override public com.google.gson.JsonObject settings() { return settings; }
                @Override public int min() { return inner.min(); }
                @Override public int max() { return inner.max(); }
                @Override public boolean ordered() { return true; }
                @Override public double read(final int stored) { return stored; }
                @Override public java.util.OptionalInt fromNumber(final double n) { return inner.fromNumber(n); }
                @Override public java.util.OptionalInt fromScore(final double s) { return inner.fromScore(s); }
                @Override public java.util.Set<String> combines() { return inner.combines(); }
                @Override public int combine(final Combining c, final java.util.List<dev.acemagex.qualia.api.Portion> p) { return inner.combine(c, p); }
                @Override public net.minecraft.network.chat.Component display(final net.minecraft.resources.ResourceLocation q, final int v) { return inner.display(q, v); }
                @Override public DataResult<Integer> parse(final com.google.gson.JsonElement w) { return inner.parse(w); }
                @Override public com.google.gson.JsonElement written(final int v) { return inner.written(v); }
                @Override public java.util.Set<String> tests() { return java.util.Set.of("exactly", "value"); }
            });
        });
        shapes.fix();
        final DataResult<Quale> r = new QualeReader(shapes).read(TestQualia.id("mypack:bad"), QualeReader.fileOf(TestQualia.id("mypack:bad")),
                TestQualia.json("{\"format\":1,\"shape\":\"test:bad\",\"carriers\":[\"item\"],\"colour\":\"red\"}"));
        assertTrue(r.error().orElseThrow().message().contains("\"value\""), "a test named value is refused");
    }

    /**
     * Proves {@link Shape#RESERVED} holds Qualia's own names (including {@code subject}, without Heddle's {@code type}
     * and {@code reason}), {@link Shape#reserved(String)} combines Qualia's and Heddle's (false for null), and
     * {@link QualeReader} refuses a shape offering a test or write mode named {@code subject}, {@code heddle_x},
     * {@code type} or {@code reason} (B-114, H2).
     */
    @Test
    void aShapeOfferingHeddleReservedTestOrWriteModeIsRefused() {
        assertEquals(Set.of("quale", "carrier", "mode", "value", "score", "outputs", "stored", "subject"), Shape.RESERVED);
        assertFalse(Shape.reserved(null));
        assertTrue(Shape.reserved("type"));
        assertTrue(Shape.reserved("reason"));
        assertTrue(Shape.reserved("subject"));
        assertTrue(Shape.reserved("heddle_x"));
        assertTrue(Shape.reserved("quale"));
        assertTrue(Shape.reserved("stored"));
        assertFalse(Shape.reserved("at_least"));

        for (final String bad : new String[] {"subject", "heddle_x", "type", "reason"}) {
            final DataResult<Quale> badTest = readWithCustomShape(Set.of("exactly", bad), Set.of("replace"));
            final String tm = badTest.error().orElseThrow().message();
            assertTrue(tm.startsWith("mypack:qualia/quale/bad.json") && tm.contains("\"" + bad + "\""), "test " + bad + ": " + tm);
            final DataResult<Quale> badWrite = readWithCustomShape(Set.of("exactly"), Set.of("replace", bad));
            final String wm = badWrite.error().orElseThrow().message();
            assertTrue(wm.startsWith("mypack:qualia/quale/bad.json") && wm.contains("\"" + bad + "\""), "write " + bad + ": " + wm);
        }
        assertTrue(readWithCustomShape(Set.of("exactly", "custom_test"), Set.of("replace", "custom_write")).error().isEmpty(),
                "control: non-reserved names are accepted");
    }

    private static DataResult<Quale> readWithCustomShape(final Set<String> tests, final Set<String> writes) {
        final dev.acemagex.qualia.shape.Shapes shapes = dev.acemagex.qualia.shape.Shapes.withBuiltins();
        shapes.register(TestQualia.id("test:custom"), settings -> {
            final Shape inner = dev.acemagex.qualia.shape.PercentageShape.parse(new com.google.gson.JsonObject()).getOrThrow();
            return DataResult.success(new Shape() {
                @Override public net.minecraft.resources.ResourceLocation type() { return TestQualia.id("test:custom"); }
                @Override public com.google.gson.JsonObject settings() { return settings; }
                @Override public int min() { return inner.min(); }
                @Override public int max() { return inner.max(); }
                @Override public boolean ordered() { return true; }
                @Override public double read(final int stored) { return stored; }
                @Override public java.util.OptionalInt fromNumber(final double n) { return inner.fromNumber(n); }
                @Override public java.util.OptionalInt fromScore(final double s) { return inner.fromScore(s); }
                @Override public Set<String> combines() { return inner.combines(); }
                @Override public int combine(final Combining c, final java.util.List<dev.acemagex.qualia.api.Portion> p) { return inner.combine(c, p); }
                @Override public net.minecraft.network.chat.Component display(final net.minecraft.resources.ResourceLocation q, final int v) { return inner.display(q, v); }
                @Override public DataResult<Integer> parse(final com.google.gson.JsonElement w) { return inner.parse(w); }
                @Override public com.google.gson.JsonElement written(final int v) { return inner.written(v); }
                @Override public Set<String> tests() { return tests; }
                @Override public Set<String> writes() { return writes; }
            });
        });
        shapes.fix();
        return new QualeReader(shapes).read(TestQualia.id("mypack:bad"), QualeReader.fileOf(TestQualia.id("mypack:bad")),
                TestQualia.json("{\"format\":1,\"shape\":\"test:custom\",\"carriers\":[\"item\"],\"colour\":\"red\"}"));
    }

    @Test
    void aShapeThatThrowsRefusesItsFileOnly() {
        final dev.acemagex.qualia.shape.Shapes shapes = dev.acemagex.qualia.shape.Shapes.withBuiltins();
        // parse succeeds; the shape it gives throws later, from combines(), which only the reader's outer catch covers
        // (a throw inside ShapeType.parse is caught by its own guard, so it would not show that catch)
        final dev.acemagex.qualia.api.Shape inner = dev.acemagex.qualia.shape.PercentageShape.parse(new com.google.gson.JsonObject()).getOrThrow();
        final dev.acemagex.qualia.api.Shape broken = (dev.acemagex.qualia.api.Shape) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {dev.acemagex.qualia.api.Shape.class}, (proxy, method, args) -> {
                    if (method.getName().equals("combines")) throw new IllegalStateException("broken shape");
                    try {
                        return method.invoke(inner, args);
                    } catch (final java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
        shapes.register(TestQualia.id("test:throws"), settings -> DataResult.success(broken));
        shapes.fix();
        final DataResult<Quale> r = new QualeReader(shapes).read(TestQualia.id("mypack:t"), QualeReader.fileOf(TestQualia.id("mypack:t")),
                TestQualia.json("{\"format\":1,\"shape\":\"test:throws\",\"carriers\":[\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}"));
        final String m = r.error().orElseThrow().message();
        assertTrue(m.startsWith("mypack:qualia/quale/t.json") && m.contains("broken shape"), m);
    }

    @Test
    void gasNeedsWeightedOrAShare() {
        assertTrue(TestQualia.read("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"gas\"],\"combine\":{\"rule\":\"lowest\",\"min_share\":10},\"colour\":\"red\"}").error().isEmpty(),
                "a percentage on gas with lowest and a share");
        assertTrue(TestQualia.read("mypack:m", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\"]},\"carriers\":[\"gas\"],\"combine\":{\"rule\":\"union\",\"min_share\":10},\"colour\":\"red\"}").error().isEmpty(),
                "labels on gas with a share");
        refused("mypack:m", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\"]},\"carriers\":[\"gas\"],\"combine\":\"union\",\"colour\":\"red\"}", "\"min_share\"");
    }

    @Test
    void anUnorderedShapeIsRefusedOnFluidsAndGasByItsCombines() {
        refused("mypack:origin", "{\"format\":1,\"shape\":\"test:origin\",\"carriers\":[\"fluid\"],\"combine\":\"weighted\",\"colour\":\"red\"}", "not \"weighted\"");
        assertTrue(TestQualia.read("mypack:origin", "{\"format\":1,\"shape\":\"test:origin\",\"carriers\":[\"item\"],\"colour\":\"red\"}").error().isEmpty(), "on items alone it loads");
    }

    @Test
    void aDefaultTheShapeCannotStore() {
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"default\":101,\"carriers\":[\"item\"],\"colour\":\"red\"}", "\"default\"");
        refused("mypack:a", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"a\",\"b\"]},\"default\":\"c\",\"carriers\":[\"item\"],\"colour\":\"red\"}", "\"default\"");
    }

    @Test
    void colour() {
        // optional since 0.3.0 (the author's call, 2026-12-02): left out, the name is drawn plain
        assertTrue(TestQualia.quale("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}").colour().isEmpty());
        assertEquals(Optional.of(net.minecraft.network.chat.TextColor.parseColor("#E0C060").getOrThrow()),
                TestQualia.quale("mypack:b", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"#E0C060\"}").colour());
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"#ZZ0000\"}", "\"colour\"");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":5}", "\"colour\" is");
    }

    @Test
    void bands() {
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\",\"bands\":[{\"to\":50,\"band\":\"bad\"},{\"from\":50,\"band\":\"good\"}]}", "overlap");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\",\"bands\":[{\"from\":60,\"to\":50,\"band\":\"bad\"}]}", "above");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\",\"bands\":[{\"to\":500,\"band\":\"bad\"}]}", ".to");
        refused("mypack:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"colour\":\"red\",\"bands\":[{\"band\":\"awful\"}]}", "bad, middle or good");
    }

    @Test
    void notAnObject() {
        final DataResult<Quale> r = TestQualia.reader().read(TestQualia.id("mypack:a"), QualeReader.fileOf(TestQualia.id("mypack:a")), com.google.gson.JsonParser.parseString("[1]"));
        assertTrue(r.error().orElseThrow().message().startsWith("mypack:qualia/quale/a.json"));
    }

    @Test
    void aColourReadsInEitherSpellingAndNotInBoth() {
        assertEquals(TestQualia.quale("mypack:cut", CUT).colour(), TestQualia.quale("mypack:cut", CUT.replace("colour", "color")).colour());
        assertTrue(TestQualia.quale("mypack:cut", CUT.replace("colour", "color")).colour().isPresent());
        refused("mypack:cut", CUT.replace("\"colour\"", "\"color\":\"gold\",\"colour\""), "\"colour\" and \"color\" are two spellings of one key");
    }
}
