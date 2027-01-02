package dev.acemagex.anneal.piece;

import com.mojang.serialization.Codec;
import dev.acemagex.anneal.Anneal;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.station.AnnealBlocks;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Anneal's items: the piece while it is worked, and a small placeholder set of a blank, what it becomes, and a hammer. */
public final class AnnealItems {

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Anneal.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Anneal.MOD_ID);

    /** {@code anneal:piece}: a piece's work, heat and history. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PieceState>> PIECE_STATE =
            COMPONENTS.registerComponentType("piece", b -> b.persistent(PieceState.CODEC).networkSynchronized(PieceState.STREAM_CODEC).cacheEncoding());

    /** {@code anneal:charge}: which ore a half-smelted charge is of, and how far it has come. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ChargeState>> CHARGE_STATE =
            COMPONENTS.registerComponentType("charge", b -> b.persistent(ChargeState.CODEC).networkSynchronized(ChargeState.STREAM_CODEC).cacheEncoding());
    /** {@code anneal:purity}: how clean a bloomery made this metal, 0 to 100. It stays on whatever the piece becomes until it is finished. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PURITY =
            COMPONENTS.registerComponentType("purity", b -> b.persistent(Codec.intRange(0, 100)).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Any blank once it has been in the fire or under the hammer, whatever it is to become. */
    public static final DeferredItem<PieceItem> PIECE = ITEMS.registerItem("piece", PieceItem::new, new Item.Properties().stacksTo(1));
    /** A charge lifted out of a bloomery before it was done. */
    public static final DeferredItem<ChargeItem> HALF_SMELTED_CHARGE = ITEMS.registerItem("half_smelted_charge", ChargeItem::new, new Item.Properties().stacksTo(1));
    /** What a bloomery gives: metal with its slag still in it. */
    public static final DeferredItem<Item> RAW_LUMP = ITEMS.registerSimpleItem("raw_lump");
    public static final DeferredItem<Item> BLADE_BLANK = ITEMS.registerSimpleItem("blade_blank");
    public static final DeferredItem<Item> PLAIN_BLADE = ITEMS.registerSimpleItem("plain_blade", new Item.Properties().stacksTo(1));
    /** Stands at the anvil's foot and picks the blade among what its blank can become. Never used up. */
    public static final DeferredItem<Item> BLADE_PATTERN = ITEMS.registerSimpleItem("blade_pattern", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SMITHS_HAMMER = ITEMS.registerSimpleItem("smiths_hammer", new Item.Properties().stacksTo(1));

    /** What strikes at the smith's anvil. */
    public static final TagKey<Item> HAMMERS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Anneal.MOD_ID, "hammers"));

    static {
        ITEMS.registerSimpleBlockItem(AnnealBlocks.FORGE_HEARTH);
        ITEMS.registerSimpleBlockItem(AnnealBlocks.SMITHS_ANVIL);
        ITEMS.registerSimpleBlockItem(AnnealBlocks.QUENCH_TROUGH);
        ITEMS.registerSimpleBlockItem(AnnealBlocks.BLOOMERY);
    }

    private AnnealItems() {
    }

    public static void register(final IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(AnnealBlocks.BLOOMERY);
                e.accept(AnnealBlocks.FORGE_HEARTH);
                e.accept(AnnealBlocks.SMITHS_ANVIL);
                e.accept(AnnealBlocks.QUENCH_TROUGH);
            } else if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(SMITHS_HAMMER);
                e.accept(BLADE_PATTERN);
            } else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(RAW_LUMP);
                e.accept(BLADE_BLANK);
                e.accept(PLAIN_BLADE);
            }
        });
    }

    /** A piece at a temperature, nothing done to it yet. */
    public static ItemStack piece(final ResourceLocation work, final double degrees, final long now) {
        return piece(new PieceState(work, Piece.blank(degrees, now)));
    }

    public static ItemStack piece(final PieceState state) {
        final ItemStack stack = new ItemStack(PIECE.get());
        stack.set(PIECE_STATE.get(), state);
        return stack;
    }

    /** Whether a station takes this: a piece whose work is known, or the blank of some work. */
    public static boolean workable(final Definitions<Item> defs, final ItemStack stack) {
        final PieceState state = stack.get(PIECE_STATE.get());
        return state != null ? defs.works().containsKey(state.work()) : !stack.isEmpty() && defs.ofBlank(stack.getItem()).isPresent();
    }

    /**
     * The one piece a station takes from this stack, read at {@code now} and its danger said, as whoever lays it down does: a piece as it has cooled since, or a new one from a
     * blank, at the air's heat, with the blank's own name and whatever else was put on it. The stack itself is not changed; empty when it is neither.
     */
    public static ItemStack laid(final Definitions<Item> defs, final ItemStack stack, final long now) {
        final Optional<Reading> reading = Reading.inAir(defs, stack, now);
        if (reading.isPresent()) return with(stack.copyWithCount(1), reading.get().warned().now());
        return defs.ofBlank(stack.getItem()).flatMap(id -> defs.metalOf(defs.works().get(id)).map(metal -> {
            final ItemStack piece = piece(id, metal.air(), now);
            piece.applyComponents(stack.getComponentsPatch());
            return piece;
        })).orElse(ItemStack.EMPTY);
    }

    /**
     * What lies on the anvil after a work's last blow: what it made, or where that is the blank of another work, the same metal as a piece of
     * that one, still hot. What was put on the old piece, such as its Purity and a name, goes on with it.
     *
     * @param made    what the work made, as the listeners of the made notice left it
     * @param piece   the old piece, its last blow written
     * @param pattern what picks among several works of that blank; with none of theirs it stays open
     */
    public static ItemStack goesOn(final Definitions<Item> defs, final ItemStack made, final ItemStack piece, final Optional<Item> pattern) {
        final ResourceLocation next = made.getCount() == 1 ? defs.chosen(made.getItem(), pattern).or(() -> defs.ofBlank(made.getItem())).orElse(null) : null;
        if (next == null) return made;
        final ItemStack on = piece.copy();
        on.applyComponents(made.getComponentsPatch());
        on.set(PIECE_STATE.get(), new PieceState(next, piece.get(PIECE_STATE.get()).piece().goingOn(defs.works().get(next).shaping())));
        return on;
    }

    /** How clean a bloomery made this metal, 0 to 100; 0 for metal that none did. */
    public static int purity(final ItemStack stack) {
        return stack.getOrDefault(PURITY.get(), 0);
    }

    /** The best a blank can be forged to, 0 to 1; empty for anything else. A piece may have faults by now, and then it is less. */
    public static Optional<Double> bestOfBlank(final Definitions<Item> defs, final ItemStack stack) {
        return defs.ofBlank(stack.getItem()).map(defs.works()::get).flatMap(defs::metalOf).map(metal -> metal.best().at(purity(stack)));
    }

    /** The same stack with its piece as given: other mods' components on it stay. */
    public static ItemStack with(final ItemStack stack, final Piece piece) {
        stack.set(PIECE_STATE.get(), stack.get(PIECE_STATE.get()).with(piece));
        return stack;
    }

    /** What is handed back of a piece: the piece, or the blank it was when nothing was done to it and it has no colour yet. */
    public static ItemStack lifted(final ItemStack stack, final Reading reading) {
        if (!reading.now().untouched() || !reading.metal().cold(reading.now().degrees())) return with(stack, reading.now());
        final ItemStack blank = new ItemStack(reading.work().blank());
        blank.applyComponents(stack.getComponentsPatch().forget(type -> type == PIECE_STATE.get()));
        return blank;
    }
}
