package dev.acemagex.handandhearth.vessel;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.Definitions.End;
import dev.acemagex.handandhearth.data.Definitions.Mixed;
import dev.acemagex.handandhearth.data.Definitions.Seen;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.Mix;
import dev.acemagex.handandhearth.data.Mix.There;
import dev.acemagex.handandhearth.data.ProcessFile;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.data.Saved;
import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.rules.Batch;
import dev.acemagex.handandhearth.rules.Batch.Share;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Hands;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.heddle.api.Outputs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What a vessel keeps: up to eight stacks of things and one fluid, worked together as one batch. While all of it is just what a
 * process takes, so many times over, the work goes on and is the station's. When it is not, what was done is kept with each of
 * the things, and it goes on from there once they are a batch again.
 */
public final class VesselEntity extends HostEntity {

    /** Who asks, in Heddle's touch questions; and the kind of Helve's surface. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "vessel");
    /** How many stacks it holds. */
    public static final int STACKS = Mix.KINDS;
    /** How full it is shown at most, in the block state. */
    static final int FULL = 4;
    /** Of more things than this not all are named. */
    private static final int NAMED = 3;

    /** What the batch became at the end it has reached, once somebody asked for that: made once, and kept for whoever takes it. */
    private record Made(End end, List<ItemStack> things, FluidStack poured) { }

    /** Each lies there without its work, which is written on it only as it leaves. */
    private final NonNullList<ItemStack> things = NonNullList.withSize(STACKS, ItemStack.EMPTY);
    /** What was done to each stack, while all together is no batch. */
    private final List<Optional<Work>> done = new ArrayList<>(Collections.nCopies(STACKS, Optional.empty()));
    private FluidStack poured = FluidStack.EMPTY;
    /** What was done to a fluid that has nothing in it. With things in it, they alone remember. */
    private Optional<Work> soaked = Optional.empty();
    /** How many times over the batch is there. */
    private int times;
    /** Whether what is in it was made here: nothing begins on that until something is added. */
    private boolean rests;
    @Nullable
    private Made made;
    /** Counts what was put in and taken out. */
    private int acts;
    private final VesselParts parts = new VesselParts(this);
    /** What was last sent to be drawn; on a client, what has arrived. */
    private CompoundTag drawn = new CompoundTag();

    public VesselEntity(final BlockPos pos, final BlockState state) {
        super(HearthBlocks.VESSEL.get(), pos, state, ASKER);
    }

    // ---- what it is ----------------------------------------------------------------------------------------------------

    VesselBlock block() {
        return (VesselBlock) getBlockState().getBlock();
    }

    Direction front() {
        return getBlockState().getValue(VesselBlock.FACING);
    }

    public VesselParts parts() {
        return parts;
    }

    @Override
    public int count() {
        return 1;
    }

    @Override
    protected boolean taken(final int slot) {
        return !bare() || !poured.isEmpty();
    }

    /** Nothing begins where nothing is. */
    @Override
    protected boolean begins(final int slot) {
        return false;
    }

    /** At the vessel itself: it does not fill its block, and its lid is there. */
    @Override
    protected BlockPos from() {
        return worldPosition;
    }

    /** Under its lid nothing gets out. */
    @Override
    protected Optional<BlockPos> outlet() {
        return open() ? super.outlet() : Optional.empty();
    }

    @Override
    protected int over(final int slot) {
        return times;
    }

    @Override
    public String name(final int slot) {
        return "batch";
    }

    /** Whether no thing is in it; there may be a fluid. */
    private boolean bare() {
        return things.stream().allMatch(ItemStack::isEmpty);
    }

    /** What lies in one of its places, without what was done to it. */
    public ItemStack thing(final int place) {
        return things.get(place);
    }

    public FluidStack poured() {
        return poured;
    }

    /** How many times over the batch that is at work is there; 0 while there is none. */
    public int times() {
        return times;
    }

    private Definitions<Item> data() {
        return HearthData.of(level);
    }

    private static There<Item> there(final ItemStack stack, final int count) {
        return new There<>(stack.getItem(), tag -> stack.is(TagKey.create(Registries.ITEM, tag)), count);
    }

    private static There<ResourceLocation> there(final FluidStack stack, final int amount) {
        return new There<>(BuiltInRegistries.FLUID.getKey(stack.getFluid()), tag -> stack.is(TagKey.create(Registries.FLUID, tag)), amount);
    }

