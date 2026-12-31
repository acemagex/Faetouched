package dev.acemagex.handandhearth.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import dev.acemagex.handandhearth.data.Definitions.End;
import dev.acemagex.handandhearth.data.Definitions.Files;
import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.data.Definitions.Mixed;
import dev.acemagex.handandhearth.data.Definitions.Seen;
import dev.acemagex.handandhearth.data.Mix.There;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lift;
import dev.acemagex.handandhearth.rules.Reading;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.heddle.api.TimeClock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The mod's files: what loads, and that a mistake is refused by name with a reason a maker can act on. */
class DefinitionsTest {

    private static final ResourceLocation STATION = ResourceLocation.parse("test:station");
    private static final ResourceLocation P0 = ResourceLocation.parse("test:p0");

    /** A station with one of each, and a process that uses each. */
    private static final String FULL = """
            {
              "format": 1, "machines": false, "clock": "day",
              "readings": { "sun": { "is": { "type": "light" }, "only": "day" }, "rain": { "is": 0, "away": 0.5 } },
              "pools": { "leaves": { "holds": 10 }, "fuel": { "holds": 8.125, "drains": 0.001, "fills": [{ "item": "#test:logs", "gives": 0.5 }, { "item": "lava", "gives": 8, "leaves": "bucket" }] } },
              "levels": { "heat": { "starts": -5, "rises": 2, "falls": 0, "towards": [{ "to": "sun", "when": { "fuel": "any", "rain": "none" } }, { "to": 20 }] } }
            }""";
    private static final String USES = """
            {
              "format": 1, "at": ["test:station"], "takes": "egg", "away": 5000, "spoils_away": true,
              "stages": [
                { "name": "one", "doses": [
                    { "name": "food", "gains": [{ "add": 1.5, "when": { "heat": { "min": 3, "max": 9 }, "sun": { "min": 1 } } }], "eats": "leaves", "right": { "min": 5, "max": 7 }, "most": 9 },
                    { "name": "hunger", "gains": [{ "add": 1, "short_of": "leaves" }, { "add": -0.5 }], "carries": true } ],
                  "goes": { "right": "two", "too_much": "three" },
                  "lift": { "too_little": "refused", "right": { "item": "a", "count": 3, "then": "one", "run": { "type": "x" } }, "too_much": "piece" } },
                { "name": "two", "look": { "item": "chick" } }, { "name": "three" } ]
            }""";

    private static String plain(final String stages) {
        return "{ \"format\": 1, \"at\": [\"test:station\"], \"takes\": \"egg\", \"stages\": [" + stages + "] }";
    }

    private static String stage(final String rest) {
        return plain("{ \"name\": \"one\", " + rest + " }, { \"name\": \"two\" }");
    }

    /** One fault, one file refused, one line that names the file and says why. */
    private static void refused(final Read read, final String file, final String why) {
        assertEquals(1, read.errors.size(), why + ": " + read.errors);
        assertEquals(1, read.loaded.refused());
        final String line = read.errors.getFirst();
        assertTrue(line.startsWith("Hand and Hearth: " + file + " refused: "), line);
        assertTrue(line.contains(why), "\"" + why + "\" in: " + line);
    }

    private static void station(final String from, final String to, final String why) {
        assertEquals(1, FULL.split(java.util.regex.Pattern.quote(from), -1).length - 1, from);
        refused(Read.of(FULL.replace(from, to)), "station file test:station", why);
    }

    private static void process(final String from, final String to, final String why) {
        assertEquals(1, USES.split(java.util.regex.Pattern.quote(from), -1).length - 1, from);
        refused(Read.of(FULL, USES.replace(from, to)), "process file test:p0", why);
    }

    private static void refusedStage(final String rest, final String why) {
        refused(Read.of(FULL, stage(rest)), "process file test:p0", why);
    }

    // ---- what loads --------------------------------------------------------------------------------------------------------

    @Test
    void theShippedFilesLoad() {
        final Read read = Read.shipped();
        assertEquals(List.of(), read.errors);
        assertEquals(List.of(), read.warnings);
        assertEquals(7, read.data().stations().size());
        assertTrue(read.data().stations().values().stream().allMatch(StationFile::machines));
        assertEquals(12, read.data().processes().size());
    }

