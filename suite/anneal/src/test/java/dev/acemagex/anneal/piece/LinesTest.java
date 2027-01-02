package dev.acemagex.anneal.piece;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The longest lines over the hotbar fit the game's own window: a line that is wider loses both its ends. */
class LinesTest {

    /** How wide the default window is, in the pixels the game's font counts in. */
    private static final int WINDOW = 427;
    /** A name longer than any that ships, since the works are the author's to name. */
    private static final String LONG = "Broadsword Blade";
    /** The game's own font: what is not 6 wide, the gap after it included. */
    private static final Map<Integer, String> WIDTHS = Map.of(2, "!',.:;i|", 3, "`l", 4, " \"()*I[]t{}", 5, "<>fk", 7, "@~");

    private static final JsonObject LANG = new JsonObject();

    /** Anneal's words, and Stint's: why a stroke was cut short is one of them. */
    @BeforeAll
    static void read() throws IOException {
        for (final String mod : List.of("anneal", "stint")) {
            try (Reader in = new InputStreamReader(LinesTest.class.getResourceAsStream("/assets/" + mod + "/lang/en_us.json"), StandardCharsets.UTF_8)) {
                JsonParser.parseReader(in).getAsJsonObject().entrySet().forEach(e -> LANG.add(e.getKey(), e.getValue()));
            }
        }
    }

    private static String say(final String key, final Object... with) {
        return String.format(LANG.get(key).getAsString(), with);
    }

    private static int width(final String line) {
        return line.chars().map(c -> WIDTHS.entrySet().stream().filter(e -> e.getValue().indexOf(c) >= 0).mapToInt(Map.Entry::getKey).findFirst().orElse(6)).sum();
    }

    private static void fits(final String line) {
        assertTrue(width(line) <= WINDOW, width(line) + " wide: " + line);
    }

    /** Measured in a client: this very line was 420 wide. */
    @Test
    void theFontIsMeasuredAsTheGameDoes() {
        assertEquals(420, width("Plain Blade finished, forged at 55% (at most 70% at this Purity), tempered to bronze"));
    }

    /** What is said after a plunge: the reason first, then what became of the piece, then the danger it is in. */
    @Test
    void aStrokeCutShortFitsWithEveryReasonAndDanger() {
        final List<String> dangers = List.of(say("anneal.danger.spent.cut"), say("anneal.danger.cracking.short", 3, 4));
        final List<String> reasons = LANG.keySet().stream().filter(key -> key.startsWith("stint.trace.stroke.")).toList();
        assertTrue(reasons.size() >= 5, "Stint names its reasons otherwise: " + reasons);
        for (final String reason : reasons) {
            final String why = say(reason);
            for (final String danger : dangers) {
                fits(say("anneal.quench.hardened.cut", why, 100) + ". " + danger);
                fits(say("anneal.quench.soft.cut", why, say("anneal.band.cherry")) + ". " + danger);
            }
            fits(say("anneal.quench.cracked.cut", why, 2, 4));
            fits(say("anneal.quench.cracked.near.cut", why, 3, 4));
        }
    }

    @Test
    void aWholeStrokeFitsWithEveryDanger() {
        for (final String danger : List.of(say("anneal.danger.spent.short"), say("anneal.danger.cracking.short", 3, 4))) {
            fits(say("anneal.quench.hardened", 100) + ". " + danger);
            fits(say("anneal.quench.soft", say("anneal.band.cherry")) + ". " + danger);
        }
        fits(say("anneal.quench.cracked.near", 3, 4));
    }

    @Test
    void aFinishedBladesLineFitsWithALongerName() {
        for (final String colour : List.of("straw", "bronze", "purple", "blue")) {
            fits(say("anneal.temper.finished", LONG, say("anneal.forging.best", 85, 85), say("anneal.temper." + colour)));
        }
        fits(say("anneal.strike.finished", LONG, say("anneal.forging.best", 85, 85)));
    }

    @Test
    void aPatternsLinesFit() {
        fits(say("anneal.pattern.unsuited", LONG + " Pattern"));
        fits(say("anneal.strike.shaped", LONG, 100, 100));
    }

    /** With one danger the long line fits, with two the shorter one does. */
    @Test
    void aLumpsLastLineFitsWithEveryDangerItCanName() {
        final String cracked = say("anneal.danger.cracking.short", 3, 4);
        for (final String key : List.of("anneal.strike.goes_on", "anneal.strike.goes_on.cold")) {
            for (final String burnt : List.of("burning", "doomed", "spent")) {
                final String burn = say("anneal.danger." + burnt + ".short");
                fits(say(key, "Pickaxe Head") + ". " + burn);
                fits(say(key + ".cut", LONG) + ". " + burn + ". " + cracked);
            }
            fits(say(key, LONG) + ". " + cracked);
        }
    }
}
