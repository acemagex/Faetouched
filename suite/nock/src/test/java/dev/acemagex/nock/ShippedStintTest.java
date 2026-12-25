package dev.acemagex.nock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.stave.Staves;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.pattern.PatternFile;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.Carving;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.IEventBus;
import org.junit.jupiter.api.Test;

/**
 * Nock's own Stint files, read as a server reads them: by Stint's reader, with Nock's step and Stint's carving. A file refused there does nothing in
 * the game and says so in the log alone. The kinds of target are a stand-in, since the real ones ask the game's registries.
 */
class ShippedStintTest {

    private static final Path STINT = Path.of(System.getProperty("nock.data"), "nock", "stint");
    private static final Map<ResourceLocation, StepType<?, ?, ?>> STEPS = Map.of(CarveStep.ID, new CarveStep(), TrueStep.ID, new TrueStep());

    private final Set<ResourceLocation> kinds = new HashSet<>();
    private final List<String> refused = new ArrayList<>();

    private static Map<ResourceLocation, JsonElement> files(final String folder) throws IOException {
        final Path root = STINT.resolve(folder);
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (final Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                out.put(Nock.id(root.relativize(f).toString().replace('\\', '/').replace(".json", "")), JsonParser.parseString(Files.readString(f)));
            }
        }
        return out;
    }

    /** What Nock's stave registers with Heddle, taken down as it does so. */
    private Reader rules() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        final RegisterHeddleEvent.Registrar registrar = (RegisterHeddleEvent.Registrar) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {RegisterHeddleEvent.Registrar.class}, (proxy, method, args) -> {
                    if (method.getName().equals("outcome")) lookup.registerJava(RuleKind.OUTCOME, (ResourceLocation) args[0], args[1]);
                    else if (method.getName().equals("targetKind")) kinds.add((ResourceLocation) args[0]);
                    return null;
                });
        final IEventBus bus = BusBuilder.builder().build();
        Staves.register(bus);
        bus.post(new RegisterHeddleEvent(registrar));
        lookup.fixJava();
        return new Reader(lookup, null);
    }

    private DataResult<TargetSpec> target(final JsonObject json) {
        final ResourceLocation kind = ResourceLocation.parse(json.get("kind").getAsString());
        if (kind.getNamespace().equals(Nock.MOD_ID) && !kinds.contains(kind)) return DataResult.error(() -> "no kind " + kind);
        return DataResult.success(new TargetSpec() {
            @Override
            public ResourceLocation kind() {
                return kind;
            }

            @Override
            public TargetFound find(final FindContext ctx) {
                return new TargetFound.NotThis();
            }

            @Override
            public StillThere stillThere(final TargetQuery query) {
                return StillThere.UNKNOWN;
            }
        });
    }

    private StintData shipped() throws IOException {
        final Readers.Env env = new Readers.Env(rules(), id -> Optional.ofNullable(STEPS.get(id)), (json, keys, rules) -> target(json));
        return StintData.readAll(files("target"), files("sequence"), env, refused::add);
    }

    private CarveStep.Settings carving() throws IOException {
        return (CarveStep.Settings) shipped().sequence(Nock.id("rough_bow")).orElseThrow(() -> new AssertionError(refused)).steps().getFirst().settings();
    }

    @Test
    void stintTakesEveryFile() throws IOException {
        final StintData data = shipped();
        assertEquals(List.of(), refused);
        assertEquals(files("target").keySet(), data.targets().keySet());
        assertEquals(files("sequence").keySet(), data.sequences().keySet());
    }

    /** The knife is asked for, and a slip into the bow spoils the stave. */
    @Test
    void aStaveIsCarvedWithAKnife() throws IOException {
        final var step = shipped().sequence(Nock.id("rough_bow")).orElseThrow(() -> new AssertionError(refused)).steps().getFirst();
        assertEquals("#nock:scrapers", step.needs().orElseThrow().source().getAsJsonObject().get("item").getAsString());
        assertEquals(OnFail.FAIL_STINT, step.onFail());
        assertEquals(Optional.of("nock.stave.spoiled"), step.failText(), "and the player reads what went wrong");
    }

    /** Spoiled, it is no bow and no stave any more, but two sticks. */
    @Test
    void aSpoiledStaveLeavesTwoSticks() throws IOException {
        final var remains = shipped().sequence(Nock.id("rough_bow")).orElseThrow(() -> new AssertionError(refused)).remains().orElseThrow();
        assertTrue(remains.consume());
        assertEquals(1, remains.items().size());
        assertEquals(ResourceLocation.withDefaultNamespace("stick"), remains.items().getFirst().item());
        assertEquals(2, remains.items().getFirst().count());
    }

    /** What a pack may write for better wood ({@code docs/staves.md}): read without the mods it names, which then answer 0 and nothing. */
    @Test
    void aStaveMayStartCloserToEven() {
        final Reader rules = rules();
        assertEquals(Optional.empty(), refusal(rules, "{ 'type': 'nock:rough_out' }"));
        assertEquals(Optional.empty(), refusal(rules, "{ 'type': 'nock:rough_out', 'evenness': { 'type': 'if', 'then': 0.3, "
                + "'condition': { 'type': 'qualia:quale_is', 'quale': 'pollard:soundness', 'at_least': 'clear' } } }"));
        assertTrue(refusal(rules, "{ 'type': 'nock:rough_out', 'even': 0.3 }").orElseThrow().contains("unknown setting \"even\""));
        assertTrue(refusal(rules, "{ 'type': 'nock:rough_out', 'evenness': 'much' }").orElseThrow().contains("nock:rough_out: evenness: "));
    }

    private static Optional<String> refusal(final Reader rules, final String json) {
        return rules.outcome(JsonParser.parseString(json)).error().map(DataResult.Error::message);
    }

    /** The bow in the wood is one piece, fits a stave, and lies inside it, so that there is wood to take off on every side. */
    @Test
    void theBowInTheWoodCanBeCarvedFree() throws IOException {
        final CarveStep.Settings carving = carving();
        final PatternFile pattern = PatternFile.read(files("pattern").get(carving.pattern().orElseThrow()));
        final CellMask bow = pattern.cells();
        final CellGrid stave = CellGrid.full(16, 16, 32, 16);
        assertTrue(bow.fits(stave));
        assertEquals(1, PatternFile.pieces(bow));
        for (int i = 0; i < bow.size(); i++) {
            if (!bow.has(i)) continue;
            assertTrue(stave.x(i) > 0 && stave.x(i) < 15 && stave.y(i) > 0 && stave.y(i) < 31 && stave.z(i) > 0 && stave.z(i) < 15, "a cell at the stave's outside");
        }
        assertFalse(Carving.free(stave, bow));
        final IntArrayList waste = new IntArrayList();
        for (int i = 0; i < bow.size(); i++) if (!bow.has(i)) waste.add(i);
        stave.remove(waste);
        assertTrue(Carving.free(stave, bow));
        assertEquals(bow.count(), Carving.guideLeft(stave, bow));
    }
}