    private List<There<Item>> things() {
        return things.stream().filter(s -> !s.isEmpty()).map(s -> there(s, s.getCount())).toList();
    }

    private Optional<There<ResourceLocation>> fluid() {
        return poured.isEmpty() ? Optional.empty() : Optional.of(there(poured, poured.getAmount()));
    }

    /** Whether a batch of this station has any use for such a thing, as both sides can tell. */
    static boolean wants(final Definitions<Item> data, final ResourceLocation station, final ItemStack stack) {
        return !stack.isEmpty() && data.wants(station, there(stack, 1));
    }

    /** Whether a batch here has any use for such a thing. */
    boolean wants(final ItemStack stack) {
        return wants(data(), station(), stack);
    }

    /** Whether a batch here has any use for such a fluid. */
    boolean wants(final FluidStack stack) {
        return !stack.isEmpty() && data().pours(station(), there(stack, 1));
    }

    // ---- the lid -------------------------------------------------------------------------------------------------------

    /** Whether hands and machines reach what is in it. */
    public boolean open() {
        return !getBlockState().getValue(VesselBlock.LID);
    }

    /** Puts the lid on or takes it off (server). What went on up to now went on as it was; its readings are taken anew at once. */
    public void turn() {
        settle();
        level.setBlock(worldPosition, getBlockState().cycle(VesselBlock.LID), Block.UPDATE_ALL);
        reread();
        write();
        show();
    }

    // ---- what goes together --------------------------------------------------------------------------------------------

    /** Whether so little has been done that something new may still be added: it is in the first stage of its process, and too short in that. */
    private boolean young(final Work work) {
        final ResourceLocation id = ResourceLocation.tryParse(work.process());
        final ProcessFile<Item> file = id == null ? null : data().processes().get(id);
        if (file == null) return false;
        final Stage<Yield<Item>> first = file.process().stages().getFirst();
        return first.name().equals(work.stage()) && first.fit(work) == Fit.TOO_LITTLE;
    }

    /** Whether the work that is going on lets a fluid in, which is always new. */
    private boolean loose() {
        return Stream.concat(work(0).stream(), soaked.stream()).allMatch(this::young);
    }

    /** Whether all these stand alike: in one stage of one process, and as well there; and hardly begun where something new is among them. */
    private boolean one(final List<Optional<Work>> all) {
        final List<Work> begun = all.stream().flatMap(Optional::stream).toList();
        if (begun.isEmpty()) return true;
        final Work first = begun.getFirst();
        final Stage<Yield<Item>> stage = engine().stage(first).orElse(null);
        if (stage == null || !begun.stream().allMatch(w -> w.process().equals(first.process()) && w.stage().equals(first.stage()))) return false;
        // of two that are spoilt each in its own way the mean might be right
        return begun.stream().allMatch(this::young) || begun.size() == all.size() && begun.stream().allMatch(w -> stage.doses().stream().allMatch(d -> d.right().fit(w.dose(d.name())) == d.right().fit(first.dose(d.name()))));
    }

    /** What was done to each stack that is here. */
    private List<Optional<Work>> begun() {
        return IntStream.range(0, STACKS).filter(k -> !things.get(k).isEmpty()).mapToObj(k -> work(0).isPresent() ? work(0) : done.get(k)).toList();
    }

    /** Before something goes in or comes out: what was done to the batch is each part's own. */
    private void apart() {
        final Optional<Work> work = work(0);
        if (work.isEmpty()) return;
        for (int k = 0; k < STACKS; k++) done.set(k, things.get(k).isEmpty() ? Optional.empty() : work);
        soaked = bare() ? work : Optional.empty();
        state = Hands.off(state, 0);
        times = 0;
        made = null;
    }

    /** After that: if all of it is a batch, the work goes on from what was done to its parts. A process that hardly began gives way to another. */
    private void together() {
        if (!bare()) soaked = Optional.empty();
        if (isEmpty()) rests = false;
        if (state == null || rests || isEmpty()) return;
        final List<Share> parts = bare() ? List.of(new Share(soaked, poured.getAmount()))
                : IntStream.range(0, STACKS).filter(k -> !things.get(k).isEmpty()).mapToObj(k -> new Share(done.get(k), things.get(k).getCount())).toList();
        if (!one(parts.stream().map(Share::done).toList())) return;
        final Optional<Work> before = Batch.together(parts);
        for (final Mixed m : data().mixed(station(), things(), fluid())) {
            final boolean its = before.filter(w -> w.process().equals(m.process().toString())).isPresent();
            if (!its && before.filter(w -> !young(w)).isPresent()) continue;
            state = Hands.put(state, 0, its ? before.get() : new Work(m.process().toString(), data().processes().get(m.process()).process().stages().getFirst().name(), Map.of()));
            times = m.times();
            Collections.fill(done, Optional.empty());
            soaked = Optional.empty();
            return;
        }
    }

