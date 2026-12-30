package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.pollard.tree.FellOutcome;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What a data file may say of a tree and of its fall. */
class SettingsTest {

    private static DataResult<TreeRules> tree(final String json) {
        return TreeRules.read(JsonParser.parseString(json).getAsJsonObject());
    }

    private static DataResult<Outcome> fell(final String json) {
        return FellOutcome.parse(JsonParser.parseString(json).getAsJsonObject(), null);
    }

    @Test
    void nothingSaidMeansAnyTreeThickEnough() {
        assertEquals(new TreeRules(5, 3, Set.of(), Optional.empty(), false), tree("{}").getOrThrow());
    }

    @Test
    void allThatMayBeSaid() {
        final ResourceLocation oak = ResourceLocation.fromNamespaceAndPath("dynamictrees", "oak");
        assertEquals(new TreeRules(24, 64, Set.of(oak), Optional.empty(), false), tree("{\"min_radius\":24,\"min_height\":64,\"species\":[\"dynamictrees:oak\"]}").getOrThrow());
        final ResourceLocation axes = ResourceLocation.withDefaultNamespace("axes");
        assertEquals(new TreeRules(5, 3, Set.of(), Optional.of(new Tool(axes, true)), true), tree("{\"with\":\"#minecraft:axes\",\"sneaking\":true}").getOrThrow());
        assertEquals(Optional.of(new Tool(axes, false)), tree("{\"with\":\"axes\"}").getOrThrow().with());
        assertEquals(new TreeRules(1, 1, Set.of(), Optional.empty(), false), tree("{\"min_radius\":1,\"min_height\":1}").getOrThrow());
    }

    @Test
    void aSlipIsRefused() {
        for (final String bad : new String[] {"{\"min_radius\":0}", "{\"min_radius\":25}", "{\"min_radius\":\"thick\"}", "{\"min_height\":0}", "{\"min_height\":65}",
                "{\"min_radius\":5.5}", "{\"species\":[\"not an id\"]}", "{\"radius\":5}", "{\"with\":\"An Axe\"}", "{\"with\":\"##axes\"}", "{\"sneaking\":1}"}) {
            assertTrue(tree(bad).isError(), bad + " was taken");
        }
    }

    @Test
    void howALogIsTouched() {
        final Tool axes = new Tool(ResourceLocation.withDefaultNamespace("axes"), true);
        assertEquals(new LogRules(Optional.empty(), false), LogRules.read(JsonParser.parseString("{}").getAsJsonObject()).getOrThrow());
        assertEquals(new LogRules(Optional.of(axes), true), LogRules.read(JsonParser.parseString("{\"with\":\"#minecraft:axes\",\"sneaking\":true}").getAsJsonObject()).getOrThrow());
        assertTrue(LogRules.read(JsonParser.parseString("{\"min_radius\":5}").getAsJsonObject()).isError());
    }

    @Test
    void aTreeLeavesALogOnlyWhereTheFileSaysSo() {
        assertFalse(((FellOutcome) fell("{\"toward\":\"lean\"}").getOrThrow()).lies());
        assertTrue(((FellOutcome) fell("{\"log\":true}").getOrThrow()).lies());
        assertTrue(fell("{\"log\":\"yes\"}").isError());
    }

    @Test
    void theFallIsOneOfSevenWords() {
        assertEquals(Toward.LEAN, ((FellOutcome) fell("{\"type\":\"pollard:fell\"}").getOrThrow()).toward());
        for (final Toward way : Toward.values()) {
            assertEquals(way, ((FellOutcome) fell("{\"type\":\"pollard:fell\",\"toward\":\"" + way.getSerializedName() + "\"}").getOrThrow()).toward());
        }
        for (final String bad : new String[] {"{\"toward\":\"up\"}", "{\"toward\":3}", "{\"way\":\"north\"}"}) assertTrue(fell(bad).isError(), bad + " was taken");
    }

    @Test
    void theWordsMeanWhatTheySay() {
        final Lean west = new Lean(2, -1, 0);
        assertEquals(Direction.NORTH, Toward.NORTH.from(west, Direction.EAST));
        assertEquals(Direction.EAST, Toward.EAST.from(west, null));
        assertEquals(Direction.SOUTH, Toward.SOUTH.from(west, null));
        assertEquals(Direction.WEST, Toward.WEST.from(west, Direction.EAST));
        assertEquals(Direction.WEST, Toward.LEAN.from(west, Direction.EAST));
        assertEquals(Direction.EAST, Toward.AWAY.from(west, Direction.EAST));
        assertEquals(Direction.WEST, Toward.AWAY.from(west, null));
        assertEquals(Direction.WEST, Toward.AIMED.from(west, Direction.EAST));
    }
}