    @Test
    void everyKeyIsRead() {
        final Read read = Read.of(FULL, USES);
        assertEquals(List.of(), read.errors);
        final StationFile<String> s = read.data().stations().get(STATION);
        assertEquals(TimeClock.DAY, s.clock());
        assertFalse(s.machines());
        assertEquals(Reading.Only.DAY, s.station().readings().get("sun").only());
        assertTrue(s.station().readings().get("sun").away().isEmpty());
        assertEquals(500, s.station().readings().get("rain").away().orElseThrow());
        assertEquals(8125, s.station().pools().get("fuel").holds());
        assertEquals(1, s.station().pools().get("fuel").drains());
        assertEquals(Map.of("fuel", List.of(new StationFile.Fill<>(new What<String>(Either.right(ResourceLocation.parse("test:logs"))), 500, Optional.empty()),
                new StationFile.Fill<>(new What<>(Either.left("lava")), 8000, Optional.of("bucket")))), s.fills());
        final var heat = s.station().levels().get("heat");
        assertEquals(List.of(-5000L, 2000L, 0L), List.of(heat.starts(), heat.rises(), heat.falls()));
        assertEquals(Optional.of("sun"), heat.towards().get(0).reading());
        assertEquals(List.of(Span.ANY, Span.NONE), heat.towards().get(0).when().stream().map(w -> w.in()).toList());
        assertEquals(20_000, heat.towards().get(1).to());

        final ProcessFile<String> p = read.data().processes().get(P0);
        assertEquals(5000, p.process().away());
        assertTrue(p.process().spoils());
        final var one = p.process().stages().getFirst();
        assertEquals(new Span(5000, 7000), one.doses().get(0).right());
        assertEquals(9000, one.doses().get(0).most());
        assertEquals(Optional.of("leaves"), one.doses().get(0).eats());
        assertEquals(1500, one.doses().get(0).gains().getFirst().add());
        assertEquals(new Span(3000, 9000), one.doses().get(0).gains().getFirst().when().getFirst().in());
        assertEquals(Optional.of("leaves"), one.doses().get(1).gains().get(0).shortOf());
        assertTrue(one.doses().get(1).carries());
        assertEquals(Map.of(Fit.RIGHT, "two", Fit.TOO_MUCH, "three"), one.goes());
        assertEquals(new Lift.Refused<>(), one.lift().get(Fit.TOO_LITTLE));
        assertEquals(new Lift.Piece<>(), one.lift().get(Fit.TOO_MUCH));
        assertEquals(3, ((Lift.Gives<ProcessFile.Yield<String>>) one.lift().get(Fit.RIGHT)).thing().count());
        assertEquals(JsonParser.parseString("{ \"type\": \"x\" }"), read.loaded.runs().get(new End(P0, "one", Fit.RIGHT)));
        assertEquals(JsonParser.parseString("0"), read.loaded.readings().get(STATION).get("rain"));
        assertEquals(Map.of(new Seen(P0, "two"), JsonParser.parseString("{ \"item\": \"chick\" }")), read.loaded.looks());
    }

    /** The item itself goes before a tag of it, whichever pool comes first by name. */
    @Test
    void whatFillsAPoolIsFound() {
        final Read read = Read.of("""
                { "format": 1, "pools": { "ash": { "holds": 9, "fills": [{ "item": "#test:logs", "gives": 1 }] }, "fuel": { "holds": 9, "fills": [{ "item": "coal", "gives": 2 }, { "item": "log", "gives": 3 }] },
                  "salt": { "holds": 9 } } }""");
        assertEquals(List.of(), read.errors);
        final Predicate<ResourceLocation> logs = tag -> tag.equals(ResourceLocation.parse("test:logs"));
        assertEquals(List.of("fuel", "ash"), read.data().fillings(STATION, "log", logs).stream().map(Definitions.Filling::pool).toList());
        assertEquals(List.of("ash"), read.data().fillings(STATION, "plank", logs).stream().map(Definitions.Filling::pool).toList());
        assertEquals(List.of(2000L), read.data().fillings(STATION, "coal", tag -> false).stream().map(f -> f.fill().gives()).toList());
        assertEquals(List.of(), read.data().fillings(P0, "coal", tag -> false));
    }

    @Test
    void whatCannotFillAPoolIsRefused() {
        station("\"gives\": 8,", "\"gives\": 8.126,", "pools: fuel: fills: one lava is more than the pool holds");
        station("\"gives\": 8,", "\"gives\": 0,", "pools: fuel: fills: [1] gives: 0 is not from 0.001");
        station("\"leaves\": { \"holds\": 10 }", "\"leaves\": { \"holds\": 10, \"fills\": [{ \"item\": \"lava\", \"gives\": 1 }] }", "pools: leaves: fills: lava fills fuel already");
    }

    @Test
    void aLookThatCannotBeReadIsRefused() {
        process("\"look\": { \"item\": \"chick\" }", "\"look\": { \"type\": \"bad\" }", "stage two: look: a look names an item");
    }

    @Test
    void whatIsNotSaidHasItsDefault() {
        final Read read = Read.of("{ \"format\": 1 }", stage("\"doses\": [{ \"name\": \"time\", \"gains\": 1 }]"));
        assertEquals(List.of(), read.errors);
        assertEquals(TimeClock.GAME, read.data().stations().get(STATION).clock());
        final var p = read.data().processes().get(P0).process();
        assertEquals(Amount.NEVER, p.away());
        assertTrue(!p.spoils() && !p.byItself());
        final var time = p.stages().getFirst().doses().getFirst();
        assertEquals(Span.ALL, time.right());
        assertEquals(Amount.MOST, time.most());
        assertEquals(Amount.ONE, time.gains().getFirst().add());
        assertEquals(new Lift.Piece<>(), p.stages().getFirst().lifted(Fit.RIGHT));
        assertEquals(0, Read.of("{ \"format\": 1 }", stage("\"doses\": []").replace("\"takes\"", "\"away\": \"waits\", \"takes\"")).data().processes().get(P0).process().away());
    }

    /** A client gets everything it works a station out with, and none of the rules only the server runs. */
    @Test
    void aClientReadsTheSame() {
        for (final Read read : List.of(Read.of(FULL, USES), Read.shipped(), mixes(MIXES), Read.of("{ \"format\": 1 }", plain("{ \"name\": \"one\" }").replace("\"takes\": \"egg\", ", "")))) {
            same(read.data(), JsonOps.INSTANCE);
            same(read.data(), NbtOps.INSTANCE);
        }
    }

