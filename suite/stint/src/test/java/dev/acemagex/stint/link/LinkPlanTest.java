package dev.acemagex.stint.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.data.StintData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A link step's settings: what they default to, what is refused, and what the rings show. */
class LinkPlanTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:sheet");
    private static final String LEAST = "\"rings\": \"minecraft:iron_nugget\", \"sheet\": \"minecraft:iron_bars\", \"open_model\": \"mypack:heddle_prop/open\", \"closed_model\": \"mypack:heddle_prop/closed\"";

    @BeforeAll
    static void theGamesItems() {
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static DataResult<LinkPlan> read(final String more) {
        return new LinkStep().settings(new StepSettings(TestEnv.json("{ " + LEAST + more + " }"), TestEnv.RULES, S, "link"));
    }

    private static void refused(final String more, final String why) {
        final String said = read(more).error().orElseThrow(() -> new AssertionError("taken: " + more)).message();
        assertTrue(said.contains(why), said);
    }

    @Test
    void theLeastIsTwelveByTwelve() {
        final LinkPlan p = read("").getOrThrow();
        assertEquals(new LinkPath(12, 12), p.path());
        assertEquals(0.8 / 12, p.ring(), 1e-9);
        assertEquals(Items.IRON_BARS, p.sheet());
        // as a board sends it to its watchers
        assertEquals(p, LinkPlan.CODEC.parse(JsonOps.INSTANCE, LinkPlan.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow()).getOrThrow());
    }

    @Test
    void theLongerSideIsItsWidth() {
        assertEquals(0.05, read(", \"columns\": 6, \"rows\": 16").getOrThrow().ring(), 1e-9);
    }

    @Test
    void theRingsCloseRowByRow() {
        final LinkPlan p = read(", \"columns\": 3, \"rows\": 3").getOrThrow();
        assertEquals("[1, 1, 1, 0, 0, 0, 0, 0, 0]", java.util.Arrays.toString(p.places(0)));
        assertEquals("[1, 1, 1, 1, 0, 0, 0, 0, 0]", java.util.Arrays.toString(p.places(2)));
        assertEquals("[1, 1, 1, 1, 1, 1, 0, 0, 0]", java.util.Arrays.toString(p.places(5)));
        assertEquals("[1, 1, 1, 1, 1, 1, 0, 0, 1]", java.util.Arrays.toString(p.places(7)));
        assertEquals("[1, 1, 1, 1, 1, 1, 1, 1, 1]", java.util.Arrays.toString(p.places(10)));
    }

    @Test
    void whatCannotBeLinkedIsRefused() {
        refused(", \"colums\": 5", "no setting is named \"colums\"");
        refused(", \"rows\": 1", "1");
        refused(", \"rows\": 33", "33");
        final String same = "{ \"rings\": \"minecraft:stick\", \"sheet\": \"minecraft:stick\", \"open_model\": \"a:b\", \"closed_model\": \"a:b\" }";
        assertTrue(new LinkStep().settings(new StepSettings(TestEnv.json(same), TestEnv.RULES, S, "link")).error().orElseThrow().message().contains("two different items"));
    }

    @Test
    void aLinkStepIsNeverOptional() {
        for (final boolean optional : new boolean[] {false, true}) {
            final List<String> log = new ArrayList<>();
            final var json = TestEnv.json("{ \"format\": 1, \"harvest\": false, \"steps\": [ { \"id\": \"link\", \"type\": \"stint:link\", \"optional\": " + optional + ", \"settings\": { " + LEAST
                    + " } }, { \"id\": \"go\", \"type\": \"test:plain\" } ] }");
            assertEquals(!optional, StintData.readAll(Map.of(), Map.of(S, json), TestEnv.ENV, log::add).sequence(S).isPresent(), log.toString());
            assertEquals(optional, log.toString().contains("a stint:link step is required, never optional"), log.toString());
        }
    }

    @Test
    void aVisitToASheetPaysNothing() {
        for (final String more : List.of("", ", \"harvest\": true", ", \"harvest\": false, \"results\": [ { \"id\": \"minecraft:stick\" } ]", ", \"harvest\": false")) {
            final List<String> log = new ArrayList<>();
            final var json = TestEnv.json("{ \"format\": 1" + more + ", \"steps\": [ { \"id\": \"link\", \"type\": \"stint:link\", \"settings\": { " + LEAST + " } } ] }");
            final boolean loads = more.equals(", \"harvest\": false");
            assertEquals(loads, StintData.readAll(Map.of(), Map.of(S, json), TestEnv.ENV, log::add).sequence(S).isPresent(), more + log);
            assertEquals(!loads, log.toString().contains("every visit to the sheet completes it"), more + log);
        }
    }
}
