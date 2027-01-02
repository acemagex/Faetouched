package dev.acemagex.handandhearth.board;

import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PatternBoard;
import dev.acemagex.heddle.api.PatternPeg;
import dev.acemagex.heddle.api.PatternStation;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What hangs on a board. Which pattern was picked is the station's to say and to save: the board asks the stations around it and draws the
 * answer. Its pegs are Helve's parts, so a click, the words and the ghost of a held pattern are Helve's too.
 */
public final class BoardEntity extends BlockEntity implements PatternBoard, SurfaceOwner, Clearable {

    /** Who asks, in Heddle's touch questions; and the kind of Helve's surface. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("handandhearth", "pattern_board");
    private static final String PEG = "peg_";
    /** The ticks between two looks around for a station that goes by something here and is not known yet. */
    private static final int LOOKS = 20;

    private final NonNullList<ItemStack> hung = NonNullList.withSize(Pegs.COUNT, ItemStack.EMPTY);
    /** The station that goes by each pattern, as it last said itself; null for none. Never saved. */
    private final BlockPos[] serves = new BlockPos[Pegs.COUNT];
    private int rests;
    @Nullable
    private SurfaceHandle handle;
    /** Its chunk goes and takes the board along: nothing is over, and it comes back as it is. */
    private boolean unloading;

    public BoardEntity(final BlockPos pos, final BlockState state) {
        super(HearthBlocks.BOARD.get(), pos, state);
    }

    @Override
    public ItemStack hangs(final int peg) {
        return peg >= 0 && peg < Pegs.COUNT ? hung.get(peg) : ItemStack.EMPTY;
    }

    /** The station that goes by the pattern at this peg. */
    Optional<BlockPos> serves(final int peg) {
        return Optional.ofNullable(serves[peg]);
    }

    private PatternPeg peg(final int peg) {
        return new PatternPeg(worldPosition, peg);
    }

    // ---- stations nearby -----------------------------------------------------------------------------------------------

    /** Every station within reach; only what is loaded is looked at. */
    private Map<BlockPos, PatternStation> around() {
        final Map<BlockPos, PatternStation> found = new HashMap<>();
        final int reach = PatternStation.REACH;
        for (int x = SectionPos.blockToSectionCoord(worldPosition.getX() - reach); x <= SectionPos.blockToSectionCoord(worldPosition.getX() + reach); x++) {
            for (int z = SectionPos.blockToSectionCoord(worldPosition.getZ() - reach); z <= SectionPos.blockToSectionCoord(worldPosition.getZ() + reach); z++) {
                final LevelChunk chunk = ((ServerLevel) level).getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                chunk.getBlockEntities().forEach((at, there) -> {
                    if (Nearest.within(worldPosition, at) && there instanceof final PatternStation s) found.put(at, s);
                });
            }
        }
        return found;
    }

    /** The station this board serves among those that are so. */
    private Optional<BlockPos> nearest(final Predicate<PatternStation> so) {
        final Map<BlockPos, PatternStation> around = around();
        around.values().removeIf(so.negate());
        return Nearest.of(around.keySet(), worldPosition, getBlockState().getValue(BoardBlock.FACING));
    }

    private Optional<BlockPos> takes(final ItemStack pattern) {
        return nearest(s -> s.takes(pattern));
    }

    @Nullable
    private PatternStation station(final BlockPos at) {
        return level.getBlockEntity(at) instanceof final PatternStation s ? s : null;
    }

    /** Outlines the station it serves to somebody who has just set it up. */
    void shows(final ServerPlayer player) {
        nearest(s -> true).ifPresent(at -> PacketDistributor.sendToPlayer(player, new Served(at)));
    }

    void tick() {
        if (handle == null) put();
        check();
        if (--rests > 0) return;
        rests = LOOKS;
        seek();
    }