    private static <T> void same(final Definitions<String> data, final DynamicOps<T> ops) {
        final Codec<Definitions<String>> codec = Definitions.codec(Codec.STRING);
        final Definitions<String> sent = codec.parse(ops, codec.encodeStart(ops, data).getOrThrow()).getOrThrow();
        assertEquals(data.stations().keySet(), sent.stations().keySet());
        data.stations().forEach((id, s) -> assertEquals(new StationFile<>(s.clock(), s.station(), s.fills(), s.handles(), s.machines(), Map.of(), Optional.empty()), sent.stations().get(id)));
        assertEquals(data.processes().keySet(), sent.processes().keySet());
        data.processes().forEach((id, p) -> {
            final ProcessFile<String> got = sent.processes().get(id);
            assertEquals(p.at(), got.at());
            assertEquals(p.takes(), got.takes());
            assertEquals(p.mix(), got.mix());
            assertEquals(Map.of(), got.colours());
            assertEquals(p.process().away(), got.process().away());
            assertEquals(p.process().spoils(), got.process().spoils());
            assertEquals(p.process().byItself(), got.process().byItself());
            for (int i = 0; i < p.process().stages().size(); i++) {
                final var a = p.process().stages().get(i);
                final var b = got.process().stages().get(i);
                assertEquals(a.name(), b.name());
                assertEquals(a.doses(), b.doses());
                assertEquals(a.goes(), b.goes());
                assertEquals(a.lift().keySet(), b.lift().keySet());
                a.lift().forEach((fit, lift) -> assertEquals(lift instanceof Lift.Gives<ProcessFile.Yield<String>> g
                        ? new Lift.Gives<>(new ProcessFile.Yield<>(g.thing().things(), g.thing().pour(), Optional.empty()), g.then()) : lift, b.lift().get(fit)));
            }
        });
    }

    @Test
    void anItemGoesBeforeATag() {
        final String one = plain("{ \"name\": \"one\" }");
        final Read read = Read.of("{ \"format\": 1 }", one.replace("\"egg\"", "\"#test:eggs\""), one.replace("\"egg\"", "\"#test:all\""), one);
        assertEquals(List.of(), read.errors);
        assertEquals(Optional.of(ResourceLocation.parse("test:p2")), read.data().startedBy(STATION, "egg", tag -> true));
        assertEquals(Optional.of(P0), read.data().startedBy(STATION, "roe", tag -> true));
        assertEquals(Optional.of(ResourceLocation.parse("test:p1")), read.data().startedBy(STATION, "roe", tag -> tag.getPath().equals("all")));
        assertEquals(Optional.empty(), read.data().startedBy(STATION, "roe", tag -> false));
        assertEquals(Optional.empty(), read.data().startedBy(P0, "egg", tag -> true));
    }

    @Test
    void whatStartsByItselfStaysUnlessTheFileSays() {
        final Read read = Read.of("{ \"format\": 1 }", stage("\"doses\": [{ \"name\": \"time\", \"gains\": 1, \"right\": { \"min\": 5, \"max\": 9 } }], \"lift\": { \"right\": { \"item\": \"salt\" } }").replace("\"takes\": \"egg\", ", ""));
        assertEquals(List.of(), read.errors);
        final var one = read.data().processes().get(P0).process().stages().getFirst();
        assertEquals(new Lift.Refused<>(), one.lifted(Fit.TOO_LITTLE));
        assertEquals("salt", ((Lift.Gives<ProcessFile.Yield<String>>) one.lifted(Fit.RIGHT)).thing().item());
        assertEquals(new Lift.Refused<>(), one.lifted(Fit.TOO_MUCH));
    }

    @Test
    void conditionsAreAskedFirst() {
        final String off = "{ \"neoforge:conditions\": \"no\", \"format\": 7 }";
        assertEquals(List.of(), Read.of(off).errors);
        assertEquals(0, Read.of(off).data().stations().size());
        assertEquals(1, Read.of(FULL.replace("\"format\": 1,", "\"format\": 1, \"neoforge:conditions\": \"yes\",")).data().stations().size());
        station("\"format\": 1,", "\"format\": 1, \"neoforge:conditions\": \"odd\",", "neoforge:conditions: no such condition");
    }

    /** A stock that goes by the day is gone in a night asleep: allowed, and said. */
    @Test
    void aStockByTheDayIsRemarkedOn() {
        final Read read = Read.of(FULL, USES);
        assertEquals(2, read.warnings.size(), read.warnings.toString());
        assertTrue(read.warnings.get(0).contains("pool \"fuel\" drains by the day clock"), read.warnings.get(0));
        assertTrue(read.warnings.get(1).contains("test:p0 goes short by the day clock"), read.warnings.get(1));
        assertEquals(List.of(), Read.of(FULL.replace("\"clock\": \"day\"", "\"clock\": \"game\"").replace(", \"only\": \"day\"", ""), USES).warnings);
    }

    // ---- batches -------------------------------------------------------------------------------------------------------------

    /** A batch with one of each. */
    private static final String MIXES = """
            {
              "format": 1, "at": ["test:station"],
              "takes": { "items": [{ "item": "egg", "count": 2 }, { "item": "#test:logs" }], "fluid": { "fluid": "test:water", "amount": 250 }, "most": 4 },
              "stages": [
                { "name": "one", "doses": [{ "name": "t", "gains": 1, "right": { "min": 5, "max": 9 } }], "goes": { "too_much": "two" }, "colour": "#a0b1c2",
                  "lift": { "too_little": "refused", "right": { "gives": [{ "item": "cake" }, { "item": "ash", "count": 3 }], "fluid": { "fluid": "test:broth", "amount": 100 }, "run": { "type": "x" } } } },
                { "name": "two", "lift": { "right": { "item": "coal" } } } ]
            }""";
    private static final Kind VESSEL = Kind.vessel(1000);

    private static Read mixes(final String... processes) {
        return Read.at(VESSEL, "{ \"format\": 1, \"colour\": \"#010203\" }", processes);
    }

    private static void mix(final String from, final String to, final String why) {
        assertEquals(1, MIXES.split(java.util.regex.Pattern.quote(from), -1).length - 1, from);
        refused(mixes(MIXES.replace(from, to)), "process file test:p0", why);
    }

