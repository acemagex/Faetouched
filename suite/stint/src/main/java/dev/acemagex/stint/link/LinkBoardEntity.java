package dev.acemagex.stint.link;

import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.block.LinkBoardBlock;
import dev.acemagex.stint.net.Payloads;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What a board keeps (0.29.0): one stack, loose rings linked so far or the sheet they became. It never ticks, and no pipe or hopper
 * reaches it. Its watchers are told of each link by a payload of two numbers ({@link Payloads.Linked}), and of the stack only when
 * another lies there.
 */
public final class LinkBoardEntity extends BlockEntity implements Clearable {

    /** Client: told of every board that loaded, changed (true) or went (false). Set by Stint's client entry. */
    public static volatile BiConsumer<LinkBoardEntity, Boolean> clientLife;

    private ItemStack held = ItemStack.EMPTY;
    /** Client: the plan as the server sent it. */
    private Optional<LinkPlan> sent = Optional.empty();

    LinkBoardEntity(final BlockPos pos, final BlockState state) {
        super(LinkBoards.type(), pos, state);
    }

    public ItemStack held() {
        return held;
    }

    /** What is linked here, by the target file its block names; empty when that did not load. */
    public Optional<LinkPlan> plan() {
        if (level != null && level.isClientSide()) return sent;
        return getBlockState().getBlock() instanceof LinkBoardBlock b ? LinkBoards.plan(Stint.data(), b.target()) : Optional.empty();
    }

    public LinkPath path() {
        return plan().orElseThrow().path();
    }

    public LinkLie lie() {
        return new LinkLie(worldPosition, getBlockState().getValue(LinkBoardBlock.FACING), getBlockState().getValue(LinkBoardBlock.UPRIGHT));
    }

    /** The links closed so far; all of them on a finished sheet. */
    public int done() {
        return plan().map(p -> held.is(p.sheet()) ? p.path().total() : LinkBoards.links(held).in(p.path().total())).orElse(0);
    }

    /** Whether there is something to link here. */
    public boolean unfinished() {
        return plan().filter(p -> held.is(p.rings())).isPresent();
    }

    /** Lays a stack of one here, or an empty one to clear the board (server). */
    void lay(final ItemStack stack) {
        held = stack;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** So many links are closed now (server); with the last one it is the sheet. */
    void link(final int links) {
        final LinkPlan plan = plan().orElseThrow();
        if (links >= plan.path().total()) {
            lay(new ItemStack(plan.sheet()));
            plan.doneSound().ifPresent(s -> level.playSound(null, worldPosition, SoundEvent.createVariableRangeEvent(s), SoundSource.BLOCKS, 1, 1));
            return;
        }
        linked(links);
        setChanged();
        tell();
    }

    /** Tells whoever has this chunk how far the sheet has come (server). */
    void tell() {
        if (level instanceof ServerLevel server) PacketDistributor.sendToPlayersTrackingChunk(server, new ChunkPos(worldPosition), new Payloads.Linked(server.dimension(), worldPosition, done()));
    }

    /** Writes the number on the rings; on a client, as the server told it. */
    public void linked(final int links) {
        plan().filter(p -> held.is(p.rings())).ifPresent(p -> LinkBoards.write(held, new LinkBoards.Links(links, p.path().total())));
    }

    @Override
    public void clearContent() {
        lay(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // empty too: a client passes over an update with nothing in it, and would go on showing the sheet
        tag.put("held", held.saveOptional(registries));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        held = ItemStack.parseOptional(registries, tag.getCompound("held"));
        // only what a client is sent has it; saved, a board has none
        if (tag.contains("plan")) sent = LinkPlan.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.getCompound("plan")).result();
        told(true);
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = saveCustomOnly(registries);
        plan().flatMap(p -> LinkPlan.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), p).result()).ifPresent(t -> tag.put("plan", t));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void told(final boolean here) {
        final BiConsumer<LinkBoardEntity, Boolean> life = clientLife;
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
