package dev.acemagex.stint.test;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * {@code stint:test_remains}, the test switch's stand-in for what a failed stint leaves (0.7.0, docs/data-formats-carving-and-patterns.md):
 * an item registered only with {@code -Dstint.test=true}, named only by Stint's own test files. Its model is the
 * vanilla stick's; nothing outside the test data names it. Cantrip's broken staff takes its place in segment 16.
 */
public final class TestRemains {

    public static final String NAME = "test_remains";
    private static DeferredHolder<Item, Item> item;

    private TestRemains() {
    }

    /** Called only under the test switch. */
    public static void register(final IEventBus modBus) {
        final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, "stint");
        item = items.register(NAME, () -> new Item(new Item.Properties()));
        items.register(modBus);
    }

    public static boolean registered() {
        return item != null;
    }
}