    private static There<String> there(final String item, final int amount, final String... tags) {
        return new There<>(item, tag -> List.of(tags).contains(tag.toString()), amount);
    }

    private static Optional<There<ResourceLocation>> poured(final String fluid, final int amount) {
        return Optional.of(new There<>(ResourceLocation.parse(fluid), tag -> false, amount));
    }

    /** Stalks in one bucket, up to four of them, that give off a gas and are mud if somebody breaks them out. */
    private static final String BATH = """
            {
              "format": 1, "at": ["test:station"],
              "takes": { "items": [{ "item": "stalk" }], "fluid": { "fluid": "test:water", "amount": 1000, "once": true }, "most": 4 },
              "stages": [{ "name": "one", "doses": [{ "name": "gas", "gains": 0.5, "right": { "max": 400 }, "gives_off": "test:bog" }], "goes": { "too_much": "two" }, "falls": [{ "item": "mud", "count": 2 }] }, { "name": "two" }]
            }""";

    /** Four times over it is still one bucket, which is all the vessel holds. */
    @Test
    void aBathAGasAndWhatFallsAreRead() {
        final Read read = mixes(BATH);
        assertEquals(List.of(), read.errors);
        assertEquals(List.of(), read.warnings);
        final Definitions<String> data = read.data();
        final var one = data.processes().get(P0).process().stages().getFirst();
        assertEquals(Optional.of("test:bog"), one.doses().getFirst().airs());
        assertEquals(List.of(new ProcessFile.Thing<>("mud", 2)), one.falls().orElseThrow().things());
        assertEquals(List.of(new Mixed(P0, 3)), data.mixed(STATION, List.of(there("stalk", 3)), poured("test:water", 1000)));
        assertEquals(List.of(), data.mixed(STATION, List.of(there("stalk", 3)), poured("test:water", 3000)));
        assertEquals(List.of(), data.mixed(STATION, List.of(there("stalk", 3)), Optional.empty()));
        assertEquals(List.of(), data.mixed(STATION, List.of(there("stalk", 3)), poured("test:lava", 1000)));
        assertTrue(data.room(STATION, List.of(there("stalk", 1)), poured("test:water", 1000)));
        assertFalse(data.room(STATION, List.of(there("stalk", 1)), poured("test:water", 1001)));
        assertFalse(data.room(STATION, List.of(there("stalk", 1)), poured("test:lava", 1)));
        final var codec = Definitions.codec(Codec.STRING);
        assertEquals(data.processes(), codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow().processes(), "a client is sent another");
    }

    @Test
    void aWrongBathGasOrFallIsRefused() {
        bath("\"items\": [{ \"item\": \"stalk\" }], ", "", "fluid: once: with no \"items\"");
        bath("\"test:bog\"", "\"test:dry\"", "gives_off: there is no fluid test:dry");
        bath("\"gains\": 0.5", "\"gains\": [{ \"add\": -1 }]", "what is given off is not taken back");
        refused(Read.of(FULL, stage("\"doses\": [{ \"name\": \"d\", \"gains\": 1, \"eats\": \"leaves\", \"gives_off\": \"test:bog\" }]")), "process file test:p0", "a dose that eats from a pool gives nothing off");
        refused(Read.at(Kind.places(true, Set.of()), "{ \"format\": 1 }", "{ \"format\": 1, \"at\": [\"test:station\"], \"stages\": [{ \"name\": \"one\", \"falls\": [{ \"item\": \"mud\" }] }] }"), "process file test:p0", "falls: what starts by itself was never laid down");
    }

    /** What gathers between two looks must have room under the window, and a night asleep is no time for a gas. */
    @Test
    void aGasThatCannotBeLetOutInTimeIsRemarkedOn() {
        final List<String> soon = mixes(BATH.replace("0.5", "2.1")).warnings;
        assertEquals(1, soon.size(), soon.toString());
        assertTrue(soon.getFirst().contains("process test:p0: stage one: dose gas: in 200 ticks more of what it gives off can gather"), soon.getFirst());
        assertEquals(List.of(), mixes(BATH.replace("0.5", "2")).warnings);
        final List<String> day = Read.at(VESSEL, "{ \"format\": 1, \"clock\": \"day\" }", BATH).warnings;
        assertTrue(day.size() == 1 && day.getFirst().contains("a night asleep is too much of it"), day.toString());
    }

    private static void bath(final String from, final String to, final String why) {
        assertEquals(1, BATH.split(java.util.regex.Pattern.quote(from), -1).length - 1, from);
        refused(mixes(BATH.replace(from, to)), "process file test:p0", why);
    }

    @Test
    void aBatchIsRead() {
        final Read read = mixes(MIXES);
        assertEquals(List.of(), read.errors);
        final ProcessFile<String> p = read.data().processes().get(P0);
        assertTrue(p.takes().isEmpty() && !p.process().byItself());
        final Mix<String> mix = p.mix().orElseThrow();
        assertEquals(List.of(new Mix.Some<>(new What<>(Either.left("egg")), 2), new Mix.Some<>(new What<String>(Either.right(ResourceLocation.parse("test:logs"))), 1)), mix.items());
        assertEquals(250, mix.fluid().orElseThrow().amount());
        assertEquals(4, mix.most());
        final var one = p.process().stages().getFirst();
        final var yield = ((Lift.Gives<ProcessFile.Yield<String>>) one.lift().get(Fit.RIGHT)).thing();
        assertEquals(List.of(new ProcessFile.Thing<>("cake", 1), new ProcessFile.Thing<>("ash", 3)), yield.things());
        assertEquals(Optional.of(new ProcessFile.Pour(ResourceLocation.parse("test:broth"), 100)), yield.pour());
        assertEquals(JsonParser.parseString("{ \"type\": \"x\" }"), read.loaded.runs().get(new End(P0, "one", Fit.RIGHT)));
        assertEquals(new Lift.Refused<>(), one.lift().get(Fit.TOO_LITTLE));
        assertEquals(Optional.empty(), read.data().startedBy(STATION, "egg", tag -> true));
        // a fluid alone is a batch too, and once over where nothing is said
        final Read wet = mixes(MIXES.replace("\"items\": [{ \"item\": \"egg\", \"count\": 2 }, { \"item\": \"#test:logs\" }], ", "").replace(", \"most\": 4", ""));
        assertEquals(List.of(), wet.errors);
        assertEquals(List.of(new Mixed(P0, 1)), wet.data().mixed(STATION, List.of(), poured("test:water", 250)));
        assertEquals(List.of(), wet.data().mixed(STATION, List.of(), poured("test:water", 500)));
    }

