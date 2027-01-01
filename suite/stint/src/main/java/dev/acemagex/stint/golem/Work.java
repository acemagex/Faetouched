package dev.acemagex.stint.golem;

import com.mojang.authlib.GameProfile;
import dev.acemagex.heddle.api.Worker;
import dev.acemagex.stint.api.Recordings;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.api.StintReplay;
import dev.acemagex.stint.golem.Stock.Lot;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What a golem does (suite/stint/docs/golems.md): out of the chest beside it exactly what one piece needs, the recorded acts at the station before it
 * while its hearth burns, and the piece back into the chest. Its stand-in's inventory is the golem's hands: every item is in the chest, in
 * the stint or in those hands, and all three are saved. Server thread only.
 */
public final class Work {

    /** How far its hearth may be. */
    public static final int REACH = 4;
    /** So many pieces gone wrong in a row, and it waits for somebody. */
    static final int TRIES = 3;
    private static final int LOOKS_EVERY = 20;

    private final Golem golem;
    private BlockPos hearth;
    /** What it was taught; null for nothing yet. */
    private Craft craft;
    /** What it held when it was saved, until its stand-in is made. */
    private final List<ItemStack> held = new ArrayList<>();
    /** Where a piece is begun and not done; null for none. With no replay the work rests, and goes on from there. */
    private BlockPos station;
    private int failed;
    /** Why it went wrong last. */
    private String why = "";

    private Worker worker;
    private StintReplay replay;
    private CompletableFuture<Optional<StintRecording>> asked;
    /** Held here, so the shelf reads it once. */
    private StintRecording known;

    Work(final Golem golem) {
        this.golem = golem;
    }

    // ---- what others do with it ------------------------------------------------------------------------------------

    void wake(final BlockPos by) {
        hearth = by.immutable();
    }

    /** Shown a recording: it makes that from now on. A piece half done of another stays at the station, for anybody. */
    void learn(final Craft shown) {
        failed = 0;
        if (craft != null && craft.id().equals(shown.id())) return;
        forget();
        craft = shown;
    }

    /** Knows nothing any more. A piece half done stays at the station. */
    public void forget() {
        rest();
        station = null;
        craft = null;
        known = null;
        asked = null;
        failed = 0;
    }

    /** Somebody has seen to it: it tries again. */
    void again() {
        failed = 0;
    }

    /** Lets go of the work for now, and of its stand-in: the hearth went out, or the golem goes with its chunk. */
    void rest() {
        if (replay != null) replay.leave();
        replay = null;
        if (worker == null) return;
        held.addAll(takeAll());
        worker.dismiss();
        worker = null;
    }

    /** All it has, which it has no more: it dies. */
    List<ItemStack> spill() {
        forget();
        final List<ItemStack> out = new ArrayList<>(held);
        held.clear();
        return out;
    }

    // ---- for its rows ---------------------------------------------------------------------------------------------

    /** Copies of what it holds. */
    public List<ItemStack> hands() {
        final List<ItemStack> out = new ArrayList<>(held);
        if (worker != null) out.addAll(worker.getInventory().items);
        return out.stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList();
    }

    /** What it was taught, or null. */
    public Craft craft() {
        return craft;
    }

    public boolean working() {
        return replay != null;
    }

    /** Whether it stands before work that is not ready for its next act. */
    public boolean waiting() {
        return replay != null && replay.waiting();
    }

    public int played() {
        return replay == null ? 0 : replay.played();
    }

    // ---- its day --------------------------------------------------------------------------------------------------

    void tick(final ServerLevel level) {
        if (!Switch.on(level)) {
            // as in land that is not loaded: the piece lies there until it goes on
            rest();
            if ((golem.tickCount + golem.getId()) % LOOKS_EVERY == 0) fares(Fares.OFF);
            return;
        }
        if (replay == null) {
            // each golem in a tick of its own
            if ((golem.tickCount + golem.getId()) % LOOKS_EVERY == 0) look(level);
            // the tick a piece is begun in is its first, as it was for the player
            if (replay == null) return;
        }
        if (!warm(level)) {
            rest();
            fares(Fares.COLD);
            return;
        }
        final int before = replay.played();
        replay.tick();
        if (replay.played() != before) golem.swing(InteractionHand.MAIN_HAND, true);
        if (replay.over()) over(level);
    }

