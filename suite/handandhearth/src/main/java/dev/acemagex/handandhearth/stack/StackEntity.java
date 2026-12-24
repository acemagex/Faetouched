package dev.acemagex.handandhearth.stack;

import com.mojang.logging.LogUtils;
import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.Definitions.End;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.data.Saved;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Hands;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import dev.acemagex.handandhearth.rules.Ran;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.handandhearth.rules.Station;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.handandhearth.world.Looks;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

/**
 * What a stack keeps: for each layer the thing laid down and its work, the lowest first. A layer is a slot of the core, so each
 * has its own timers. It lives on the server alone; what a player sees is in the block state. It never ticks: its block looks
 * at it now and then, and everything between two looks is worked out.
 */
public final class StackEntity extends BlockEntity implements Clearable {

    private static final Logger LOG = LogUtils.getLogger();
    /** Who asks, in Heddle's touch questions. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "stack");
    /** A machine may ask every tick. That nothing is ready is told it for this long without looking again. */
    private static final int GLANCE = 20;
    /** A look that found nothing new is written down this often, for a server that is killed. */
    private static final int WRITTEN = 1200;
    /** Stacks whose last look is not written down: what is not would count as time with nobody there. The server's thread alone. */
    private static final Set<StackEntity> UNWRITTEN = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Works for a station whose file is gone: it knows no process, so everything lifts as it is. */
    private static final Engine<Yield<Item>> NONE = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of());

    /** A thing that lies here, and what it became at the end it has reached, once somebody asked for that. */
    private record Layer(ItemStack thing, @Nullable Made made) { }

    /** Made once, for whoever asks first, and kept for whoever takes it: no asking twice for a better one. */
    private record Made(End end, ItemStack stack) { }

    private final List<Layer> laid = new ArrayList<>();
    @Nullable
    private State state;
    private long written;

    public StackEntity(final BlockPos pos, final BlockState state) {
        super(HearthBlocks.STACK.get(), pos, state);
    }

    // ---- what lies here ------------------------------------------------------------------------------------------------

    public int layers() {
        return laid.size();
    }

    private StackBlock block() {
        return (StackBlock) getBlockState().getBlock();
    }

    private ServerLevel server() {
        return (ServerLevel) level;
    }

    /** A station's file has the ID of its block. */
    private ResourceLocation station() {
        return BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock());
    }

    private Engine<Yield<Item>> engine() {
        return HearthData.of(level).engine(station()).orElse(NONE);
    }

    /** The work of a layer; none for what only lies there, such as the rest of what a machine is taking. */
    Optional<Work> work(final int layer) {
        return state == null || layer < 0 || layer >= state.slots().size() ? Optional.empty() : state.slots().get(layer);
    }

    /** Whether one more of this would be laid on top. */
    boolean takes(final ItemStack stack) {
        return laid.size() < StackBlock.MOST && Pieces.work(HearthData.of(level), station(), stack).isPresent();
    }

    /** The one door to what lies here: every insert and every lift asks it first, a hand's or a machine's, for the layer it means. */
    Verdict mayTouch(final TouchActor who, final TouchKind kind, final int layer) {
        return mayTouch(server(), worldPosition, who, kind, layer);
    }

    /** The same where a heap is about to begin. */
    static Verdict mayTouch(final ServerLevel level, final BlockPos pos, final TouchActor who, final TouchKind kind, final int layer) {
        return HeddleApi.actions().mayTouch(who, level, pos, kind, ASKER);
    }

    // ---- time ----------------------------------------------------------------------------------------------------------

    /** Works out all that went on since the last look, and shows it. */
    public void look() {
        settle();
        show();
    }

    /** The same without showing it: all an act needs, and all that can be done while the block is being taken away. */
    void settle() {
        final long game = level.getGameTime();
        if (state == null) {
            state = Looks.fresh(server(), from(), station(), laid.size()).orElse(null);
            return;
        }
        if (state.looked() == game) return;
        final State before = state;
        final Ran ran = Looks.look(server(), from(), station(), before);
        state = ran.state();
        if (!ran.turns().isEmpty() || !state.seen().equals(before.seen()) || game - written >= WRITTEN || game < written) write();
        else UNWRITTEN.add(this);
    }

    /** As if so many more ticks had gone by with somebody near, for the next look: for the rows, and for a trial nobody has to wait for. */
    void older(final long ticks) {
        settle();
        if (state != null) state = state.older(ticks);
    }

    /** Its readings are taken above it: a full stack would shade itself. */
    private BlockPos from() {
        return worldPosition.above();
    }

    private void write() {
        written = level.getGameTime();
        UNWRITTEN.remove(this);
        setChanged();
    }

    /** A chunk that nothing marked is not saved as it goes. The event comes just before the save, when the level no longer knows the chunk. */
    static void onUnload(final ChunkEvent.Unload e) {
        if (!(e.getChunk() instanceof final LevelChunk chunk) || chunk.getLevel().isClientSide()) return;
        for (final BlockEntity be : chunk.getBlockEntities().values()) {
            if (be instanceof final StackEntity here && UNWRITTEN.remove(here)) chunk.setUnsaved(true);
        }
    }

    static void onStop(final ServerStoppingEvent e) {
        List.copyOf(UNWRITTEN).forEach(StackEntity::write);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide()) UNWRITTEN.remove(this);
    }

    /** After an act: the top layer may be another. */
    private void acted(final State after) {
        state = after;
        write();
        show();
    }

    /** Puts into the block state what can be seen: how many layers, and how the top one stands. A heap with none is gone. */
    private void show() {
        final BlockState is = getBlockState();
        if (laid.isEmpty() && !block().stays()) {
            level.removeBlock(worldPosition, false);
            return;
        }
        final BlockState now = is.setValue(StackBlock.LAYERS, laid.size()).setValue(StackBlock.STANDS, stands());
        // whoever stands on it would sink into a new layer
        if (now != is) level.setBlock(worldPosition, Block.pushEntitiesUp(is, now, level, worldPosition), Block.UPDATE_ALL);
    }

    private Stands stands() {
        final Engine<Yield<Item>> engine = engine();
        return work(laid.size() - 1).flatMap(w -> engine.stage(w).map(s -> Stands.of(s.shown(s.fit(w))))).orElse(Stands.RIGHT);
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

    // ---- acts ----------------------------------------------------------------------------------------------------------

    /** Lays one of these on top (server); only what {@link #takes} says yes to. */
    void lay(final ItemStack stack) {
        settle();
        final Work work = Pieces.work(HearthData.of(level), station(), stack).orElseThrow();
        laid.add(new Layer(Pieces.bare(stack), null));
        acted(state.more(work));
    }

    /** Takes the top layer off (server); empty where it cannot be taken yet, and then nothing changes. */
    Optional<ItemStack> lift(@Nullable final ServerPlayer by) {
        settle();
        final int top = laid.size() - 1;
        if (top < 0 || state == null) return Optional.empty();
        final Lifted<Yield<Item>> off = Hands.lift(engine(), state, top);
        final Optional<ItemStack> stack = switch (off) {
            case Lifted.Nothing<Yield<Item>> n -> n.refused() ? Optional.empty() : Optional.of(laid.get(top).thing());
            case Lifted.Piece<Yield<Item>> p -> Optional.of(Pieces.half(HearthData.of(level), laid.get(top).thing(), p.piece()));
            case Lifted.Thing<Yield<Item>> t -> made(top, t, by);
        };
        if (stack.isPresent()) done(top, off.after());
        return stack.map(ItemStack::copy);
    }

    /** The top layer after something was taken: gone, or starting over. */
    private void done(final int top, final State after) {
        final boolean gone = after.slots().get(top).isEmpty();
        if (gone) laid.remove(top);
        else laid.set(top, new Layer(laid.get(top).thing(), null));
        acted(gone ? after.fewer() : after);
    }

    /** What the top layer became: made now, or the same as when it was first asked for. Empty if whoever heard of it changed the stack meanwhile. */
    private Optional<ItemStack> made(final int top, final Lifted.Thing<Yield<Item>> t, @Nullable final ServerPlayer by) {
        final Layer here = laid.get(top);
        final End end = end(t);
        if (here.made() != null && here.made().end().equals(end)) return Optional.of(here.made().stack());
        final ItemStack stack = make(here.thing(), t, by);
        if (laid.size() != top + 1 || laid.get(top) != here) return Optional.empty();
        laid.set(top, new Layer(here.thing(), new Made(end, stack)));
        write();
        return Optional.of(stack);
    }

    /** The file's item, after Heddle's outcome and every listener have had it. One of them that fails costs nobody the thing. */
    private ItemStack make(final ItemStack from, final Lifted.Thing<Yield<Item>> t, @Nullable final ServerPlayer by) {
        final End end = end(t);
        final Outputs out = Outputs.ofItems(List.of(plain(t)));
        final RuleContext context = RuleContext.of(level).position(worldPosition).actor(by).item(from).build();
        try {
            final Outcome run = HearthData.run(end).orElse(null);
            if (run != null) run.apply(context, out);
        } catch (final RuntimeException ex) {
            LOG.error("Hand and Hearth: what {} runs as its stage {} is lifted failed", end.process(), end.stage(), ex);
        }
        try {
            MadeEvent.post(end.process(), List.of(from), List.of(), out, context);
        } catch (final RuntimeException ex) {
            LOG.error("Hand and Hearth: a listener failed as {} was made at the end of {}", end.process(), end.stage(), ex);
        }
        return out.items().getFirst();
    }

    private static ItemStack plain(final Lifted.Thing<Yield<Item>> t) {
        return new ItemStack(t.thing().item(), t.thing().count());
    }

    private static End end(final Lifted.Thing<Yield<Item>> t) {
        return new End(ResourceLocation.parse(t.ended().process()), t.ended().stage(), t.fit());
    }

    /** Every layer as it stands, the top one first: for when the block is gone. What could not be lifted yet falls half worked. */
    List<ItemStack> fall() {
        settle();
        final List<Layer> layers = List.copyOf(laid);
        final State last = state;
        // nothing lies here from now on, whatever the listeners do
        laid.clear();
        state = null;
        final List<ItemStack> out = new ArrayList<>();
        for (int k = layers.size() - 1; k >= 0; k--) {
            final Layer layer = layers.get(k);
            final Work work = last == null ? null : last.slots().get(k).orElse(null);
            if (work == null) out.add(layer.thing());
            else if (!(Hands.lift(engine(), last, k) instanceof final Lifted.Thing<Yield<Item>> t)) out.add(Pieces.half(HearthData.of(level), layer.thing(), work));
            else out.add(layer.made() != null && layer.made().end().equals(end(t)) ? layer.made().stack() : make(layer.thing(), t, null));
        }
        return out;
    }

    // ---- machines ------------------------------------------------------------------------------------------------------

    /** Whether the top layer is something a machine may take: finished, never a half-worked piece. Nothing is made for the asking. */
    boolean ready() {
        if (block().tool().isPresent() || state == null || laid.isEmpty()) return false;
        if (level.getGameTime() - state.looked() < GLANCE && !gives()) return false;
        settle();
        return gives();
    }

    /** Whether the top layer is done: not a half-worked piece, nor one that cannot be taken yet. */
    boolean finished() {
        settle();
        return state != null && gives();
    }

    private boolean gives() {
        final int top = laid.size() - 1;
        return work(top).isEmpty() || Hands.lift(engine(), state, top) instanceof Lifted.Thing;
    }

    /**
     * What a machine is handed if it takes what is {@link #ready}. Made here if nobody asked before, for a hopper takes it as
     * read that it is then handed the very thing it was offered.
     */
    ItemStack offered() {
        final int top = laid.size() - 1;
        return Hands.lift(engine(), state, top) instanceof final Lifted.Thing<Yield<Item>> t ? made(top, t, null).orElse(ItemStack.EMPTY) : laid.get(top).thing();
    }

    /** Whether all of what is offered has to be taken at once: its layer starts over then, and has no room for a rest. */
    boolean whole() {
        return Hands.lift(engine(), state, laid.size() - 1) instanceof final Lifted.Thing<Yield<Item>> t && t.after().slots().getLast().isPresent();
    }

    /** Hands so many of what is offered over; what is left of it lies there as it is. */
    ItemStack hand(final int count) {
        final int top = laid.size() - 1;
        final ItemStack all = offered();
        final State after = Hands.lift(engine(), state, top).after();
        if (all.getCount() > count) {
            laid.set(top, new Layer(all.copyWithCount(all.getCount() - count), null));
            acted(after);
        } else {
            done(top, after);
        }
        return all.copyWithCount(count);
    }

    /** What is to be seen in a layer: what it became, if it is finished, by its file alone while nobody has asked for it. */
    ItemStack shown(final int layer) {
        if (layer < 0 || layer >= laid.size()) return ItemStack.EMPTY;
        final Layer here = laid.get(layer);
        if (layer < laid.size() - 1 || !(level instanceof ServerLevel) || !ready() || !(Hands.lift(engine(), state, layer) instanceof final Lifted.Thing<Yield<Item>> t)) return here.thing();
        return here.made() != null && here.made().end().equals(end(t)) ? here.made().stack() : plain(t);
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------

    @Override
    public void clearContent() {
        laid.clear();
        if (state != null) state = state.resized(0);
        setChanged();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (state != null) Saved.STATE.encodeStart(NbtOps.INSTANCE, state).resultOrPartial(why -> LOG.error("Hand and Hearth: the stack at {} could not be written: {}", worldPosition, why)).ifPresent(t -> tag.put("state", t));
        final ListTag layers = new ListTag();
        for (final Layer l : laid) {
            final CompoundTag one = new CompoundTag();
            one.put("thing", l.thing().saveOptional(registries));
            if (l.made() != null) {
                one.put("made", l.made().stack().saveOptional(registries));
                one.putString("process", l.made().end().process().toString());
                one.putString("stage", l.made().end().stage());
                one.putString("fit", l.made().end().fit().name());
            }
            layers.add(one);
        }
        tag.put("laid", layers);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        laid.clear();
        for (final Tag t : tag.getList("laid", Tag.TAG_COMPOUND)) {
            final CompoundTag one = (CompoundTag) t;
            laid.add(new Layer(ItemStack.parseOptional(registries, one.getCompound("thing")), made(one, registries)));
        }
        state = tag.contains("state") ? Saved.STATE.parse(NbtOps.INSTANCE, tag.get("state"))
                .resultOrPartial(why -> LOG.error("Hand and Hearth: the stack at {} could not be read: {}", worldPosition, why)).map(s -> s.resized(laid.size())).orElse(null) : null;
    }

    /** Null where nothing was made yet, or it cannot be read: then it is made again. */
    @Nullable
    private static Made made(final CompoundTag one, final HolderLookup.Provider registries) {
        final ResourceLocation process = ResourceLocation.tryParse(one.getString("process"));
        final Fit fit = Arrays.stream(Fit.values()).filter(f -> f.name().equals(one.getString("fit"))).findFirst().orElse(null);
        final ItemStack stack = ItemStack.parseOptional(registries, one.getCompound("made"));
        return process == null || fit == null || stack.isEmpty() ? null : new Made(new End(process, one.getString("stage"), fit), stack);
    }
}
