package dev.acemagex.qualia.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.qualia.recipe.DemandWalker;
import dev.emi.emi.api.EmiRegistry;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The EMI plugin's first load (the rule since 0.6.0's launch crash: every client entry point gets one): EMI loads the
 * class through its annotation and calls {@code register}; here a stand-in registry made with {@link Proxy} records the
 * calls, with no game, no recipes and no carry rules. Also the recipe JSON walk the index rests on.
 */
class EmiPluginFirstLoadTest {

    final List<String> calls = new ArrayList<>();

    EmiRegistry registry() {
        return (EmiRegistry) Proxy.newProxyInstance(EmiRegistry.class.getClassLoader(), new Class<?>[] {EmiRegistry.class}, (proxy, method, args) -> {
            calls.add(method.getName());
            return method.getReturnType() == boolean.class ? false : method.getReturnType() == int.class ? 0 : null;
        });
    }

    static final java.util.function.Supplier<net.minecraft.core.HolderLookup.Provider> REGISTRIES = QualiaEmiPlugin.registries;

    @AfterEach
    void restore() throws Exception {
        QualiaEmiPlugin.recipesOf = r -> r.getRecipeManager().getRecipes();
        QualiaEmiPlugin.carry = () -> dev.acemagex.qualia.Qualia.clientCarry().all();
        QualiaEmiPlugin.registries = REGISTRIES;
        recipeViewer(true);
    }

    /** Sets the client config's recipe_viewer value as a load of the file would (its field; the spec needs a file). */
    static void recipeViewer(final boolean on) throws Exception {
        final java.lang.reflect.Field f = dev.acemagex.qualia.client.ClientConfig.class.getDeclaredField("recipeViewer");
        f.setAccessible(true);
        f.setBoolean(null, on);
    }

    @Test
    void withTheSwitchOffNothingIsRegistered() throws Exception {
        QualiaEmiPlugin.recipesOf = r -> List.of();
        QualiaEmiPlugin.carry = Map::of;
        QualiaEmiPlugin.registries = () -> RegistryAccess.EMPTY;
        recipeViewer(false);
        new QualiaEmiPlugin().register(registry());
        assertEquals(0, QualiaEmiPlugin.lastDecorators);
        assertTrue(calls.isEmpty(), "no call on EMI's registry: " + calls);
    }

    @Test
    void theFirstRegisterAddsOneDecoratorAndThrowsNothing() {
        QualiaEmiPlugin.recipesOf = r -> List.of();
        QualiaEmiPlugin.carry = Map::of;
        QualiaEmiPlugin.registries = () -> RegistryAccess.EMPTY;
        final QualiaEmiPlugin plugin = assertDoesNotThrow(QualiaEmiPlugin::new);
        assertDoesNotThrow(() -> plugin.register(registry()));
        assertEquals(1, QualiaEmiPlugin.lastDecorators);
        assertEquals(0, QualiaEmiPlugin.lastPages);
        assertTrue(calls.contains("addRecipeDecorator"), String.valueOf(calls));
    }

    @Test
    void aFaultInsideIsCaughtNotPassedOn() {
        QualiaEmiPlugin.recipesOf = r -> {
            throw new IllegalStateException("a stand-in fault");
        };
        assertDoesNotThrow(() -> new QualiaEmiPlugin().register(registry()));
        assertEquals(0, QualiaEmiPlugin.lastDecorators);
    }

    @Test
    void theWalkFindsQualiasIngredientsAtAnyDepth() {
        final String create = "{\"type\":\"create:mixing\",\"ingredients\":[{\"item\":\"minecraft:coal\"},"
                + "{\"type\":\"qualia:fluid_quale\",\"fluids\":\"minecraft:water\",\"require\":{\"quale\":\"p:purity\",\"at_least\":80},\"amount\":250}]}";
        final String mbd2 = "{\"inputs\":{\"item\":[{\"content\":{\"type\":\"qualia:quale\",\"items\":\"minecraft:raw_iron\",\"require\":[{\"quale\":\"p:purity\",\"at_least\":90}],\"count\":1}}]}}";
        final List<DemandWalker.Found> a = DemandWalker.find(JsonParser.parseString(create));
        assertEquals(1, a.size());
        assertTrue(a.get(0).fluid());
        final List<DemandWalker.Found> b = DemandWalker.find(JsonParser.parseString(mbd2));
        assertEquals(1, b.size());
        assertEquals("minecraft:raw_iron", b.get(0).json().get("items").getAsString());
        assertEquals(0, DemandWalker.find(JsonParser.parseString("{\"type\":\"minecraft:smelting\",\"ingredient\":{\"item\":\"minecraft:raw_iron\"}}")).size());
    }

