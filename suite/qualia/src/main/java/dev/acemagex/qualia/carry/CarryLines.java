package dev.acemagex.qualia.carry;

import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.display.Lines;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

/**
 * A carry rule described in words for a recipe viewer (0.8.0): one line per entry, built by the formatter, so the
 * viewer and the tooltip draw a quale the same way. "Purity: lowest of Iron Ingot, less 5".
 */
public final class CarryLines {

    private CarryLines() {
    }

    public static List<Component> lines(final CarryRule rule) {
        final List<Component> out = new ArrayList<>(rule.entries().size());
        for (final CarryRule.Entry e : rule.entries()) out.add(line(e));
        return out;
    }

    public static Component line(final CarryRule.Entry e) {
        if (e.value().isPresent()) return Lines.carrySet(e.quale(), e.value().getAsInt());
        if (e.number().isPresent()) return Lines.carryNumber(e.quale());
        final List<Component> inputs = new ArrayList<>(e.from().size());
        for (final Selector s : e.from()) inputs.add(name(s));
        final String how;
        final String fallback;
        if (e.pick() != CarryRule.Pick.NONE) {
            how = "pick";
            fallback = "one picked from %s";
        } else if (e.mean()) {
            how = "mean";
            fallback = "average of %s";
        } else {
            final String rule = e.combining().map(c -> c.rule()).orElse(Combines.WEIGHTED);
            how = rule;
            fallback = switch (rule) {
                case "lowest" -> "lowest of %s";
                case "highest" -> "highest of %s";
                case "weighted" -> "amount-weighted average of %s";
                case "union" -> "every label of %s";
                case "shared" -> "the labels shared by %s";
                default -> rule + " of %s";
            };
        }
        return Lines.carry(e.quale(), how, fallback, inputs, e.through().map(CarryLines::through));
    }

    private static Component through(final Through t) {
        if (t instanceof Through.Offset o) {
            final double v = o.offset();
            final String n = v == Math.rint(v) ? Long.toString(Math.round(Math.abs(v))) : Double.toString(Math.abs(v));
            return v < 0 ? Component.translatableWithFallback("qualia.carry.less", "less %s", n) : Component.translatableWithFallback("qualia.carry.plus", "plus %s", n);
        }
        return Component.translatableWithFallback("qualia.carry.curve", "through a curve");
    }

    /** An input selector's name: an item's or a fluid's own name, a tag as written, a slot's name, or "any input". */
    public static Component name(final Selector s) {
        return switch (s.match()) {
            case ANY -> Component.translatableWithFallback("qualia.carry.any", "any input");
            case TAG -> Component.literal("#" + s.id());
            case SLOT -> Component.literal(s.slot());
            case ID -> switch (s.kind()) {
                case ITEM -> BuiltInRegistries.ITEM.getOptional(s.id()).map(i -> (Component) i.getDescription()).orElse(Component.literal(s.id().toString()));
                case FLUID -> BuiltInRegistries.FLUID.getOptional(s.id()).map(f -> f.getFluidType().getDescription()).orElse(Component.literal(s.id().toString()));
                default -> Component.literal(s.id().toString());
            };
        };
    }

    /** Whether a rule says anything to show. */
    public static boolean shows(final Optional<CarryRule> rule) {
        return rule.isPresent() && !rule.get().entries().isEmpty();
    }
}