    /** All of it together and in the right shares is the batch; less of it has room, and nothing else has. */
    @Test
    void theBatchThatIsThereIsFound() {
        final Definitions<String> data = mixes(MIXES).data();
        final There<String> logs = there("oak", 2, "test:logs");
        assertEquals(List.of(new Mixed(P0, 2)), data.mixed(STATION, List.of(there("egg", 4), logs), poured("test:water", 500)));
        assertEquals(List.of(new Mixed(P0, 2)), data.mixed(STATION, List.of(there("egg", 3), there("oak", 1, "test:logs"), there("egg", 1), there("fir", 1, "test:logs")), poured("test:water", 500)));
        assertEquals(List.of(), data.mixed(STATION, List.of(there("egg", 4), logs), Optional.empty()));
        assertEquals(List.of(), data.mixed(STATION, List.of(there("egg", 4), logs), poured("test:lava", 500)));
        assertEquals(List.of(), data.mixed(STATION, List.of(there("egg", 10), there("oak", 5, "test:logs")), poured("test:water", 1250)));
        assertEquals(List.of(), data.mixed(P0, List.of(there("egg", 4), logs), poured("test:water", 500)));

        assertTrue(data.room(STATION, List.of(there("egg", 8)), Optional.empty()));
        assertTrue(!data.room(STATION, List.of(there("egg", 9)), Optional.empty()));
        assertTrue(!data.room(STATION, List.of(there("egg", 1), there("dirt", 1)), Optional.empty()));
        assertTrue(data.room(STATION, List.of(), poured("test:water", 1000)) && !data.room(STATION, List.of(), poured("test:lava", 1)));
        assertTrue(data.wants(STATION, there("egg", 1)) && data.wants(STATION, logs) && !data.wants(STATION, there("oak", 1)));
        assertTrue(data.pours(STATION, poured("test:water", 1).orElseThrow()) && !data.pours(STATION, poured("test:lava", 1).orElseThrow()));
    }

    /** What names a thing goes before what names a tag, then what takes more of it, then the first by ID. */
    @Test
    void theClosestBatchGoesFirst() {
        final String eggs = plain("{ \"name\": \"one\" }");
        final Read read = mixes(eggs.replace("\"egg\"", "{ \"items\": [{ \"item\": \"#test:eggs\" }], \"most\": 64 }"), eggs.replace("\"egg\"", "{ \"items\": [{ \"item\": \"egg\" }], \"most\": 8 }"),
                eggs.replace("\"egg\"", "{ \"items\": [{ \"item\": \"egg\", \"count\": 2 }], \"most\": 8 }"), eggs.replace("\"egg\"", "{ \"items\": [{ \"item\": \"#test:all\" }], \"most\": 64 }"));
        assertEquals(List.of(), read.errors);
        final Function<Integer, List<String>> of = n -> read.data().mixed(STATION, List.of(there("egg", n, "test:eggs", "test:all")), Optional.empty()).stream().map(m -> m.process().getPath() + " " + m.times()).toList();
        assertEquals(List.of("p2 2", "p1 4", "p0 4", "p3 4"), of.apply(4));
        assertEquals(List.of("p1 3", "p0 3", "p3 3"), of.apply(3));
        assertEquals(List.of("p0 20", "p3 20"), of.apply(20));
    }

    @Test
    void aStageHasItsColourOrTheStations() {
        final Definitions<String> data = mixes(MIXES).data();
        assertEquals(Optional.of(0xa0b1c2), data.colour(STATION, Optional.of(new Seen(P0, "one"))));
        assertEquals(Optional.of(0x010203), data.colour(STATION, Optional.of(new Seen(P0, "two"))));
        assertEquals(Optional.of(0x010203), data.colour(STATION, Optional.empty()));
        assertEquals(Optional.empty(), data.colour(P0, Optional.empty()));
    }

