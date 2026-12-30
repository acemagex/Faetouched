package dev.acemagex.nock.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import dev.acemagex.nock.compat.emi.client.NockEmiPlugin.Step;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Effect;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Grade;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.registry.EmiTags;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** EMI finds the plugin by its annotation and calls it: here with a stand-in for its registry and no game. And its pages say what the shipped files do. */
class EmiPluginFirstLoadTest {

    private static final Supplier<List<Step>> STEPS = NockEmiPlugin.steps;
    private static final Path DATA = Path.of(System.getProperty("nock.data"));

    /** The two pages of EMI's own that show what the game refuses. */
    private static final List<String> REMOVED = List.of("removes emi:/crafting/repairing/nock/longbow", "removes emi:/grindstone/repairing/nock/longbow");

    private final List<String> calls = new ArrayList<>();

    private EmiRegistry registry() {
        return (EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName().equals("removeRecipes") ? "removes " + args[0] : method.getName());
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
        assertEquals(REMOVED, calls);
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
        assertEquals(REMOVED, calls);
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

    /** Parts that do the same share a page, so a hundred kinds of planks are one. */
    @Test
    void partsThatDoTheSameShareAPage() {
        final var pages = NockEmiPlugin.alike(Stream.of("oak", "birch", "spruce", "dark_oak"), wood -> switch (wood) {
            case "birch" -> Effect.wood(1.1, 0.75);
            case "dark_oak" -> Effect.wood(0.9, 0.95);
            default -> Effect.wood(1, 0.8);
        });
        assertEquals(List.of(List.of("oak", "spruce"), List.of("birch"), List.of("dark_oak")), List.copyOf(pages.values()));
    }

    /** One item three ways, as EMI holds it, with no game behind it. */
    private static final class OneItem extends EmiStack {

        private static final DataComponentType<Integer> WAY = DataComponentType.<Integer>builder().persistent(Codec.INT).build();
        private final int way;

        private OneItem(final int way) {
            this.way = way;
        }

        @Override
        public EmiStack copy() {
            final EmiStack out = new OneItem(way);
            out.setAmount(amount);
            out.comparison(comparison);
            return out;
        }

        @Override
        public boolean isEmpty() {
            return false;
        }

        @Override
        public DataComponentPatch getComponentChanges() {
            return DataComponentPatch.builder().set(WAY, way).build();
        }

        @Override
        public Object getKey() {
            return "longbow";
        }

        @Override
        public ResourceLocation getId() {
            return ResourceLocation.parse("test:longbow");
        }

        @Override
        public List<Component> getTooltipText() {
            return List.of();
        }

        @Override
        public Component getName() {
            return Component.empty();
        }

        @Override
        public void render(final GuiGraphics draw, final int x, final int y, final float delta, final int flags) { }
    }

    /** A slot shows a bow of each grade, and a player's own bow, like none of them, still finds the page. */
    @Test
    void aSlotShowsEveryGrade() {
        final List<EmiStack> grades = List.of(new OneItem(0), new OneItem(1), new OneItem(2));
        // EMI knows items by the class of their key, as it does once the game runs. This stand-in's key is a string
        EmiTags.ADAPTERS_BY_CLASS.map().put(String.class, null);
        try {
            assertEquals(1, EmiIngredient.of(grades).getEmiStacks().size(), "left to itself EMI takes them for one");
            assertEquals(List.of(0, 1, 2), NockEmiPlugin.each(grades).getEmiStacks().stream().map(s -> ((OneItem) s).way).toList());
        } finally {
            EmiTags.ADAPTERS_BY_CLASS.map().remove(String.class);
        }
        final EmiStack ofAPlayer = new OneItem(7);
        for (final EmiStack plain : grades) assertTrue(plain.isEqual(ofAPlayer), "the page's own list is as it was");
    }

    /** The rows rough a bow out by a file of their own, with one click in place of the carving: the rest of it is the shipped one's. */
    @Test
    void theRowsUseTheShippedYield() throws IOException {
        assertEquals(shipped("nock/stint/sequence/rough_bow.json").get("yield"), shipped("stint/stint/sequence/test/nock_stave.json").get("yield"));
        assertEquals(shipped("nock/stint/target/bow_stave.json").get("kind"), shipped("stint/stint/target/test/nock_stave.json").get("kind"));
    }
}
