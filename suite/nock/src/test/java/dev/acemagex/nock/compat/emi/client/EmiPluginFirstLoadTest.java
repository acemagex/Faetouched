package dev.acemagex.nock.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.nock.compat.emi.client.NockEmiPlugin.Step;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Grade;
import dev.emi.emi.api.EmiRegistry;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** EMI finds the plugin by its annotation and calls it: here with a stand-in for its registry and no game. And its pages say what the shipped files do. */
class EmiPluginFirstLoadTest {

    private static final Supplier<List<Step>> STEPS = NockEmiPlugin.steps;
    private static final Path DATA = Path.of(System.getProperty("nock.data"));

    private final List<String> calls = new ArrayList<>();

    private EmiRegistry registry() {
        return (EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName());
            return method.getReturnType() == boolean.class ? false : method.getReturnType() == int.class ? 0 : null;
        });
    }

    @AfterEach
    void restore() {
        NockEmiPlugin.steps = STEPS;
    }

    @Test
    void withNoStepsThereAreNoTabs() {
        NockEmiPlugin.steps = List::of;
        final NockEmiPlugin plugin = assertDoesNotThrow(NockEmiPlugin::new);
        assertDoesNotThrow(() -> plugin.register(registry()));
        assertEquals(List.of(), calls);
    }

    @Test
    void aFaultStaysInside() {
        final boolean[] asked = new boolean[1];
        NockEmiPlugin.steps = () -> {
            asked[0] = true;
            throw new IllegalStateException("a stand-in fault");
        };
        assertDoesNotThrow(() -> new NockEmiPlugin().register(registry()));
        assertTrue(asked[0]);
        assertEquals(List.of(), calls);
    }

    private static JsonObject shipped(final String file) throws IOException {
        return JsonParser.parseString(Files.readString(DATA.resolve(file))).getAsJsonObject();
    }

    @Test
    void theArrowsPageCountsAsTheFileDoes() throws IOException {
        final JsonObject arrow = shipped("nock/stint/sequence/arrow.json");
        assertEquals(NockEmiPlugin.SHEAF, arrow.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt());
        final var inputs = arrow.getAsJsonArray("steps").get(0).getAsJsonObject().getAsJsonArray("input");
        assertEquals(3, inputs.size());
        for (final JsonElement in : inputs) assertEquals(NockEmiPlugin.OF_EACH, in.getAsJsonObject().get("count").getAsInt());
    }

    /** Its examples are bows a player could have made, one of each word. */
    @Test
    void theExamplesAreOneOfEachGrade() {
        final Figures f = Figures.PLACEHOLDER;
        final List<Grade> grades = new ArrayList<>();
        for (final double trueness : new double[] {0.95, 0.75, 0.45}) {
            final Bow bow = NockEmiPlugin.bent(trueness, f);
            assertTrue(bow.tillered(f), "it bears a full draw: " + bow);
            grades.add(Grade.of(bow.trueness(f)));
        }
        assertEquals(List.of(Grade.values()), grades);
    }

    /** The rows rough a bow out by a file of their own, with one click in place of the carving: the rest of it is the shipped one's. */
    @Test
    void theRowsUseTheShippedYield() throws IOException {
        assertEquals(shipped("nock/stint/sequence/rough_bow.json").get("yield"), shipped("stint/stint/sequence/test/nock_stave.json").get("yield"));
        assertEquals(shipped("nock/stint/target/bow_stave.json").get("kind"), shipped("stint/stint/target/test/nock_stave.json").get("kind"));
    }
}
