package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.step.LiveSession;
import dev.acemagex.stint.test.TestLive;
import dev.acemagex.stint.test.TestMechanic;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.Test;

/** Stint 0.9.0: what a sequence with a live session may be (docs/api-sketch-live-sessions.md, section 4), and whose its acts are. */
class LiveReadTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:s");
    private static final ResourceLocation T = ResourceLocation.parse("mypack:t");

    /** No engine: the step type is only read here. */
    private static final LiveSession TYPE = new LiveSession(
            id -> id.equals(TestLive.ID) ? Optional.of(TestLive.INSTANCE) : id.equals(TestMechanic.ID) ? Optional.of(TestMechanic.INSTANCE) : Optional.empty(), new LiveSession.Host() {
                @Override public void begin(final StepContext<LiveSession.Settings, Unit> ctx) { }
                @Override public void act(final StepAct<LiveSession.Settings, Unit, Object> act) { }
                @Override public void deadline(final StepContext<LiveSession.Settings, Unit> ctx) { }
                @Override public void left(final StepContext<LiveSession.Settings, Unit> ctx) { }
            });

    private static final Readers.Env ENV = new Readers.Env(TestEnv.ENV.rules(), id -> id.equals(LiveSession.ID) ? Optional.of(TYPE) : TestEnv.ENV.types().apply(id), TestEnv.ENV.targets());

    private static final String PLAIN = "{ \"id\": \"a\", \"type\": \"test:plain\" }";
    private static final String MARK = "{ \"id\": \"mark\", \"type\": \"stint:mark\" }";

    /** A live step with the given mechanic and further keys. */
    private static String live(final String id, final String mechanic, final String more) {
        return "{ \"id\": \"" + id + "\", \"type\": \"stint:live_session\"" + more + ", \"settings\": { \"mechanic\": \"stint:" + mechanic + "\" } }";
    }

    private static final String LENGTH = ", \"length\": 200";

    private static DataResult<SequenceFile> read(final String... steps) {
        return Readers.sequence(S, TestEnv.json("{ \"format\": 1, \"harvest\": false, \"steps\": [" + String.join(", ", steps) + "] }"), ENV);
    }

    private static void refused(final DataResult<SequenceFile> r, final String why) {
        assertTrue(r.error().isPresent(), "it loaded");
        assertTrue(r.error().get().message().contains(why), r.error().get().message());
    }

    private static void loads(final DataResult<SequenceFile> r) {
        assertTrue(r.error().isEmpty(), () -> r.error().get().message());
    }

    @Test
    void aLiveSessionIsRequiredLastAndTimed() {
        loads(read(live("s", "test_live", LENGTH)));
        loads(read(MARK, live("s", "test_live", LENGTH)));
        refused(read(live("s", "test_live", "")), "\"length\"");
        refused(read(live("s", "test_live", LENGTH + ", \"optional\": true"), PLAIN), "never optional");
        refused(read(live("s", "test_live", LENGTH), PLAIN), "the sequence's last");
        refused(read(live("s", "test_live", LENGTH), live("t", "test_live", LENGTH)), "the sequence's last");
    }

    @Test
    void noStepIsEndedByALiveSession() {
        final String open = "{ \"id\": \"a\", \"type\": \"test:plain\"%s }";
        loads(read(open.formatted(""), live("s", "test_mechanic", LENGTH)));
        refused(read(open.formatted(", \"ended_by\": \"s\""), live("s", "test_mechanic", LENGTH)), "a live session, which takes acts only once it has begun");
    }

    @Test
    void oneWhoseMechanicTakesArgumentsComesFirst() {
        refused(read(PLAIN, live("s", "test_live", LENGTH)), "takes arguments as its stint begins");
        refused(read(MARK, PLAIN, live("s", "test_live", LENGTH)), "takes arguments as its stint begins");
        // a mechanic that takes none may follow any step
        loads(read(PLAIN, live("s", "test_mechanic", LENGTH)));
    }

    @Test
    void aLiveSessionIsPlayedOnAZoneOnly() {
        for (final String kind : List.of("heddle:zone", "heddle:block_blob", "heddle:entity")) {
            final List<String> log = new ArrayList<>();
            final StintData d = StintData.readAll(Map.of(T, TestEnv.json("{ \"format\": 1, \"kind\": \"" + kind + "\", \"floor\": \"none\", \"sequence\": \"mypack:s\" }")),
                    Map.of(S, TestEnv.json("{ \"format\": 1, \"harvest\": false, \"steps\": [" + live("s", "test_live", LENGTH) + "] }")), ENV, log::add);
            assertEquals(kind.equals("heddle:zone"), d.target(T).isPresent(), kind + ": " + log);
            if (!kind.equals("heddle:zone")) assertTrue(log.get(0).contains("played on a heddle:zone"), log.toString());
        }
    }

    @Test
    void itsViewsHaveARate() {
        final String step = "{ \"id\": \"s\", \"type\": \"stint:live_session\", \"length\": 200, \"settings\": { \"mechanic\": \"stint:test_live\"%s } }";
        assertEquals(4, ((LiveSession.Settings) read(step.formatted("")).result().orElseThrow().steps().get(0).settings()).changesPerSecond());
        for (final String good : List.of("1", "10")) {
            assertEquals(Integer.parseInt(good), ((LiveSession.Settings) read(step.formatted(", \"changes_per_second\": " + good)).result().orElseThrow().steps().get(0).settings()).changesPerSecond());
        }
        for (final String bad : List.of("0", "11", "2.5", "\"4\"", "null", "[4]")) refused(read(step.formatted(", \"changes_per_second\": " + bad)), "changes_per_second");
        refused(read(step.formatted(", \"changes\": 4")), "has no key");
    }

    @Test
    void itsActsAreItsMechanics() {
        final LiveSession.Settings toy = (LiveSession.Settings) read(live("s", "test_live", LENGTH)).result().orElseThrow().steps().get(0).settings();
        assertEquals(TestLive.Act.class, TYPE.actType(toy));
        assertTrue(TYPE.acts(toy) == TestLive.INSTANCE.acts() && TYPE.clientActs(toy));
        // a type that says nothing of its settings answers as it always did
        final TestEnv.Plain plain = new TestEnv.Plain(java.util.EnumSet.of(dev.acemagex.stint.api.OnFail.COUNT_AS_MISSED));
        assertEquals(plain.actType(), plain.actType(Unit.INSTANCE));
        assertFalse(plain.clientActs(Unit.INSTANCE));
        assertTrue(ActSource.valueOf("WORLD") != ActSource.SERVER && Touched.class.isInterface());
    }
}
