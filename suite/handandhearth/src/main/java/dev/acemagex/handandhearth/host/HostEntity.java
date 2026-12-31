package dev.acemagex.handandhearth.host;

import com.mojang.logging.LogUtils;
import dev.acemagex.handandhearth.data.Definitions.End;
import dev.acemagex.handandhearth.data.Definitions.Filling;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.ProcessFile.Thing;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.data.Saved;
import dev.acemagex.handandhearth.data.StationFile;
import dev.acemagex.handandhearth.data.StationFile.Handle;
import dev.acemagex.handandhearth.rules.About;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Dose;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Engine.Next;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Hands;
import dev.acemagex.handandhearth.rules.Hands.Filled;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import dev.acemagex.handandhearth.rules.Pool;
import dev.acemagex.handandhearth.rules.Ran;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.handandhearth.rules.Station;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.handandhearth.world.Looks;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TimeClock;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.helve.api.Answer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.slf4j.Logger;

/**
 * What every station's block keeps, whatever lies in it: its state of the core, and the time that has gone by. It lives on the
 * server alone and never ticks: its block looks at it now and then, and everything between two looks is worked out.
 */
public abstract class HostEntity extends BlockEntity implements Clearable {

    protected static final Logger LOG = LogUtils.getLogger();
    /** Whoever asks all the time, a machine or somebody who only looks on, is told what was so at most this long ago. */
    protected static final int GLANCE = 20;
    /** A look that found nothing new is written down this often, for a server that is killed. */
    private static final int WRITTEN = 1200;
    /** Stations whose last look is not written down: what is not would count as time with nobody there. The server's thread alone. */
    private static final Set<HostEntity> UNWRITTEN = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Whoever is no player: a hopper, a pipe. */
    public static final TouchActor MACHINE = new TouchActor.None();
    /** How far ahead a slot's next change is worked out for the words about it, in the engine's looks: some, and more for a station full of other work. */
    private static final int AHEAD = 64;
    private static final int AHEAD_SLOT = 4;
    /** How far a gas rises through water. */
    private static final int DEEPEST = 16;
    private static final Component WANTS = Component.translatable("handandhearth.turning.wants");
    private static final Verdict BY_HAND = Verdict.no(Component.translatable("handandhearth.station.by_hand"));
    /** Works for a station whose file is gone: it knows no process, so everything lifts as it is. */
    private static final Engine<Yield<Item>> NONE = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of());

    /** Who asks, in Heddle's touch questions. */
    private final ResourceLocation asker;
    /** Null before the first look, and while no file of its station is loaded. */
    @Nullable
    protected State state;
    /** Where it stood at its last look. */
    private long stood;
    private long written;

    protected HostEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState is, final ResourceLocation asker) {
        super(type, pos, is);
        this.asker = asker;
        this.stood = pos.asLong();
    }

    // ---- what each kind says -------------------------------------------------------------------------------------------

    /** How many slots of the core it has. */
    public abstract int count();

    /** Whether something lies in a slot, work or not. */
    protected abstract boolean taken(int slot);

    /** Whether work may begin by itself in a slot with nothing in it. */
    protected abstract boolean begins(int slot);

    /** What of this may go on, by what lies here now: all of it, unless a kind says otherwise. */
    protected State kept(final State was) {
        return was;
    }

    /** Where its readings are taken. */
    protected abstract BlockPos from();

    /** Where a gas leaves it: above it, or above the water it stands in, unless a whole block lies on the way. Empty where it cannot. */
    protected Optional<BlockPos> outlet() {
        BlockPos up = worldPosition;
        for (int k = 0; k < DEEPEST; k++) {
            up = up.above();
            if (level.getBlockState(up).isFaceSturdy(level, up, Direction.DOWN)) return Optional.empty();
            if (!level.getFluidState(up).is(FluidTags.WATER)) return Optional.of(up);
        }
        return Optional.empty();
    }

    /** How many times over the work of a slot is there. */
    protected int over(final int slot) {
        return 1;
    }

    /** Shows how it stands: in the block state, or on its surface. */
    protected abstract void show();

    /** Everything in it as it stands, for when the block is gone; nothing is left in it. */
    public abstract List<ItemStack> fall();

    /** What a slot is called in the files' and the commands' words. */
    public abstract String name(int slot);

    /** What a player reads about a slot, three lines at most, as of the last look; none where nothing lies. */
    public abstract List<Component> telling(int slot);

    // ---- what they share -----------------------------------------------------------------------------------------------

    protected final ServerLevel server() {
        return (ServerLevel) level;
    }

    /** A station's file has the ID of its block. */
    protected final ResourceLocation station() {
        return BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock());
    }

    protected final Engine<Yield<Item>> engine() {
        return HearthData.of(level).engine(station()).orElse(NONE);
    }

    /** Who asks, in Heddle's touch questions. */
    final ResourceLocation asker() {
        return asker;
    }

    /** Its file, if one is loaded. */
    protected final Optional<StationFile<Item>> file() {
        return Optional.ofNullable(HearthData.of(level).stations().get(station()));
    }

    /** The work in a slot; none for what only lies there, such as the rest of what a machine is taking. */
    public final Optional<Work> work(final int slot) {
        return state == null || slot < 0 || slot >= state.slots().size() ? Optional.empty() : state.slots().get(slot);
    }

    public final boolean isEmpty() {
        for (int k = 0; k < count(); k++) if (taken(k)) return false;
        return true;
    }

    /** The one door to what lies here: every insert and every lift asks it first, a hand's or a machine's. */
    public final Verdict mayTouch(final TouchActor who, final TouchKind kind) {
        return mayTouch(server(), worldPosition, station(), who, kind, asker);
    }

    /** The same where a station is about to begin. */
    public static Verdict mayTouch(final ServerLevel level, final BlockPos pos, final ResourceLocation station, final TouchActor who, final TouchKind kind, final ResourceLocation asker) {
        if (!hand(who) && !machines(level, station)) return BY_HAND;
        return HeddleApi.actions().mayTouch(who, level, pos, kind, asker);
    }

    /** Whether somebody does it with their own hands. What clicks for a machine, such as a deployer, is a machine. */
    private static boolean hand(final TouchActor who) {
        return who instanceof TouchActor.Player(final ServerPlayer player) && !player.isFakePlayer();
    }

    /** Whether machines may work at such a station: they may, unless its file says no. */
    public static boolean machines(final Level level, final ResourceLocation station) {
        final StationFile<Item> file = HearthData.of(level).stations().get(station);
        return file == null || file.machines();
    }

    public final boolean machines() {
        return machines(level, station());
    }

    /** Whether this player may, as Helve has to be told. */
    public final Answer answer(final ServerPlayer player, final TouchKind kind) {
        final Verdict v = mayTouch(new TouchActor.Player(player), kind);
        return v.passed() ? Answer.YES : v.reason().map(Answer::no).orElse(Answer.NO);
    }

    // ---- what is made --------------------------------------------------------------------------------------------------

    protected static End end(final Lifted.Thing<Yield<Item>> t) {
        return new End(ResourceLocation.parse(t.ended().process()), t.ended().stage(), t.fit());
    }

    /**
     * What a file gives, after Heddle's outcome and every listener have had it. One of them that fails costs nobody the thing.
     *
     * @param from   the things it is made of
     * @param poured the fluids
     * @param out    what the file gives; what comes back is the same, changed
     */
    protected final void make(final End end, final List<ItemStack> from, final List<FluidStack> poured, final Outputs out, @Nullable final ServerPlayer by) {
        final RuleContext context = RuleContext.of(level).position(worldPosition).actor(by).item(from.isEmpty() ? null : from.getFirst()).build();
        try {
            final Outcome run = HearthData.run(end).orElse(null);
            if (run != null) run.apply(context, out);
        } catch (final RuntimeException ex) {
            LOG.error("Hand and Hearth: what {} runs as its stage {} is lifted failed", end.process(), end.stage(), ex);
        }
        try {
            MadeEvent.post(end.process(), from, poured, out, context);
        } catch (final RuntimeException ex) {
            LOG.error("Hand and Hearth: a listener failed as {} was made at the end of {}", end.process(), end.stage(), ex);
        }
    }

    /** What is left of work that is not done when the station is broken, so many times over, if its file says. Nobody made it: it is as the file has it. */
    protected final Optional<List<ItemStack>> left(final Work work, final int times) {
        return engine().stage(work).flatMap(Stage::falls).map(y -> stacks(y, times));
    }

    /** What a file gives so many times over, in stacks. */
    protected static List<ItemStack> stacks(final Yield<Item> what, final int times) {
        final List<ItemStack> out = new ArrayList<>();
        for (final Thing<Item> one : what.things()) {
            final int stack = one.item().getDefaultMaxStackSize();
            for (int left = one.count() * times; left > 0; left -= stack) out.add(new ItemStack(one.item(), Math.min(left, stack)));
        }
        return out;
    }

    // ---- what is said --------------------------------------------------------------------------------------------------

    /** Whether something lies in a slot. */
    public final boolean lies(final int slot) {
        return taken(slot);
    }

    /** The words about what lies in a slot, which is called so; null where nothing lies and something only grows. */
    protected final List<Component> telling(final int slot, @Nullable final Component thing) {
        final Work work = work(slot).orElse(null);
        if (work == null) return thing == null ? List.of() : List.of(thing);
        final Engine<Yield<Item>> engine = engine();
        final Optional<Next> next = engine.next(state, slot, Engine.LONGEST, AHEAD + AHEAD_SLOT * count());
        final boolean day = file().filter(f -> f.clock() == TimeClock.DAY).isPresent();
        return Telling.of(thing, work, engine.stage(work), next, next.map(n -> day ? About.by(state.at(), n.after()) : About.in(n.after())), waits(work));
    }

    /** The pool that work goes short of: one that has not a bite for it, and that something here fills. What a handle fills is no want, but work to do. */
    private Optional<String> waits(final Work work) {
        final Set<String> filled = file().map(f -> f.fills().keySet()).orElse(Set.of());
        return engine().stage(work).stream().flatMap(s -> s.doses().stream()).filter(d -> d.right().fit(work.dose(d.name())) == Fit.TOO_LITTLE)
                .flatMap(d -> d.eats().filter(p -> filled.contains(p) && in(p) < d.bite()).stream()).findFirst();
    }

    // ---- its pools -----------------------------------------------------------------------------------------------------

    /** Every pool of a station that this fills, whatever room they have. A half-worked piece fills none: nobody means to burn one. */
    static List<Filling<Item>> fillings(final Level level, final ResourceLocation station, final ItemStack stack) {
        return stack.isEmpty() || stack.has(Pieces.WORK.get()) ? List.of()
                : HearthData.of(level).fillings(station, stack.getItem(), tag -> stack.is(TagKey.create(Registries.ITEM, tag)));
    }

    /** The pool one of this goes into now: the first with room for all of it. */
    public final Optional<Filling<Item>> fills(final ItemStack stack) {
        final List<Filling<Item>> all = fillings(level, station(), stack);
        if (all.isEmpty()) return Optional.empty();
        settle();
        return all.stream().filter(f -> room(f) > 0).findFirst();
    }

    /** How many of a thing its pool has room for, a stack at most. */
    final int room(final Filling<Item> f) {
        if (state == null) return 0;
        final long rest = pool(f.pool()).holds() - state.pools().getOrDefault(f.pool(), 0L);
        return (int) Math.clamp(rest / f.fill().gives(), 0, Item.DEFAULT_MAX_STACK_SIZE);
    }

    private Pool pool(final String name) {
        return file().orElseThrow().station().pools().get(name);
    }

    /** Fills a pool with so many of a thing (server); no more than there is {@link #room} for. */
    final void fill(final Filling<Item> f, final int count) {
        settle();
        state = Hands.fill(state, f.pool(), pool(f.pool()), f.fill().gives() * count).after();
        write();
        show();
    }

    /** The pools that something fills, by name: a machine has a slot for each. */
    public final List<String> fed() {
        return file().map(f -> f.fills().keySet().stream().sorted().toList()).orElse(List.of());
    }

    /** Whether a machine may fill the pool with this number so. Nothing that leaves something: a hopper would lose the empty bucket. */
    private boolean feeds(final int pool, final Filling<Item> f) {
        final List<String> fed = fed();
        return pool < fed.size() && f.pool().equals(fed.get(pool)) && f.fill().leaves().isEmpty();
    }

    /** Whether a machine may ever fill the pool with this number with one of these. */
    public final boolean feeds(final int pool, final ItemStack stack) {
        return fillings(level, station(), stack).stream().anyMatch(f -> feeds(pool, f));
    }

    /** Fills the pool with this number for a machine, as far as it holds; what is left of the stack. */
    public final ItemStack feed(final int pool, final ItemStack stack, final boolean simulate) {
        final Filling<Item> f = fills(stack).orElse(null);
        if (f == null || !feeds(pool, f) || !mayTouch(MACHINE, TouchKind.INSERT).passed()) return stack;
        final int goes = Math.min(stack.getCount(), room(f));
        if (!simulate) fill(f, goes);
        return stack.copyWithCount(stack.getCount() - goes);
    }

    /** A pool or a level as it stands; a level has no end, so it holds 0. */
    public record Store(String name, long has, long holds) { }

    /** Its pools and then its levels, by name, as they are now. */
    public final List<Store> stores() {
        glance();
        final Station is = file().map(StationFile::station).orElse(null);
        if (is == null || state == null) return List.of();
        return Stream.concat(is.pools().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(p -> new Store(p.getKey(), in(p.getKey()), p.getValue().holds())),
                is.levels().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(l -> new Store(l.getKey(), state.levels().getOrDefault(l.getKey(), l.getValue().starts()), 0))).toList();
    }

    /** How much is in a pool. */
    public final long in(final String pool) {
        return state == null ? 0 : state.pools().getOrDefault(pool, 0L);
    }

    // ---- its handles ---------------------------------------------------------------------------------------------------

    /** What working a handle does, if the station's file says. */
    public final Optional<Handle<Item>> handle(final String name) {
        return file().map(f -> f.handles().get(name));
    }

    /** Whether this player may work a handle with what they hold; Helve asks before every turn. */
    public final Answer mayTurn(final ServerPlayer player, final String name) {
        final Handle<Item> handle = handle(name).orElse(null);
        if (handle == null) return Answer.NO;
        return takes(handle, player.getMainHandItem()) ? answer(player, TouchKind.INTERACT) : Answer.no(WANTS);
    }

    private static boolean takes(final Handle<Item> handle, final ItemStack held) {
        return handle.takes(held.getItem(), tag -> held.is(TagKey.create(Registries.ITEM, tag)));
    }

    /** One turn (server): as much goes into its pool as there is room for. Whether anything did. */
    public final boolean turned(final Handle<Item> handle) {
        settle();
        final Filled filled = Hands.fill(state, handle.fills(), pool(handle.fills()), handle.gives());
        if (filled.took() == 0) return false;
        state = filled.after();
        write();
        show();
        return true;
    }

    /** What a player with this in the hand reads at a handle: its name, how full its pool is, and whether it wants something else in the hand. */
    public final List<Component> telling(final String name, final ItemStack held) {
        final Component called = Telling.handle(name);
        final Handle<Item> handle = handle(name).orElse(null);
        if (handle == null) return List.of(called);
        final Component full = Component.translatable("handandhearth.turning.full", Math.min(100, 100 * in(handle.fills()) / pool(handle.fills()).holds())).withStyle(ChatFormatting.GRAY);
        return takes(handle, held) ? List.of(called, full) : List.of(called, full, WANTS.copy().withStyle(ChatFormatting.DARK_GRAY));
    }

    // ---- time ----------------------------------------------------------------------------------------------------------

    /** How soon it is looked at again if nobody does, in ticks. */
    protected int pace() {
        return (int) Engine.LOOK;
    }

    /** Works out all that went on since the last look, and shows it. */
    public final void look() {
        settle();
        show();
    }

    /**
     * Lets out what gas has gathered, as much as the air there takes; the rest stays, until it is too much. The block's own tick
     * does this and nothing else: a gas that comes may change the blocks beside this one, and each change is a look.
     */
    public final void air() {
        if (state == null) return;
        final BlockPos to = outlet().orElse(null);
        if (to == null) return;
        boolean left = false;
        for (int k = 0; k < count(); k++) {
            final Work work = work(k).orElse(null);
            for (final Dose d : work == null ? List.<Dose>of() : engine().stage(work).map(Stage::doses).orElse(List.of())) {
                if (d.airs().isEmpty()) continue;
                final int over = Math.max(1, over(k));
                final int whole = (int) Math.min(Integer.MAX_VALUE, work.dose(d.name()) * over / Amount.ONE);
                final Fluid gas = BuiltInRegistries.FLUID.get(ResourceLocation.parse(d.airs().get()));
                if (whole <= 0 || gas == Fluids.EMPTY) continue;
                final int took = HeddleApi.medium().emit(server(), to, new FluidStack(gas, whole), IFluidHandler.FluidAction.EXECUTE).accepted();
                // what is there now is another station, or other work
                if (took <= 0 || state == null || work(k).filter(w -> w.stage().equals(work.stage()) && w.process().equals(work.process())).isEmpty()) continue;
                state = Hands.add(engine(), state, k, d.name(), -Math.ceilDiv(took * Amount.ONE, over));
                left = true;
            }
        }
        if (!left) return;
        write();
        show();
    }

    /** Lets what is done fall out beneath it, where its stage says so. The block's own tick does this, as it lets out a gas. */
    public void drop() {
    }

    /** Whether something could be laid into it somewhere. */
    public boolean anyFree() {
        return false;
    }

    /** The same, unless somebody did within the last second. */
    public final void glance() {
        if (state == null || Math.abs(level.getGameTime() - state.looked()) >= GLANCE) look();
    }

    /** The same without showing it: all an act needs, and all that can be done while the block is being taken away. */
    public final void settle() {
        final long game = level.getGameTime();
        if (state == null) {
            state = Looks.fresh(server(), from(), station(), count()).orElse(null);
            return;
        }
        state = kept(state);
        if (stood != worldPosition.asLong()) {
            Looks.elsewhere(server(), from(), station(), state).ifPresent(here -> {
                state = here;
                stood = worldPosition.asLong();
                write();
            });
            return;
        }
        if (state.looked() == game) return;
        final State before = state;
        final Ran ran = Looks.look(server(), from(), station(), before, k -> taken(k) || !begins(k));
        state = ran.state();
        if (!ran.turns().isEmpty() || !state.seen().equals(before.seen()) || game - written >= WRITTEN || game < written) write();
        else UNWRITTEN.add(this);
    }

    /** Takes its readings anew in a tick in which it has looked already: something about the station itself is another now. */
    protected final void reread() {
        if (state != null) state = state.seeing(Looks.readings(server(), from(), station()));
    }

    /** As if so many more ticks had gone by with somebody near, for the next look: for the rows, and for a trial nobody has to wait for. */
    public final void older(final long ticks) {
        settle();
        if (state != null) state = state.older(ticks);
    }

    protected final void write() {
        written = level.getGameTime();
        UNWRITTEN.remove(this);
        setChanged();
    }

    /** A chunk that nothing marked is not saved as it goes. The event comes just before the save, when the level no longer knows the chunk. */
    public static void onUnload(final ChunkEvent.Unload e) {
        if (!(e.getChunk() instanceof final LevelChunk chunk) || chunk.getLevel().isClientSide()) return;
        for (final BlockEntity be : chunk.getBlockEntities().values()) {
            if (be instanceof final HostEntity here && UNWRITTEN.remove(here)) chunk.setUnsaved(true);
        }
    }

    public static void onStop(final ServerStoppingEvent e) {
        List.copyOf(UNWRITTEN).forEach(HostEntity::write);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide()) UNWRITTEN.remove(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || level.isClientSide()) return;
        // the block's tick is saved with the chunk; one that was lost begins again
        if (!level.getBlockTicks().hasScheduledTick(worldPosition, getBlockState().getBlock())) level.scheduleTick(worldPosition, getBlockState().getBlock(), (int) Engine.LOOK);
        // that tick shows it too: a change of the block here could load the chunk beside this one, on the server's thread
        settle();
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("stood", stood);
        if (state != null) Saved.STATE.encodeStart(NbtOps.INSTANCE, state).resultOrPartial(why -> LOG.error("Hand and Hearth: the station at {} could not be written: {}", worldPosition, why)).ifPresent(t -> tag.put("state", t));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        state = tag.contains("state") ? Saved.STATE.parse(NbtOps.INSTANCE, tag.get("state"))
                .resultOrPartial(why -> LOG.error("Hand and Hearth: the station at {} could not be read: {}", worldPosition, why)).map(s -> s.resized(count())).orElse(null) : null;
        stood = state != null && tag.contains("stood") ? tag.getLong("stood") : worldPosition.asLong();
    }
}
