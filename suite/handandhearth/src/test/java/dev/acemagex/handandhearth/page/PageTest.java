package dev.acemagex.handandhearth.page;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.handandhearth.data.Read;
import dev.acemagex.handandhearth.page.Page.Step;
import dev.acemagex.handandhearth.page.Page.Stock;
import dev.acemagex.handandhearth.page.Page.Want;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lasting;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.When;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What a page says of a process is what the rules do with it. */
class PageTest {

    private static final OptionalLong OPEN = OptionalLong.empty();
    /** What goes short of leaves has to eat them, and this wants nothing by itself. */
    private static final String EATS = "{ \"name\": \"food\", \"gains\": 1, \"eats\": \"leaves\" }, ";

    private static OptionalLong at(final long number) {
        return OptionalLong.of(number);
    }

    private static Want takes(final String unit, final OptionalLong least, final OptionalLong most, final When... when) {
        return new Want.Takes(new Lasting(unit, least, most), List.of(when), false);
    }

    /** The one page there is of a shipped process. */
    private static Page<String> shipped(final String process) {
        final List<Page<String>> pages = Page.all(Read.shipped().data()).stream().filter(p -> p.process().getPath().equals(process)).toList();
        assertEquals(1, pages.size(), process);
        return pages.getFirst();
    }

    /** What the one stage of a process wants at a station with a pool and a level. */
    private static List<Want> wants(final String doses) {
        return only("{ \"name\": \"one\", \"doses\": [" + doses + "] }").steps().getFirst().wants();
    }

    private static Page<String> only(final String stages) {
        final List<Page<String>> pages = pages(stages);
        assertEquals(1, pages.size());
        return pages.getFirst();
    }

    private static List<Page<String>> pages(final String stages) {
        final Read read = Read.of("""
                {
                  "format": 1,
                  "readings": { "sun": { "is": 0 }, "rain": { "is": 0 } },
                  "pools": { "leaves": { "holds": 10, "fills": [{ "item": "leaf", "gives": 1 }] }, "bare": { "holds": 4 }, "wood": { "holds": 6, "fills": [{ "item": "log", "gives": 2 }] } },
                  "levels": { "heat": { "rises": 1, "falls": 1, "towards": [{ "to": 90, "when": { "wood": "any" } }, { "to": 20 }] } }
                }""", "{ \"format\": 1, \"at\": [\"test:station\"], \"takes\": \"egg\", \"stages\": [" + stages + "] }");
        assertEquals(List.of(), read.errors);
        return Page.all(read.data());
    }

    @Test
    void whatAPoolGivesIsWantedByTheAmount() {
        final Page<String> salting = shipped("trial_salting");
        assertEquals("trial_table", salting.station().getPath());
        assertEquals("minecraft:beef", salting.takes().orElseThrow().toString());
        assertEquals(List.of("raw", "salted", "tough"), salting.steps().stream().map(Step::name).toList());
        // it takes no more than three by itself, so there is no too much
        assertEquals(List.of(new Want.Eats("salt", at(3_000), OPEN, List.of())), salting.steps().getFirst().wants());
        assertEquals(Map.of(Fit.RIGHT, "salted"), salting.steps().getFirst().goes());
        assertEquals(Map.of(), salting.steps().getFirst().gives());
        assertEquals(List.of(takes("minutes", OPEN, at(5))), salting.steps().get(1).wants());
        assertEquals("minecraft:cooked_beef", salting.steps().get(1).gives().get(Fit.RIGHT).thing().item());
        assertEquals(List.of(), salting.steps().get(2).wants());
        final Stock<String> salt = salting.stocks().getFirst();
        assertEquals(List.of("salt"), salting.stocks().stream().map(Stock::pool).toList());
        assertEquals(8_000, salt.holds());
        assertEquals(List.of("minecraft:sugar", "minecraft:honey_bottle"), salt.fills().stream().map(f -> f.item().toString()).toList());
    }

