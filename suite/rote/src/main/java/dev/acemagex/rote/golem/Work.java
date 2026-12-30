package dev.acemagex.rote.golem;

import com.mojang.authlib.GameProfile;
import dev.acemagex.heddle.api.Worker;
import dev.acemagex.rote.RoteThings;
import dev.acemagex.rote.hearth.HearthEntity;
import dev.acemagex.rote.recording.Craft;
import dev.acemagex.rote.recording.Shelf;
import dev.acemagex.rote.rules.Stock;
import dev.acemagex.rote.rules.Stock.Lot;
import dev.acemagex.stint.api.Recordings;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.api.StintReplay;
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
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What a golem does (suite/rote/docs/golem.md): out of the chest beside it exactly what one piece needs, the recorded acts at the station before it
 * while its hearth gives warmth, and the piece back into the chest. Its stand-in's inventory is the golem's hands: every item is in the chest, in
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
    private ItemStack recording = ItemStack.EMPTY;
    /** What it held when it was saved, until its stand-in is made. */
    private final List<ItemStack> held = new ArrayList<>();
    /** Where a piece is begun and not done; null for none. With no replay the work rests, and goes on from there. */
    private BlockPos station;
    /** Ticks of fire it has had from the hearth and not used. */
    private int warmth;
    private int failed;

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

    /** Takes one recording out of a stack; false when it has one already. */
    boolean lay(final ItemStack stack) {
        if (!recording.isEmpty() || !stack.has(RoteThings.CRAFT)) return false;
        recording = stack.split(1);
        failed = 0;
        return true;
    }

    /** Gives its recording back. A piece half done stays at the station, for anybody. */
    public ItemStack takeBack() {
        rest();
        station = null;
        final ItemStack out = recording;
        recording = ItemStack.EMPTY;
        known = null;
        asked = null;
        return out;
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
        final ItemStack rec = takeBack();
        final List<ItemStack> out = new ArrayList<>(held);
        held.clear();
        if (!rec.isEmpty()) out.add(rec);
        return out;
    }

    // ---- for its rows ---------------------------------------------------------------------------------------------

    /** Copies of what it holds. */
    public List<ItemStack> hands() {
        final List<ItemStack> out = new ArrayList<>(held);
        if (worker != null) out.addAll(worker.getInventory().items);
        return out.stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList();
    }

    public ItemStack recording() {
        return recording.copy();
    }

    public boolean working() {
        return replay != null;
    }

    public int played() {
        return replay == null ? 0 : replay.played();
    }

    // ---- its day --------------------------------------------------------------------------------------------------

    void tick(final ServerLevel level) {
        if (replay == null) {
            // each golem in a tick of its own
            if ((golem.tickCount + golem.getId()) % LOOKS_EVERY == 0) look(level);
            return;
        }
        if (warmth <= 0 && !warm(level)) {
            rest();
            says("cold");
            return;
        }
        warmth--;
        final int before = replay.played();
        replay.tick();
        if (replay.played() != before) golem.swing(InteractionHand.MAIN_HAND, true);
        if (replay.over()) over(level);
    }

    private void over(final ServerLevel level) {
        final Optional<String> why = replay.stopped();
        replay.leave();
        replay = null;
        station = null;
        if (why.isPresent()) wrong(why.get());
        else failed = 0;
        pay(level);
    }

    private void wrong(final String why) {
        failed++;
        golem.says(Component.translatable("rote.golem.stopped", why));
    }

    private void look(final ServerLevel level) {
        if (station == null && !pay(level)) {
            says("full");
            return;
        }
        final Craft craft = recording.get(RoteThings.CRAFT);
        if (craft == null) {
            says("idle");
            return;
        }
        // it goes on saying why
        if (failed >= TRIES) return;
        if (known == null && !read(level, craft)) return;
        if (station != null) goOn(level, craft);
        else begin(level, craft);
    }

    /** Whether the recording is at hand; it may take some ticks. */
    private boolean read(final ServerLevel level, final Craft craft) {
        if (asked == null) asked = Shelf.of(level.getServer()).get(craft.id());
        if (!asked.isDone()) return false;
        known = asked.join().orElse(null);
        asked = null;
        if (known == null) says("lost");
        return known != null;
    }

    private void goOn(final ServerLevel level, final Craft craft) {
        if (warmth <= 0 && !warm(level)) {
            says("cold");
            return;
        }
        final Recordings.Begun b = StintApi.recordings().resume(worker(level), craft.id(), known, station);
        if (b.replay().isPresent()) {
            at(craft, b.replay().get());
            return;
        }
        // the piece is somebody else's now, or done
        station = null;
        wrong(b.why());
        pay(level);
    }

    private void begin(final ServerLevel level, final Craft craft) {
        final IItemHandler chest = chest(level);
        if (chest == null) {
            says("no_chest");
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
            golem.says(Component.translatable("rote.golem.lacks", new Craft.Use(ResourceLocation.parse(l.item()), l.count()).words()));
            return;
        }
        final BlockPos before = golem.blockPosition().relative(golem.getDirection());
        for (final BlockPos at : List.of(before, before.above())) {
            if (StintApi.records(level.getServer()).at(level.dimension(), at).filter(r -> !r.released()).isPresent()) {
                says("taken");
                return;
            }
        }
        if (warmth <= 0 && !warm(level)) {
            says("cold");
            return;
        }
        final Worker who = worker(level);
        for (int i = 0; i < plan.take().length; i++) {
            if (plan.take()[i] == 0) continue;
            final ItemStack some = chest.extractItem(i, plan.take()[i], false);
            who.getInventory().add(some);
            // more than two hands hold: back it goes, and the stint says what it lacks
            if (!some.isEmpty()) ItemHandlerHelper.insertItemStacked(chest, some, false);
        }
        String why = "";
        for (final BlockPos at : List.of(before, before.above())) {
            if (level.getBlockState(at).isAir()) continue;
            final Recordings.Begun b = StintApi.recordings().begin(who, craft.id(), known, at);
            if (b.replay().isPresent()) {
                station = at;
                at(craft, b.replay().get());
                return;
            }
            why = b.why();
        }
        pay(level);
        if (why.isEmpty()) says("no_station");
        else wrong(why);
    }

    private void at(final Craft craft, final StintReplay now) {
        replay = now;
        golem.says(Component.translatable("rote.golem.makes", craft.name()));
    }

    private void says(final String word) {
        golem.says(Component.translatable("rote.golem." + word));
    }

    // ---- hearth, chest and hands ----------------------------------------------------------------------------------

    /** Asks its hearth for a second of warmth. */
    private boolean warm(final ServerLevel level) {
        if (hearth == null || !hearth.closerThan(golem.blockPosition(), REACH * 2) || !level.isLoaded(hearth)) return false;
        if (level.getBlockEntity(hearth) instanceof HearthEntity h) warmth += h.draw();
        return warmth > 0;
    }

    /** The chest behind it, or at its one side, or at the other. */
    private IItemHandler chest(final ServerLevel level) {
        final Direction faces = golem.getDirection();
        for (final Direction side : List.of(faces.getOpposite(), faces.getClockWise(), faces.getCounterClockWise())) {
            final IItemHandler has = level.getCapability(Capabilities.ItemHandler.BLOCK, golem.blockPosition().relative(side), null);
            if (has != null) return has;
        }
        return null;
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
            final UUID id = UUID.nameUUIDFromBytes(("rote:" + golem.getUUID()).getBytes(StandardCharsets.UTF_8));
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
        if (!recording.isEmpty()) out.put("recording", recording.save(registries));
        final ListTag has = new ListTag();
        for (final ItemStack s : hands()) has.add(s.save(registries));
        out.put("hands", has);
        out.putInt("warmth", warmth);
        out.putInt("failed", failed);
        return out;
    }

    void load(final CompoundTag in, final HolderLookup.Provider registries) {
        hearth = NbtUtils.readBlockPos(in, "hearth").orElse(null);
        station = NbtUtils.readBlockPos(in, "station").orElse(null);
        recording = ItemStack.parseOptional(registries, in.getCompound("recording"));
        held.clear();
        for (final Tag t : in.getList("hands", Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(held::add);
        warmth = Math.max(0, in.getInt("warmth"));
        failed = in.getInt("failed");
    }
}
