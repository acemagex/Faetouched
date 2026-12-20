package dev.acemagex.stint.pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * The pattern editor, {@code stint:pattern_editor} (docs/api-sketch-patterns.md, section 5): a block holding a pattern
 * while the author shapes it. Placed and taken away by command only: no item, no recipe, no loot, and no player breaks it,
 * since it may hold work not yet saved. Drawn and worked by the client half; every change is the server's.
 */
public final class PatternEditor {

    private static final Logger LOG = LogUtils.getLogger();
    public static final String NAME = "pattern_editor";

    /** Set by the client half: told when an editor's state came from the server, or with false that the editor went. */
    public static volatile BiConsumer<Entity, Boolean> clientState;
    /** Set by the client half: begin editing the editor here (a right-click on one, or the server's word). */
    public static volatile Consumer<BlockPos> clientOpen;

    private static DeferredHolder<Block, Block> block;
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<Entity>> entityType;

    private PatternEditor() {
    }

    static void register(final IEventBus modBus) {
        final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, "stint");
        final DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "stint");
        block = blocks.register(NAME, () -> new EditorBlock(BlockBehaviour.Properties.of().strength(-1.0F, 3_600_000.0F).noOcclusion().noCollission().noLootTable()
                // with no collision the game would read it as not solid, and flowing water or lava would wash it and the pattern away
                .forceSolidOn()
                .pushReaction(PushReaction.BLOCK).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
        entityType = types.register(NAME, () -> BlockEntityType.Builder.of(Entity::new, block.get()).build(null));
        blocks.register(modBus);
        types.register(modBus);
    }

    public static BlockState state() {
        return block.get().defaultBlockState();
    }

    /** The editor at a place whose chunk is loaded. */
    public static Optional<Entity> at(final Level level, final BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof Entity e ? Optional.of(e) : Optional.empty();
    }

    /** The block. */
    static final class EditorBlock extends BaseEntityBlock {
        static final MapCodec<EditorBlock> CODEC = simpleCodec(EditorBlock::new);

        EditorBlock(final BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        protected RenderShape getRenderShape(final BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
            return new Entity(pos, state);
        }

        @Override
        protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext ctx) {
            return Shapes.block();
        }

        @Override
        protected boolean propagatesSkylightDown(final BlockState state, final BlockGetter level, final BlockPos pos) {
            return true;
        }

        @Override
        protected float getShadeBrightness(final BlockState state, final BlockGetter level, final BlockPos pos) {
            return 1.0F;
        }

        /** No hand takes it away, a creative one neither: it may hold unsaved work ({@code /stint pattern remove}). */
        @Override
        public boolean onDestroyedByPlayer(final BlockState state, final Level level, final BlockPos pos, final Player player, final boolean willHarvest, final FluidState fluid) {
            return false;
        }

        @Override
        protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
            if (!PatternServer.may(player)) return InteractionResult.PASS;
            final Consumer<BlockPos> open = clientOpen;
            if (level.isClientSide() && open != null) open.accept(pos);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
    }

    /** The block entity: the pattern, its history, its name, and the last message taken. */
    public static final class Entity extends BlockEntity {
        private EditHistory history = new EditHistory(Size.LOG.mask(IntList.of()), EditHistory.Label.NONE);
        private boolean unsaved;
        /** Whose message the server took last, and its number: the client that sent a later one waits for that one's answer. */
        private Optional<UUID> by = Optional.empty();
        private int seq;
        /** Client only: how many strokes the server can undo and redo. */
        private int undos;
        private int redos;

        Entity(final BlockPos pos, final BlockState state) {
            super(entityType.get(), pos, state);
        }

        public CellMask cells() {
            return history.cells();
        }

        /** The pattern it was saved as or loaded from. */
        public Optional<ResourceLocation> name() {
            return history.label().name();
        }

        public boolean unsaved() {
            return unsaved;
        }

        public Map<String, JsonElement> others() {
            return history.label().others();
        }

        public Optional<UUID> by() {
            return by;
        }

        public int seq() {
            return seq;
        }

        public int undos() {
            return level != null && level.isClientSide() ? undos : history.undos();
        }

        public int redos() {
            return level != null && level.isClientSide() ? redos : history.redos();
        }

        /** Server: a message was taken (or refused): its sender hears the state as it stands after it. */
        void took(final UUID player, final int number) {
            by = Optional.of(player);
            seq = number;
        }

        /** Server: one edit, saved and sent. */
        boolean edit(final long stroke, final IntList off, final IntList on) {
            final boolean changed = history.edit(stroke, off, on);
            if (changed) unsaved = true;
            send();
            return changed;
        }

        /** Server: undo, or redo, saved and sent. */
        boolean step(final boolean redo) {
            final boolean changed = redo ? history.redo() : history.undo();
            if (changed) unsaved = true;
            send();
            return changed;
        }

        /** Server: a new editor's first cells, with nothing to undo. */
        void begin(final CellMask cells) {
            history = new EditHistory(cells, EditHistory.Label.NONE);
            unsaved = false;
            send();
        }

        /** Server: a saved pattern opened in place of what it held: one stroke, so an undo takes it back, name and all. */
        void open(final ResourceLocation id, final PatternFile pattern) {
            history.open(pattern.cells(), new EditHistory.Label(Optional.of(id), pattern.others()));
            unsaved = false;
            send();
        }

        /** Server: it holds this pattern now, as saved. */
        void named(final ResourceLocation id, final Map<String, JsonElement> keys) {
            history.relabel(new EditHistory.Label(Optional.of(id), keys));
            unsaved = false;
            send();
        }

        void send() {
            setChanged();
            if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            CellMask.CODEC.encodeStart(NbtOps.INSTANCE, cells()).ifSuccess(t -> tag.put("cells", t));
            name().ifPresent(n -> tag.putString("name", n.toString()));
            tag.putBoolean("unsaved", unsaved);
            if (!others().isEmpty()) {
                final JsonObject o = new JsonObject();
                others().forEach(o::add);
                tag.putString("others", o.toString());
            }
        }

        @Override
        protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            final Tag t = tag.get("cells");
            final EditHistory.Label label = new EditHistory.Label(Optional.ofNullable(tag.contains("name") ? ResourceLocation.tryParse(tag.getString("name")) : null),
                    tag.contains("others") ? keys(tag.getString("others")) : Map.of());
            if (t != null) {
                CellMask.CODEC.parse(NbtOps.INSTANCE, t).resultOrPartial(e -> LOG.warn("Stint: a pattern editor's cells at {} did not read: {}", worldPosition, e))
                        .filter(m -> Size.of(m).equals(Size.LOG) && m.resolution() == Size.RESOLUTION)
                        .ifPresent(m -> history = new EditHistory(m, label));
            }
            unsaved = tag.getBoolean("unsaved");
            by = tag.hasUUID("by") ? Optional.of(tag.getUUID("by")) : Optional.empty();
            seq = tag.getInt("seq");
            undos = tag.getInt("undos");
            redos = tag.getInt("redos");
        }

        private static Map<String, JsonElement> keys(final String json) {
            try {
                return JsonParser.parseString(json).getAsJsonObject().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            } catch (final RuntimeException ex) {
                LOG.warn("Stint: a pattern editor's other keys did not read: {}", ex.toString());
                return Map.of();
            }
        }

        @Override
        public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
            final CompoundTag tag = saveWithoutMetadata(registries);
            by.ifPresent(u -> tag.putUUID("by", u));
            tag.putInt("seq", seq);
            tag.putInt("undos", history.undos());
            tag.putInt("redos", history.redos());
            return tag;
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public void onDataPacket(final Connection net, final ClientboundBlockEntityDataPacket pkt, final HolderLookup.Provider registries) {
            super.onDataPacket(net, pkt, registries);
            tell(true);
        }

        @Override
        public void handleUpdateTag(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.handleUpdateTag(tag, registries);
            tell(true);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            tell(true);
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            tell(false);
        }

        @Override
        public void onChunkUnloaded() {
            super.onChunkUnloaded();
            tell(false);
        }

        private void tell(final boolean here) {
            final BiConsumer<Entity, Boolean> s = clientState;
            if (level != null && level.isClientSide() && s != null) s.accept(this, here);
        }
    }
}
