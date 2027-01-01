package dev.acemagex.stint.table;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A tracing table's one slot, {@code workpiece}, and how what lies in it is turned. It is no container and offers none, so no hopper
 * and no pipe reaches it (knowledge/gameplay/suite-roadmap/station-contract.md).
 */
public final class TracingTableEntity extends BlockEntity implements Clearable {

    /** Client: told of every table that loaded, changed (true) or went (false). Set by Stint's client entry. */
    public static volatile BiConsumer<TracingTableEntity, Boolean> clientLife;

    /** How far over the table's top a piece stands, so that their faces do not fight. */
    private static final double GAP = 1.0 / 64;
    private static final Codec<List<Finished>> FINISHED = Finished.CODEC.listOf();

    private ItemStack held = ItemStack.EMPTY;
    private Direction toward = Direction.NORTH;
    private Lie lie = Lie.facing(Direction.NORTH);
    private List<Finished> finished = List.of();
    /** Client: the shape as the server sent it. */
    private Optional<PieceShape> sent = Optional.empty();

    public TracingTableEntity(final BlockPos pos, final BlockState state) {
        super(TracingTables.type(), pos, state);
    }

    public ItemStack held() {
        return held;
    }

    /** The side of the table its worker stands at. */
    public Direction toward() {
        return toward;
    }

    public Lie lie() {
        return lie;
    }

    /** The sides done since the piece was set on. */
    public List<Finished> finished() {
        return finished;
    }

    /** What lies here as it is drawn and traced on; empty for nothing, and for a piece whose file is gone: it can still be lifted. */
    public Optional<PieceShape> shape() {
        return level != null && level.isClientSide() ? sent : PieceFiles.shape(held);
    }

    /** The number of the side that is turned to the worker. */
    public int side() {
        return Lie.number(lie.inPiece(toward));
    }

    /** That side, when something may be traced on it. */
    public Optional<Front> front() {
        final int n = side();
        return shape().flatMap(s -> s.side(n).map(f -> new Front(n, f, lie, middle(s))));
    }

    /** Where the middle of a piece of this shape is in the world. */
    public Vec3 middle(final PieceShape shape) {
        return Vec3.atBottomCenterOf(worldPosition).add(0, TracingTableBlock.TOP + GAP + shape.tall() / 2, 0);
    }

    // ---- server: each tells the clients ----

    /** Sets a piece on, its first side toward a player; an empty stack takes what lies here away. */
    void set(final ItemStack stack, final Direction side) {
        held = stack;
        finished = List.of();
        toward = side;
        lie = Lie.facing(side);
        changed();
    }

    /** What lies here is now this, worked on and not moved. */
    void worked(final ItemStack stack, final Optional<Finished> side) {
        held = stack;
        final List<Finished> next = new ArrayList<>(finished);
        side.ifPresent(f -> {
            next.removeIf(x -> x.side() == f.side());
            next.add(f);
        });
        finished = held.isEmpty() ? List.of() : List.copyOf(next);
        changed();
    }

    void turn(final Lie now) {
        lie = now;
        changed();
    }

    void workedFrom(final Direction side) {
        toward = side;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public void clearContent() {
        set(ItemStack.EMPTY, toward);
        if (level instanceof ServerLevel server) TracingTables.cleared(server, worldPosition);
    }

    // ---- saving and sending ----

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // empty too: a client passes over an update with nothing in it, and would go on showing the piece
        tag.put("workpiece", held.saveOptional(registries));
        tag.putString("toward", toward.getSerializedName());
        Lie.CODEC.encodeStart(NbtOps.INSTANCE, lie).result().ifPresent(t -> tag.put("lie", t));
        if (!finished.isEmpty()) FINISHED.encodeStart(NbtOps.INSTANCE, finished).result().ifPresent(t -> tag.put("finished", t));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = ItemStack.parseOptional(registries, tag.getCompound("workpiece"));
        final Direction side = Direction.byName(tag.getString("toward"));
        toward = side == null || side.getAxis().isVertical() ? Direction.NORTH : side;
        lie = Lie.CODEC.parse(NbtOps.INSTANCE, tag.getCompound("lie")).result().orElse(Lie.facing(toward));
        finished = tag.contains("finished") ? FINISHED.parse(NbtOps.INSTANCE, tag.get("finished")).result().orElse(List.of()) : List.of();
        // only what a client is sent has it
        sent = tag.contains("shape") ? PieceShape.CODEC.parse(NbtOps.INSTANCE, tag.get("shape")).result() : Optional.empty();
        told(true);
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = saveCustomOnly(registries);
        shape().flatMap(s -> PieceShape.CODEC.encodeStart(NbtOps.INSTANCE, s).result()).ifPresent(t -> tag.put("shape", t));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void told(final boolean here) {
        final BiConsumer<TracingTableEntity, Boolean> life = clientLife;
        if (level != null && level.isClientSide() && life != null) life.accept(this, here);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        told(true);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        told(false);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        told(false);
    }
}
