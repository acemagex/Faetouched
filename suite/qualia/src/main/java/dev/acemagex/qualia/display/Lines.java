package dev.acemagex.qualia.display;

import com.google.gson.JsonElement;
import dev.acemagex.qualia.api.Band;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.QualeValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * The formatter: a carrier's values as lines, the one place the tooltip, Jade, the commands and scripts take them from
 * (suite/qualia/docs/display.md). A line is an unstyled root with coloured children, since Jade strips a line's root
 * colour and keeps its children's: the quale's name in its colour (grey when its file gives none), the separator, the
 * value in its band's colour, and a triangle beside a good or a bad value.
 */
public final class Lines {

    private Lines() {
    }

    /** Declared values first, in the order given (quale ID order), then the unknown ones, in ID order. */
    public static List<Component> lines(final List<QualeValue> declared, final Map<ResourceLocation, Integer> unknown) {
        final List<Component> out = new ArrayList<>(declared.size() + unknown.size());
        for (final QualeValue v : declared) out.add(line(v));
        unknown.forEach((id, stored) -> out.add(unknownLine(id, stored)));
        return out;
    }

    /** One declared value's line. */
    public static Component line(final QualeValue v) {
        final Optional<Band> band = v.quale().band(v.value());
        final ChatFormatting colour = band.map(Lines::colour).orElse(LineStyle.PLAIN);
        final MutableComponent line = Component.empty();
        line.append(v.quale().colour()
                .map(c -> v.quale().name().copy().withStyle(s -> s.withColor(c)))
                // no colour in the file: the plain colour on a wrapper, so a name's own colour (a text component's) stays
                .orElseGet(() -> Component.empty().withStyle(LineStyle.NAME).append(v.quale().name())));
        line.append(Component.translatableWithFallback("qualia.line.separator", ": ").withStyle(LineStyle.SEPARATOR));
        // The value's colour goes on a wrapper around the shape's text, never on the text itself, so a part a shape
        // colours itself keeps its colour.
        line.append(Component.empty().withStyle(colour).append(v.display()));
        band.flatMap(Lines::mark).ifPresent(mark -> line.append(Component.literal(mark).withStyle(colour)));
        return line;
    }

    /**
     * A recipe's demand (0.8.0): "Purity: 90 or more ▲", the name in its colour, the written value in its band's colour
     * with its mark, then the test in words. {@code stored} has no value: "Purity: any grade" or "Purity: plain". With
     * no declared quale, the ID and the value as written, dim.
     */
    public static Component demand(final Optional<Quale> quale, final ResourceLocation id, final String test, final JsonElement written) {
        if (quale.isEmpty()) {
            return Component.empty().append(Component.translatableWithFallback("qualia.demand.unknown", "%s: %s %s", id.toString(), test, written.toString()).withStyle(LineStyle.UNKNOWN));
        }
        final Quale q = quale.get();
        final MutableComponent line = Component.empty();
        line.append(name(q));
        line.append(Component.translatableWithFallback("qualia.line.separator", ": ").withStyle(LineStyle.SEPARATOR));
        if ("stored".equals(test)) {
            final boolean want = written.isJsonPrimitive() && written.getAsJsonPrimitive().isBoolean() && written.getAsBoolean();
            line.append(want ? Component.translatableWithFallback("qualia.demand.stored.true", "any grade").withStyle(LineStyle.PLAIN)
                    : Component.translatableWithFallback("qualia.demand.stored.false", "plain").withStyle(LineStyle.PLAIN));
            return line;
        }
        final Optional<Integer> stored = q.shape().parse(written).result();
        final Optional<Band> band = stored.flatMap(q::band);
        final ChatFormatting colour = band.map(Lines::colour).orElse(LineStyle.PLAIN);
        final Component value = stored.<Component>map(s -> q.shape().display(q.id(), s)).orElseGet(() -> Component.literal(written.toString()));
        final Component shown = Component.empty().withStyle(colour).append(value);
        final String key = "qualia.demand." + test;
        final Component phrase = switch (test) {
            case "at_least" -> Component.translatableWithFallback(key, "%s or more", shown);
            case "at_most" -> Component.translatableWithFallback(key, "%s or less", shown);
            case "exactly" -> Component.translatableWithFallback(key, "exactly %s", shown);
            case "has" -> Component.translatableWithFallback(key, "with %s", shown);
            case "lacks" -> Component.translatableWithFallback(key, "without %s", shown);
            default -> Component.translatableWithFallback("qualia.demand.other", "%s %s", test, shown);
        };
        line.append(Component.empty().withStyle(LineStyle.PLAIN).append(phrase));
        band.flatMap(Lines::mark).ifPresent(mark -> line.append(Component.literal(mark).withStyle(colour)));
        return line;
    }