    private void acted() {
        acts++;
        // before anything that may fail: Helve goes by it when it has to say who holds the thing
        parts.changed();
        write();
        show();
    }

    // ---- putting in ----------------------------------------------------------------------------------------------------

    /**
     * How many of these may go in now (server). A hand may put in anything a batch here has a use for: a wrong mix only never
     * begins. A machine puts in no more than some batch takes together with all that is there, and so never makes a wrong one.
     */
    public int fits(final ItemStack stack, final boolean hand) {
        if (!open() || !wants(stack)) return 0;
        settle();
        // a fluid with nothing in it has work of its own, and that ends where a thing goes in
        if (state == null || bare() && !loose()) return 0;
        final List<Optional<Work>> all = new ArrayList<>(begun());
        all.add(Optional.ofNullable(stack.get(Pieces.WORK.get())));
        if (!one(all)) return 0;
        final int most = Math.min(stack.getCount(), space(stack));
        return hand ? most : most(most, n -> data().room(station(), Stream.concat(things().stream(), Stream.of(there(stack, n))).toList(), fluid()));
    }

    /** The most, up to so many, that still goes, where less always goes if more does. */
    private static int most(final int limit, final IntPredicate goes) {
        int n = 0;
        for (int step = Integer.highestOneBit(limit); step > 0; step /= 2) if (n + step <= limit && goes.test(n + step)) n += step;
        return n;
    }

    private int space(final ItemStack stack) {
        return IntStream.range(0, STACKS).map(k -> space(k, stack)).sum();
    }

    /** How many of these find room in one of its places. */
    int space(final int place, final ItemStack stack) {
        final ItemStack here = things.get(place);
        if (here.isEmpty()) return stack.getMaxStackSize();
        return ItemStack.isSameItemSameComponents(here, Pieces.bare(stack)) ? Math.max(0, here.getMaxStackSize() - here.getCount()) : 0;
    }

    /** Where the next of these goes: to others like it before a free place; -1 where there is no room at all. */
    int place(final ItemStack stack) {
        return IntStream.concat(IntStream.range(0, STACKS).filter(k -> !things.get(k).isEmpty()), IntStream.range(0, STACKS).filter(k -> things.get(k).isEmpty()))
                .filter(k -> space(k, stack) > 0).findFirst().orElse(-1);
    }

    /** Puts so many of these in (server); no more than {@link #fits} says. */
    public void add(final ItemStack stack, final int count) {
        settle();
        apart();
        rests = false;
        final Optional<Work> half = Optional.ofNullable(stack.get(Pieces.WORK.get()));
        final ItemStack bare = Pieces.bare(stack);
        int left = count;
        while (left > 0) {
            final int k = place(stack);
            if (k < 0) throw new IllegalStateException("there is no room for " + left + " more of " + stack);
            final int had = things.get(k).getCount();
            final int goes = Math.min(left, space(k, stack));
            done.set(k, Batch.together(List.of(new Share(done.get(k), had), new Share(half, goes))));
            things.set(k, bare.copyWithCount(had + goes));
            left -= goes;
        }
        together();
        acted();
    }

    /** How much of this may be poured in now (server); as {@link #fits}. */
    public int pours(final FluidStack in, final boolean hand) {
        if (in.isEmpty() || !open() || !poured.isEmpty() && !FluidStack.isSameFluidSameComponents(poured, in) || !wants(in)) return 0;
        settle();
        if (state == null || !loose()) return 0;
        final int most = Math.min(in.getAmount(), block().holds() - poured.getAmount());
        return hand ? Math.max(0, most) : most(Math.max(0, most), n -> data().room(station(), things(), Optional.of(there(in, poured.getAmount() + n))));
    }

