package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.Drawing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The texts of a shown scene as they were last laid out (0.26.1): breaking lines and measuring rows is most of what a text
 * costs, and its words rarely change. A layout is made again when
 *
 * <ul>
 * <li>{@code basis} is another: what every width is read with (the language, the font);</li>
 * <li>the text has another width, row height, place of the rows, or margin;</li>
 * <li>its lines read otherwise, in words or in style. That is asked when the text is another object and after each put; on
 *     every frame only of a line whose words can change by themselves, as a key's name does in "Press [R]".</li>
 * </ul>
 *
 * <p>What a line read as is kept, not the line: a mod may hold on to it and append to it. {@code T} is a row of words as the
 * font takes it. Client thread. Internal.
 */
final class KeptLayouts<T> {

    /** A stretch of a line in one style: all that the font sees of it. */
    private record Piece(Style style, String words) { }

    /**
     * @param read     what each line read as when it was laid out
     * @param changing the places of the lines whose words can change by themselves
     * @param asked    whether {@code text} was read since the last put
     */
    private record Kept<T>(Drawing.Text text, Object basis, List<List<Piece>> read, List<Integer> changing, boolean asked, TextLayout<T> laid) { }

    private final Map<String, Kept<T>> kept = new HashMap<>();

    /** A text's layout: the one kept under its key if it still stands, else what {@code lay} gives. */
    TextLayout<T> of(final Drawing.Text text, final Object basis, final Function<Drawing.Text, TextLayout<T>> lay) {
        final Kept<T> k = kept.get(text.key());
        final boolean could = k != null && k.basis.equals(basis);
        if (could && k.asked && k.text == text && readsOn(k)) return k.laid;
        final List<List<Piece>> now = text.lines().stream().map(KeptLayouts::read).toList();
        final TextLayout<T> laid = could && TextLayout.alike(k.text, text) && k.read.equals(now) ? k.laid : lay.apply(text);
        final List<Integer> changing = new ArrayList<>();
        for (int i = 0; i < now.size(); i++) if (!steady(text.lines().get(i))) changing.add(i);
        kept.put(text.key(), new Kept<>(text, basis, now, List.copyOf(changing), true, laid));
        return laid;
    }

    /** Whether the lines that can change by themselves still read as they did. */
    private static boolean readsOn(final Kept<?> k) {
        for (final int i : k.changing) if (!read(k.text.lines().get(i)).equals(k.read.get(i))) return false;
        return true;
    }

    private static List<Piece> read(final Component line) {
        final List<Piece> out = new ArrayList<>();
        line.visit((style, words) -> {
            out.add(new Piece(style, words));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** A scene was put: forgets the texts it has no more, and reads the others once more. */
    void put(final Predicate<String> has) {
        kept.keySet().removeIf(has.negate());
        for (final String key : List.copyOf(kept.keySet())) readAgain(key);
    }

    /** One text was put: its lines are read once more, for a mod may have appended to one it holds. */
    void readAgain(final String key) {
        kept.computeIfPresent(key, (name, k) -> new Kept<>(k.text, k.basis, k.read, k.changing, false, k.laid));
    }

    void forget(final String key) {
        kept.remove(key);
    }

    int size() {
        return kept.size();
    }

    /** Whether a line reads the same for as long as the language is the same: words and translations, and nothing else. */
    static boolean steady(final Component c) {
        final boolean own = switch (c.getContents()) {
            case PlainTextContents p -> true;
            case TranslatableContents t -> {
                // NeoForge: a language file may give a whole component for a key, a key's name in it too
                if (Language.getInstance().getComponent(t.getKey()) != null) yield false;
                for (final Object arg : t.getArgs()) if (arg instanceof Component a && !steady(a)) yield false;
                yield true;
            }
            default -> false;
        };
        if (!own) return false;
        for (final Component s : c.getSiblings()) if (!steady(s)) return false;
        return true;
    }
}
