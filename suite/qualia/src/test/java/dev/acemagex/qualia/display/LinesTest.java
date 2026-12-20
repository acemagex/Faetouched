package dev.acemagex.qualia.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeValue;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The formatter's lines as text and style: each shape, each band, both triangles, unbanded values, unknown values. */
class LinesTest {

    static final Quale PURITY = TestQualia.quale("p:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\","
            + "\"colour\":\"#E0C060\",\"name\":\"Purity\",\"bands\":[{\"to\":19,\"band\":\"bad\"},{\"from\":20,\"to\":79,\"band\":\"middle\"},{\"from\":80,\"to\":99,\"band\":\"good\"}]}");
    static final Quale CUT = TestQualia.quale("p:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],"
            + "\"colour\":\"#B08D57\",\"name\":\"Cut\"}");
    static final Quale GRIT = TestQualia.quale("p:grit", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":0,\"max\":10,\"decimals\":1},\"carriers\":[\"item\"],"
            + "\"colour\":\"gray\",\"name\":\"Grit\",\"bands\":[{\"from\":5,\"band\":\"bad\"}]}");
    static final Quale MARKS = TestQualia.quale("p:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\",\"weak\",\"strong\"],\"groups\":[[\"weak\",\"strong\"]]},"
            + "\"carriers\":[\"item\"],\"default\":[\"a\"],\"colour\":\"#9FB0C8\",\"name\":\"Marks\"}");

    static Component line(final Quale q, final int v) {
        return Lines.line(new QualeValue(q, v, true));
    }

    static TextColor colourOf(final Component c) {
        return c.getStyle().getColor();
    }

