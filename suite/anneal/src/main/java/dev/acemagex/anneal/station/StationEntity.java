package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Course;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Piece;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a station keeps: one stack, a piece or what a piece became. It never ticks on the server: the piece's heat is worked
 * out from its last reading, so an unloaded chunk, a stopped server and a long absence all come to the same. No pipe or hopper
 * reaches it: it offers no item handler.
 */
public abstract class StationEntity extends BlockEntity implements Clearable {

    private ItemStack held = ItemStack.EMPTY;
    /** The client's own: the band the piece was last seen in, for its sound as the colour turns. */
    private int seenBand = Cues.NONE;
    /** When a piece was last laid here; never saved. */
    private long laidAt = Long.MIN_VALUE / 2;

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
        return level == null ? Optional.empty() : Reading.of(AnnealData.of(level), held, now(), this::course);
    }

    /** Lays a piece here (server): one taken by {@link AnnealItems#laid}, read at this moment. */
    public void lay(final ItemStack piece) {
        held = piece;
        laidAt = now();
        changed();
    }

    /** Whether a piece was laid here a moment ago: the same press of the use key, held a little long, must not lift it again. */
    public boolean justLaid() {
        return now() - laidAt < 8 && now() >= laidAt;
    }

    /** What would be lifted off now, read at this moment. Nothing changes: the caller empties the station once it is safe elsewhere. */
    public ItemStack lifted() {
        return reading().map(r -> AnnealItems.lifted(held.copy(), taken(r))).orElseGet(held::copy);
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

    /** The piece as something just left it (server). */
    protected void write(final Piece piece) {
        held = AnnealItems.with(held.copy(), piece);
        changed();
    }

    /** The piece is lost: what is left of it falls beside the station (server). */
    protected void lose(final List<WorkFile.Portion<Item>> leaves) {
        clear();
        for (final WorkFile.Portion<Item> p : leaves) Block.popResource(level, worldPosition.above(), new ItemStack(p.item(), p.count()));
    }

    protected void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    static void clientTick(final Level level, final BlockPos pos, final StationEntity station) {
        station.seenBand = Cues.tick(level, pos.getBottomCenter().add(0, 1.05, 0), station.reading(), station.seenBand);
    }

    @Override
    public void clearContent() {
        clear();
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!held.isEmpty()) tag.put("held", held.save(registries));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = tag.contains("held") ? ItemStack.parseOptional(registries, tag.getCompound("held")) : ItemStack.EMPTY;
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
