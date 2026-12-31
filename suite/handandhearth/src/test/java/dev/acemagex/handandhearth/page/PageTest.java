package dev.acemagex.handandhearth.page;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import net.minecraft.resources.ResourceLocation;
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

    /** A heap that only stores is no way to make a thing. */
    @Test
    void whatOnlyLiesThereHasNoPage() {
        assertEquals(0, pages("{ \"name\": \"lying\", \"lift\": { \"right\": { \"item\": \"egg\" } } }").size());
        assertEquals(1, pages("{ \"name\": \"lying\", \"lift\": { \"right\": { \"item\": \"other\" } } }").size());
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
    void aPageTellsWhetherMachinesMayWork() {
        assertTrue(shipped("trial_salting").machines());
        final Read read = Read.of("{ \"format\": 1, \"machines\": false }", "{ \"format\": 1, \"at\": [\"test:station\"], \"takes\": \"egg\", \"stages\": [{ \"name\": \"one\" }] }");
        assertFalse(Page.all(read.data()).getFirst().machines());
    }

    /** A gas is no measure of time: how long it may gather depends on whether it gets out. */
    @Test
    void aGasIsNamedAndNotTimed() {
        final Step<String> on = only("{ \"name\": \"one\", \"falls\": [{ \"item\": \"mud\" }], \"doses\": [{ \"name\": \"bog\", \"gains\": 0.5, \"gives_off\": \"a:bog\", \"right\": { \"max\": 400 } }, { \"name\": \"air\", \"gains\": 1, \"gives_off\": \"a:air\" }] }").steps().getFirst();
        assertEquals(List.of(), on.wants());
        assertEquals(List.of(new Page.Air(ResourceLocation.parse("a:bog"), true), new Page.Air(ResourceLocation.parse("a:air"), false)), on.airs());
        assertEquals("mud", on.falls().orElseThrow().item());
        assertFalse(on.drops());
        assertTrue(on.machines());
        assertFalse(only("{ \"name\": \"one\", \"machines\": false, \"lift\": { \"right\": { \"item\": \"silk\" } } }").steps().getFirst().machines());
        assertTrue(only("{ \"name\": \"one\", \"drops\": true, \"lift\": { \"right\": { \"item\": \"silk\" } } }").steps().getFirst().drops());
    }

    @Test
    void whatIsEatenHasTwoEnds() {
        assertEquals(List.of(new Want.Eats("leaves", at(2_000), at(5_000), List.of())), wants("{ \"name\": \"food\", \"gains\": 1, \"eats\": \"leaves\", \"right\": { \"min\": 2, \"max\": 5 } }"));
    }

    /** A meal of ten minutes is told as one, a bite of less than a minute is not. */
    @Test
    void aLongMealSaysHowLong() {
        final Want eats = new Want.Eats("leaves", at(12_000), OPEN, List.of());
        assertEquals(List.of(new Want.Over(eats, new Lasting("minutes", at(10), OPEN), false)), wants("{ \"name\": \"food\", \"gains\": 0.001, \"eats\": \"leaves\", \"right\": { \"min\": 12 } }"));
        assertEquals(List.of(eats), wants("{ \"name\": \"food\", \"gains\": 0.011, \"eats\": \"leaves\", \"right\": { \"min\": 12 } }"));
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
        assertEquals(List.of(new Want.Lacks(List.of("leaves"), new Lasting("minutes", OPEN, at(8)), List.of(), true)),
                wants(EATS + "{ \"name\": \"hunger\", \"gains\": [{ \"add\": 1, \"short_of\": \"leaves\" }, { \"add\": -0.5 }], \"right\": { \"max\": 4800 } }"));
        // it gains by either and twice as much by both, and only in the sun
        assertEquals(List.of(new Want.Lacks(List.of("leaves", "wood"), new Lasting("minutes", OPEN, at(2)), List.of(new When("sun", Span.ANY)), true)),
                wants(EATS + "{ \"name\": \"fire\", \"gains\": 1, \"eats\": \"wood\" }, { \"name\": \"hunger\", \"gains\": [{ \"add\": 1, \"short_of\": \"leaves\", \"when\": { \"sun\": \"any\" } }, "
                        + "{ \"add\": 1, \"short_of\": \"wood\", \"when\": { \"sun\": \"any\" } }], \"right\": { \"max\": 4800 } }"));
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
    void aConditionIsAsWideAsItsLinesAllowTogether() {
        final String time = "{ \"name\": \"time\", \"gains\": [{ \"add\": 1, \"when\": { \"%s\": %s } }, { \"add\": 1, \"when\": { \"%s\": %s } }], \"right\": { \"min\": 4800 } }";
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(2), OPEN), List.of(new When("heat", new Span(5_000, 90_000))), true)),
                wants(time.formatted("heat", "{ \"min\": 5, \"max\": 70 }", "heat", "{ \"min\": 50, \"max\": 90 }")));
        // whatever the heat is, one of the two holds, or it is under 0 by one of them
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(4), OPEN), List.of(), true)), wants(time.formatted("heat", "{ \"max\": 49 }", "heat", "{ \"min\": 50 }")));
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(2), OPEN), List.of(new When("heat", new Span(0, Long.MAX_VALUE))), true)),
                wants(time.formatted("heat", "{ \"min\": 0 }", "heat", "{ \"min\": 10 }")), "a level may be under 0");
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(2), OPEN), List.of(), true)), wants(time.formatted("leaves", "{ \"min\": 0 }", "leaves", "\"any\"")), "a pool never is");
    }

    @Test
    void byDayAndByNightAreNeverAtOnce() {
        final Lasting apart = new Lasting("sun_hours", at(16), OPEN);
        final Lasting both = new Lasting("sun_hours", at(8), OPEN);
        assertEquals(List.of(new Want.Takes(apart, List.of(), true)), inTheSunAnd(1, "\"moon\": \"any\""));
        assertEquals(List.of(new Want.Takes(both, List.of(), true)), inTheSunAnd(1, "\"moon\": \"none\""), "by day there is no moon");
        assertEquals(List.of(new Want.Takes(both, List.of(), true)), inTheSunAnd(1, "\"rain\": \"any\""), "it may rain in the sun");
        // the second line never holds at all, however much it would add
        assertEquals(List.of(new Want.Takes(apart, List.of(new When("sun", Span.ANY)), true)), inTheSunAnd(5, "\"moon\": \"any\", \"sun\": \"any\""));
        assertEquals(List.of(new Want.Takes(apart, List.of(new When("rain", Span.ANY), new When("sun", Span.ANY)), true)),
                underTheSky("{ \"add\": 1, \"when\": { \"rain\": \"any\", \"sun\": \"any\" } }, { \"add\": 5, \"when\": { \"moon\": \"any\", \"sun\": \"any\" } }"), "and it takes nothing from what the other asks for");
        assertEquals(List.of(new Want.Takes(apart, List.of(new When("sun", Span.ANY)), true)),
                underTheSky("{ \"add\": 2, \"when\": { \"sun\": \"any\" } }, { \"add\": -1, \"when\": { \"moon\": \"none\" } }"), "what is lost without a moon is lost by day");
    }

    /** What a dose of 16 hours wants that gains one in the sun, and so much while this holds. */
    private static List<Want> inTheSunAnd(final int add, final String when) {
        return underTheSky("{ \"add\": 1, \"when\": { \"sun\": \"any\" } }, { \"add\": " + add + ", \"when\": { " + when + " } }");
    }

    /** What a dose of 16 hours wants with these gains, by the day clock: the sun is there by day alone, the moon by night alone. */
    private static List<Want> underTheSky(final String gains) {
        final Read read = Read.of("{ \"format\": 1, \"clock\": \"day\", \"readings\": { \"sun\": { \"is\": 0, \"only\": \"day\" }, \"moon\": { \"is\": 0, \"only\": \"night\" }, \"rain\": { \"is\": 0 } } }",
                "{ \"format\": 1, \"at\": [\"test:station\"], \"takes\": \"egg\", \"stages\": [{ \"name\": \"one\", \"doses\": [{ \"name\": \"time\", \"gains\": [" + gains + "], "
                        + "\"right\": { \"min\": 16000 } }] }] }");
        assertEquals(List.of(), read.errors);
        return Page.all(read.data()).getFirst().steps().getFirst().wants();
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
        // nor is it always short of leaves, nor always no hotter than 60 where it is 50 at least
        final List<Want> two = List.of(new Want.Takes(new Lasting("minutes", at(2), OPEN), List.of(), true));
        assertEquals(two, wants(EATS + "{ \"name\": \"time\", \"gains\": [{ \"add\": 2 }, { \"add\": -1, \"short_of\": \"leaves\" }], \"right\": { \"min\": 4800 } }"));
        assertEquals(List.of(new Want.Takes(new Lasting("minutes", at(2), OPEN), List.of(new When("heat", new Span(50_000, Long.MAX_VALUE))), true)),
                wants("{ \"name\": \"time\", \"gains\": [{ \"add\": 2, \"when\": { \"heat\": { \"min\": 50 } } }, { \"add\": -1, \"when\": { \"heat\": { \"min\": 40, \"max\": 60 } } }], \"right\": { \"min\": 4800 } }"));
    }

    @Test
    void whatCameAlongIsCountedIn() {
        final String soot = "{ \"name\": \"soot\", \"gains\": 1, \"right\": { \"max\": 4800 }, \"carries\": true }";
        final Want alone = takes("minutes", OPEN, at(4));
        final List<Step<String>> two = only("{ \"name\": \"one\", \"doses\": [" + soot + "], \"goes\": { \"too_much\": \"two\" } }, { \"name\": \"two\", \"doses\": [" + soot + "] }").steps();
        assertEquals(List.of(alone), two.getFirst().wants());
        assertEquals(List.of(new Want.Carried(alone)), two.get(1).wants());
        // the stage before it has no dose of this name
        assertEquals(List.of(alone), only("{ \"name\": \"one\", \"doses\": [{ \"name\": \"time\", \"gains\": 1, \"right\": { \"min\": 1 } }], \"goes\": { \"right\": \"two\" } }, { \"name\": \"two\", \"doses\": [" + soot + "] }").steps().get(1).wants());
        // one that has it never turns into this one: what a hand starts over begins with nothing
        assertEquals(List.of(alone), only("{ \"name\": \"one\", \"doses\": [" + soot + "] }, { \"name\": \"two\", \"doses\": [" + soot + "] }").steps().get(1).wants());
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

    /** All but the string that only lies in a heap. */
    @Test
    void everyShippedProcessHasAPageAtEachOfItsStations() {
        final var files = Read.shipped().data();
        final List<Page<String>> pages = Page.all(files);
        assertTrue(pages.stream().noneMatch(p -> p.process().getPath().equals("trial_lying")));
        assertEquals(files.processes().entrySet().stream().filter(e -> !e.getKey().getPath().equals("trial_lying")).mapToInt(e -> e.getValue().at().size()).sum(), pages.size());
        for (final Page<String> p : pages) assertTrue(files.processes().get(p.process()).at().contains(p.station()));
    }
}
