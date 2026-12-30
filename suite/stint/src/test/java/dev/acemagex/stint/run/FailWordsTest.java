package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.step.CarveStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.Test;

/** What a player reads when a step fails its stint (0.22.0): never the step's ID. */
class FailWordsTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    private static Optional<StepDef> read(final String more, final List<String> log) {
        final JsonElement seq = TestEnv.json("{ \"format\": 1, \"steps\": [ { \"id\": \"carve\", \"type\": \"test:any_fail\"" + more + " } ] }");
        return StintData.readAll(Map.of(), Map.of(S, seq), TestEnv.ENV, log::add).sequence(S).map(s -> s.steps().get(0));
    }

    private static StepDef step(final String more) {
        final List<String> log = new ArrayList<>();
        final Optional<StepDef> d = read(more, log);
        assertEquals(List.of(), log);
        return d.orElseThrow();
    }

    private static StepDef with(final StepType<?, ?, ?> type, final Object settings) {
        return new StepDef("carve", ResourceLocation.parse("test:it"), type, settings, false, Optional.empty(), OnFail.FAIL_STINT, Optional.empty(), dev.acemagex.stint.data.HandRule.NONE, List.of(), Optional.empty(), Optional.empty());
    }

    private static String said(final StepDef d, final StepReason how) {
        return ((TranslatableContents) FailWords.of(d, how).getContents()).getKey();
    }

    private static void refused(final String more, final String mentions) {
        final List<String> log = new ArrayList<>();
        assertEquals(Optional.empty(), read(more, log), more);
        assertEquals(1, log.size(), more);
        assertEquals(true, log.get(0).contains(mentions), log.get(0));
    }

    @Test
    void aStepsOwnWordsAreSaidWhenItsWorkFails() {
        final StepDef d = step(", \"on_fail\": \"fail_stint\", \"fail_text\": \"mypack.cut\"");
        assertEquals("mypack.cut", said(d, StepReason.FAILED));
    }

    @Test
    void timeAndLeavingAreNotTheWorksFault() {
        final StepDef d = step(", \"on_fail\": \"fail_stint\", \"fail_text\": \"mypack.cut\"");
        assertEquals("stint.failed.time", said(d, StepReason.DEADLINE_PASSED));
        assertEquals("stint.failed.left", said(d, StepReason.LEFT));
    }

    @Test
    void withNoneTheTypeSpeaksForIt() {
        assertEquals("stint.failed.work", said(step(", \"on_fail\": \"fail_stint\""), StepReason.FAILED));
        assertEquals("stint.failed.carve", ((TranslatableContents) new CarveStep().failText(null).getContents()).getKey());
    }

    @Test
    void aTypeWithNothingToSayEndsTheStintAllTheSame() {
        assertEquals("stint.failed.work", said(with(new Silent(false), Unit.INSTANCE), StepReason.FAILED));
        assertEquals("stint.failed.work", said(with(new Silent(true), Unit.INSTANCE), StepReason.FAILED));
    }

    @Test
    void theWordsAreReadOrRefusedAtLoad() {
        assertEquals(Optional.empty(), step("").failText());
        final String fails = ", \"on_fail\": \"fail_stint\", \"fail_text\": ";
        assertEquals(Optional.of("x".repeat(100)), step(fails + "\"" + "x".repeat(100) + "\"").failText());
        final String carved = "\uD83E\uDEB5".repeat(100);
        assertEquals(Optional.of(carved), step(fails + "\"" + carved + "\"").failText(), "counted as the schema counts");
        refused(fails + "\"" + "x".repeat(101) + "\"", "1 to 100 characters");
        refused(fails + "\" \"", "1 to 100 characters");
        refused(fails + "7", "1 to 100 characters");
        refused(", \"fail_text\": \"mypack.cut\"", "\"on_fail\" is count_as_missed");
    }

    /** A step type of another mod whose words are missing, or that throws. */
    private record Silent(TestEnv.Plain plain, boolean throwing) implements StepType<Unit, Integer, Unit> {
        Silent(final boolean throwing) {
            this(new TestEnv.Plain(java.util.EnumSet.allOf(OnFail.class)), throwing);
        }

        @Override
        public Component failText(final Unit settings) {
            if (throwing) throw new IllegalStateException("a type of another mod");
            return null;
        }

        @Override
        public com.mojang.serialization.DataResult<Unit> settings(final dev.acemagex.stint.api.StepSettings in) {
            return plain.settings(in);
        }

        @Override
        public dev.acemagex.stint.api.StepFormat<Integer> state() {
            return plain.state();
        }

        @Override
        public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Unit> acts() {
            return plain.acts();
        }

        @Override
        public Class<Unit> actType() {
            return plain.actType();
        }

        @Override
        public void begin(final dev.acemagex.stint.api.StepContext<Unit, Integer> ctx) {
        }
    }
}