    @Test
    void aWrongBatchIsRefused() {
        mix("\"#test:logs\"", "\"egg\"", "takes: items: one of them is named twice");
        mix("\"most\": 4", "\"most\": 65", "takes: most: 65 is not from 1 to 64");
        mix("\"most\": 4", "\"least\": 4", "takes: unknown key \"least\"");
        mix("\"amount\": 250", "\"amount\": 251", "takes: fluid: \"most\" times over it is 1004, and test:station holds 1000");
        mix("\"count\": 2", "\"count\": 32", "takes: \"most\" times over it is 9 stacks, and a vessel holds 8");
        mix("test:water", "test:dry", "takes: fluid: there is no fluid test:dry");
        mix("{ \"item\": \"cake\" }", "{ \"item\": \"cake\", \"count\": 2 }", "stage one: lift: \"most\" times over it is 9 stacks, and a vessel holds 8");
        mix("\"amount\": 100", "\"amount\": 251", "stage one: lift: fluid: \"most\" times over it is 1004, and test:station holds 1000");
        mix("test:broth", "test:dry", "stage one: lift: fluid: there is no fluid test:dry");
        mix("{ \"item\": \"coal\" }", "{ \"item\": \"coal\", \"then\": \"two\" }", "stage two: lift: then: a batch does not start over");
        mix("#a0b1c2", "red", "colour: \"red\" is no colour (#rrggbb)");
        refused(mixes(plain("{ \"name\": \"one\" }").replace("\"egg\"", "{}")), "process file test:p0", "takes: a batch takes \"items\", a \"fluid\" or both");
        refused(mixes(MIXES, MIXES), "process file test:p1", "takes: the same batch starts test:p0 at test:station already");
        refused(mixes(plain("{ \"name\": \"one\" }")), "process file test:p0", "takes: test:station is a vessel, and works what takes a batch");
        refused(Read.at(Kind.places(true, Set.of()), "{ \"format\": 1 }", MIXES), "process file test:p0", "takes: test:station is no vessel, and works no batch");
        refusedStage("\"lift\": { \"right\": { \"gives\": [{ \"item\": \"a\" }, { \"item\": \"b\" }] } }", "stage one: lift: only what takes a batch gives a list of things, or a fluid");
    }

    // ---- handles ---------------------------------------------------------------------------------------------------------------

    private static final Kind SITE = Kind.places(true, Set.of("crank", "pedal"));
    private static final String TURNED = """
            { "format": 1, "pools": { "spin": { "holds": 5, "drains": 0.5 } },
              "handles": { "crank": { "fills": "spin", "gives": 5, "every": 7, "with": "#test:tools" }, "pedal": { "fills": "spin", "gives": 0.25 } } }""";

    private static void turned(final String from, final String to, final String why) {
        assertEquals(1, TURNED.split(java.util.regex.Pattern.quote(from), -1).length - 1, from);
        refused(Read.at(SITE, TURNED.replace(from, to)), "station file test:station", why);
    }

    @Test
    void whatAHandleDoesIsRead() {
        final Read read = Read.at(SITE, TURNED);
        assertEquals(List.of(), read.errors);
        assertEquals(List.of(), read.warnings);
        final Map<String, StationFile.Handle<String>> handles = read.data().stations().get(STATION).handles();
        final StationFile.Handle<String> crank = handles.get("crank");
        assertEquals(new StationFile.Handle<>("spin", 5000, 7, Optional.of(new What<String>(Either.right(ResourceLocation.parse("test:tools"))))), crank);
        assertEquals(new StationFile.Handle<String>("spin", 250, 10, Optional.empty()), handles.get("pedal"));
        assertTrue(crank.takes("hammer", tag -> tag.getPath().equals("tools")) && !crank.takes("egg", tag -> false) && handles.get("pedal").takes("egg", tag -> false));
        same(read.data(), JsonOps.INSTANCE);
    }

    @Test
    void aWrongHandleIsRefused() {
        turned("\"crank\": { \"fills\": \"spin\"", "\"crank\": { \"fills\": \"heat\"", "handles: crank: fills: there is no pool \"heat\"");
        turned("\"gives\": 5", "\"gives\": 5.001", "handles: crank: gives: one turn is more than the pool holds");
        turned("\"gives\": 0.25", "\"gives\": 0", "handles: pedal: gives: 0 is not from 0.001 to ");
        turned("\"every\": 7", "\"every\": 0", "handles: crank: every: 0 is not from 1 to 200");
        turned("\"every\": 7", "\"every\": 201", "handles: crank: every: 201 is not from 1 to 200");
        turned("\"every\": 7", "\"each\": 7", "handles: crank: unknown key \"each\"");
        turned("\"pedal\"", "\"lever\"", "handles: test:station has no handle \"lever\"");
    }

    /** Where no block has the station's ID yet nobody can say. */
    @Test
    void aHandleNobodyNamesIsRemarkedOn() {
        final Read read = Read.at(SITE, "{ \"format\": 1 }");
        assertEquals(List.of(), read.errors);
        assertEquals(List.of("Hand and Hearth: station test:station: its handle \"crank\" does nothing: the file does not name it",
                "Hand and Hearth: station test:station: its handle \"pedal\" does nothing: the file does not name it"), read.warnings);
        assertEquals(List.of(), Read.of(TURNED).errors);
    }

    /** On a stack a layer is a thing that was laid. */
    @Test
    void nothingGrowsOnAStack() {
        final String grows = plain("{ \"name\": \"one\" }").replace("\"takes\": \"egg\", ", "");
        refused(Read.at(Kind.places(false, Set.of()), "{ \"format\": 1 }", grows), "process file test:p0", "takes: nothing begins by itself at test:station: say what is laid there");
        assertEquals(List.of(), Read.at(Kind.places(true, Set.of()), "{ \"format\": 1 }", grows).errors);
        assertEquals(List.of(), Read.at(Kind.places(false, Set.of()), "{ \"format\": 1 }", plain("{ \"name\": \"one\" }")).errors);
    }

    // ---- what is refused ----------------------------------------------------------------------------------------------------

