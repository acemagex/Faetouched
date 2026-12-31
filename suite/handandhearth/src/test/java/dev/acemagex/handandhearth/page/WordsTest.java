package dev.acemagex.handandhearth.page;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.handandhearth.data.Read;
import dev.acemagex.handandhearth.host.HostEntity.Store;
import dev.acemagex.handandhearth.host.Telling;
import dev.acemagex.handandhearth.page.Page.Want;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lasting;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalLong;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The lines of a page and of Jade as a player reads them in English. */
class WordsTest {

    private static final OptionalLong OPEN = OptionalLong.empty();
    private static Language before;

    @BeforeAll
    static void english() throws IOException {
        final JsonObject words = JsonParser.parseString(Files.readString(Path.of(System.getProperty("handandhearth.data"), "../assets/handandhearth/lang/en_us.json"))).getAsJsonObject();
        before = Language.getInstance();
        Language.inject(new Language() {
            @Override
            public String getOrDefault(final String key, final String otherwise) {
                return words.has(key) ? words.get(key).getAsString() : otherwise;
            }

            @Override
            public boolean has(final String key) {
                return words.has(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(final FormattedText text) {
                return FormattedCharSequence.EMPTY;
            }
        });
    }

    @AfterAll
    static void back() {
        Language.inject(before);
    }

    private static List<String> stage(final String process, final int stage) {
        final Page<String> page = Page.all(Read.shipped().data()).stream().filter(p -> p.process().getPath().equals(process)).findFirst().orElseThrow();
        return Words.step(page.process(), page.steps().get(stage)).stream().map(Component::getString).toList();
    }

    private static String with(final When... when) {
        return Words.want(new Want.Takes(new Lasting("minutes", OptionalLong.of(5), OPEN), List.of(when), false)).getString();
    }

    @Test
    void aStageOfTheTrialsReadsWell() {
        assertEquals(List.of("Raw", "3 of Salt", "Becomes Salted"), stage("trial_salting", 0));
        assertEquals(List.of("Salted", "at most 5 min", "Too much: becomes Tough"), stage("trial_salting", 1));
        assertEquals(List.of("Tough"), stage("trial_salting", 2));
        assertEquals(List.of("Raw", "1 to 2 min at best with Heat at least 80", "Too much: becomes Burnt"), stage("trial_simmer", 0));
        assertEquals(List.of("Spinning", "10 to 30 s with Spin", "Too much: becomes Snarled"), stage("trial_spinning", 0));
        assertEquals(List.of("Drying", "8 hour(s) of the day at best", "Becomes Dry"), stage("trial_drying", 0));
    }

    private static String off(final String process, final int stage, final Fit fit) {
        final Page<String> page = Page.all(Read.shipped().data()).stream().filter(p -> p.process().getPath().equals(process)).findFirst().orElseThrow();
        return Words.off(page.process(), page.steps().get(stage), fit).getString();
    }

    /** As the station itself says it. */
    @Test
    void whatComesOffSaysHowItStoodWhereThatCanBeOneWayOrAnother() {
        assertEquals(Telling.stands("handandhearth:trial_salting", "salted", Fit.RIGHT).getString(), off("trial_salting", 1, Fit.RIGHT));
        assertEquals("Tough", off("trial_salting", 2, Fit.RIGHT));
        assertEquals("Salted", off("trial_salting", 1, Fit.TOO_LITTLE));
    }

    @Test
    void whatAStageGivesOffIsSaid() {
        assertEquals("Gives off Smoke", Words.air(Component.literal("Smoke"), false).getString());
        assertEquals("Gives off Smoke, which spoils it if it can't get out", Words.air(Component.literal("Smoke"), true).getString());
    }

    @Test
    void eachConditionHasItsWords() {
        assertEquals("5 min", with());
        assertEquals("5 min with no Rain", with(new When("rain", Span.NONE)));
        assertEquals("5 min with Heat at most 7.5", with(new When("heat", new Span(Long.MIN_VALUE, 7_500))));
        assertEquals("5 min with Heat from 3 to 9 and Sun and no Rain", with(new When("heat", new Span(3_000, 9_000)), new When("sun", Span.ANY), new When("rain", Span.NONE)));
    }

    @Test
    void amountsAndWhatIsLackingToo() {
        assertEquals("2.5 to 3 of Salt", Words.want(new Want.Eats("salt", OptionalLong.of(2_500), OptionalLong.of(3_000), List.of())).getString());
        assertEquals("3 of Salt", Words.want(new Want.Eats("salt", OptionalLong.of(3_000), OptionalLong.of(3_000), List.of())).getString());
        assertEquals("at most 4 min without Mulberry leaves", Words.want(new Want.Lacks(List.of("mulberry_leaves"), new Lasting("minutes", OPEN, OptionalLong.of(4)), List.of(), false)).getString());
        assertEquals("at most 4 min at worst without Leaves or Water with Heat at least 3", Words.want(new Want.Lacks(List.of("leaves", "water"), new Lasting("minutes", OPEN, OptionalLong.of(4)),
                List.of(new When("heat", new Span(3_000, Long.MAX_VALUE))), true)).getString());
        assertEquals("at most 4 min at worst", Words.want(new Want.Takes(new Lasting("minutes", OPEN, OptionalLong.of(4)), List.of(), true)).getString());
        assertEquals("1000000000.5 of Salt", Words.want(new Want.Eats("salt", OptionalLong.of(1_000_000_000_500L), OPEN, List.of())).getString());
        assertEquals("3 of Salt over 10 min", Words.want(new Want.Over(new Want.Eats("salt", OptionalLong.of(3_000), OPEN, List.of()), new Lasting("minutes", OptionalLong.of(10), OPEN), false)).getString());
        assertEquals("3 of Salt, stages before included", Words.want(new Want.Carried(new Want.Eats("salt", OptionalLong.of(3_000), OPEN, List.of()))).getString());
    }

    @Test
    void whatAStationHasIsToldDownToATenth() {
        assertEquals("Fuel: 74.9 of 8000", Telling.store(new Store("fuel", 74_999, 8_000_000)).getString());
        assertEquals("Heat: 20", Telling.store(new Store("heat", 20_000, 0)).getString());
        assertEquals("Heat: -5.1", Telling.store(new Store("heat", -5_001, 0)).getString());
    }
}
