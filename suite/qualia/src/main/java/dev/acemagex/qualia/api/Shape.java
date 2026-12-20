package dev.acemagex.qualia.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.RuleReader;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The kind of value a quale holds, with its settings: what a {@link ShapeType} reads from a quale file's
 * {@code shape}. Everything Qualia does with a value goes through these members, by name: Qualia never asks what kind
 * of shape it holds.
 *
 * <p>A value is always stored as a whole number from {@link #min()} to {@link #max()}. Every shape keeps two rules:
 * <b>what is shown is what is stored</b> (never more precision stored than {@link #display} shows, so two values that
 * read the same are the same), and <b>landing on the stored form rounds down</b>, toward the lower stored number
 * (never toward zero). Implementations are immutable.
 *
 * <p>The names in {@link #tests()} and {@link #writes()} must not be reserved ({@link #reserved(String)}: Qualia's
 * {@link #RESERVED} and Heddle's {@link RuleReader#RESERVED} and {@link RuleReader#RESERVED_PREFIX}): Heddle and
 * Qualia's rule types read those as their own settings, and a quale file whose shape offers one is refused.
 */
public interface Shape {

    /**
     * Qualia's own names a shape may not use for a test or a write mode (Heddle's are {@link RuleReader#RESERVED} and
     * {@link RuleReader#RESERVED_PREFIX}; check both with {@link #reserved(String)}). Since 0.8.0 also {@code stored},
     * the recipe ingredient's own test (whether a stack carries any value for the quale); since 0.9.0 {@code type} and
     * {@code reason} moved to {@link RuleReader#RESERVED} and {@code subject} is listed here too.
     */
    Set<String> RESERVED = Set.of("quale", "carrier", "mode", "value", "score", "outputs", "stored", "subject");

    /** Since 0.9.0: whether a name is taken: Heddle's ({@link RuleReader#reserved}) or Qualia's ({@link #RESERVED}); false for null. */
    static boolean reserved(@Nullable final String name) {
        return name != null && (RuleReader.reserved(name) || RESERVED.contains(name));
    }

    /** The shape type's ID ({@code qualia:levels}). */
    ResourceLocation type();

    /** The settings it was read from, {@code type} included: synced to clients, which read them again. */
    JsonObject settings();

    /** The lowest stored value. */
    int min();

    /** The highest stored value. */
    int max();

    /**
     * Whether stored values are in the shape's order (a higher number is "more"). An unordered shape offers only
     * {@code exactly} among the ordered tests by default, and takes no {@code bands}.
     */
    boolean ordered();

    /** The value as a number, for Heddle's quantities: a level's position, a percentage, a number's value. */
    double read(int stored);

    /** A number back onto the stored form (rounded down, then landed), or empty when the shape has no way back. */
    OptionalInt fromNumber(double number);

    /** A score from 0 to 1 onto the stored form (rounded down), or empty when the shape has none. */
    OptionalInt fromScore(double score);

    /**
     * What every write and every combine passes a value through: the stored values the shape allows. The default holds
     * it between {@link #min()} and {@link #max()}.
     */
    default int land(final int stored) {
        return Math.max(min(), Math.min(max(), stored));
    }

    /** The names of the combine rules this shape accepts. */
    Set<String> combines();

    /** Whether a rule takes a minimum share. By default every rule the shape accepts but {@code weighted}. */
    default boolean allowsMinShare(final String rule) {
        return combines().contains(rule) && !Combines.WEIGHTED.equals(rule);
    }

    /**
     * Combines any number of portions (at least one) into one stored value, already landed, under the rule and its
     * share; one call for the whole list, so a rule that rounds rounds once.
     *
     * @throws IllegalArgumentException for a rule not in {@link #combines()}, a share the rule does not take, or no portions
     */
    int combine(Combining combining, List<Portion> portions);

    /**
     * The text of a value, exactly what is stored, and nothing around it (the quale's name, colour and band are drawn
     * by the caller).
     *
     * @param quale the quale the value belongs to, for shapes whose text is translated per quale
     */
    Component display(ResourceLocation quale, int stored);

    /** A value as data writes it ("fair", 70, 2.5) onto the stored form; refused when the shape cannot store it exactly. */
    DataResult<Integer> parse(JsonElement written);

    /** A stored value in the form data writes it; {@code parse(written(v))} gives {@code v} back. */
    JsonElement written(int stored);

    /**
     * Since 0.9.0: the stored values a picker offers by name, in order: a levels shape's steps, each label of a labels
     * shape (one value per label). Empty for a shape whose values are a range (a percentage, a number).
     */
    default List<Integer> namedValues() {
        return List.of();
    }

    /**
     * Since 0.9.0: the shape in words for an info page, unstyled: its named values listed ("rough, fair, clean"), else
     * every value when it has at most eight ("0, 1, 2"), else its range ("from 0 to 100"). The default works from
     * {@link #namedValues()}, {@link #min()}, {@link #max()} and {@link #display}, counting the values in {@code long}
     * arithmetic so bounds billions apart give a range; a shape may say it better.
     *
     * @param quale the quale the shape belongs to, passed to {@link #display}
     */
    default Component summary(final ResourceLocation quale) {
        final List<Integer> named = namedValues();
        if (!named.isEmpty()) {
            final MutableComponent list = Component.empty();
            for (int i = 0; i < named.size(); i++) {
                if (i > 0) list.append(Component.literal(", "));
                list.append(display(quale, named.get(i)));
            }
            return list;
        }
        final long lo = min();
        final long hi = max();
        if (hi >= lo && hi - lo < 8L) {
            final MutableComponent list = Component.empty();
            for (long v = lo; v <= hi; v++) {
                if (v > lo) list.append(Component.literal(", "));
                list.append(display(quale, (int) v));
            }
            return list;
        }
        return Component.translatableWithFallback("qualia.shape.range", "from %s to %s", display(quale, min()), display(quale, max()));
    }

    /** The test names a condition may use: {@code at_least}, {@code at_most}, {@code exactly}, or {@code exactly} alone when unordered. */
    default Set<String> tests() {
        return ordered() ? Set.of("at_least", "at_most", "exactly") : Set.of("exactly");
    }

    /** Reads a test's written value once, into a predicate on stored values; refused for a name not offered or a bad value. */
    default DataResult<IntPredicate> test(final String name, final JsonElement written) {
        if (!tests().contains(name)) return DataResult.error(() -> "the shape " + type() + " offers the tests " + tests().stream().sorted().toList() + ", not \"" + name + "\"");
        return parse(written).map(want -> switch (name) {
            case "at_least" -> (IntPredicate) v -> v >= want;
            case "at_most" -> v -> v <= want;
            default -> v -> v == want;
        });
    }

    /** The write modes this shape accepts: {@code replace} by default. */
    default Set<String> writes() {
        return Set.of("replace");
    }

    /**
     * Reads a written value once, knowing the mode, into the change it makes to a stored value (Qualia lands the
     * result); refused for a mode not offered or a value that mode cannot take.
     */
    default DataResult<IntUnaryOperator> write(final String mode, final JsonElement written) {
        if (!writes().contains(mode)) return DataResult.error(() -> "the shape " + type() + " offers the write modes " + writes().stream().sorted().toList() + ", not \"" + mode + "\"");
        return parse(written).map(given -> (IntUnaryOperator) current -> given);
    }
}
