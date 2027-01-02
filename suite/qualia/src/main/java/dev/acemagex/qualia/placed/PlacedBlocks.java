package dev.acemagex.qualia.placed;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import dev.acemagex.qualia.value.QualiaValues;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DataMapHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import org.slf4j.Logger;

/**
 * Blocks that keep the values of the item they were placed from, and give them back when they are broken (0.12.0). On the
 * server alone: a client is told nothing.
 *
 * <p>The values lie in the chunk ({@link Kept}). Nothing tells a mod that a block is gone, so an entry names its block,
 * and one that no longer fits what stands there counts for nothing. Nothing here runs by the tick.
 *
 * <p>Where it can't be told whether a value would be lost or come twice, it is lost: one good block must never make two.
 */
public final class PlacedBlocks {

    private static final Logger LOG = LogUtils.getLogger();
    /** The saved form: {@link Kept#codec}. */
    public static final Codec<Kept<Block>> CODEC = Kept.codec(BuiltInRegistries.BLOCK::getOptional, BuiltInRegistries.BLOCK::getKey);

    /** Blocks that give their values to everything they drop, and not to themselves alone. Empty as it ships. */
    public static final TagKey<Block> GRADES_ALL_DROPS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("qualia", "grades_all_drops"));

    /** How far from its piston a block can come to stand: 12 pushed ones, and the piston's own head. */
    private static final int PISTON_REACH = 14;
    /** A piston moves 12 blocks, each with 6 neighbours; more is left for a mod that lets it move more. */
    private static final int MOST_LOOKED_AT = 1024;

    /** The game's copper weathers in 4 stages; a pack's own list could go round in a ring. */
    private static final int MOST_STAGES = 8;

    private record Move(BlockPos from, BlockPos to, Kept.Entry<Block> entry) { }

    private final Supplier<AttachmentType<Kept<Block>>> type;
    private final Supplier<DataComponentType<QualiaValues>> values;
    /** The moving blocks whose values have gone along in this tick: a piston beside theirs must not take them for its own. */
    private final Set<PistonMovingBlockEntity> handled = new HashSet<>();
    /** The last item used on a block in this tick. */
    private UseOnContext using;
    /** The placing that came of that use. */
    private BlockEvent.EntityPlaceEvent its;

    public PlacedBlocks(final Supplier<AttachmentType<Kept<Block>>> type, final Supplier<DataComponentType<QualiaValues>> values) {
        this.type = type;
        this.values = values;
    }

    // ---------- reading and writing ----------

    /** What is kept for the block that stands there, or null. */
    public Kept.Entry<Block> at(final ServerLevel level, final BlockPos pos) {
        final LevelChunk chunk = chunk(level, pos);
        final Kept<Block> kept = chunk == null ? null : chunk.getExistingDataOrNull(type.get());
        final Kept.Entry<Block> entry = kept == null ? null : kept.get(place(pos));
        return entry != null && fits(entry, standing(chunk, pos)) ? entry : null;
    }

    /** A chunk's whole list, or null: for the server rows. */
    public Kept<Block> list(final ServerLevel level, final BlockPos pos) {
        final LevelChunk chunk = chunk(level, pos);
        return chunk == null ? null : chunk.getExistingDataOrNull(type.get());
    }

    /** How many places a chunk's list has: for the server rows. */
    public int held(final ServerLevel level, final BlockPos pos) {
        final Kept<Block> kept = list(level, pos);
        return kept == null ? 0 : kept.size();
    }

    /** Keeps one item's values for the block that stands there, or nothing (null). */
    public void keep(final ServerLevel level, final BlockPos pos, final QualiaValues one) {
        final LevelChunk chunk = chunk(level, pos);
        if (chunk != null) write(chunk, pos, one == null ? null : new Kept.Entry<>(chunk.getBlockState(pos).getBlock(), List.of(one)));
    }

    public DataComponentType<QualiaValues> values() {
        return values.get();
    }

    /** The chunk if it is there; never loads one, and null off the server's own thread. */
    private static LevelChunk chunk(final ServerLevel level, final BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static int place(final BlockPos pos) {
        return Kept.at(pos.getX(), pos.getY(), pos.getZ());
    }

    /** The chunk's list goes with its last entry, so that a chunk without one costs nothing again. */
    private void write(final LevelChunk chunk, final BlockPos pos, final Kept.Entry<Block> entry) {
        Kept<Block> kept = chunk.getExistingDataOrNull(type.get());
        if (kept == null) {
            if (entry == null) return;
            kept = new Kept<>();
            chunk.setData(type.get(), kept);
        }
        if (!kept.put(place(pos), entry)) return;
        if (kept.isEmpty()) chunk.removeData(type.get());
        chunk.setUnsaved(true);
    }

    /** The block there; for one that a piston is moving, the block it will be. */
    private static Block standing(final LevelChunk chunk, final BlockPos pos) {
        final BlockState state = chunk.getBlockState(pos);
        return state.is(Blocks.MOVING_PISTON) && chunk.getBlockEntity(pos) instanceof PistonMovingBlockEntity moving
                ? moving.getMovedState().getBlock() : state.getBlock();
    }

    /** Whether an entry is that of this block: the one that was placed, or what an axe, wax or the weather made of it. */
    private static boolean fits(final Kept.Entry<Block> entry, final Block now) {
        return entry.block() == now || first(entry.block()) == first(now);
    }

    /** A block without its wax, its weathering and its bark. */
    private static Block first(final Block block) {
        final Block bare = DataMapHooks.getBlockUnwaxed(block);
        Block b = bare == null ? block : bare;
        int left = MOST_STAGES;
        for (Block p = DataMapHooks.getPreviousOxidizedStage(b); p != null && left-- > 0; p = DataMapHooks.getPreviousOxidizedStage(b)) b = p;
        final BlockState bark = b.defaultBlockState();
        // The game asks a block without an entry in the data map for its axis, and throws if it has none.
        if (!bark.hasProperty(RotatedPillarBlock.AXIS) && b.builtInRegistryHolder().getData(NeoForgeDataMaps.STRIPPABLES) == null) return b;
        final BlockState stripped = AxeItem.getAxeStrippingState(bark);
        return stripped == null ? b : stripped.getBlock();
    }

    // ---------- placing ----------

    /** Which item is used: the event for the placed block names only who placed it, and the other hand may hold that block too. */
    public void onUse(final UseItemOnBlockEvent e) {
        if (!(e.getLevel() instanceof ServerLevel)) return;
        using = e.getUseOnContext();
        its = null;
    }

    /**
     * Before every other mod: the first placing after an item was used is that item's. What is placed in answer to it, as
     * by Create's wand of symmetry, comes out of the bag, and the item in use has nothing to give to it.
     */
    public void onPlacing(final BlockEvent.EntityPlaceEvent e) {
        if (using != null && its == null && using.getPlayer() == e.getEntity() && using.getLevel() == e.getLevel()) its = e;
    }

    /** After every mod that may still refuse the block. */
    public void onPlace(final BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (e instanceof BlockEvent.EntityMultiPlaceEvent many) {
            // A place that was set twice is there twice; its first is how it was before.
            final LongSet seen = new LongOpenHashSet();
            boolean given = false;
            for (final BlockSnapshot s : many.getReplacedBlockSnapshots()) {
                if (!seen.add(s.getPos().asLong())) continue;
                // One item is one block, or the two halves of one. A stretch of Create's tracks is paid out of the whole bag.
                given |= onPlaced(level, s, e == its && (!given || isHalf(level.getBlockState(s.getPos()))));
            }
        } else {
            onPlaced(level, e.getBlockSnapshot(), e == its);
        }
    }

    /** Half of a door, a bed or a tall plant; only one of the two drops the item, and which one is the block's own affair. */
    private static boolean isHalf(final BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || state.hasProperty(BlockStateProperties.BED_PART);
    }

    /** Says whether the block got the item's values. */
    private boolean onPlaced(final ServerLevel level, final BlockSnapshot before, final boolean ofItem) {
        final BlockPos pos = before.getPos();
        final LevelChunk chunk = chunk(level, pos);
        if (chunk == null) return false;
        final Block now = chunk.getBlockState(pos).getBlock();
        final Kept<Block> kept = chunk.getExistingDataOrNull(type.get());
        // NeoForge makes the stack whole again for the event, so the last block of a stack still has its item.
        final QualiaValues given = ofItem && places(using.getItemInHand(), now) ? using.getItemInHand().get(values.get()) : null;
        if (kept == null && given == null) return false;
        Kept.Entry<Block> entry = kept == null ? null : kept.get(place(pos));
        // Still the same thing: a slab on a slab, or a log that lost its bark. Otherwise what was kept there is over.
        if (entry != null && !(fits(entry, before.getState().getBlock()) && fits(entry, now))) entry = null;
        if (given != null) entry = entry == null ? new Kept.Entry<>(now, List.of(given)) : entry.and(given);
        write(chunk, pos, entry);
        return given != null;
    }

    private static boolean places(final ItemStack stack, final Block block) {
        return stack.getItem() instanceof BlockItem item && (item.getBlock() == block || block.asItem() == item);
    }

    // ---------- breaking ----------

    /**
     * Gives the values back to what a block drops. Every way to break one rolls its loot: by hand, an explosion, water,
     * Create's drills.
     *
     * <p>Once, and then they are gone from the block, whether it goes or not: a crop that is harvested by a click rolls its
     * loot and stands there still, and would give a good seed each time.
     */
    ObjectArrayList<ItemStack> onLoot(final ObjectArrayList<ItemStack> loot, final LootContext context) {
        final BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        final Vec3 origin = state == null ? null : context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) return loot;
        final BlockPos pos = BlockPos.containing(origin);
        final LevelChunk chunk = chunk(context.getLevel(), pos);
        final Kept<Block> kept = chunk == null ? null : chunk.getExistingDataOrNull(type.get());
        final Kept.Entry<Block> entry = kept == null ? null : kept.get(place(pos));
        if (entry == null) return loot;
        final boolean own = fits(entry, state.getBlock());
        // A machine may roll another block's loot where it stands itself: then its own values stay.
        if (own || !fits(entry, standing(chunk, pos))) write(chunk, pos, null);
        if (!own) return loot;
        grade(loot, state, entry.each());
        return loot;
    }

    /** What a broken block's drops get of the items it was. */
    private void grade(final List<ItemStack> loot, final BlockState state, final List<QualiaValues> each) {
        giveBack(loot, state.getBlock().asItem(), each);
        if (!state.is(GRADES_ALL_DROPS)) return;
        for (final ItemStack drop : loot) {
            if (!drop.isEmpty() && !drop.has(values.get())) drop.set(values.get(), each.getFirst());
        }
    }

    /** For a block that is in the world no more, and was this item. */
    public void grade(final BlockState broken, final ItemStack was, final List<ItemStack> drops) {
        final QualiaValues one = places(was, broken.getBlock()) ? was.get(values.get()) : null;
        if (one != null) grade(drops, broken, List.of(one));
    }

    /** One item for each that was put in; what the block drops beyond that stays plain. */
    private void giveBack(final List<ItemStack> loot, final Item item, final List<QualiaValues> each) {
        int next = 0;
        // What is split off goes to the end of the list, and its turn comes there.
        for (int i = 0; i < loot.size() && next < each.size(); i++) {
            final ItemStack drop = loot.get(i);
            if (drop.isEmpty() || !drop.is(item) || drop.has(values.get())) continue;
            final QualiaValues own = each.get(next);
            int alike = 1;
            while (alike < drop.getCount() && next + alike < each.size() && each.get(next + alike).equals(own)) alike++;
            if (alike < drop.getCount()) loot.add(drop.split(drop.getCount() - alike));
            drop.set(values.get(), own);
            next += alike;
        }
    }

    /** At a tick's end, and when the server stops: lets go of what was true for that tick alone. */
    public void afterTick() {
        using = null;
        its = null;
        if (!handled.isEmpty()) handled.clear();
    }

    // ---------- pistons ----------

    /**
     * A piston has moved its blocks: their values go along. What it moved is read off the moving blocks themselves, since
     * the event of a piston drawing back comes too early to ask what it will move.
     */
    public void onPiston(final PistonEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !anyNear(level, e.getPos())) return;
        final boolean out = e.getPistonMoveType().isExtend;
        final Direction to = out ? e.getDirection() : e.getDirection().getOpposite();
        final List<Move> moves = new ArrayList<>();
        final LongSet seen = new LongOpenHashSet();
        final Deque<BlockPos> next = new ArrayDeque<>();
        next.add(e.getPos().relative(e.getDirection(), out ? 2 : 1));
        while (!next.isEmpty() && seen.size() < MOST_LOOKED_AT) {
            final BlockPos pos = next.poll();
            if (!seen.add(pos.asLong())) continue;
            final LevelChunk chunk = chunk(level, pos);
            if (chunk == null || !chunk.getBlockState(pos).is(Blocks.MOVING_PISTON)) continue;
            // One that has never ticked was set moving in this tick; the pistons' own heads are none of ours.
            if (!(chunk.getBlockEntity(pos) instanceof PistonMovingBlockEntity moving) || moving.isSourcePiston()
                    || moving.getLastTicked() != 0 || moving.getMovementDirection() != to || !handled.add(moving)) continue;
            final BlockPos from = pos.relative(to.getOpposite());
            moves.add(new Move(from, pos, left(level, from, moving.getMovedState().getBlock())));
            for (final Direction d : Direction.values()) next.add(pos.relative(d));
        }
        for (final Move m : moves) {
            move(level, m.from(), null);
            move(level, m.to(), null);
        }
        for (final Move m : moves) {
            if (m.entry() != null) move(level, m.to(), m.entry());
        }
    }

    /** The entry a moved block left behind. */
    private Kept.Entry<Block> left(final ServerLevel level, final BlockPos from, final Block moved) {
        final LevelChunk chunk = chunk(level, from);
        final Kept<Block> kept = chunk == null ? null : chunk.getExistingDataOrNull(type.get());
        final Kept.Entry<Block> entry = kept == null ? null : kept.get(place(from));
        return entry != null && fits(entry, moved) ? entry : null;
    }

    private void move(final ServerLevel level, final BlockPos pos, final Kept.Entry<Block> entry) {
        final LevelChunk chunk = chunk(level, pos);
        if (chunk != null) write(chunk, pos, entry);
    }

    private boolean anyNear(final ServerLevel level, final BlockPos pos) {
        for (int x = pos.getX() - PISTON_REACH >> 4; x <= pos.getX() + PISTON_REACH >> 4; x++) {
            for (int z = pos.getZ() - PISTON_REACH >> 4; z <= pos.getZ() + PISTON_REACH >> 4; z++) {
                final LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null && chunk.getExistingDataOrNull(type.get()) != null) return true;
            }
        }
        return false;
    }

    // ---------- carried by a mod ----------

    /** What is carried has no place of its own: its list has this one, and no other. */
    private static final int CARRIED = 0;

    /** Takes up what is kept for the block that stands there and forgets it there; null for nothing. */
    private Kept.Entry<Block> take(final ServerLevel level, final BlockPos pos) {
        final LevelChunk chunk = chunk(level, pos);
        final Kept<Block> kept = chunk == null ? null : chunk.getExistingDataOrNull(type.get());
        final Kept.Entry<Block> entry = kept == null ? null : kept.get(place(pos));
        if (entry == null) return null;
        final boolean own = fits(entry, standing(chunk, pos));
        write(chunk, pos, null);
        return own ? entry : null;
    }

    /** The same in a form that can be saved. */
    public CompoundTag lift(final ServerLevel level, final BlockPos pos) {
        final Kept.Entry<Block> entry = take(level, pos);
        if (entry == null) return null;
        final Kept<Block> one = new Kept<>();
        one.put(CARRIED, entry);
        return (CompoundTag) CODEC.encodeStart(NbtOps.INSTANCE, one).getOrThrow();
    }

    /** The same onto the item that was placed; of several in one block, such as a double slab, the first. */
    public void liftOnto(final ServerLevel level, final BlockPos pos, final ItemStack onto) {
        final Kept.Entry<Block> entry = take(level, pos);
        if (entry != null) onto.set(values.get(), entry.each().getFirst());
    }

    /** As if this item had been placed there; what was kept there before is over. */
    public void layFrom(final ServerLevel level, final BlockPos pos, final ItemStack from) {
        keep(level, pos, places(from, level.getBlockState(pos).getBlock()) ? from.get(values.get()) : null);
    }

    /** Keeps it for the block that stands there now, if it is that block's; what was kept there before is over. */
    public void lay(final ServerLevel level, final BlockPos pos, final CompoundTag lifted) {
        final LevelChunk chunk = chunk(level, pos);
        if (chunk == null) return;
        final Kept.Entry<Block> entry = lifted == null ? null : carried(lifted);
        write(chunk, pos, entry != null && fits(entry, standing(chunk, pos)) ? entry : null);
    }

    private static Kept.Entry<Block> carried(final CompoundTag lifted) {
        return CODEC.parse(NbtOps.INSTANCE, lifted).resultOrPartial(why -> LOG.warn("Qualia: a carried block's values can't be read and are lost: {}", why))
                .map(one -> one.get(CARRIED)).orElse(null);
    }

    // ---------- loading ----------

    /** A loaded chunk lets go of the entries whose blocks went without a word: burnt, or replaced by a command or a mod. */
    public void onChunkLoad(final ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel) || !(e.getChunk() instanceof LevelChunk chunk)) return;
        final Kept<Block> kept = chunk.getExistingDataOrNull(type.get());
        if (kept == null) return;
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final boolean any = kept.removeIf((at, entry) -> !fits(entry,
                standing(chunk, pos.set(chunk.getPos().getBlockX(Kept.x(at)), Kept.y(at), chunk.getPos().getBlockZ(Kept.z(at))))));
        if (kept.isEmpty()) chunk.removeData(type.get());
        if (any) chunk.setUnsaved(true);
    }
}
