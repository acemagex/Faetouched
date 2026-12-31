package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * Helps a rule say itself ({@link Condition#says()}, {@link Quantity#says()}): the words of a type that brings none of
 * its own, and numbers as players read them. Since 0.36.0.
 *
 * <p>A type's own words, when its rule doesn't say more, are the translation {@code <namespace>.condition.<path>.says}
 * or {@code <namespace>.quantity.<path>.says} (a {@code /} in the path becomes a {@code .}); with no such translation,
 * its path as plain words: {@code mypack:near_fire} says "near fire". So a type a script registers is worded by one line
 * in the pack's language file.
 */
public final class RuleWords {

    private RuleWords() {
    }

    /** The words of a condition type, from its translation or its ID. */
    public static MutableComponent condition(final ResourceLocation type) {
        return ofType("condition", type);
    }

    /** The words of a quantity type, from its translation or its ID. */
    public static MutableComponent quantity(final ResourceLocation type) {
        return ofType("quantity", type);
    }

    /** A number without a needless {@code .0}: to two decimals, and below 1 to three digits, so a small one never reads as 0. */
    public static MutableComponent number(final double value) {
        final double size = Math.abs(value);
        if (value != 0.0 && !(size >= 1.0e-6 && size < 1.0e15)) return Component.literal(Double.toString(value));
        final BigDecimal exact = BigDecimal.valueOf(value);
        final BigDecimal said = size >= 1.0 ? exact.setScale(2, RoundingMode.HALF_UP) : exact.round(new MathContext(3, RoundingMode.HALF_UP));
        return Component.literal(said.stripTrailingZeros().toPlainString());
    }

    /** A share as a percentage: 0.1 as "10%". */
    public static MutableComponent percent(final double share) {
        return number(share * 100.0).append("%");
    }

    /** An ID's path as plain words: {@code rites/near_fire} as "near fire". */
    public static String plain(final String path) {
        return path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
    }

    private static MutableComponent ofType(final String kind, final ResourceLocation type) {
        return Component.translatableWithFallback(type.getNamespace() + "." + kind + "." + type.getPath().replace('/', '.') + ".says", plain(type.getPath()));
    }

    /** The words of the type a rule's JSON names; a bare name is Heddle's own. For a rule whose class says nothing. */
    static Component ofSource(final String kind, final JsonElement source) {
        if (source instanceof JsonObject o && o.get("type") != null && o.get("type").isJsonPrimitive()) {
            final String text = o.get("type").getAsString();
            final ResourceLocation id = text.indexOf(':') >= 0 ? ResourceLocation.tryParse(text) : ResourceLocation.tryBuild("heddle", text);
            if (id != null) return ofType(kind, id);
        }
        return Component.literal(String.valueOf(source));
    }
}