    /** Draws flat what no station goes by any more. */
    private void check() {
        for (int k = 0; k < Pegs.COUNT; k++) {
            final BlockPos at = serves[k];
            if (at == null) continue;
            final PatternStation s = level.isLoaded(at) ? station(at) : null;
            if (s == null || !s.goesBy(peg(k))) serves(k, null);
        }
    }

    /** Finds who goes by what hangs here: after a start, or where a station came back with its pick. */
    private void seek() {
        around().forEach((at, s) -> {
            for (int k = 0; k < Pegs.COUNT; k++) {
                if (!s.goesBy(peg(k))) continue;
                if (hung.get(k).isEmpty()) s.gone(peg(k));
                else if (serves[k] == null) serves(k, at);
            }
        });
    }

    private void serves(final int peg, @Nullable final BlockPos station) {
        serves[peg] = station;
        draw(peg);
    }

    /** No station goes by this peg from here on, whether it was known here or not. */
    private void forget(final int peg) {
        serves[peg] = null;
        around().values().forEach(s -> s.gone(peg(peg)));
    }

    // ---- its parts -----------------------------------------------------------------------------------------------------

    private Part part(final int peg) {
        final Pegs pegs = BoardBlock.pegs(getBlockState());
        final Part part = new Part(PEG + peg, pegs.box(peg), Optional.empty(), pegs.pose(peg, serves[peg] != null), 1, false);
        return hung.get(peg).isEmpty() ? part : part.showing(new PropModel.Item(hung.get(peg)));
    }

    private static int peg(final String part) {
        return part.charAt(PEG.length()) - '0';
    }

    private void put() {
        handle = HelveApi.surfaces().put((ServerLevel) level, new SurfaceId(ASKER, worldPosition), Vec3.atBottomCenterOf(worldPosition), IntStream.range(0, Pegs.COUNT).mapToObj(this::part).toList(), this);
    }

    private void draw(final int peg) {
        if (handle != null) handle.draw(part(peg));
    }