    private void over(final ServerLevel level) {
        final Optional<String> stopped = replay.stopped();
        replay.leave();
        replay = null;
        station = null;
        if (stopped.isPresent()) wrong(stopped.get());
        else failed = 0;
        pay(level);
    }

    private void wrong(final String because) {
        failed++;
        why = because;
        fares(Fares.STOPPED, why);
    }

    private void look(final ServerLevel level) {
        // without fire it does nothing at all, whatever else is in the way
        if (!warm(level)) {
            fares(Fares.COLD);
            return;
        }
        if (station == null && !pay(level)) {
            final Direction chest = chestSide(level);
            if (chest == null) fares(Fares.NO_CHEST);
            else golem.fares(Fares.FULL, chest, hands().getFirst());
            return;
        }
        if (craft == null) {
            fares(Fares.IDLE);
            return;
        }
        if (failed >= TRIES) {
            fares(Fares.STOPPED, why);
            return;
        }
        if (known == null && !read(level)) return;
        if (station != null) goOn(level);
        else begin(level);
    }

    /** Whether the recording is at hand; it may take some ticks. */
    private boolean read(final ServerLevel level) {
        if (asked == null) asked = Shelf.of(level.getServer()).get(craft.id());
        if (!asked.isDone()) return false;
        known = asked.join().orElse(null);
        asked = null;
        if (known == null) fares(Fares.LOST);
        return known != null;
    }

    private void goOn(final ServerLevel level) {
        final Recordings.Begun b = StintApi.recordings().resume(worker(level), craft.id(), known, station);
        if (b.replay().isPresent()) {
            at(b.replay().get());
            return;
        }
        // the piece is somebody else's now, or done
        station = null;
        wrong(b.why());
        pay(level);
    }