    /** Pours so much of this in (server); no more than {@link #pours} says. */
    public void pour(final FluidStack in, final int amount) {
        settle();
        apart();
        rests = false;
        soaked = Batch.together(List.of(new Share(soaked, poured.getAmount()), new Share(Optional.empty(), amount)));
        poured = in.copyWithAmount(poured.getAmount() + amount);
        together();
        acted();
    }

    // ---- what is made --------------------------------------------------------------------------------------------------

    private Lifted<Yield<Item>> lifted() {
        return Hands.lift(engine(), state, 0);
    }

    /** What the batch makes: now, or the same as when it was first asked for. Null if whoever heard of it changed what is here meanwhile, or left nothing of it: the vessel is empty then. */
    @Nullable
    private Made made(final Lifted.Thing<Yield<Item>> t, @Nullable final ServerPlayer by) {
        if (made != null && made.end().equals(end(t))) return made;
        final Made now = make(t, times, things.stream().filter(s -> !s.isEmpty()).toList(), poured, by);
        if (work(0).filter(w -> w == t.ended()).isEmpty()) return null;
        if (now.things().isEmpty() && now.poured().isEmpty()) {
            empty();
            state = Hands.off(state, 0);
            acted();
            return null;
        }
        made = now;
        write();
        return now;
    }

    /** @param of what it is made of, so many times over */
    private Made make(final Lifted.Thing<Yield<Item>> t, final int times, final List<ItemStack> of, final FluidStack in, @Nullable final ServerPlayer by) {
        final Outputs out = Outputs.of(plain(t, times), t.thing().pour().isPresent() ? List.of(water(t, times)) : List.of());
        make(end(t), of, in.isEmpty() ? List.of() : List.of(in), out, by);
        final List<ItemStack> all = new ArrayList<>();
        for (final ItemStack s : out.items()) for (int left = s.getCount(); !s.isEmpty() && left > 0; left -= s.getMaxStackSize()) all.add(s.copyWithCount(Math.min(left, s.getMaxStackSize())));
        final FluidStack wet = out.fluids().isEmpty() ? FluidStack.EMPTY : out.fluids().getFirst();
        return new Made(end(t), List.copyOf(all), wet.isEmpty() ? FluidStack.EMPTY : wet.copyWithAmount(Math.min(wet.getAmount(), block().holds())));
    }

    /** What the file gives for the whole batch, in stacks. */
    private static List<ItemStack> plain(final Lifted.Thing<Yield<Item>> t, final int times) {
        return stacks(t.thing(), times);
    }

    private static FluidStack water(final Lifted.Thing<Yield<Item>> t, final int times) {
        return t.thing().pour().map(p -> new FluidStack(BuiltInRegistries.FLUID.get(p.fluid()), p.amount() * times)).orElse(FluidStack.EMPTY);
    }