    @Test
    void aWrongStationIsRefused() {
        station("\"format\": 1,", "", "format");
        station("\"format\": 1,", "\"format\": 2,", "format");
        station("\"clock\"", "\"clocks\"", "unknown key \"clocks\"");
        station("\"machines\": false", "\"machines\": \"none\"", "machines: Not a boolean");
        station("\"day\",\n", "\"week\",\n", "clock: ");
        station("\"only\": \"day\"", "\"only\": \"noon\"", "readings: sun: only: \"noon\" is not one of day, night");
        station("\"is\": 0, ", "", "readings: rain: \"is\" is missing");
        station("\"is\": 0", "\"is\": { \"kind\": 1 }", "readings: rain: is: a quantity has a type");
        station("\"away\": 0.5", "\"away\": 0.0005", "readings: rain: away: 5.0E-4 has more than three decimals");
        station("\"away\": 0.5", "\"away\": null", "readings: rain: away: null is no value");
        station("\"holds\": 10", "\"holds\": 0", "pools: leaves: holds: 0 is not from 0.001 to ");
        station("\"drains\": 0.001", "\"drains\": -1", "pools: fuel: drains: -1 is not from 0 to ");
        station("\"rises\": 2", "\"rises\": 0", "levels: heat: it neither rises nor falls");
        station("\"to\": \"sun\"", "\"to\": \"moon\"", "levels: heat: towards: [0] to: there is no reading \"moon\"");
        station("\"to\": \"sun\"", "\"to\": \"Sun\"", "levels: heat: towards: [0] to: \"Sun\" is not a name");
        station("\"rain\": \"none\"", "\"heat\": \"none\"", "levels: heat: towards: [0] when: \"heat\" is a level");
        station("\"rain\": \"none\"", "\"snow\": \"none\"", "levels: heat: towards: [0] when: there is no reading or pool \"snow\"");
        station("\"rain\": \"none\"", "\"rain\": \"some\"", "when: rain: \"some\" is not one of any, none");
        station("\"rain\": \"none\"", "\"rain\": {}", "when: rain: neither min nor max is given");
        station("\"rain\": \"none\"", "\"rain\": { \"min\": 3, \"max\": 2 }", "when: rain: min is more than max");
        station(", \"when\": { \"fuel\": \"any\", \"rain\": \"none\" }", "", "levels: heat: towards: [1] is never reached");
        station("\"leaves\": {", "\"rain\": {", "\"rain\" names two things");
        station("\"leaves\": {", "\"heat\": {", "\"heat\" names two things");
        refused(Read.of(FULL.replace("\"clock\": \"day\"", "\"clock\": \"game\"")), "station file test:station", "readings: sun: only: the clock \"game\" knows no day or night");
        refused(Read.of("[]"), "station file test:station", "not a JSON object");
    }

    @Test
    void aWrongProcessIsRefused() {
        process("\"at\": [\"test:station\"]", "\"at\": []", "at: 0 of them");
        process("\"at\": [\"test:station\"]", "\"at\": [\"test:other\"]", "at: no station file test:other has loaded");
        process("\"at\": [\"test:station\"]", "\"at\": [\"test:station\", \"test:station\"]", "at: a station is named twice");
        process("\"takes\": \"egg\"", "\"takes\": \"#Not a tag\"", "takes: ");
        process("\"takes\": \"egg\"", "\"takes\": \"#\"", "takes: it names no tag");
        process("\"away\": 5000", "\"away\": \"sleeps\"", "away: \"sleeps\" is not one of goes_on, waits");
        process("\"away\": 5000", "\"away\": 0.5", "away: 0.5 is not from 1 to ");
        process("\"spoils_away\"", "\"spoils\"", "unknown key \"spoils\"");
        process("\"short_of\": \"leaves\"", "\"short_of\": \"fuel\"", "stage one: dose hunger: gains: no dose of this stage eats \"fuel\"");
        process("\"eats\": \"leaves\"", "\"eats\": \"grass\"", "dose hunger: gains: no dose of this stage eats \"leaves\"");
        process("\"heat\": {", "\"cold\": {", "at test:station: stage one: dose food: gains: when: it has no reading, level or pool \"cold\"");
        process("\"add\": 1.5", "\"add\": -1.5", "dose food: gains: a dose that eats cannot give back");
        process("\"most\": 9", "\"most\": null", "stages: [0] doses: [0] most: null is no value");
        process("\"most\": 9", "\"most\": 4", "dose food: right: it stops at its most before it is right");
        process("\"most\": 9", "\"most\": 7", "goes: too_much: no dose can go over its window");
        process("\"right\": \"two\"", "\"right\": \"one\"", "stage one: goes: right: \"one\" is not a later stage");
        process("\"right\": \"two\"", "\"right\": \"four\"", "stage one: goes: right: there is no stage \"four\"");
        process("\"right\": \"two\"", "\"too_little\": \"two\"", "goes: unknown key \"too_little\"");
        process("\"then\": \"one\"", "\"then\": \"four\"", "lift: right: then: there is no stage \"four\"");
        process("\"too_little\": \"refused\"", "\"too_little\": \"no\"", "lift: too_little: \"no\" is not one of piece, refused");
        process("\"lift\": { \"too_little\"", "\"shows\": \"spoilt\", \"lift\": { \"too_little\"", "shows: \"spoilt\" is not one of right, too_little, too_much");
        process("\"count\": 3", "\"count\": 65", "lift: right: count: 65 is not from 1 to 64");
        process("\"count\": 3", "\"count\": 1.5", "lift: right: count: 1.5 is not a whole number");
        process("\"run\": { \"type\": \"x\" }", "\"run\": {}", "stage one: lift: right: run: an outcome has a type");
        process("{ \"name\": \"three\" }", "{ \"name\": \"three\" }, { \"name\": \"three\" }", "stage three: there are two stages of this name");
        process("\"name\": \"hunger\"", "\"name\": \"food\"", "dose food: there are two doses of this name");
    }

    @Test
    void aStageSaysAsWhatItIsSeen() {
        final String laid = stage("\"shows\": \"too_much\"");
        // the stages of what begins by itself are made anew as they are read
        for (final String process : List.of(laid, laid.replace("\"takes\": \"egg\", ", ""))) {
            final Read read = Read.of(FULL, process);
            assertEquals(List.of(), read.errors);
            assertEquals(Optional.of(Fit.TOO_MUCH), read.data().processes().get(P0).process().stages().getFirst().shows());
        }
    }

