package dev.acemagex.anneal.station;

import com.mojang.logging.LogUtils;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.PieceState;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * What a station keeps: one stack, a piece or what a piece became. The piece never ticks on the server: its heat is worked
 * out from its last reading, so an unloaded chunk, a stopped server and a long absence all come to the same. No pipe or hopper
 * reaches it.
 */
public abstract class StationEntity extends BlockEntity implements Clearable, Liftable {

    private static final Logger LOG = LogUtils.getLogger();

    private ItemStack held = ItemStack.EMPTY;
    /** The client's own: the band the piece was last seen in, for its sound as the colour turns. */
    private int seenBand = Cues.NONE;
    /** A use key held down presses again every 4 ticks: presses of one player closer than this are one. */
    private static final int HELD = 6;
    /** Each player's last press of the use key that laid a piece here or lifted it off, or that was still the same press; never saved. */
    private final Map<UUID, Long> presses = new HashMap<>();

    protected StationEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    /** How a piece lying here changes. */
    protected abstract Course course(Metal metal, Piece piece);

    public ItemStack held() {
        return held;
    }

    protected long now() {
        return level.getGameTime();
    }

    /** The piece as it is now, on either side; empty when there is none, or what lies here is finished. */
    public Optional<Reading> reading() {
        return level == null ? Optional.empty() : readingAt(now());
    }

    /** The piece as it was at a moment since it was last touched. */
    protected Optional<Reading> readingAt(final long time) {
        return Reading.of(AnnealData.of(level), held, time, this::course);
    }

    /** Lays a piece here (server): one taken by {@link AnnealItems#laid}, read at this moment. */
    public void lay(final ItemStack piece) {
        held = piece;
        changed();
    }

    /** This player's use key laid a piece here or lifted it off (server). */
    void pressed(final Player player) {
        presses.values().removeIf(at -> now() - at >= HELD || now() < at);
        presses.put(player.getUUID(), now());
    }

    /** Whether this player laid a piece here or lifted it off a moment ago: the same press, held a little long, does nothing else yet. */
    boolean justPressed(final Player player) {
        final Long at = presses.get(player.getUUID());
        return at != null && now() - at < HELD && now() >= at;
    }

    @Override
    public boolean liftable() {
        return !held.isEmpty();
    }

    /** The same for a press that would undo that: a key held down goes on being that one press, however long. */
    @Override
    public boolean stillHeld(final Player player) {
        if (!justPressed(player)) return false;
        pressed(player);
        return true;
    }

    /** What would be lifted off now, read at this moment. Nothing changes: the caller empties the station once it is safe elsewhere. */
    public ItemStack lifted() {
        return lifted(r -> r);
    }

    private ItemStack lifted(final UnaryOperator<Reading> as) {
        return reading().map(r -> AnnealItems.lifted(held.copy(), as.apply(taken(r)))).orElseGet(held::copy);
    }

    /** What leaving this station does to a piece. */
    protected Reading taken(final Reading reading) {
        return reading;
    }

    /** Empties the station (server). */
    public void clear() {
        held = ItemStack.EMPTY;
        changed();
    }

    /**
     * Hands over what {@link #lifted} reads now, its danger said, and empties the station: this player's use key took it (server).
     * A hard piece that shows a temper colour is done, and is handed over as what it became.
     */
    ItemStack take(final ServerPlayer player) {
        final Optional<Reading> done = reading().filter(Reading::tempered);
        done.ifPresent(r -> write(r.now()));
        final ItemStack out = done.map(r -> made(player, r)).orElseGet(() -> lifted(Reading::warned));
        clear();
        pressed(player);
        return out;
    }

    /** The piece as something just left it (server). */
    protected void write(final Piece piece) {
        held = AnnealItems.with(held.copy(), piece);
        changed();
    }

    /** What the piece lying here, read and written as it was done, became: the work's result, after its own outcomes and every listener have had it (server). */
    protected ItemStack made(final ServerPlayer player, final Reading done) {
        final WorkFile<Item> work = done.work();
        final ResourceLocation id = done.state().work();
        final Outputs outputs = Outputs.ofItems(List.of(new ItemStack(work.result().item(), work.result().count())));
        final RuleContext context = RuleContext.of(level).position(worldPosition).actor(player).item(held).score(done.forging()).build();
        AnnealData.finish(id).ifPresent(finish -> {
            try {
                finish.apply(context, outputs);
            } catch (final RuntimeException ex) {
                LOG.error("Anneal: the finish of {} failed: {}", id, ex.toString(), ex);
            }
        });
        return MadeEvent.post(id, List.of(held), List.of(), outputs, context).items().getFirst();
    }

    /** The piece is lost: what is left of it falls beside the station (server). */
    protected void lose(final List<WorkFile.Portion<Item>> leaves) {
        clear();
        for (final WorkFile.Portion<Item> p : leaves) fall(level, worldPosition.above(), new ItemStack(p.item(), p.count()));
    }

    /** Metal falls whatever the game's rule for the drops of blocks says: it is what lay here, as in a chest. No more to a stack than the item allows. */
    static void fall(final Level level, final BlockPos pos, final ItemStack stack) {
        while (!stack.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack.split(stack.getMaxStackSize()));
    }

    protected void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Copied here from a world whose clock is ahead (server), the piece would keep its heat until this clock had caught up. */
    @Override
    public void onLoad() {
        super.onLoad();
        final PieceState state = held.get(AnnealItems.PIECE_STATE.get());
        if (!level.isClientSide() && state != null && state.piece().at() > now()) write(state.piece().on(now()));
    }

    static void clientTick(final Level level, final BlockPos pos, final StationEntity station) {
        station.seenBand = Cues.tick(level, pos.getBottomCenter().add(0, 1.05, 0), 1, station.reading(), station.seenBand);
        if (station instanceof AnvilEntity anvil && anvil.plate().isPresent()) AnvilEntity.onPlate.accept(anvil);
    }

    @Override
    public void clearContent() {
        clear();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // empty too: a client passes over an update with nothing in it, and would go on showing the piece
        tag.put("held", held.saveOptional(registries));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = ItemStack.parseOptional(registries, tag.getCompound("held"));
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
