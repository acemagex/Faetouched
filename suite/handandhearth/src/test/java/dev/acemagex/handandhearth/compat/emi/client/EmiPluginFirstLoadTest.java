package dev.acemagex.handandhearth.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.HearthData;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiStack;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** EMI loads the plugin through its annotation and calls it; here with a stand-in for its registry, and with the game's items but no game. */
class EmiPluginFirstLoadTest {

    /** As the server sends it. */
    private static final String WORK = """
            { "at": [%s], "takes": "minecraft:clay_ball", "stages": [{ "name": "setting",
              "doses": [{ "name": "time", "gains": 1, "right": { "min": 100 } }], "lift": { "right": { "item": "minecraft:brick", "count": 2 } } }] }""";

    private static final Supplier<Definitions<Item>> FILES = HearthEmiPlugin.files;

    private final List<String> calls = new ArrayList<>();
    private final List<EmiRecipe> recipes = new ArrayList<>();

    @BeforeAll
    static void items() {
        // the game's own classes ask NeoForge for the mods found at launch; here there are none
        if (LoadingModList.get() == null) LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private EmiRegistry registry() {
        return (EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName());
            if (args != null && args.length == 1 && args[0] instanceof final EmiRecipe recipe) recipes.add(recipe);
            return method.getReturnType() == boolean.class ? false : method.getReturnType() == int.class ? 0 : null;
        });
    }

    @AfterEach
    void restore() {
        HearthEmiPlugin.files = FILES;
    }

    @Test
    void withNothingToShowItAddsNothing() {
        HearthEmiPlugin.files = Definitions::empty;
        final HearthEmiPlugin plugin = assertDoesNotThrow(HearthEmiPlugin::new);
        assertDoesNotThrow(() -> plugin.register(registry()));
        assertEquals(List.of(), calls);
    }

    @Test
    void eachStationThatIsThereHasATabWithItsPages() {
        final String none = "{ }";
        final JsonElement files = JsonParser.parseString("{ \"stations\": { \"minecraft:anvil\": " + none + ", \"minecraft:fire\": " + none + ", \"test:gone\": " + none + " }, \"processes\": { \"test:sets\": " + WORK.formatted("\"minecraft:anvil\", \"minecraft:fire\", \"test:gone\"")
                + ", \"test:wets\": " + WORK.formatted("\"minecraft:anvil\"") + " } }");
        final Definitions<Item> read = Definitions.codec(HearthData.ITEM).parse(JsonOps.INSTANCE, files).getOrThrow();
        HearthEmiPlugin.files = () -> read;
        new HearthEmiPlugin().register(registry());
        // two pages in one tab; a fire has no item, so nothing stands for it; the third block is not in the game
        assertEquals(List.of("addCategory", "addWorkstation", "addRecipe", "addRecipe", "addCategory", "addRecipe"), calls);
        assertEquals(List.of("handandhearth:/minecraft/anvil/test/sets/1", "handandhearth:/minecraft/anvil/test/wets/1", "handandhearth:/minecraft/fire/test/sets/1"), recipes.stream().map(r -> r.getId().toString()).toList());
        final EmiRecipe anvil = recipes.getFirst();
        assertEquals("handandhearth:minecraft/anvil", anvil.getCategory().getId().toString());
        assertEquals(List.of(Items.CLAY_BALL), anvil.getInputs().stream().flatMap(i -> i.getEmiStacks().stream()).map(EmiStack::getKey).toList());
        assertEquals(List.of(Items.BRICK), anvil.getOutputs().stream().map(EmiStack::getKey).toList());
        assertEquals(2, anvil.getOutputs().getFirst().getAmount());
    }

    @Test
    void aFaultInsideIsNotPassedOn() {
        HearthEmiPlugin.files = () -> {
            throw new IllegalStateException("a stand-in fault");
        };
        assertDoesNotThrow(() -> new HearthEmiPlugin().register(registry()));
        assertEquals(List.of(), calls);
    }
}