    /**
     * What a carry rule's entry keeps (0.8.0): "Purity: lowest of the inputs, less 5". The aggregate in words, the inputs,
     * {@code through} in words, or a fixed value, or a formula named only by the fact that it is one.
     */
    public static Component carry(final Quale q, final String how, final String fallback, final List<Component> inputs, final Optional<Component> through) {
        final MutableComponent line = Component.empty();
        line.append(name(q));
        line.append(Component.translatableWithFallback("qualia.line.separator", ": ").withStyle(LineStyle.SEPARATOR));
        final MutableComponent list = Component.empty();
        for (int i = 0; i < inputs.size(); i++) {
            if (i > 0) list.append(Component.literal(", "));
            list.append(inputs.get(i));
        }
        final MutableComponent rest = Component.empty().withStyle(LineStyle.PLAIN);
        rest.append(Component.translatableWithFallback("qualia.carry." + how, fallback, list));
        through.ifPresent(t -> rest.append(Component.literal(", ")).append(t));
        line.append(rest);
        return line;
    }

    /** A carry entry that sets a fixed value (0.8.0): "Grit: set to fine". */
    public static Component carrySet(final Quale q, final int stored) {
        final MutableComponent line = Component.empty();
        line.append(name(q));
        line.append(Component.translatableWithFallback("qualia.line.separator", ": ").withStyle(LineStyle.SEPARATOR));
        line.append(Component.empty().withStyle(LineStyle.PLAIN).append(Component.translatableWithFallback("qualia.carry.set", "set to %s", q.shape().display(q.id(), stored))));
        return line;
    }

    /** A carry entry computed from a formula (0.8.0): "Purity: worked out from the inputs". */
    public static Component carryNumber(final Quale q) {
        final MutableComponent line = Component.empty();
        line.append(name(q));
        line.append(Component.translatableWithFallback("qualia.line.separator", ": ").withStyle(LineStyle.SEPARATOR));
        line.append(Component.translatableWithFallback("qualia.carry.number", "worked out from the inputs").withStyle(LineStyle.PLAIN));
        return line;
    }

    /**
     * A quale's shape in words (0.8.0; since 0.9.0 from {@link dev.acemagex.qualia.api.Shape#summary}), for an info
     * page, styled with the line's plain colour on a wrapper so any colour the shape sets itself stays.
     */
    public static Component shapeSummary(final Quale q) {
        return Component.empty().withStyle(LineStyle.PLAIN).append(q.shape().summary(q.id()));
    }

    /** A quale's name in its colour, or plain grey on a wrapper (as a value line draws it). */
    public static Component name(final Quale q) {
        return q.colour()
                .map(c -> (Component) q.name().copy().withStyle(st -> st.withColor(c)))
                .orElseGet(() -> Component.empty().withStyle(LineStyle.NAME).append(q.name()));
    }

    /** A value no declared quale reads here: its ID and raw stored number, dim. */
    public static Component unknownLine(final ResourceLocation id, final int stored) {
        return Component.empty().append(Component.translatableWithFallback("qualia.line.unknown", "%s: %s", id.toString(), stored).withStyle(LineStyle.UNKNOWN));
    }

    /** The colour of a band. */
    public static ChatFormatting colour(final Band band) {
        return switch (band) {
            case BAD -> LineStyle.BAD;
            case MIDDLE -> LineStyle.MIDDLE;
            case GOOD -> LineStyle.GOOD;
        };
    }

    /** The mark beside a value in a band: a triangle for good and bad, none for middle. */
    public static Optional<String> mark(final Band band) {
        return switch (band) {
            case BAD -> Optional.of(LineStyle.BAD_MARK);
            case MIDDLE -> Optional.empty();
            case GOOD -> Optional.of(LineStyle.GOOD_MARK);
        };
    }
}