    @Test
    void aHolderThatIsNotEmisWidgetGroupGivesNoSlotsAndSaysSo() {
        // 0.8.1: a later EMI whose holder is another class must fall back to the default spot, visibly, not throw
        final dev.emi.emi.api.widget.WidgetHolder other = (dev.emi.emi.api.widget.WidgetHolder) Proxy.newProxyInstance(
                dev.emi.emi.api.widget.WidgetHolder.class.getClassLoader(), new Class<?>[] {dev.emi.emi.api.widget.WidgetHolder.class},
                (proxy, method, args) -> method.getReturnType() == int.class ? 100 : null);
        QualiaEmiPlugin.slotBoundsRead = true;
        assertEquals(0, QualiaEmiPlugin.slotBounds(other).size());
        assertEquals(false, QualiaEmiPlugin.slotBoundsRead);
    }

    /**
     * An info page's "kept by" goes on the recipe's own result when a selector of the entry matches it (B-114, Q6):
     * "*" and slot selectors were dropped, and a tag put the page on every item in it. Stand-in items (strings), since
     * a real item needs the game.
     */
    @Test
    void aCarryEntryMarksTheRecipesOwnResult() {
        final net.minecraft.resources.ResourceLocation ingot = net.minecraft.resources.ResourceLocation.parse("minecraft:iron_ingot");
        final java.util.function.Function<String, net.minecraft.resources.ResourceLocation> id = net.minecraft.resources.ResourceLocation::parse;
        final java.util.function.BiPredicate<String, net.minecraft.resources.ResourceLocation> inTag = (item, tag) -> tag.getPath().equals("ingots") && item.endsWith("_ingot");
        final java.util.Optional<String> result = java.util.Optional.of("minecraft:iron_ingot");
        final dev.acemagex.qualia.api.Carrier item = dev.acemagex.qualia.api.Carrier.ITEM;
        final dev.acemagex.qualia.carry.Selector any = new dev.acemagex.qualia.carry.Selector(item, dev.acemagex.qualia.carry.Selector.Match.ANY, null);
        final dev.acemagex.qualia.carry.Selector slot = dev.acemagex.qualia.carry.Selector.slot("product");
        final dev.acemagex.qualia.carry.Selector byId = new dev.acemagex.qualia.carry.Selector(item, dev.acemagex.qualia.carry.Selector.Match.ID, ingot);
        final dev.acemagex.qualia.carry.Selector other = new dev.acemagex.qualia.carry.Selector(item, dev.acemagex.qualia.carry.Selector.Match.ID,
                net.minecraft.resources.ResourceLocation.parse("minecraft:gold_ingot"));
        final dev.acemagex.qualia.carry.Selector tag = new dev.acemagex.qualia.carry.Selector(item, dev.acemagex.qualia.carry.Selector.Match.TAG,
                net.minecraft.resources.ResourceLocation.parse("c:ingots"));
        final dev.acemagex.qualia.carry.Selector fluid = new dev.acemagex.qualia.carry.Selector(dev.acemagex.qualia.api.Carrier.FLUID,
                dev.acemagex.qualia.carry.Selector.Match.ANY, null);
        // an ID selector names its one item, whatever the recipe's result (a byproduct, a result only a grid can say)
        final java.util.function.Function<net.minecraft.resources.ResourceLocation, java.util.Optional<String>> named = r -> java.util.Optional.of(r.toString());
        final java.util.Optional<String> none = java.util.Optional.empty();
        assertEquals(List.of("minecraft:iron_ingot"), QualiaEmiPlugin.keptItems(List.of(any), result, id, inTag, named), "\"*\" marks the result");
        assertEquals(List.of("minecraft:iron_ingot"), QualiaEmiPlugin.keptItems(List.of(slot), result, id, inTag, named), "a slot selector marks the result");
        assertEquals(List.of("minecraft:iron_ingot"), QualiaEmiPlugin.keptItems(List.of(byId), result, id, inTag, named));
        assertEquals(List.of("minecraft:iron_ingot"), QualiaEmiPlugin.keptItems(List.of(tag), result, id, inTag, named), "a tag marks the result alone, not every item in it");
        assertEquals(List.of("minecraft:gold_ingot"), QualiaEmiPlugin.keptItems(List.of(other), result, id, inTag, named), "an ID that is not the result: a byproduct, marked");
        assertEquals(List.of("minecraft:gold_ingot"), QualiaEmiPlugin.keptItems(List.of(other), none, id, inTag, named), "an ID with no result to say: marked");
        assertTrue(QualiaEmiPlugin.keptItems(List.of(tag), java.util.Optional.of("minecraft:stone"), id, inTag, named).isEmpty(), "a tag that does not hold the result");
        assertTrue(QualiaEmiPlugin.keptItems(List.of(fluid), result, id, inTag, named).isEmpty(), "a fluid selector");
        assertTrue(QualiaEmiPlugin.keptItems(List.of(any), none, id, inTag, named).isEmpty(), "no result to say");
        assertEquals(List.of("minecraft:iron_ingot"), QualiaEmiPlugin.keptItems(List.of(any, byId), result, id, inTag, named), "once each");
    }
}
