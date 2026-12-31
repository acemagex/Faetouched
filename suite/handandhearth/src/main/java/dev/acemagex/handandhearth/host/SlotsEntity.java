package dev.acemagex.handandhearth.host;

import dev.acemagex.handandhearth.data.Definitions.End;
import dev.acemagex.handandhearth.data.Definitions.Seen;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Hands;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.helve.api.Part;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A station whose slots each hold one thing and its work: the layers of a stack, the places of a surface. How many there are
 * is the block's, and never changes while it stands.
 */
public abstract class SlotsEntity extends HostEntity {

    /** What lies in a slot, and what it became at the end it has reached, once somebody asked for that. */
    private record Slot(ItemStack thing, @Nullable Made made) {
        static final Slot FREE = new Slot(ItemStack.EMPTY, null);
    }

    /** Made once, for whoever asks first, and kept for whoever takes it: no asking twice for a better one. */
    private record Made(End end, ItemStack stack) { }

    private static final String COUNT = "_count";

    private final List<Slot> slots;
    /** What a save has in slots this block no longer has. */
    private final List<ItemStack> over = new ArrayList<>();
    private final SlotsParts parts = new SlotsParts(this);

    protected SlotsEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState is, final ResourceLocation asker, final int count) {
        super(type, pos, is, asker);
        slots = new ArrayList<>(Collections.nCopies(count, Slot.FREE));
    }

    // ---- what each kind says -------------------------------------------------------------------------------------------

    /** Whether something may be laid into this slot, as far as the others go: on a stack it is the lowest free one alone. */
    protected abstract boolean opens(int slot);

    /** Whether what lies in this slot may be taken, as far as the others go: on a stack it is the top one alone. */
    protected abstract boolean reaches(int slot);

    // ---- and of its parts, which are Helve's -----------------------------------------------------------------------------

    /** Whether a click on a part works its slot. Otherwise the block takes the clicks, and the parts are there for sending alone. */
    protected abstract boolean byParts();

    /** The slots that have a part now, each with a key of its own. */
    protected abstract int[] worked();

    protected abstract String key(int slot);

    /** The slot a thing goes into that is sent to this part. */
    protected abstract OptionalInt slot(String part);

    /** The part of a slot as it is now. */
    protected abstract Part part(int slot);

    /** What a hand works besides, by the names the station's file has for them. */
    protected Map<String, Part> handles() {
        return Map.of();
    }

    /** Where the arrow is that sends what is finished on: beside the things, on none of them. */
    protected abstract Part arrow();

    // ----

    protected SlotsBlock block() {
        return (SlotsBlock) getBlockState().getBlock();
    }

    /** Whether it takes a tool to lift, and so no machine does. */
    private boolean tooled() {
        return block().tool().isPresent();
    }

    /** Nothing begins where nothing was laid, unless a kind says so. */
    @Override
    protected boolean begins(final int slot) {
        return false;
    }

    /** Draws its parts. A kind that shows more does that as well. */
    @Override
    protected void show() {
        parts.show();
    }

    /** Its parts are elsewhere now: they are put anew. */
    protected final void moved() {
        if (parts.there()) parts.put();
    }

    public final SlotsParts parts() {
        return parts;
    }

    // ---- what lies here ------------------------------------------------------------------------------------------------

    @Override
    public final int count() {
        return slots.size();
    }

    @Override
    protected final boolean taken(final int slot) {
        return !free(slot);
    }

    /** Whether nothing lies in a slot, and nothing grows there. What grew by a file that is gone takes no room. */
    public final boolean free(final int slot) {
        return slots.get(slot) == Slot.FREE && work(slot).filter(w -> engine().stage(w).isPresent()).isEmpty();
    }

    /** Where nothing was laid only what begins by itself goes on: its file may have changed since, and the parts of a save need not agree. */
    @Override
    protected final State kept(final State was) {
        State is = was;
        for (int k = 0; k < count(); k++) {
            if (slots.get(k) == Slot.FREE && work(k).flatMap(w -> engine().process(w.process())).filter(p -> !p.byItself()).isPresent()) is = Hands.off(is, k);
        }
        return is;
    }

    /** Whether something goes on in a slot where nothing was laid. */
    private boolean grows(final int slot) {
        return slots.get(slot).thing().isEmpty() && work(slot).isPresent();
    }

    /** How many things there are to take, or were laid: what still grows is none yet. */
    public final int lying() {
        return (int) IntStream.range(0, count()).filter(k -> !free(k) && (!grows(k) || gives(k))).count();
    }

    final ItemStack thing(final int slot) {
        return slots.get(slot).thing();
    }

    /** Whether there is work for this here at all. */
    public final boolean knows(final ItemStack stack) {
        return Pieces.work(HearthData.of(level), station(), stack).isPresent();
    }

    /** Whether one of this would be laid into the slot (server). What a pool has room for goes there first. */
    public final boolean takes(final int slot, final ItemStack stack) {
        return opens(slot) && wouldTake(slot, stack);
    }

    /** The same once the slots before it are filled: who asks ahead for several things asks slot after slot. */
    final boolean wouldTake(final int slot, final ItemStack stack) {
        return slot >= 0 && slot < count() && free(slot) && knows(stack) && fills(stack).isEmpty();
    }

    /** How the thing in a slot stands, as it is shown; right for what only lies there. */
    protected final Fit stands(final int slot) {
        final Engine<Yield<Item>> engine = engine();
        return work(slot).flatMap(w -> engine.stage(w).map(s -> s.shown(s.fit(w)))).orElse(Fit.RIGHT);
    }

    // ---- acts ----------------------------------------------------------------------------------------------------------

    /** Lays one of these into a slot (server); only what {@link #takes} says yes to. */
    public final void lay(final int slot, final ItemStack stack) {
        settle();
        final Work work = Pieces.work(HearthData.of(level), station(), stack).orElseThrow();
        acted(slot, new Slot(Pieces.bare(stack), null), Hands.put(Hands.off(state, slot), slot, work));
    }

    /** Takes out what lies in a slot (server); empty where it cannot be taken yet, and then nothing changes. */
    public final Optional<ItemStack> lift(final int slot, @Nullable final ServerPlayer by) {
        settle();
        if (state == null || slot < 0 || slot >= count() || free(slot) || !reaches(slot)) return Optional.empty();
        if (by != null && by.isFakePlayer() && !forMachines(slot)) return Optional.empty();
        final Optional<ItemStack> stack = switch (Hands.lift(engine(), state, slot)) {
            case Lifted.Nothing<Yield<Item>> n -> n.refused() ? Optional.empty() : Optional.of(slots.get(slot).thing());
            case Lifted.Piece<Yield<Item>> p -> Optional.of(Pieces.half(HearthData.of(level), slots.get(slot).thing(), p.piece()));
            case Lifted.Thing<Yield<Item>> t -> made(slot, t, by);
        };
        if (stack.isPresent()) done(slot);
        return stack.map(ItemStack::copy);
    }

    /** A slot after its thing was taken: free, or starting over. What it was made by may have changed the others meanwhile. */
    private void done(final int slot) {
        final State after = Hands.lift(engine(), state, slot).after();
        acted(slot, after.slots().get(slot).isEmpty() || grows(slot) ? Slot.FREE : new Slot(slots.get(slot).thing(), null), after);
    }

    private void acted(final int slot, final Slot now, final State after) {
        slots.set(slot, now);
        state = after;
        // before anything that may fail: Helve goes by it when it has to say who holds the thing
        parts.changed(slot);
        write();
        show();
    }

    /**
     * What the thing in a slot became: made now, or the same as when it was first asked for. Empty if whoever heard of it changed
     * the slot meanwhile. An empty stack if they left nothing of it: the slot is then done with, and it is for the caller to say so.
     */
    private Optional<ItemStack> made(final int slot, final Lifted.Thing<Yield<Item>> t, @Nullable final ServerPlayer by) {
        final Slot here = slots.get(slot);
        final Optional<Work> work = work(slot);
        final End end = end(t);
        if (here.made() != null && here.made().end().equals(end)) return Optional.of(here.made().stack());
        final ItemStack stack = make(here.thing(), t, by);
        // where something grew the slot looks like any free one: its work tells whether that is still there
        if (slots.get(slot) != here || !work(slot).equals(work) || !reaches(slot)) return Optional.empty();
        if (stack.isEmpty()) return Optional.of(ItemStack.EMPTY);
        slots.set(slot, new Slot(here.thing(), new Made(end, stack)));
        write();
        return Optional.of(stack);
    }

    private ItemStack make(final ItemStack from, final Lifted.Thing<Yield<Item>> t, @Nullable final ServerPlayer by) {
        final Outputs out = Outputs.ofItems(List.of(plain(t)));
        make(end(t), from.isEmpty() ? List.of() : List.of(from), List.of(), out, by);
        return out.items().getFirst();
    }

    private static ItemStack plain(final Lifted.Thing<Yield<Item>> t) {
        return new ItemStack(t.thing().item(), t.thing().count());
    }

    /**
     * What is done in a stage that says so falls out beneath, unless a whole block lies there: then it stays, for a hand or a
     * hopper. Nobody takes it, so no guard is asked, as with a gas.
     */
    @Override
    public final void drop() {
        BlockPos under = null;
        for (int k = count() - 1; k >= 0; k--) {
            // whoever hears of a making may take the block away
            if (state == null || isRemoved()) return;
            if (work(k).flatMap(engine()::stage).filter(Stage::drops).isEmpty() || !gives(k)) continue;
            if (under == null) {
                under = worldPosition.below();
                if (level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) return;
            }
            final ItemStack fell = lift(k, null).orElse(ItemStack.EMPTY).copy();
            while (!fell.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, under.getX() + 0.5, under.getY() + 0.7, under.getZ() + 0.5, fell.split(fell.getMaxStackSize()), 0, 0, 0));
            }
        }
    }

    @Override
    public final boolean anyFree() {
        return IntStream.range(0, count()).anyMatch(k -> opens(k) && free(k));
    }

    /** The last slot's thing first. What could not be lifted yet falls half worked, and what still grew is gone. */
    @Override
    public final List<ItemStack> fall() {
        settle();
        final List<Slot> lay = List.copyOf(slots);
        final State last = state;
        // nothing lies here from now on, whatever the listeners do
        Collections.fill(slots, Slot.FREE);
        state = null;
        final List<ItemStack> out = new ArrayList<>(over);
        over.clear();
        for (int k = lay.size() - 1; k >= 0; k--) {
            final Slot slot = lay.get(k);
            final Work work = last == null ? null : last.slots().get(k).orElse(null);
            if (work == null) out.add(slot.thing());
            else if (!(Hands.lift(engine(), last, k) instanceof final Lifted.Thing<Yield<Item>> t)) out.addAll(left(work, 1).orElseGet(() -> List.of(Pieces.half(HearthData.of(level), slot.thing(), work))));
            else out.add(slot.made() != null && slot.made().end().equals(end(t)) ? slot.made().stack() : make(slot.thing(), t, null));
        }
        out.removeIf(ItemStack::isEmpty);
        return out;
    }

    // ---- what is finished ----------------------------------------------------------------------------------------------

    /** Whether what lies in a slot is something a machine may take: finished, never a half-worked piece. Nothing is made for the asking. */
    public final boolean ready(final int slot) {
        if (tooled() || state == null || slot < 0 || slot >= count() || free(slot) || !reaches(slot)) return false;
        if (level.getGameTime() - state.looked() < GLANCE && !gives(slot)) return false;
        settle();
        return gives(slot) && forMachines(slot);
    }

    /** Whether a machine may lift in the stage that a slot is in. */
    private boolean forMachines(final int slot) {
        return work(slot).flatMap(engine()::stage).map(Stage::machines).orElse(true);
    }

    /** Whether what lies in a slot is done: not a half-worked piece, nor one that cannot be taken yet. */
    public final boolean finished(final int slot) {
        settle();
        return state != null && !free(slot) && gives(slot);
    }

    /** Whether what lies in a slot may be sent on with one click, as of the last look. */
    final boolean sendable(final int slot) {
        return !tooled() && state != null && !free(slot) && reaches(slot) && gives(slot);
    }

    private boolean gives(final int slot) {
        return work(slot).isEmpty() || Hands.lift(engine(), state, slot) instanceof Lifted.Thing;
    }

    /**
     * What is handed over if somebody takes what is {@link #ready}. Made here if nobody asked before, for a hopper takes it as
     * read that it is then handed the very thing it was offered. Where nothing came of it, the slot is done with.
     */
    public final ItemStack offered(final int slot, @Nullable final ServerPlayer by) {
        if (!(Hands.lift(engine(), state, slot) instanceof final Lifted.Thing<Yield<Item>> t)) return slots.get(slot).thing();
        final Optional<ItemStack> what = made(slot, t, by);
        if (what.filter(ItemStack::isEmpty).isPresent()) done(slot);
        return what.orElse(ItemStack.EMPTY);
    }

    /** Whether all of what is offered has to be taken at once: its slot starts over then, and has no room for a rest. */
    public final boolean whole(final int slot) {
        return Hands.lift(engine(), state, slot) instanceof final Lifted.Thing<Yield<Item>> t && t.after().slots().get(slot).isPresent();
    }

    /** Hands so many of what is offered over; what is left of it lies there as it is. */
    public final ItemStack hand(final int slot, final int count) {
        final ItemStack all = offered(slot, null);
        if (all.getCount() > count) acted(slot, new Slot(all.copyWithCount(all.getCount() - count), null), Hands.lift(engine(), state, slot).after());
        else done(slot);
        return all.copyWithCount(count);
    }

    /** What is to be seen in a slot: what it became, if it is finished, by its file alone while nobody has asked for it. */
    public final ItemStack shown(final int slot) {
        if (slot < 0 || slot >= count()) return ItemStack.EMPTY;
        return level instanceof ServerLevel && ready(slot) ? became(slot) : slots.get(slot).thing();
    }

    /** The thing in a slot, or what it became if it is finished, as of the last look. */
    private ItemStack became(final int slot) {
        final Slot here = slots.get(slot);
        if (state == null || !(Hands.lift(engine(), state, slot) instanceof final Lifted.Thing<Yield<Item>> t)) return here.thing();
        return here.made() != null && here.made().end().equals(end(t)) ? here.made().stack() : plain(t);
    }

    /** What is drawn in a slot: what its stage's file says, else what it became, or itself. Nothing where nothing lies, or the thing of a mod that is gone. */
    protected final Optional<PropModel> model(final int slot) {
        if (free(slot)) return Optional.empty();
        final Optional<PropModel> look = work(slot).flatMap(w -> Optional.ofNullable(ResourceLocation.tryParse(w.process())).flatMap(id -> HearthData.look(new Seen(id, w.stage()))));
        if (look.isPresent()) return look;
        final ItemStack thing = became(slot);
        return thing.isEmpty() ? Optional.empty() : Optional.of(new PropModel.Item(thing));
    }

    // ---- what is said about it -----------------------------------------------------------------------------------------

    @Override
    public final List<Component> telling(final int slot) {
        return slot < 0 || slot >= count() || free(slot) ? List.of() : telling(slot, became(slot).isEmpty() ? null : became(slot).getHoverName());
    }

    /** What would become of this here, for whoever is about to send it: the stage it would be in. */
    final Component note(final ItemStack stack) {
        return Pieces.work(HearthData.of(level), station(), stack).map(w -> Telling.stage(w.process(), w.stage())).orElseGet(Component::empty);
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------

    @Override
    public void clearContent() {
        Collections.fill(slots, Slot.FREE);
        over.clear();
        if (state != null) state = state.resized(0).resized(count());
        setChanged();
    }

    /** Its parts are there while it is loaded. What lay in slots this block no longer has falls. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || level.isClientSide() || isRemoved()) return;
        parts.put();
        if (over.isEmpty()) return;
        for (final ItemStack s : over) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), s);
        over.clear();
        write();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        parts.remove();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        final ListTag all = new ListTag();
        for (int k = 0; k < slots.size(); k++) {
            final Slot s = slots.get(k);
            if (s == Slot.FREE) continue;
            final CompoundTag one = thing(k, s.thing(), registries);
            if (s.made() != null) {
                written(one, "made", s.made().stack(), registries);
                one.putString("process", s.made().end().process().toString());
                one.putString("stage", s.made().end().stage());
                one.putString("fit", s.made().end().fit().name());
            }
            all.add(one);
        }
        for (final ItemStack s : over) all.add(thing(slots.size(), s, registries));
        tag.put("laid", all);
    }

    private static CompoundTag thing(final int slot, final ItemStack thing, final HolderLookup.Provider registries) {
        final CompoundTag one = new CompoundTag();
        one.putInt("slot", slot);
        written(one, "thing", thing, registries);
        return one;
    }

    /** The game writes no stack of more than 99, and whoever hears of a making may make more: the number is written beside it. */
    private static void written(final CompoundTag in, final String key, final ItemStack stack, final HolderLookup.Provider registries) {
        in.put(key, stack.copyWithCount(1).saveOptional(registries));
        in.putInt(key + COUNT, stack.getCount());
    }

    private static ItemStack read(final CompoundTag in, final String key, final HolderLookup.Provider registries) {
        final ItemStack stack = ItemStack.parseOptional(registries, in.getCompound(key));
        return in.contains(key + COUNT) ? stack.copyWithCount(in.getInt(key + COUNT)) : stack;
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Collections.fill(slots, Slot.FREE);
        over.clear();
        final ListTag all = tag.getList("laid", Tag.TAG_COMPOUND);
        for (int k = 0; k < all.size(); k++) {
            final CompoundTag one = all.getCompound(k);
            // the first stacks were saved without the numbers, the lowest layer first
            final int slot = one.contains("slot") ? one.getInt("slot") : k;
            final ItemStack thing = read(one, "thing", registries);
            if (slot >= 0 && slot < slots.size()) slots.set(slot, new Slot(thing, made(one, registries)));
            else over.add(thing);
        }
    }

    /** Null where nothing was made yet, or it cannot be read: then it is made again. */
    @Nullable
    private static Made made(final CompoundTag one, final HolderLookup.Provider registries) {
        final ResourceLocation process = ResourceLocation.tryParse(one.getString("process"));
        final Fit fit = Arrays.stream(Fit.values()).filter(f -> f.name().equals(one.getString("fit"))).findFirst().orElse(null);
        final ItemStack stack = read(one, "made", registries);
        return process == null || fit == null || stack.isEmpty() ? null : new Made(new End(process, one.getString("stage"), fit), stack);
    }
}
