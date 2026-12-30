package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.api.Page;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

/** A page's columns stand under one another, though its lines are plain words with spaces between them. */
class PageTextTest {

    /** Letters 6 wide and spaces 4, bold ones a pixel more, as in the game's own font. */
    private static final PageText.Letters FONT = new PageText.Letters() {
        @Override
        public int width(final Component words) {
            final int[] wide = {0};
            words.visit((style, s) -> {
                for (final char c : s.toCharArray()) wide[0] += (c == ' ' ? 4 : 6) + (style.isBold() ? 1 : 0);
                return Optional.empty();
            }, Style.EMPTY);
            return wide[0];
        }

        @Override
        public List<Component> split(final Component words, final int room) {
            final List<Component> out = new ArrayList<>();
            String line = "";
            for (final String word : words.getString().split(" ")) {
                final String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && width(Component.literal(longer)) > room) {
                    out.add(Component.literal(line));
                    line = word;
                } else line = longer;
            }
            if (!line.isEmpty()) out.add(Component.literal(line));
            return out;
        }
    };

    private static Component w(final String s) {
        return Component.literal(s);
    }

    /** How far from a line's left edge that word begins, in pixels. */
    private static int begins(final Component line, final String word) {
        final int[] at = {0};
        final int[] found = {-1};
        line.visit((style, s) -> {
            if (found[0] < 0 && s.equals(word)) found[0] = at[0];
            at[0] += FONT.width(Component.literal(s).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return found[0];
    }

    @Test
    void theColumnsStandUnderTheirHeads() {
        final PageText t = PageText.of(new Page(w("Staff"), List.of(w(""), w("now"), w("other")),
                List.of(List.of(w("Damage"), w("6"), w("8")), List.of(w("Mana"), w("12"), w("140")), List.of(w("Range"), w(""), w("9")))), 300, FONT);
        final int first = begins(t.heads().get(1), "now");
        final int second = begins(t.heads().get(1), "other");
        assertEquals(36 + PageBox.GAP, first, "the longest name is 36 wide");
        assertEquals(first, begins(t.rows().get(0), "6"));
        assertEquals(first, begins(t.rows().get(1), "12"));
        assertEquals(second, begins(t.rows().get(0), "8"));
        assertEquals(second, begins(t.rows().get(1), "140"));
        assertEquals(second, begins(t.rows().get(2), "9"), "an empty cell before it");
    }

    @Test
    void aLongCellGoesOnUnderItself() {
        final PageText t = PageText.of(new Page(w("Gem"), List.of(), List.of(List.of(w("a long name in many words"), w("7")), List.of(w("b"), w("8")))), 90, FONT);
        assertTrue(t.rows().size() > 2, "nothing was broken");
        assertEquals("b", t.rows().getLast().getString().split(" ")[0]);
        assertEquals(begins(t.rows().getFirst(), "7"), begins(t.rows().getLast(), "8"), "the numbers moved apart");
    }

    @Test
    void noLineIsWiderThanThePageNorThePageThanItsRoom() {
        final Page page = new Page(w("A title of more words than there is room for"), List.of(w("one"), w("two"), w("three")),
                List.of(List.of(w("words and words and words"), w("more and more"), w("12")), List.of(w("One cell that runs over the whole width of the page and on"))));
        for (final int room : new int[] {120, 143, 300}) {
            final PageText t = PageText.of(page, room, FONT);
            assertTrue(t.wide() <= room, t.wide() + " in a room of " + room);
            for (final List<Component> part : List.of(t.heads(), t.rows())) {
                for (final Component line : part) assertTrue(FONT.width(line) <= t.wide(), "\"" + line.getString() + "\" in " + t.wide());
            }
        }
    }

    @Test
    void anEmptyRowIsAnEmptyLine() {
        final PageText t = PageText.of(new Page(w("Gem"), List.of(), List.of(List.of(w("a")), List.of(w("")), List.of(w("b")))), 200, FONT);
        assertEquals(List.of("a", "", "b"), t.rows().stream().map(Component::getString).toList());
    }

    @Test
    void spacesMakeEveryWidth() {
        for (int wide = 12; wide < 80; wide++) assertEquals(wide, FONT.width(PageText.pad(wide, 4, 5)));
        assertEquals(10, FONT.width(PageText.pad(11, 4, 5)), "rather a pixel short than one too far");
        assertEquals(0, FONT.width(PageText.pad(0, 4, 5)));
        assertEquals(0, FONT.width(PageText.pad(-7, 4, 5)));
    }
}