    /** What was made takes the place of what it was made of. Whoever hears of a making may make more things than there is room for: those go to the taker. */
    private void become(final Made what, @Nullable final ServerPlayer by) {
        Collections.fill(things, ItemStack.EMPTY);
        Collections.fill(done, Optional.empty());
        state = Hands.off(state, 0);
        times = 0;
        made = null;
        rests = true;
        poured = what.poured().copy();
        for (int k = 0; k < what.things().size(); k++) {
            final ItemStack one = what.things().get(k).copy();
            if (k < STACKS) things.set(k, one);
            else if (by != null) ItemHandlerHelper.giveItemToPlayer(by, one);
            else Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), one);
        }
    }

    // ---- taking out ----------------------------------------------------------------------------------------------------

    /**
     * The last stack of what is in it (server). What is finished is made first, and what is not remembers what was done to it.
     * Empty where nothing can be taken yet, or there is only a fluid; then nothing changes.
     */
    public Optional<ItemStack> take(@Nullable final ServerPlayer by) {
        settle();
        if (state == null || !open()) return Optional.empty();
        if (work(0).isPresent()) {
            switch (lifted()) {
                case Lifted.Nothing<Yield<Item>> n -> {
                    return Optional.empty();
                }
                case Lifted.Piece<Yield<Item>> p -> { }
                case Lifted.Thing<Yield<Item>> t -> {
                    final Made what = made(t, by);
                    if (what == null || what.things().isEmpty()) return Optional.empty();
                    become(what, by);
                }
            }
        }
        return IntStream.range(0, STACKS).filter(k -> !things.get(k).isEmpty()).max().stream().mapToObj(k -> out(k, things.get(k).getCount())).findFirst();
    }

    /** Takes so many out of one place; what is left is what it is then. */
    private ItemStack out(final int place, final int count) {
        apart();
        final ItemStack all = things.get(place);
        final ItemStack out = all.copyWithCount(count);
        final ItemStack given = done.get(place).map(w -> Pieces.half(data(), out, w)).orElse(out);
        things.set(place, count < all.getCount() ? all.copyWithCount(all.getCount() - count) : ItemStack.EMPTY);
        if (count >= all.getCount()) done.set(place, Optional.empty());
        together();
        acted();
        return given;
    }

    /** Whether what is in it was made here, or is about to be. */
    private boolean gives() {
        return work(0).isPresent() ? lifted() instanceof Lifted.Thing : rests;
    }

    /** Whether a machine may take what is in it: what was made and nothing else. Nothing is made for the asking. */
    public boolean ready() {
        if (state == null || !open()) return false;
        if (level.getGameTime() - state.looked() < GLANCE && !gives()) return false;
        settle();
        return gives();
    }

    /** Whether something may be sent on with one click, as of the last look. */
    boolean sendable() {
        return state != null && open() && gives() && !seen().isEmpty();
    }

    /** The first place out of which something may be sent on. */
    OptionalInt first() {
        return ready() ? IntStream.range(0, STACKS).filter(k -> !shown(k).isEmpty()).findFirst() : OptionalInt.empty();
    }

    /** What is handed over if somebody takes what is {@link #ready} from a place. Made here if nobody asked before, for a hopper takes it as read that it gets the very thing it was offered. */
    public ItemStack offered(final int place, @Nullable final ServerPlayer by) {
        if (work(0).isEmpty()) return things.get(place);
        final Made what = lifted() instanceof final Lifted.Thing<Yield<Item>> t ? made(t, by) : null;
        return what != null && place < what.things().size() ? what.things().get(place) : ItemStack.EMPTY;
    }

    /** Hands so many of what was {@link #offered} over. */
    public ItemStack hand(final int place, final int count, @Nullable final ServerPlayer by) {
        if (work(0).isPresent() && made != null) become(made, by);
        return out(place, count);
    }

    /** What may be drawn off now (server): by hand any fluid that is not at work, by machine only what was made. */
    public FluidStack flows(final boolean hand, @Nullable final ServerPlayer by) {
        if (hand) settle();
        if (state == null || !open() || !hand && !ready()) return FluidStack.EMPTY;
        if (work(0).isEmpty()) return poured;
        final Made what = lifted() instanceof final Lifted.Thing<Yield<Item>> t ? made(t, by) : null;
        return what == null ? FluidStack.EMPTY : what.poured();
    }

    /** Draws so much of what {@link #flows} off. */
    public void draw(final int amount, @Nullable final ServerPlayer by) {
        if (work(0).isPresent() && made != null) become(made, by);
        poured = amount < poured.getAmount() ? poured.copyWithAmount(poured.getAmount() - amount) : FluidStack.EMPTY;
        if (poured.isEmpty()) soaked = Optional.empty();
        together();
        acted();
    }

    /** What could not be finished falls with its work on it, or as what its file says is left of it. A fluid is lost. */
    @Override
    public List<ItemStack> fall() {
        settle();
        final Optional<List<ItemStack>> left = work(0).filter(w -> !(lifted() instanceof Lifted.Thing)).flatMap(w -> left(w, times));
        if (left.isPresent()) {
            empty();
            state = null;
            return left.get();
        }
        final Lifted.Thing<Yield<Item>> t = state != null && work(0).isPresent() && lifted() instanceof final Lifted.Thing<Yield<Item>> thing ? thing : null;
        if (t == null) apart();
        final List<ItemStack> lay = new ArrayList<>();
        for (int k = 0; k < STACKS; k++) {
            final ItemStack one = things.get(k);
            if (!one.isEmpty()) lay.add(done.get(k).map(w -> Pieces.half(data(), one, w)).orElse(one));
        }
        final Made before = t != null && made != null && made.end().equals(end(t)) ? made : null;
        final int over = times;
        final FluidStack in = poured;
        // nothing is in it from now on, whatever the listeners do
        empty();
        state = null;
        return t == null ? lay : before != null ? before.things() : make(t, over, lay, in, null).things();
    }

    private void empty() {
        Collections.fill(things, ItemStack.EMPTY);
        Collections.fill(done, Optional.empty());
        poured = FluidStack.EMPTY;
        soaked = Optional.empty();
        times = 0;
        rests = false;
        made = null;
    }

    @Override
    public void clearContent() {
        empty();
        if (state != null) state = Hands.off(state, 0);
        setChanged();
    }

    // ---- what is seen --------------------------------------------------------------------------------------------------

    /** The things in it, or those they became if they are finished; by their file alone while nobody has asked for them. */
    private List<ItemStack> seen() {
        if (state == null || work(0).isEmpty() || !(lifted() instanceof final Lifted.Thing<Yield<Item>> t)) return things.stream().filter(s -> !s.isEmpty()).toList();
        return made != null && made.end().equals(end(t)) ? made.things() : plain(t, times);
    }

    /** The fluid in it, or the one it became. */
    FluidStack surface() {
        if (state == null || work(0).isEmpty() || !(lifted() instanceof final Lifted.Thing<Yield<Item>> t)) return poured;
        return made != null && made.end().equals(end(t)) ? made.poured() : water(t, times);
    }

    /** What a machine sees in a place. */
    ItemStack shown(final int place) {
        if (!(level instanceof ServerLevel) || !ready() || work(0).isEmpty()) return things.get(place);
        final List<ItemStack> all = seen();
        return place < all.size() ? all.get(place) : ItemStack.EMPTY;
    }

    /** How full it is, 0 to 1: by its fluid or by its stacks, whichever is more. */
    double full() {
        return Math.max((double) poured.getAmount() / block().holds(), (double) things.stream().filter(s -> !s.isEmpty()).count() / STACKS);
    }

    /** What makes a click on what was seen before out of date. */
    List<Object> standing() {
        final Engine<Yield<Item>> engine = engine();
        return List.of(acts, work(0).map(Work::stage), work(0).flatMap(w -> engine.stage(w).map(s -> s.shown(s.fit(w)))));
    }

    @Override
    public List<Component> telling(final int slot) {
        if (isEmpty()) return List.of();
        final List<Component> names = Stream.concat(seen().stream().map(ItemStack::getHoverName), Stream.of(surface()).filter(f -> !f.isEmpty()).map(FluidStack::getHoverName)).distinct().toList();
        if (names.isEmpty()) return List.of();
        Component all = names.getFirst();
        for (int k = 1; k < Math.min(NAMED, names.size()); k++) all = Component.translatable("handandhearth.vessel.and", all, names.get(k));
        return telling(0, names.size() > NAMED ? Component.translatable("handandhearth.vessel.more", all, names.size() - NAMED) : all);
    }

    /** Puts how full it is into the block state, and sends the colour of what is in it. */
    @Override
    protected void show() {
        final int fill = isEmpty() ? 0 : Math.clamp((int) Math.ceil(full() * FULL), 1, FULL);
        if (getBlockState().getValue(VesselBlock.FILL) != fill) level.setBlock(worldPosition, getBlockState().setValue(VesselBlock.FILL, fill), Block.UPDATE_ALL);
        final CompoundTag now = colours();
        if (!now.equals(drawn)) {
            drawn = now;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        parts.show();
    }

    /** What it is to be drawn in: as its stage says, else its station, else as the fluid is. */
    private CompoundTag colours() {
        final CompoundTag out = new CompoundTag();
        if (isEmpty()) return out;
        final Optional<Seen> stage = work(0).flatMap(w -> Optional.ofNullable(ResourceLocation.tryParse(w.process())).map(id -> new Seen(id, w.stage())));
        final Optional<Integer> colour = data().colour(station(), stage);
        if (colour.isPresent()) out.putInt("colour", colour.get());
        else if (!poured.isEmpty()) out.putString("fluid", BuiltInRegistries.FLUID.getKey(poured.getFluid()).toString());
        return out;
    }

    /** The colour a file gives what is in it, on a client. */
    public OptionalInt colour() {
        return drawn.contains("colour", Tag.TAG_INT) ? OptionalInt.of(drawn.getInt("colour")) : OptionalInt.empty();
    }

    /** The fluid whose own colour it has, on a client, where no file says. */
    public Fluid tinted() {
        final ResourceLocation id = ResourceLocation.tryParse(drawn.getString("fluid"));
        return id == null || drawn.getString("fluid").isEmpty() ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        return drawn.copy();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(final Connection net, final ClientboundBlockEntityDataPacket packet, final HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    /** Nothing of what it keeps is sent, only what it looks like; its colour is in the chunk's own drawing. */
    @Override
    public void handleUpdateTag(@Nullable final CompoundTag tag, final HolderLookup.Provider registries) {
        drawn = tag == null ? new CompoundTag() : tag.copy();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }

    // ---- in the world --------------------------------------------------------------------------------------------------

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide() && !isRemoved()) parts.put();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        parts.remove();
    }

    /** A block that is turned has its parts elsewhere, and its lid may be turned by a command. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(final BlockState state) {
        final BlockState before = getBlockState();
        super.setBlockState(state);
        if (!parts.there()) return;
        if (before.getValue(VesselBlock.FACING) != front()) parts.put();
        else if (before.getValue(VesselBlock.LID) == open()) parts.turned();
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        final ListTag all = new ListTag();
        for (int k = 0; k < STACKS; k++) {
            if (things.get(k).isEmpty()) continue;
            final CompoundTag one = new CompoundTag();
            one.putInt("place", k);
            one.put("thing", things.get(k).saveOptional(registries));
            written(done.get(k), one, "done");
            all.add(one);
        }
        tag.put("things", all);
        if (!poured.isEmpty()) tag.put("poured", poured.saveOptional(registries));
        written(soaked, tag, "soaked");
        tag.putInt("times", times);
        tag.putBoolean("rests", rests);
        if (made == null) return;
        final CompoundTag what = new CompoundTag();
        what.putString("process", made.end().process().toString());
        what.putString("stage", made.end().stage());
        what.putString("fit", made.end().fit().name());
        final ListTag out = new ListTag();
        made.things().forEach(s -> out.add(s.saveOptional(registries)));
        what.put("things", out);
        if (!made.poured().isEmpty()) what.put("poured", made.poured().saveOptional(registries));
        tag.put("made", what);
    }

    private static void written(final Optional<Work> work, final CompoundTag tag, final String key) {
        work.flatMap(w -> Saved.WORK.encodeStart(NbtOps.INSTANCE, w).result()).ifPresent(t -> tag.put(key, t));
    }

    private static Optional<Work> read(final CompoundTag tag, final String key) {
        return tag.contains(key) ? Saved.WORK.parse(NbtOps.INSTANCE, tag.get(key)).result() : Optional.empty();
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        empty();
        final ListTag all = tag.getList("things", Tag.TAG_COMPOUND);
        for (int n = 0; n < all.size(); n++) {
            final CompoundTag one = all.getCompound(n);
            final int place = one.getInt("place");
            if (place < 0 || place >= STACKS) continue;
            things.set(place, ItemStack.parseOptional(registries, one.getCompound("thing")));
            if (!things.get(place).isEmpty()) done.set(place, read(one, "done"));
        }
        poured = FluidStack.parseOptional(registries, tag.getCompound("poured"));
        soaked = read(tag, "soaked");
        times = Math.max(1, tag.getInt("times"));
        rests = tag.getBoolean("rests");
        made = made(tag.getCompound("made"), registries);
        // the things of a mod that is gone: there is nothing left to work
        if (state != null && isEmpty()) state = Hands.off(state, 0);
        if (work(0).isEmpty()) times = 0;
    }

    /** Null where nothing was made yet, or it cannot be read: then it is made again. */
    @Nullable
    private static Made made(final CompoundTag tag, final HolderLookup.Provider registries) {
        final ResourceLocation process = ResourceLocation.tryParse(tag.getString("process"));
        final Fit fit = Arrays.stream(Fit.values()).filter(f -> f.name().equals(tag.getString("fit"))).findFirst().orElse(null);
        if (process == null || fit == null) return null;
        final ListTag all = tag.getList("things", Tag.TAG_COMPOUND);
        final List<ItemStack> out = IntStream.range(0, all.size()).mapToObj(n -> ItemStack.parseOptional(registries, all.getCompound(n))).toList();
        final FluidStack poured = FluidStack.parseOptional(registries, tag.getCompound("poured"));
        return out.stream().anyMatch(ItemStack::isEmpty) || out.isEmpty() && poured.isEmpty() ? null : new Made(new End(process, tag.getString("stage"), fit), out, poured);
    }
}
