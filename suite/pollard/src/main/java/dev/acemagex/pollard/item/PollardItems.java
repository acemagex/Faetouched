package dev.acemagex.pollard.item;

import dev.acemagex.pollard.Pollard;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What a feller carries beside an axe. */
public final class PollardItems {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Pollard.MOD_ID);

    /** Hung on a trunk it shows how the tree leans. */
    public static final DeferredItem<PlumbLineItem> PLUMB_LINE = ITEMS.registerItem("plumb_line", PlumbLineItem::new, new Item.Properties().stacksTo(1));
    /** Driven into the back cut it tips a tree that leans the other way. */
    public static final DeferredItem<Item> FELLING_WEDGE = ITEMS.registerSimpleItem("felling_wedge", new Item.Properties().stacksTo(16));

    private PollardItems() {
    }

    public static void register(final IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            e.accept(PLUMB_LINE);
            e.accept(FELLING_WEDGE);
        });
    }
}