    @Test
    void whatHurriesItIsLeftOutOfItsConditions() {
        // 24000 at 1 a tick and 2 more in the sun: 8000 ticks of the day clock at best
        assertEquals(List.of(new Want.Takes(new Lasting("sun_hours", at(8), OPEN), List.of(), true)), shipped("trial_drying").steps().getFirst().wants());
        // the lid only helps; no line gains without the heat
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(1), at(2)), List.of(new When("heat", new Span(80_000, Long.MAX_VALUE))), true)), shipped("trial_simmer").steps().getFirst().wants());
    }

    @Test
    void theFuelOfItsHeatIsShown() {
        final Page<String> simmer = shipped("trial_simmer");
        assertTrue(simmer.takes().isEmpty());
        assertEquals(16, simmer.mix().orElseThrow().most());
        assertEquals(List.of("fuel"), simmer.stocks().stream().map(Stock::pool).toList());
    }

    @Test
    void aHandleFillsAPoolToo() {
        final Stock<String> spin = shipped("trial_spinning").stocks().getFirst();
        assertEquals("spin", spin.pool());
        assertEquals(List.of(), spin.fills());
        assertEquals(Set.of("wheel"), spin.handles().keySet());
        assertEquals(List.of(takes("seconds", at(10), at(30), new When("spin", Span.ANY))), shipped("trial_spinning").steps().getFirst().wants());
    }

    @Test
    void whatBeginsByItselfTakesNothing() {
        final Page<String> growing = shipped("trial_growing");
        assertEquals(Optional.empty(), growing.takes());
        assertEquals(Optional.empty(), growing.mix());
        assertEquals(List.of(takes("minutes", at(1), OPEN, new When("wet", Span.ANY))), growing.steps().getFirst().wants());
    }

    @Test
    void aTimeIsNeverTooShortNorTooLong() {
        // 6000 at 3 a tick are there after 2000 ticks, and 12001 are passed after 4000
        final Want.Takes time = (Want.Takes) wants("{ \"name\": \"time\", \"gains\": 3, \"right\": { \"min\": 6000, \"max\": 12001 } }").getFirst();
        assertEquals(new Lasting("seconds", at(100), at(200)), time.time());
        final Want.Takes odd = (Want.Takes) wants("{ \"name\": \"time\", \"gains\": 1, \"right\": { \"min\": 0.001, \"max\": 0.999 } }").getFirst();
        assertEquals(new Lasting("seconds", at(1), at(0)), odd.time(), "a tick is too much already");
    }

    @Test
    void doingWithoutHasItsOwnWords() {
        // half of what it gains is lost all the while: 4800 at half a one a tick
        assertEquals(List.of(new Want.Lacks("leaves", new Lasting("minutes", OPEN, at(8)))),
                wants(EATS + "{ \"name\": \"hunger\", \"gains\": [{ \"add\": 1, \"short_of\": \"leaves\" }, { \"add\": -0.5 }], \"right\": { \"max\": 4800 } }"));
        // one line that gains though nothing is short: that is no want of leaves
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", OPEN, at(2)), List.of(), true)),
                wants(EATS + "{ \"name\": \"hunger\", \"gains\": [{ \"add\": 1, \"short_of\": \"leaves\" }, { \"add\": 1 }], \"right\": { \"max\": 4800 } }"));
    }

    @Test
    void onlyWhatEveryLineAsksForIsACondition() {
        // the sun hurries it, and it gains without
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(2), OPEN), List.of(new When("heat", Span.ANY)), true)),
                wants("{ \"name\": \"time\", \"gains\": [{ \"add\": 1, \"when\": { \"heat\": \"any\", \"sun\": \"any\" } }, { \"add\": 1, \"when\": { \"heat\": \"any\" } }], \"right\": { \"min\": 4800 } }"));
    }

    @Test
    void linesThatNeverHoldTogetherDoNotAddUp() {
        // one a tick in the sun and one out of it: never two
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(4), OPEN), List.of(), true)),
                wants("{ \"name\": \"time\", \"gains\": [{ \"add\": 1, \"when\": { \"sun\": \"any\" } }, { \"add\": 1, \"when\": { \"sun\": \"none\" } }], \"right\": { \"min\": 4800 } }"));
        // the faster of two ways, with what comes on top of it alone
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(1), OPEN), List.of(), true)),
                wants("{ \"name\": \"time\", \"gains\": [{ \"add\": 2, \"when\": { \"heat\": { \"max\": 49 } } }, { \"add\": 3, \"when\": { \"heat\": { \"min\": 50 } } }, { \"add\": 1, \"when\": { \"heat\": { \"min\": 50 }, \"sun\": \"any\" } }], \"right\": { \"min\": 4800 } }"));
    }

    @Test
    void whatIsAlwaysLostGoesOff() {
        // the rain takes nothing off as long as it is dry
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(4), OPEN), List.of(new When("sun", Span.ANY)), true)),
                wants("{ \"name\": \"time\", \"gains\": [{ \"add\": 2, \"when\": { \"sun\": \"any\" } }, { \"add\": -1, \"when\": { \"sun\": \"any\" } }, { \"add\": -5, \"when\": { \"rain\": \"any\" } }], \"right\": { \"min\": 4800 } }"));
        assertEquals(List.of(), wants("{ \"name\": \"time\", \"gains\": [{ \"add\": 1 }, { \"add\": -1 }], \"right\": { \"min\": 4800 } }"), "it never gains");
    }

    @Test
    void whatCameAlongIsCountedIn() {
        final String soot = "{ \"name\": \"soot\", \"gains\": 1, \"right\": { \"max\": 4800 }, \"carries\": true }";
        final Want alone = takes("minutes", OPEN, at(4));
        final List<Step<String>> two = only("{ \"name\": \"one\", \"doses\": [" + soot + "] }, { \"name\": \"two\", \"doses\": [" + soot + "] }").steps();
        assertEquals(List.of(alone), two.getFirst().wants());
        assertEquals(List.of(new Want.Carried(alone)), two.get(1).wants());
        // no stage before it has a dose of this name
        assertEquals(List.of(alone), only("{ \"name\": \"one\" }, { \"name\": \"two\", \"doses\": [" + soot + "] }").steps().get(1).wants());
    }

    @Test
    void aDoseThatIsRightWhateverHappensSaysNothing() {
        assertEquals(List.of(), wants("{ \"name\": \"time\", \"gains\": 1 }"));
        assertEquals(List.of(), wants("{ \"name\": \"time\", \"gains\": 1, \"right\": { \"max\": 50 }, \"most\": 50 }"));
        assertEquals(List.of(), wants("{ \"name\": \"time\", \"gains\": 1, \"right\": { \"min\": 0 } }"));
        assertEquals(List.of(), wants("{ \"name\": \"time\", \"gains\": -1, \"right\": { \"max\": 50 } }"));
    }

    @Test
    void onlyWhatAHandCanFillAndTheWorkGoesByIsAStock() {
        // the heat goes by wood; nothing fills the bare pool; the leaves are not asked for
        final Page<String> page = only("{ \"name\": \"one\", \"doses\": [{ \"name\": \"time\", \"gains\": [{ \"add\": 1, \"when\": { \"heat\": { \"min\": 5 }, \"bare\": \"none\", \"sun\": \"any\" } }] }] }");
        assertEquals(List.of("wood"), page.stocks().stream().map(Stock::pool).toList());
        assertEquals(List.of("leaves"), only("{ \"name\": \"one\", \"doses\": [{ \"name\": \"food\", \"gains\": 1, \"eats\": \"leaves\" }] }").stocks().stream().map(Stock::pool).toList());
        assertEquals(List.of(), only("{ \"name\": \"one\" }").stocks());
    }

    @Test
    void aLongProcessHasSeveralPages() {
        final StringBuilder stages = new StringBuilder("{ \"name\": \"s0\" }");
        for (int k = 1; k < 2 * Page.STEPS + 1; k++) stages.append(", { \"name\": \"s").append(k).append("\" }");
        final List<Page<String>> pages = pages(stages.toString());
        assertEquals(List.of(1, 2, 3), pages.stream().map(Page::part).toList());
        assertTrue(pages.stream().allMatch(p -> p.parts() == 3));
        assertEquals(List.of(Page.STEPS, Page.STEPS, 1), pages.stream().map(p -> p.steps().size()).toList());
        assertEquals("s" + Page.STEPS, pages.get(1).steps().getFirst().name());
        final StringBuilder full = new StringBuilder("{ \"name\": \"s0\" }");
        for (int k = 1; k < Page.STEPS; k++) full.append(", { \"name\": \"s").append(k).append("\" }");
        assertEquals(1, pages(full.toString()).size());
    }

    @Test
    void everyShippedProcessHasAPageAtEachOfItsStations() {
        final var files = Read.shipped().data();
        final List<Page<String>> pages = Page.all(files);
        assertEquals(files.processes().values().stream().mapToInt(p -> p.at().size()).sum(), pages.size());
        for (final Page<String> p : pages) assertTrue(files.processes().get(p.process()).at().contains(p.station()));
    }
}