    @Test
    void eachBandItsColourAndMark() {
        final Component good = line(PURITY, 90);
        assertEquals("Purity: 90% ▲", good.getString());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), colourOf(good.getSiblings().get(2)));
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), colourOf(good.getSiblings().get(3)));
        final Component middle = line(PURITY, 50);
        assertEquals("Purity: 50%", middle.getString());
        assertEquals(3, middle.getSiblings().size());   // no mark beside a middle value
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.YELLOW), colourOf(middle.getSiblings().get(2)));
        final Component bad = line(PURITY, 10);
        assertEquals("Purity: 10% ▼", bad.getString());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), colourOf(bad.getSiblings().get(3)));
    }

    @Test
    void theRootIsUnstyledAndTheNameInTheQualesColour() {
        final Component l = line(PURITY, 90);
        assertTrue(l.getStyle().isEmpty(), "Jade strips a root's colour, so the root carries none");
        assertEquals(TextColor.parseColor("#E0C060").getOrThrow(), colourOf(l.getSiblings().get(0)));
        assertEquals(TextColor.fromLegacyFormat(LineStyle.SEPARATOR), colourOf(l.getSiblings().get(1)));
    }

    @Test
    void aValueInNoRangeIsPlain() {
        final Component top = line(PURITY, 100);   // 100 sits in no range of this test quale
        assertEquals("Purity: 100%", top.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(top.getSiblings().get(2)));
    }

    @Test
    void eachShape() {
        final Component cut = line(CUT, 2);
        assertEquals("Cut: fair", cut.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(cut.getSiblings().get(2)));   // no bands: plain
        assertEquals("Grit: 2.5", line(GRIT, 25).getString());
        assertEquals("Grit: 7.5 ▼", line(GRIT, 75).getString());
        assertEquals("Marks: a, strong", line(MARKS, 1 | 8).getString());
        assertEquals("Marks: none", line(MARKS, 0).getString());   // the empty set on a quale whose default is not empty
    }

    @Test
    void linesKeepOrderAndPutUnknownLast() {
        final TreeMap<ResourceLocation, Integer> unknown = new TreeMap<>(dev.acemagex.qualia.quale.QualeSet.ORDER);
        unknown.putAll(Map.of(TestQualia.id("p:gone"), 3, TestQualia.id("o:old"), 7));
        final List<Component> l = Lines.lines(List.of(new QualeValue(CUT, 2, true), new QualeValue(PURITY, 90, true)), unknown);
        assertEquals(List.of("Cut: fair", "Purity: 90% ▲", "o:old: 7", "p:gone: 3"), l.stream().map(Component::getString).toList());
        final Component gone = l.get(3);
        assertTrue(gone.getStyle().isEmpty());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.UNKNOWN), colourOf(gone.getSiblings().get(0)));
    }

    @Test
    void aQualeWithNoColourHasItsNamePlainAndItsValueStillBanded() {
        final Quale plain = TestQualia.quale("p:plain", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"name\":\"Plain\","
                + "\"bands\":[{\"from\":80,\"band\":\"good\"}]}");
        final Component l = line(plain, 90);
        assertEquals("Plain: 90% ▲", l.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.NAME), colourOf(l.getSiblings().get(0)));
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), colourOf(l.getSiblings().get(2)));
    }

    @Test
    void aPartTheShapeColoursItselfKeepsItsColour() {
        // a test shape whose display holds a child of its own colour: the band's colour sits on the wrapper around it
        final dev.acemagex.qualia.api.Shape base = PURITY.shape();
        final dev.acemagex.qualia.api.Shape tinted = new dev.acemagex.qualia.api.Shape() {
            public ResourceLocation type() { return TestQualia.id("test:tinted"); }
            public com.google.gson.JsonObject settings() { return new com.google.gson.JsonObject(); }
            public int min() { return base.min(); }
            public int max() { return base.max(); }
            public boolean ordered() { return true; }
            public double read(final int stored) { return base.read(stored); }
            public java.util.OptionalInt fromNumber(final double n) { return base.fromNumber(n); }
            public java.util.OptionalInt fromScore(final double s) { return base.fromScore(s); }
            public java.util.Set<String> combines() { return base.combines(); }
            public int combine(final dev.acemagex.qualia.api.Combining c, final List<dev.acemagex.qualia.api.Portion> p) { return base.combine(c, p); }
            public Component display(final ResourceLocation q, final int stored) {
                return Component.literal("v").append(Component.literal("!").withStyle(ChatFormatting.BLUE));
            }
            public com.mojang.serialization.DataResult<Integer> parse(final com.google.gson.JsonElement w) { return base.parse(w); }
            public com.google.gson.JsonElement written(final int stored) { return base.written(stored); }
        };
        final Quale q = new Quale(TestQualia.id("p:tinted"), tinted, 0, java.util.Set.of(dev.acemagex.qualia.api.Carrier.ITEM), java.util.Optional.empty(),
                Component.literal("T"), java.util.Optional.empty(), List.of(new dev.acemagex.qualia.api.BandRange(80, 100, dev.acemagex.qualia.api.Band.GOOD)),
                new com.google.gson.JsonObject());
        final Component value = line(q, 90).getSiblings().get(2);
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), colourOf(value));
        final Component display = value.getSiblings().get(0);
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.BLUE), colourOf(display.getSiblings().get(0)), "the shape's own coloured part keeps its colour");
        assertNull(colourOf(display), "the shape's text itself is not restyled");
    }

    @Test
    void nothingStoredNoLines() {
        assertTrue(Lines.lines(List.of(), Map.of()).isEmpty());
    }

    @Test
    void middleHasNoMarkGoodAndBadHaveOne() {
        assertNull(Lines.mark(dev.acemagex.qualia.api.Band.MIDDLE).orElse(null));
        assertEquals(LineStyle.GOOD_MARK, Lines.mark(dev.acemagex.qualia.api.Band.GOOD).orElseThrow());
        assertEquals(LineStyle.BAD_MARK, Lines.mark(dev.acemagex.qualia.api.Band.BAD).orElseThrow());
    }

    @Test
    void theKeptLineIsDim() {
        final Component kept = TooltipLines.keptLine();
        assertEquals("Kept only by the pack's own recipes", kept.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.KEPT), colourOf(kept.getSiblings().get(0)));
    }

    /** A shape delegating everything except {@code summary}, refusing past 16 {@code display} calls so a broken loop fails fast. */
    private static dev.acemagex.qualia.api.Shape guarded(final dev.acemagex.qualia.api.Shape base, final String overflowMessage) {
        final int[] shown = {0};
        return new dev.acemagex.qualia.api.Shape() {
            @Override public ResourceLocation type() { return base.type(); }
            @Override public com.google.gson.JsonObject settings() { return base.settings(); }
            @Override public int min() { return base.min(); }
            @Override public int max() { return base.max(); }
            @Override public boolean ordered() { return base.ordered(); }
            @Override public double read(final int stored) { return base.read(stored); }
            @Override public java.util.OptionalInt fromNumber(final double n) { return base.fromNumber(n); }
            @Override public java.util.OptionalInt fromScore(final double s) { return base.fromScore(s); }
            @Override public int land(final int stored) { return base.land(stored); }
            @Override public java.util.Set<String> combines() { return base.combines(); }
            @Override public boolean allowsMinShare(final String rule) { return base.allowsMinShare(rule); }
            @Override public int combine(final dev.acemagex.qualia.api.Combining c, final List<dev.acemagex.qualia.api.Portion> p) { return base.combine(c, p); }
            @Override public Component display(final ResourceLocation q, final int stored) {
                if (++shown[0] > 16) throw new AssertionError(overflowMessage);
                return base.display(q, stored);
            }
            @Override public com.mojang.serialization.DataResult<Integer> parse(final com.google.gson.JsonElement w) { return base.parse(w); }
            @Override public com.google.gson.JsonElement written(final int stored) { return base.written(stored); }
            @Override public List<Integer> namedValues() { return base.namedValues(); }
        };
    }

    /** Bounds 3,000,000,000 apart give a range, not an endless list (B-114, Q1, H7: Shape.summary counts in long). */
    @Test
    void aShapeWiderThanAnIntSummarisesAsARange() {
        final dev.acemagex.qualia.api.Shape number = TestQualia.quale("p:wide", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":-2000000000,\"max\":1000000000},"
                + "\"carriers\":[\"item\"],\"colour\":\"gray\",\"name\":\"Wide\"}").shape();
        // Does not override summary, so Shape.summary's default runs against the display guard and fails fast on overflow.
        final Quale wide = new Quale(TestQualia.id("p:wide"), guarded(number, "the summary listed every value"), 0, java.util.Set.of(dev.acemagex.qualia.api.Carrier.ITEM),
                java.util.Optional.empty(), Component.literal("Wide"), java.util.Optional.empty(), List.of(), new com.google.gson.JsonObject());
        final Component s = Lines.shapeSummary(wide);
        assertEquals("from -2000000000 to 1000000000", s.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(s));
    }

    /** A short shape whose top is the largest int lists its eight values and stops (B-114, H7: Shape.summary loops in long). */
    @Test
    void aShortShapeEndingAtTheLargestIntStops() {
        final dev.acemagex.qualia.api.Shape number = TestQualia.quale("p:top", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":2147483640,\"max\":2147483647},"
                + "\"carriers\":[\"item\"],\"colour\":\"gray\",\"name\":\"Top\"}").shape();
        final Quale top = new Quale(TestQualia.id("p:top"), guarded(number, "the summary ran past the shape's top"), 2147483640, java.util.Set.of(dev.acemagex.qualia.api.Carrier.ITEM),
                java.util.Optional.empty(), Component.literal("Top"), java.util.Optional.empty(), List.of(), new com.google.gson.JsonObject());
        final Component s = Lines.shapeSummary(top);
        assertEquals(8, s.getString().split(", ").length);
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(s));
    }

    /**
     * Proves {@link Lines#shapeSummary(Quale)} delegates to {@link dev.acemagex.qualia.api.Shape#summary(ResourceLocation)}
     * and applies {@link LineStyle#PLAIN} on a wrapper: {@code test:origin} (unordered marks 0 to 2, not a bit mask)
     * sums up as "0, 1, 2" instead of "2", built-in shapes keep their text and plain style, and a shape overriding
     * {@code summary} is called and keeps any colour it sets itself (B-114, H7).
     */
    @Test
    void shapeSummaryUsesTheShapesOwnSummary() {
        final Quale origin = TestQualia.quale("p:origin", "{\"format\":1,\"shape\":\"test:origin\",\"carriers\":[\"item\"],\"name\":\"Origin\"}");
        final Component originLine = Lines.shapeSummary(origin);
        assertEquals("0, 1, 2", originLine.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(originLine));

        assertEquals("rough, fair, clean", Lines.shapeSummary(CUT).getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(Lines.shapeSummary(CUT)));
        assertEquals("a, b, weak, strong", Lines.shapeSummary(MARKS).getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(Lines.shapeSummary(MARKS)));
        assertEquals("from 0% to 100%", Lines.shapeSummary(PURITY).getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(Lines.shapeSummary(PURITY)));

        final dev.acemagex.qualia.api.Shape base = PURITY.shape();
        final dev.acemagex.qualia.api.Shape custom = new dev.acemagex.qualia.api.Shape() {
            @Override public ResourceLocation type() { return TestQualia.id("test:custom_summary"); }
            @Override public com.google.gson.JsonObject settings() { return new com.google.gson.JsonObject(); }
            @Override public int min() { return base.min(); }
            @Override public int max() { return base.max(); }
            @Override public boolean ordered() { return base.ordered(); }
            @Override public double read(final int stored) { return base.read(stored); }
            @Override public java.util.OptionalInt fromNumber(final double n) { return base.fromNumber(n); }
            @Override public java.util.OptionalInt fromScore(final double s) { return base.fromScore(s); }
            @Override public java.util.Set<String> combines() { return base.combines(); }
            @Override public int combine(final dev.acemagex.qualia.api.Combining c, final List<dev.acemagex.qualia.api.Portion> p) { return base.combine(c, p); }
            @Override public Component display(final ResourceLocation q, final int stored) { return base.display(q, stored); }
            @Override public com.mojang.serialization.DataResult<Integer> parse(final com.google.gson.JsonElement w) { return base.parse(w); }
            @Override public com.google.gson.JsonElement written(final int stored) { return base.written(stored); }
            @Override public Component summary(final ResourceLocation q) {
                return Component.literal("custom").append(Component.literal("!").withStyle(ChatFormatting.AQUA));
            }
        };
        final Quale q = new Quale(TestQualia.id("p:custom"), custom, 0, java.util.Set.of(dev.acemagex.qualia.api.Carrier.ITEM), java.util.Optional.empty(),
                Component.literal("Custom"), java.util.Optional.empty(), List.of(), new com.google.gson.JsonObject());
        final Component styled = Lines.shapeSummary(q);
        assertEquals("custom!", styled.getString());
        assertEquals(TextColor.fromLegacyFormat(LineStyle.PLAIN), colourOf(styled));
        final Component inner = styled.getSiblings().get(0);
        assertNull(colourOf(inner), "the shape's summary itself is not restyled");
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.AQUA), colourOf(inner.getSiblings().get(0)));
    }
}
