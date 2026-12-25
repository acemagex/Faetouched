package dev.acemagex.nock.item;

import dev.acemagex.nock.Nock;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.stick.NockBlocks;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Nock's items: the bow being made, and a placeholder knife to scrape it with. */
public final class NockItems {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Nock.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nock.MOD_ID);

    /** {@code nock:bow}: the limbs of a bow being made and what was done to them. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Bow>> BOW =
            COMPONENTS.registerComponentType("bow", b -> b.persistent(BowForm.CODEC).networkSynchronized(BowForm.STREAM_CODEC).cacheEncoding());

    public static final DeferredItem<RoughBowItem> ROUGH_BOW = ITEMS.registerItem("rough_bow", RoughBowItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> DRAWKNIFE = ITEMS.registerSimpleItem("drawknife", new Item.Properties().durability(250));

    /** What takes a shaving off a limb. */
    public static final TagKey<Item> SCRAPERS = TagKey.create(Registries.ITEM, Nock.id("scrapers"));

    static {
        ITEMS.registerSimpleBlockItem(NockBlocks.TILLERING_STICK);
    }

    private NockItems() {
    }

    public static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(NockBlocks.TILLERING_STICK);
            else if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(DRAWKNIFE);
            else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(ROUGH_BOW);
        });
    }

    public static ItemStack roughBow(final Bow bow) {
        final ItemStack stack = new ItemStack(ROUGH_BOW.get());
        stack.set(BOW.get(), bow);
        return stack;
    }

    /** The same stack with its bow as given: whatever else was put on it stays. */
    public static ItemStack with(final ItemStack stack, final Bow bow) {
        final ItemStack out = stack.copyWithCount(1);
        out.set(BOW.get(), bow);
        return out;
    }
}