    /** Hangs something there, or nothing. */
    private void hang(final int peg, final ItemStack what, final SoundEvent sound) {
        hung.set(peg, what);
        setChanged();
        if (handle != null) handle.changed(part(peg));
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.7F, 1);
    }

    @Override
    public Look look(final ServerPlayer player, final String part) {
        final int peg = peg(part);
        final ItemStack there = hung.get(peg);
        if (there.isEmpty()) {
            final ItemStack held = player.getMainHandItem();
            return !held.isEmpty() && takes(held).isPresent() ? Look.NOTHING.withGhost(held.copyWithCount(1)) : Look.NOTHING;
        }
        if (serves[peg] == null) return takes(there).isPresent() ? Look.words(there.getHoverName()) : Look.words(there.getHoverName(), none());
        return Look.words(there.getHoverName(), Component.translatable("handandhearth.board.picked", level.getBlockState(serves[peg]).getBlock().getName()));
    }

    private static Component none() {
        return Component.translatable("handandhearth.board.no_station", PatternStation.REACH);
    }

    /** The gesture that takes a pattern down is the one that lifts a piece off a station: sneaking, with an empty main hand. */
    private static boolean takesDown(final ServerPlayer player) {
        return player.isSecondaryUseActive() && player.getMainHandItem().isEmpty();
    }

    @Override
    public Answer mayUse(final Use use) {
        final ServerPlayer player = use.player();
        final ItemStack there = hung.get(peg(use.part()));
        if (!there.isEmpty()) {
            final boolean down = takesDown(player);
            final Optional<BlockPos> at = down ? Optional.empty() : takes(there);
            if (!down && at.isEmpty()) return Answer.no(none());
            final Answer a = may(player, down ? TouchKind.EXTRACT : TouchKind.INTERACT);
            return a.yes() && !letGo(player, peg(use.part()), at) ? Answer.NO : a;
        }
        final ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return Answer.NO;
        return takes(held).isPresent() ? may(player, TouchKind.INSERT) : Answer.no(none());
    }

    /** Whether every station that goes by this peg lets it go, but the one it is picked for. They tell the player why not. */
    private boolean letGo(final ServerPlayer player, final int peg, final Optional<BlockPos> but) {
        final Map<BlockPos, PatternStation> others = around();
        but.ifPresent(others::remove);
        return others.values().stream().allMatch(s -> s.mayTake(player, peg(peg)));
    }

    private Answer may(final ServerPlayer player, final TouchKind kind) {
        final Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), (ServerLevel) level, worldPosition, kind, ASKER);
        return v.passed() ? Answer.YES : v.reason().map(Answer::no).orElse(Answer.NO);
    }

    @Override
    public void used(final Use use) {
        if (use.phase() != Use.Phase.PRESS) return;
        final ServerPlayer player = use.player();
        final int peg = peg(use.part());
        final ItemStack there = hung.get(peg);
        if (there.isEmpty()) {
            if (!player.getMainHandItem().isEmpty()) hang(peg, player.getMainHandItem().split(1), SoundEvents.ITEM_FRAME_ADD_ITEM);
        } else if (takesDown(player)) {
            forget(peg);
            hang(peg, ItemStack.EMPTY, SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            player.setItemInHand(InteractionHand.MAIN_HAND, there);
        } else {
            takes(there).ifPresent(at -> pick(player, peg, at));
        }
    }

    private void pick(final ServerPlayer player, final int peg, final BlockPos at) {
        final PatternStation s = station(at);
        if (s == null || !s.pick(player, peg(peg), hung.get(peg))) return;
        // one that it was picked for before a nearer one was set up
        around().forEach((other, o) -> {
            if (!other.equals(at)) o.gone(peg(peg));
        });
        serves(peg, at);
        // the one that it went by before hangs flat in the same moment
        check();
        PacketDistributor.sendToPlayer(player, new Served(at));
    }

    // ---- it goes -------------------------------------------------------------------------------------------------------

    /** Takes everything down at once. */
    NonNullList<ItemStack> empty() {
        final NonNullList<ItemStack> out = NonNullList.withSize(Pegs.COUNT, ItemStack.EMPTY);
        for (int k = 0; k < Pegs.COUNT; k++) out.set(k, hung.get(k));
        clearContent();
        return out;
    }

    @Override
    public void clearContent() {
        for (int k = 0; k < Pegs.COUNT; k++) {
            if (level != null && !level.isClientSide()) forget(k);
            hung.set(k, ItemStack.EMPTY);
            if (handle != null) handle.changed(part(k));
        }
        setChanged();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloading = true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        unloading = false;
    }

    /** Moved by a machine it is taken out of the world with all that hangs on it: then the pick is over too. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!(level instanceof ServerLevel)) return;
        if (handle != null) handle.remove();
        handle = null;
        if (!unloading) for (int k = 0; k < Pegs.COUNT; k++) forget(k);
    }

    /** A board that is turned has its pegs elsewhere. */
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(final BlockState state) {
        super.setBlockState(state);
        if (handle != null) put();
    }

    // ---- saved ---------------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        final ListTag pegs = new ListTag();
        for (int k = 0; k < Pegs.COUNT; k++) {
            if (hung.get(k).isEmpty()) continue;
            final CompoundTag one = new CompoundTag();
            one.putByte("peg", (byte) k);
            one.put("item", hung.get(k).save(registries));
            pegs.add(one);
        }
        tag.put("pegs", pegs);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int k = 0; k < Pegs.COUNT; k++) {
            hung.set(k, ItemStack.EMPTY);
            serves[k] = null;
        }
        for (final Tag t : tag.getList("pegs", Tag.TAG_COMPOUND)) {
            final CompoundTag one = (CompoundTag) t;
            final int k = one.getByte("peg");
            if (k < 0 || k >= Pegs.COUNT) continue;
            hung.set(k, ItemStack.parseOptional(registries, one.getCompound("item")));
        }
        rests = 0;
        // written over while it stands, as a command does
        if (handle != null) put();
    }
}
