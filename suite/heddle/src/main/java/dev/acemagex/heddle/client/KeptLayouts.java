package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.Drawing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The texts of a shown scene as they were last laid out (0.26.1): breaking lines and measuring rows is most of what a text
 * costs, and its words rarely change. A layout is made again when
 *
 * <ul>
 * <li>the text is another in what a layout is made from: its lines, width, row height, place of the rows, or margin;</li>
 * <li>{@code basis} is another: what every width is read with (the language, the font);</li>
 * <li>a line says something else now. That is asked only of a line whose words can change by themselves, as a key's name
 *     does in "Press [R]".</li>
 * </ul>
 *
 * <p>{@code T} is a row of words as the font takes it. Client thread. Internal.
 */
final class KeptLayouts<T> {

    /** @param changing the lines whose words can change by themselves, and {@code said} what each said when laid out */
    private record Kept<T>(Drawing.Text text, Object basis, List<Component> changing, List<String> said, TextLayout<T> laid) {

        boolean stands(final Drawing.Text now, final Object basisNow) {
            if (!basis.equals(basisNow) || text != now && !TextLayout.alike(text, now)) return false;
            for (int i = 0; i < changing.size(); i++) if (!changing.get(i).getString().equals(said.get(i))) return false;
            return true;
        }
    }

    private final Map<String, Kept<T>> kept = new HashMap<>();

    /** A text's layout: the one kept under its key if it still stands, else what {@code lay} gives. */
    TextLayout<T> of(final Drawing.Text text, final Object basis, final Function<Drawing.Text, TextLayout<T>> lay) {
        final Kept<T> k = kept.get(text.key());
        if (k != null && k.stands(text, basis)) {
            // the same words in another object (moved, or put again): from now on it is known by itself
            if (k.text != text) kept.put(text.key(), new Kept<>(text, basis, k.changing, k.said, k.laid));
            return k.laid;
        }
        final List<Component> changing = new ArrayList<>();
        final List<String> said = new ArrayList<>();
        for (final Component line : text.lines()) {
            if (steady(line)) continue;
            changing.add(line);
            said.add(line.getString());
        }
        final TextLayout<T> laid = lay.apply(text);
        kept.put(text.key(), new Kept<>(text, basis, List.copyOf(changing), List.copyOf(said), laid));
        return laid;
    }

    /** Forgets the texts under other keys. */
    void retain(final Predicate<String> key) {
        kept.keySet().removeIf(key.negate());
    }

    int size() {
        return kept.size();
    }

    /** Whether a line says the same for as long as the language is the same: words and translations, and nothing else. */
    static boolean steady(final Component c) {
        final boolean own = switch (c.getContents()) {
            case PlainTextContents p -> true;
            case TranslatableContents t -> {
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