    @Test
    void aStageThatCannotBeIsRefused() {
        // what it brings along may be too much at first, and lose it
        assertEquals(List.of(), Read.of(FULL, stage("\"doses\": [{ \"name\": \"t\", \"gains\": -1, \"carries\": true, \"right\": { \"max\": 100 } }], \"goes\": { \"right\": \"two\" }")).errors);
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": 1 }], \"goes\": { \"right\": \"two\" }", "goes: right: it is right from the start");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": 1 }], \"lift\": { \"too_little\": \"refused\" }", "lift: too_little: no dose can be under its window");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": 1 }], \"lift\": { \"too_much\": \"refused\" }", "lift: too_much: no dose can go over its window");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": 1, \"right\": { \"min\": -5, \"max\": -1 } }]", "right: a dose is never less than 0");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"eats\": \"leaves\", \"gains\": [{ \"add\": 1, \"short_of\": \"leaves\" }] }]", "a dose that eats cannot gain by going short");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": [] }]", "gains: 0 of them");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": 1, \"eats\": \"grass\" }]", "at test:station: stage one: dose t: eats: it has no pool \"grass\"");
        refused(Read.of(FULL, stage("\"lift\": { \"right\": \"piece\" }").replace("\"takes\": \"egg\", ", "")), "process file test:p0", "what starts by itself cannot be laid down again");
    }

    /** What falls out by itself has to be a finished thing, and a client has to know of it. */
    @Test
    void whatFallsOutIsReadAndSent() {
        final Read read = Read.of("{ \"format\": 1 }", plain("{ \"name\": \"one\", \"drops\": true, \"lift\": { \"right\": { \"item\": \"silk\" } } }, { \"name\": \"two\" }"));
        assertEquals(List.of(), read.errors);
        assertEquals(List.of(true, false), read.data().processes().get(P0).process().stages().stream().map(s -> s.drops()).toList());
        final var codec = Definitions.codec(Codec.STRING);
        assertEquals(read.data().processes(), codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, read.data()).getOrThrow()).getOrThrow().processes(), "a client is sent another");
        refused(Read.of("{ \"format\": 1 }", plain("{ \"name\": \"one\", \"drops\": true }")), "process file test:p0", "drops: lifting gives no finished thing in this stage");
        bath("{ \"name\": \"two\" }", "{ \"name\": \"two\", \"drops\": true }", "drops: a batch stays in its vessel");
    }

    /** A stage may be for hands alone, if there is a finished thing to take, and a client has to know of it. */
    @Test
    void whatIsForHandsAloneIsReadAndSent() {
        final Read read = Read.of("{ \"format\": 1 }", plain("{ \"name\": \"one\", \"machines\": false, \"lift\": { \"right\": { \"item\": \"silk\" } } }, { \"name\": \"two\" }"));
        assertEquals(List.of(), read.errors);
        assertEquals(List.of(false, true), read.data().processes().get(P0).process().stages().stream().map(s -> s.machines()).toList());
        final var codec = Definitions.codec(Codec.STRING);
        assertEquals(read.data().processes(), codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, read.data()).getOrThrow()).getOrThrow().processes(), "a client is sent another");
        refused(Read.of("{ \"format\": 1 }", plain("{ \"name\": \"one\", \"machines\": false }")), "process file test:p0", "machines: lifting gives no finished thing in this stage");
        bath("{ \"name\": \"two\" }", "{ \"name\": \"two\", \"machines\": false }", "machines: a vessel is shut to them by its station's file");
    }

    @Test
    void aFileThatIsTooLongIsRefused() {
        final UnaryOperator<String> all = one -> IntStream.range(0, 17).mapToObj(i -> one.replace("N", "n" + i)).collect(Collectors.joining(", "));
        refused(Read.of("{ \"format\": 1, \"pools\": { " + all.apply("\"N\": { \"holds\": 1 }") + " } }"), "station file test:station", "pools: 17 of them, not up to 16");
        refusedStage("\"doses\": [" + all.apply("{ \"name\": \"N\", \"gains\": 1 }") + "]", "doses: 17 of them, not from 0 to 16");
        refusedStage("\"doses\": [{ \"name\": \"t\", \"gains\": [" + all.apply("{ \"add\": 1 }") + "] }]", "gains: 17 of them, not from 1 to 16");
        refused(Read.of(FULL, plain(all.apply("{ \"name\": \"N\" }, { \"name\": \"Na\" }, { \"name\": \"Nb\" }, { \"name\": \"Nc\" }"))), "process file test:p0", "stages: 68 of them, not from 1 to 64");
    }

    @Test
    void twoThatWouldStartTogetherAreRefused() {
        final String one = plain("{ \"name\": \"one\" }");
        final String alone = one.replace("\"takes\": \"egg\", ", "");
        refused(Read.of("{ \"format\": 1 }", one, one), "process file test:p1", "takes: egg starts test:p0 at test:station already");
        refused(Read.of("{ \"format\": 1 }", one, alone), "process file test:p1", "it starts by itself in every empty slot, which leaves none for test:p0");
        refused(Read.of("{ \"format\": 1 }", alone, one), "process file test:p1", "test:p0 starts by itself in every empty slot, which leaves none for this");
    }

    @Test
    void whatIsNoJsonIsRefusedToo() {
        final Read read = new Read(new Files(Map.of(), Map.of(), List.of("test:x refused: it could not be read")), id -> Optional.empty());
        refused(read, "test:x", "could not be read");
    }
}
