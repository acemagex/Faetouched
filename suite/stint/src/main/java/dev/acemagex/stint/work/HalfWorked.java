package dev.acemagex.stint.work;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.run.Engine;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * {@code stint:half_worked}, a workpiece lifted off with work on it (0.14.0): it holds the item the piece was placed from,
 * its cells, and its stint as it stood. An item of its own rather than the first one with more on it: a half-carved log
 * that were still a log could be placed as one, or crafted with, and so come back whole. Put down, it is that piece again,
 * and the stint goes on at the next touch. Also the click that lifts one: a sneaking right-click with an empty main hand.
 * Internal: other mods reach both through {@code StintApi.workpieces()}.
 */
public final class HalfWorked {

    private static final Logger LOG = LogUtils.getLogger();
    public static final String NAME = "half_worked";
    private static final String FROM = "from";
    private static final String CELLS = "cells";
    private static final String PATTERN = "pattern";
    private static final String WORK = "work";
    private static final int REST = 10;

    private static DeferredHolder<Item, Item> item;
    private static DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> piece;

    private HalfWorked() {
    }

    /** What a half-worked piece holds; {@code work}: its stint's stored form, when one was under way. */
    record Kept(ItemStack from, CellGrid cells, Optional<ResourceLocation> pattern, Optional<CompoundTag> work) {
        boolean tall() {
            return cells.ny() > Workpiece.RESOLUTION;
        }
    }

    /** Registers the item and its component, always (not a test piece). */
    public static void register(final IEventBus modBus) {
        final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, "stint");
        final DeferredRegister.DataComponents components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "stint");
        piece = components.registerComponentType(NAME, b -> b.persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC));
        item = items.register(NAME, () -> new HalfWorkedItem(new Item.Properties().stacksTo(1)));
        components.register(modBus);
        items.register(modBus);
    }

    public static boolean is(final ItemStack stack) {
        return item != null && item.isBound() && stack.is(item.get());
    }

    static ItemStack of(final Kept kept, final HolderLookup.Provider registries) {
        final CompoundTag t = new CompoundTag();
        t.put(FROM, kept.from().save(registries));
        t.put(CELLS, CellGrid.CODEC.encodeStart(NbtOps.INSTANCE, kept.cells()).getOrThrow());
        kept.pattern().ifPresent(p -> t.putString(PATTERN, p.toString()));
        kept.work().ifPresent(w -> t.put(WORK, w));
        final ItemStack s = new ItemStack(item.get());
        s.set(piece.get(), CustomData.of(t));
        return s;
    }

    /** What a stack holds; empty for any other item, and, said once a try, for one that does not read. */
    static Optional<Kept> read(final ItemStack stack, final HolderLookup.Provider registries) {
        final CustomData data = is(stack) ? stack.get(piece.get()) : null;
        if (data == null) return Optional.empty();
        final CompoundTag t = data.copyTag();
        final ItemStack from = ItemStack.parseOptional(registries, t.getCompound(FROM));
        final Optional<CellGrid> cells = Optional.ofNullable(t.get(CELLS)).flatMap(c -> CellGrid.CODEC.parse(NbtOps.INSTANCE, c)
                .resultOrPartial(e -> LOG.warn("Stint: a half-worked piece's cells did not read: {}", e)));
        if (from.isEmpty() || cells.isEmpty() || !Workpiece.fits(cells.get())) return Optional.empty();
        return Optional.of(new Kept(from, cells.get(), Optional.of(t.getString(PATTERN)).filter(p -> !p.isEmpty()).map(ResourceLocation::tryParse),
                t.contains(WORK, Tag.TAG_COMPOUND) ? Optional.of(t.getCompound(WORK)) : Optional.empty()));
    }

    /** The item a half-worked piece was made from (a copy); empty for any other stack. */
    public static Optional<ItemStack> from(final ItemStack stack, final HolderLookup.Provider registries) {
        return read(stack, registries).map(k -> k.from().copy());
    }

    /** Whether a player's next right-click is one that lifts: sneaking, with an empty main hand; the off hand does not matter. */
    public static boolean lifting(final Player player) {
        return player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && player.isAlive() && !player.isSpectator();
    }

    /** A piece just lifted is not put down for {@link #REST} ticks, nor while that click is held: the game repeats it every 4, which would set it straight back. */
    static void rest(final Player player, final ItemStack lifted) {
        if (is(lifted)) player.getCooldowns().addCooldown(lifted.getItem(), REST);
    }

    /**
     * The click that lifts. In the event, not in the block's own use: the game skips a block's use when a sneaking player
     * holds anything in either hand. A piece with nothing to give is left to every other listener.
     */
    public static void onRightClick(final PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        // the click that lifted it is still held: it goes on resting
        final ItemStack inHand = e.getEntity().getMainHandItem();
        if (is(inHand) && e.getEntity().getCooldowns().isOnCooldown(inHand.getItem())) rest(e.getEntity(), inHand);
        if (!lifting(e.getEntity())) return;
        final Workpiece.Entity piece = Workpiece.at(e.getLevel(), e.getPos()).orElse(null);
        if (piece == null || !piece.liftable()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        final Engine engine = Stint.engine();
        final boolean held = engine != null && engine.heldByOther(p.serverLevel(), e.getPos(), p);
        if (WorkpiecesImpl.INSTANCE.take(p, e.getPos()) == WorkpieceResult.DONE) return;
        p.displayClientMessage(Component.translatable(held ? "stint.guard.held" : "stint.piece.not_now"), true);
    }

    /** The item: named after what it was made from, and put down as the piece it was. */
    private static final class HalfWorkedItem extends Item {

        HalfWorkedItem(final Properties p) {
            super(p);
        }

        @Override
        public Component getName(final ItemStack stack) {
            final CustomData data = stack.get(piece.get());
            final ResourceLocation id = data == null ? null : ResourceLocation.tryParse(data.copyTag().getCompound(FROM).getString("id"));
            return Component.translatable("item.stint.half_worked", id == null ? Component.translatable("block.stint.workpiece") : BuiltInRegistries.ITEM.get(id).getDescription());
        }

        @Override
        public InteractionResult useOn(final UseOnContext use) {
            if (use.getLevel().isClientSide()) return InteractionResult.SUCCESS;
            if (!(use.getPlayer() instanceof ServerPlayer p)) return InteractionResult.FAIL;
            final BlockPos at = new BlockPlaceContext(use).getClickedPos();
            final WorkpieceResult r = WorkpiecesImpl.INSTANCE.placeFrom(p, at, use.getClickedFace(), use.getItemInHand(), false, Optional.empty());
            if (r != WorkpieceResult.DONE) {
                p.displayClientMessage(Component.translatable(r == WorkpieceResult.NO_ITEM ? "stint.piece.unreadable" : "stint.piece.no_place"), true);
                return InteractionResult.FAIL;
            }
            use.getLevel().playSound(null, at, SoundType.WOOD.getPlaceSound(), SoundSource.BLOCKS, 1F, 0.8F);
            return InteractionResult.CONSUME;
        }
    }
}
