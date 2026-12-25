package dev.acemagex.nock.item;

import dev.acemagex.nock.Nock;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stave.StaveItem;
import dev.acemagex.nock.stick.NockBlocks;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Nock's items: the wood a bow begins as, the bow being made, the finished one, its string, and a placeholder knife. */
public final class NockItems {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Nock.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Nock.MOD_ID);

    /** {@code nock:bow}: the limbs of a bow being made and what was done to them. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Bow>> BOW =
            COMPONENTS.registerComponentType("bow", b -> b.persistent(BowForm.CODEC).networkSynchronized(BowForm.STREAM_CODEC).cacheEncoding());

    /** {@code nock:shot}: what a finished bow does to an arrow. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Shot>> SHOT =
            COMPONENTS.registerComponentType("shot", b -> b.persistent(ShotForm.CODEC).networkSynchronized(ShotForm.STREAM_CODEC).cacheEncoding());

    /** {@code nock:unstrung}: a finished bow whose string gave way. One without this has its string. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> UNSTRUNG =
            COMPONENTS.registerComponentType("unstrung", b -> b.persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    public static final DeferredItem<StaveItem> BOW_STAVE = ITEMS.registerItem("bow_stave", StaveItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<RoughBowItem> ROUGH_BOW = ITEMS.registerItem("rough_bow", RoughBowItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> DRAWKNIFE = ITEMS.registerSimpleItem("drawknife", new Item.Properties().durability(250));
    public static final DeferredItem<Item> BOWSTRING = ITEMS.registerSimpleItem("bowstring");

    /** Its string lasts as long as the game's own bow. Two worn ones make no third in a crafting grid: that would be a plain bow, whatever theirs were. */
    public static final DeferredItem<LongbowItem> LONGBOW = ITEMS.registerItem("longbow", LongbowItem::new, new Item.Properties().durability(384).setNoRepair());

    /** What takes a shaving off a limb. */
    public static final TagKey<Item> SCRAPERS = TagKey.create(Registries.ITEM, Nock.id("scrapers"));
    /** What a tillered bow is strung with. */
    public static final TagKey<Item> BOWSTRINGS = TagKey.create(Registries.ITEM, Nock.id("bowstrings"));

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
            else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(BOW_STAVE);
                e.accept(ROUGH_BOW);
                e.accept(BOWSTRING);
            } else if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(LONGBOW);
        });
    }

    public static ItemStack roughBow(final Bow bow) {
        final ItemStack stack = new ItemStack(ROUGH_BOW.get());
        stack.set(BOW.get(), bow);
        return stack;
    }

    /** A tillered bow with its string on: all that was put on it stays, and its limbs are now its shot. */
    public static ItemStack strung(final ItemStack tillered, final Shot shot) {
        final ItemStack out = tillered.transmuteCopy(LONGBOW.get(), 1);
        out.remove(BOW.get());
        out.set(SHOT.get(), shot);
        return out;
    }

    public static ItemStack longbow(final Shot shot) {
        final ItemStack stack = new ItemStack(LONGBOW.get());
        stack.set(SHOT.get(), shot);
        return stack;
    }

    /** The same stack with its bow as given: whatever else was put on it stays. */
    public static ItemStack with(final ItemStack stack, final Bow bow) {
        final ItemStack out = stack.copyWithCount(1);
        out.set(BOW.get(), bow);
        return out;
    }
}