    private void begin(final ServerLevel level) {
        final IItemHandler chest = chest(level);
        if (chest == null) {
            fares(Fares.NO_CHEST);
            return;
        }
        final List<Lot> slots = new ArrayList<>();
        for (int i = 0; i < chest.getSlots(); i++) {
            final ItemStack s = chest.getStackInSlot(i);
            slots.add(s.isEmpty() ? new Lot("", 0) : new Lot(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), chest.extractItem(i, s.getCount(), true).getCount()));
        }
        final Stock.Plan plan = Stock.plan(slots, known.used().stream().map(u -> new Lot(u.item().toString(), u.count())).toList());
        if (plan.lacks().isPresent()) {
            final Lot l = plan.lacks().get();
            final ResourceLocation item = ResourceLocation.parse(l.item());
            golem.fares(Fares.LACKS, chestSide(level), new ItemStack(BuiltInRegistries.ITEM.get(item)), new Craft.Use(item, l.count()).words());
            return;
        }
        final BlockPos before = golem.blockPosition().relative(golem.getDirection());
        for (final BlockPos at : List.of(before, before.above())) {
            if (StintApi.records(level.getServer()).at(level.dimension(), at).filter(r -> !r.released()).isPresent()) {
                fares(Fares.TAKEN);
                return;
            }
        }
        final Worker who = worker(level);
        for (int i = 0; i < plan.take().length; i++) {
            if (plan.take()[i] == 0) continue;
            final ItemStack some = chest.extractItem(i, plan.take()[i], false);
            who.getInventory().add(some);
            // more than two hands hold: back it goes, and the stint says what it lacks
            if (!some.isEmpty()) ItemHandlerHelper.insertItemStacked(chest, some, false);
        }
        String no = "";
        for (final BlockPos at : List.of(before, before.above())) {
            if (level.getBlockState(at).isAir()) continue;
            final Recordings.Begun b = StintApi.recordings().begin(who, craft.id(), known, at);
            if (b.replay().isPresent()) {
                station = at;
                at(b.replay().get());
                return;
            }
            no = b.why();
        }
        pay(level);
        if (no.isEmpty()) fares(Fares.NO_STATION);
        else wrong(no);
    }

    private void at(final StintReplay now) {
        replay = now;
        fares(Fares.MAKES, craft.name());
    }

    private void fares(final Fares how, final Object... args) {
        golem.fares(how, golem.getDirection(), ItemStack.EMPTY, args);
    }

    // ---- hearth, chest and hands ----------------------------------------------------------------------------------

    /** Whether its hearth burns. */
    private boolean warm(final ServerLevel level) {
        return hearth != null && hearth.closerThan(golem.blockPosition(), REACH * 2) && level.isLoaded(hearth) && level.getBlockEntity(hearth) instanceof HearthEntity h && h.lit();
    }

    /** The chest behind it, or at its one side, or at the other; null for none. */
    private IItemHandler chest(final ServerLevel level) {
        final Direction side = chestSide(level);
        return side == null ? null : chest(level, side);
    }

    private Direction chestSide(final ServerLevel level) {
        final Direction faces = golem.getDirection();
        for (final Direction side : List.of(faces.getOpposite(), faces.getClockWise(), faces.getCounterClockWise())) if (chest(level, side) != null) return side;
        return null;
    }

    private IItemHandler chest(final ServerLevel level, final Direction side) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, golem.blockPosition().relative(side), null);
    }

    /** Lays all it holds in the chest; false when something is left, which it goes on holding. */
    private boolean pay(final ServerLevel level) {
        if (hands().isEmpty()) return true;
        final IItemHandler chest = chest(level);
        if (chest == null) return false;
        final NonNullList<ItemStack> has = worker(level).getInventory().items;
        boolean all = true;
        for (int i = 0; i < has.size(); i++) {
            if (has.get(i).isEmpty()) continue;
            has.set(i, ItemHandlerHelper.insertItemStacked(chest, has.get(i), false));
            all &= has.get(i).isEmpty();
        }
        return all;
    }

    private List<ItemStack> takeAll() {
        final NonNullList<ItemStack> has = worker.getInventory().items;
        final List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < has.size(); i++) {
            if (!has.get(i).isEmpty()) out.add(has.get(i));
            has.set(i, ItemStack.EMPTY);
        }
        return out;
    }

    private Worker worker(final ServerLevel level) {
        if (worker == null) {
            // of the golem's own ID, so a stint half done knows it again after a restart
            final UUID id = UUID.nameUUIDFromBytes(("stint:golem:" + golem.getUUID()).getBytes(StandardCharsets.UTF_8));
            worker = new Worker(level, new GameProfile(id, "Golem"));
            for (final ItemStack s : held) worker.getInventory().add(s);
            held.removeIf(ItemStack::isEmpty);
        }
        worker.moveTo(golem.getX(), golem.getY(), golem.getZ(), golem.getYRot(), 0);
        return worker;
    }

    // ---- saved with the golem -------------------------------------------------------------------------------------

    CompoundTag save(final HolderLookup.Provider registries) {
        final CompoundTag out = new CompoundTag();
        if (hearth != null) out.put("hearth", NbtUtils.writeBlockPos(hearth));
        if (station != null) out.put("station", NbtUtils.writeBlockPos(station));
        if (craft != null) out.put("craft", Craft.CODEC.encodeStart(NbtOps.INSTANCE, craft).getOrThrow());
        final ListTag has = new ListTag();
        for (final ItemStack s : hands()) has.add(s.save(registries));
        out.put("hands", has);
        out.putInt("failed", failed);
        out.putString("why", why);
        return out;
    }

    void load(final CompoundTag in, final HolderLookup.Provider registries) {
        hearth = NbtUtils.readBlockPos(in, "hearth").orElse(null);
        station = NbtUtils.readBlockPos(in, "station").orElse(null);
        craft = Craft.CODEC.parse(NbtOps.INSTANCE, in.get("craft") == null ? new CompoundTag() : in.get("craft")).result().orElse(null);
        held.clear();
        for (final Tag t : in.getList("hands", Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(held::add);
        failed = in.getInt("failed");
        why = in.getString("why");
    }
}
