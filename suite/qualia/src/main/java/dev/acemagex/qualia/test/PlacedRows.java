package dev.acemagex.qualia.test;

import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.QualiaApi;
import dev.acemagex.qualia.placed.Kept;
import dev.acemagex.qualia.placed.PlacedLoot;
import dev.acemagex.qualia.value.QualiaValues;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import org.slf4j.Logger;

/**
 * The rows of the placed blocks (0.12.0), for {@link QualiaRows}: a stand-in player places a block with a purity and
 * breaks it, and the row looks at what falls. Each works on a floor of its own, high over the land. Internal: test only.
 */
final class PlacedRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation PURITY = ResourceLocation.fromNamespaceAndPath("qualia_test", "purity");
    private static final int SOON = 10;
    /** So far off that no start of the world has loaded it. */
    private static final int FAR = 4096;
    private static final int TIMES = 200_000;
    /** The cube of wool that the cost row blows up: so many blocks each way from its middle. */
    private static final int CUBE = 6;

    private final QualiaCore core;
    private ServerLevel level;
    private FakePlayer hand;
    /** The block on the floor that a row works on. */
    private BlockPos at;
    private ChunkPos forced;
    /** The chunk that is to be let go of, and whether it was. */
    private LevelChunk before;
    private boolean left;
    private final Consumer<ChunkEvent.Unload> leaves = e -> {
        if (e.getChunk() == before) left = true;
    };
    /** As Create's wand of symmetry does: where a player places a block, it sets another two blocks on, out of the bag. */
    private final Consumer<BlockEvent.EntityPlaceEvent> mirror = this::mirrored;

    PlacedRows(final QualiaCore core) {
        this.core = core;
    }

    private void begin(final ServerLevel in, final BlockPos where) {
        level = in;
        at = where;
        forced = new ChunkPos(at);
        level.setChunkForced(forced.x, forced.z, true);
        hand = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("qualia-test".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "[qualia-test]"));
        hand.setGameMode(GameType.SURVIVAL);
        clear();
    }

    /** A bare stone floor of 15 blocks, with air over it. */
    private void clear() {
        for (final BlockPos p : BlockPos.betweenClosed(at.offset(-7, -1, -7), at.offset(7, 4, 7))) {
            level.setBlock(p, p.getY() < at.getY() ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    void end() {
        NeoForge.EVENT_BUS.unregister(leaves);
        NeoForge.EVENT_BUS.unregister(mirror);
        before = null;
        if (level == null) return;
        if (forced != null) {
            clear();
            level.setChunkForced(forced.x, forced.z, false);
        }
        if (hand != null) hand.getInventory().clearContent();
        level = null;
        hand = null;
        forced = null;
    }

    // ---------- the rows ----------

    void broken(final ServerLevel in, final BlockPos where, final BiConsumer<Integer, Supplier<String>> steps) {
        begin(in, where);
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 3, 90), at.below());
            if (hand.getMainHandItem().getCount() != 2) return "three wool are " + hand.getMainHandItem().getCount() + " after one was placed";
            return falls("wool broken by hand", () -> hand.gameMode.destroyBlock(at), "1 white_wool 90");
        });
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            level.removeBlock(at, false);
            place(new ItemStack(Items.WHITE_WOOL), at.below());
            return falls("plain wool where a pure one burnt", () -> hand.gameMode.destroyBlock(at), "1 white_wool -");
        });
        // A block that no player places there stays plain.
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            hand.gameMode.destroyBlock(at);
            level.setBlockAndUpdate(at, Blocks.WHITE_WOOL.defaultBlockState());
            return falls("plain wool set where a pure one was broken", () -> hand.gameMode.destroyBlock(at), "1 white_wool -");
        });
        // A harvest by a click rolls a crop's loot and leaves it standing: one good seed must not become two.
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            final String first = written(Block.getDrops(level.getBlockState(at), level, at, null));
            if (!first.equals("1 white_wool 90")) return "asked for what it drops, pure wool says " + first;
            return falls("wool whose loot was rolled before", () -> hand.gameMode.destroyBlock(at), "1 white_wool -");
        });
        steps.accept(1, () -> {
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, mirror);
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            NeoForge.EVENT_BUS.unregister(mirror);
            if (!level.getBlockState(at.east(2)).is(Blocks.WHITE_WOOL)) return "no second wool was set in answer to the first";
            final String both = purity(at) + " and " + purity(at.east(2));
            level.removeBlock(at, false);
            level.removeBlock(at.east(2), false);
            return both.equals("90 and -") ? null : "the placed wool and the one set in answer to it have " + both;
        });
        // As a stretch of Create's tracks: one item in the hand, many blocks, and the bag pays for the others.
        steps.accept(1, () -> {
            Qualia.placed().onUse(new UseItemOnBlockEvent(use(pure(Items.WHITE_WOOL, 1, 90), at.below()), UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK));
            final List<BlockPos> stretch = List.of(at, at.east(), at.east(2));
            final List<BlockSnapshot> was = stretch.stream().map(p -> BlockSnapshot.create(level.dimension(), level, p)).toList();
            stretch.forEach(p -> level.setBlockAndUpdate(p, Blocks.WHITE_WOOL.defaultBlockState()));
            EventHooks.onMultiBlockPlace(hand, was, Direction.UP);
            final List<String> each = stretch.stream().map(this::purity).toList();
            stretch.forEach(p -> hand.gameMode.destroyBlock(p));
            fallen();
            return each.equals(List.of("90", "-", "-")) ? null : "three blocks set with one pure item have " + each;
        });
        // Whichever half is broken, the other one may be the one that drops the item.
        steps.accept(1, () -> {
            place(pure(Items.RED_BED, 1, 90), at.below());
            return falls("a pure bed, broken at its foot", () -> hand.gameMode.destroyBlock(at), "1 red_bed 90");
        });
        steps.accept(1, () -> {
            place(pure(Items.OAK_DOOR, 1, 90), at.below());
            return falls("a pure door, broken at its top", () -> hand.gameMode.destroyBlock(at.above()), "1 oak_door 90");
        });
        steps.accept(1, () -> {
            place(pure(Items.BOOKSHELF, 1, 90), at.below());
            return falls("a pure bookshelf, which is on no list", () -> hand.gameMode.destroyBlock(at), "3 book -");
        });
        steps.accept(1, () -> {
            place(pure(Items.CLAY, 1, 90), at.below());
            return falls("pure clay, which the test pack lists", () -> hand.gameMode.destroyBlock(at), "4 clay_ball 90");
        });
        steps.accept(1, () -> {
            place(pure(Items.OAK_LOG, 1, 90), at.below());
            return falls("a pure log", () -> hand.gameMode.destroyBlock(at), "1 oak_log 90");
        });
        steps.accept(1, () -> {
            place(pure(Items.OAK_SLAB, 1, 90), at.below());
            place(pure(Items.OAK_SLAB, 1, 40), at);
            if (!level.getBlockState(at.above()).isAir()) return "the second slab lies on the first, not in its block";
            return falls("two slabs in one block", () -> hand.gameMode.destroyBlock(at), "1 oak_slab 40, 1 oak_slab 90");
        });
        steps.accept(1, () -> {
            place(new ItemStack(Items.OAK_SLAB), at.below());
            place(pure(Items.OAK_SLAB, 1, 40), at);
            return falls("a pure slab on a plain one", () -> hand.gameMode.destroyBlock(at), "1 oak_slab -, 1 oak_slab 40");
        });
        steps.accept(1, () -> {
            place(pure(Items.OAK_LOG, 1, 90), at.below());
            place(new ItemStack(Items.IRON_AXE), at);
            return falls("a log stripped with an axe", () -> hand.gameMode.destroyBlock(at), "1 stripped_oak_log 90");
        });
        steps.accept(1, () -> {
            // The other hand holds what the axe makes: it was not placed, and lends nothing.
            level.setBlockAndUpdate(at, Blocks.OAK_LOG.defaultBlockState());
            hand.setItemInHand(InteractionHand.OFF_HAND, pure(Items.STRIPPED_OAK_LOG, 1, 90));
            place(new ItemStack(Items.IRON_AXE), at);
            hand.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            return falls("a plain log stripped beside a pure one in the other hand", () -> hand.gameMode.destroyBlock(at), "1 stripped_oak_log -");
        });
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            final Vec3 c = Vec3.atCenterOf(at.above());
            return falls("wool in an explosion", () -> level.explode(null, c.x, c.y, c.z, 1.5f, Level.ExplosionInteraction.TNT), "1 white_wool 90");
        });
        steps.accept(1, () -> {
            clear();
            fallen();
            place(pure(Items.TORCH, 1, 90), at.below());
            level.setBlockAndUpdate(at.east(), Blocks.WATER.defaultBlockState());
            return null;
        });
        final List<String> washed = new ArrayList<>();
        steps.accept(40, () -> {
            washed.addAll(fallen());
            return washed.equals(List.of("1 torch 90")) ? null : "a torch washed away by water: " + washed;
        });
        steps.accept(1, () -> Qualia.placed().held(level, at) == 0 ? null : "the chunk still holds " + Qualia.placed().held(level, at));
    }

    /**
     * A sticky piston with slime pushes a block before it and one at its side, and draws both back. Beside it two more, one
     * next to the other, each move a block of their own in the same tick.
     */
    void pushed(final ServerLevel in, final BlockPos where, final BiConsumer<Integer, Supplier<String>> steps) {
        begin(in, where);
        final BlockPos ahead = at.east(2);
        final BlockPos beside = at.east().north();
        final BlockPos second = at.south(2);
        final BlockPos third = at.south(3);
        steps.accept(1, () -> {
            level.setBlockAndUpdate(at, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(at.east(), Blocks.SLIME_BLOCK.defaultBlockState());
            place(pure(Items.WHITE_WOOL, 1, 90), ahead.below());
            place(pure(Items.WHITE_WOOL, 1, 40), beside.below());
            if (!purity(ahead).equals("90") || !purity(beside).equals("40")) return "before the push: " + purity(ahead) + " ahead, " + purity(beside) + " beside";
            for (final BlockPos p : List.of(second, third)) {
                level.setBlockAndUpdate(p, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
                place(pure(Items.WHITE_WOOL, 1, p == second ? 90 : 40), p.east().below());
            }
            for (final BlockPos p : List.of(at, second, third)) level.setBlockAndUpdate(p.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            return null;
        });
        steps.accept(SOON, () -> moved(ahead.east(), ahead, beside.east(), beside));
        steps.accept(1, () -> moved(second.east(2), second.east(), third.east(2), third.east()));
        steps.accept(1, () -> {
            for (final BlockPos p : List.of(at, second, third)) level.setBlockAndUpdate(p.west(), Blocks.AIR.defaultBlockState());
            return null;
        });
        steps.accept(SOON, () -> moved(ahead, ahead.east(), beside, beside.east()));
        steps.accept(1, () -> moved(second.east(), second.east(2), third.east(), third.east(2)));
        steps.accept(1, () -> falls("the wool that was moved twice", () -> List.of(ahead, beside, second.east(), third.east()).forEach(p -> hand.gameMode.destroyBlock(p)),
                "1 white_wool 40, 1 white_wool 40, 1 white_wool 90, 1 white_wool 90"));
        steps.accept(1, () -> Qualia.placed().held(level, at) == 0 ? null : "the chunk still holds " + Qualia.placed().held(level, at));
    }

    private String moved(final BlockPos ahead, final BlockPos aheadBefore, final BlockPos beside, final BlockPos besideBefore) {
        final String is = purity(ahead) + " ahead, " + purity(beside) + " beside, left behind " + purity(aheadBefore) + " and " + purity(besideBefore);
        if (!is.equals("90 ahead, 40 beside, left behind - and -")) return is;
        return level.getBlockState(ahead).is(Blocks.WHITE_WOOL) && level.getBlockState(beside).is(Blocks.WHITE_WOOL) ? null : "the wool is still moving";
    }

    /** As a mod carries blocks that takes them away and sets them down again. */
    void carried(final ServerLevel in, final BlockPos where, final BiConsumer<Integer, Supplier<String>> steps) {
        begin(in, where);
        final BlockPos there = at.east(2);
        final CompoundTag[] held = new CompoundTag[1];
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            held[0] = QualiaApi.liftPlaced(level, at);
            if (held[0] == null) return "nothing was taken up from pure wool";
            if (!purity(at).equals("-")) return "what was taken up is still there: " + purity(at);
            return QualiaApi.liftPlaced(level, at) == null ? null : "it could be taken up twice";
        });
        steps.accept(1, () -> {
            level.removeBlock(at, false);
            level.setBlockAndUpdate(there, Blocks.STONE.defaultBlockState());
            QualiaApi.layPlaced(level, there, held[0]);
            return Qualia.placed().held(level, there) == 0 ? null : "wool's values were kept for stone";
        });
        steps.accept(1, () -> {
            level.setBlockAndUpdate(there, Blocks.WHITE_WOOL.defaultBlockState());
            final CompoundTag newer = held[0].copy();
            newer.putInt("format", Kept.FORMAT + 1);
            QualiaApi.layPlaced(level, there, newer);
            return Qualia.placed().held(level, there) == 0 ? null : "what a newer Qualia saved was read";
        });
        steps.accept(1, () -> {
            QualiaApi.layPlaced(level, there, held[0]);
            return falls("wool that was carried", () -> hand.gameMode.destroyBlock(there), "1 white_wool 90");
        });
        // The block went without a word, and a plain one is set down where it was.
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            if (QualiaApi.liftPlaced(level, at) != null) return "stone gave what wool had left there";
            place(pure(Items.WHITE_WOOL, 1, 40), there.below());
            level.setBlockAndUpdate(there, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(there, Blocks.WHITE_WOOL.defaultBlockState());
            QualiaApi.layPlaced(level, there, null);
            return falls("plain wool set down where pure wool had been", () -> hand.gameMode.destroyBlock(there), "1 white_wool -");
        });
        steps.accept(1, () -> Qualia.placed().held(level, at) == 0 ? null : "the chunk still holds " + Qualia.placed().held(level, at));
    }

    /** As a mod does that takes a block apart, keeps it as its item, and makes the block of it again. */
    void kept(final ServerLevel in, final BlockPos where, final BiConsumer<Integer, Supplier<String>> steps) {
        begin(in, where);
        final ItemStack up = new ItemStack(Items.WHITE_WOOL);
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            QualiaApi.liftPlacedOnto(level, at, up);
            final ItemStack again = new ItemStack(Items.WHITE_WOOL);
            QualiaApi.liftPlacedOnto(level, at, again);
            final String both = written(List.of(up)) + " and then " + written(List.of(again));
            return both.equals("1 white_wool 90 and then 1 white_wool -") ? null : "taken up twice, pure wool gives " + both;
        });
        steps.accept(1, () -> {
            level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            QualiaApi.layPlacedFrom(level, at, up);
            return Qualia.placed().held(level, at) == 0 ? null : "pure wool's values were kept for stone";
        });
        steps.accept(1, () -> {
            level.setBlockAndUpdate(at, Blocks.WHITE_WOOL.defaultBlockState());
            QualiaApi.layPlacedFrom(level, at, up);
            return falls("wool made of pure wool", () -> hand.gameMode.destroyBlock(at), "1 white_wool 90");
        });
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            QualiaApi.layPlacedFrom(level, at, new ItemStack(Items.WHITE_WOOL));
            return falls("pure wool that became plain", () -> hand.gameMode.destroyBlock(at), "1 white_wool -");
        });
        // it was one wool, so of two that drop one is as pure, and string gets nothing of it
        steps.accept(1, () -> {
            final List<ItemStack> drops = new ArrayList<>(List.of(new ItemStack(Items.WHITE_WOOL, 2), new ItemStack(Items.STRING)));
            QualiaApi.gradeDrops(Blocks.WHITE_WOOL.defaultBlockState(), up, drops);
            final String are = written(drops);
            return are.equals("1 string -, 1 white_wool -, 1 white_wool 90") ? null : "pure wool that was broken gives " + are;
        });
        steps.accept(1, () -> Qualia.placed().held(level, at) == 0 ? null : "the chunk still holds " + Qualia.placed().held(level, at));
    }

    /** Through the save on the disk: the chunk is let go of, and comes back. */
    void saved(final ServerLevel in, final BlockPos where, final BiConsumer<Integer, Supplier<String>> steps) {
        begin(in, where.offset(FAR, 0, FAR));
        final ChunkPos far = forced;
        final BlockPos gone = at.east(2);
        steps.accept(1, () -> {
            place(pure(Items.WHITE_WOOL, 1, 90), at.below());
            place(pure(Items.WHITE_WOOL, 1, 40), gone.below());
            level.setBlockAndUpdate(gone, Blocks.STONE.defaultBlockState());
            before = level.getChunkAt(at);
            left = false;
            NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, leaves);
            return Qualia.placed().held(level, at) == 2 ? null : "the chunk holds " + Qualia.placed().held(level, at) + ", not 2";
        });
        // Land that is still being made keeps a server from stopping: let its neighbours finish first.
        steps.accept(60, waited(50));
        steps.accept(1, () -> {
            level.setChunkForced(far.x, far.z, false);
            forced = null;
            return null;
        });
        // Out of sight is not out of memory: asked for again too soon, the same chunk comes back, and no save was read.
        steps.accept(1200, () -> left ? null : "the chunk is still loaded");
        steps.accept(1, () -> {
            level.setChunkForced(far.x, far.z, true);
            forced = far;
            if (level.getChunk(far.x, far.z) == before) return "the chunk was never let go of";
            return Qualia.placed().held(level, at) == 1 ? null : "the loaded chunk holds " + Qualia.placed().held(level, at) + ", not the 1 whose block is there";
        });
        // What lies about is not to be found in a chunk that was loaded only now.
        steps.accept(30, waited(20));
        steps.accept(1, () -> {
            return falls("wool from a saved chunk", () -> hand.gameMode.destroyBlock(at), "1 white_wool 90");
        });
        steps.accept(70, waited(60));
    }

    /** What it costs, in the log; the row itself asks only that a chunk without such a block holds nothing. */
    void cost(final ServerLevel in, final BlockPos where, final BiConsumer<Integer, Supplier<String>> steps) {
        begin(in, where);
        final BlockPos middle = at.above(20);
        steps.accept(1, () -> {
            if (Qualia.placed().list(level, at) != null) return "the chunk holds " + Qualia.placed().held(level, at) + " from a row before";
            level.setBlockAndUpdate(at, Blocks.WHITE_WOOL.defaultBlockState());
            final LootContext plain = loot(at);
            final ItemStack wool = new ItemStack(Items.WHITE_WOOL);
            final UseItemOnBlockEvent use = new UseItemOnBlockEvent(use(wool, at.below()), UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK);
            final BlockEvent.EntityPlaceEvent placing = new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(level.dimension(), level, at), Blocks.STONE.defaultBlockState(), hand);
            final ChunkEvent.Load load = new ChunkEvent.Load(level.getChunkAt(at), false);
            final PistonEvent.Post piston = new PistonEvent.Post(level, at, Direction.EAST, PistonEvent.PistonMoveType.EXTEND);
            final double none = nanos(() -> PlacedLoot.INSTANCE.apply(new ObjectArrayList<>(), plain));
            final double placed = nanos(() -> {
                Qualia.placed().onUse(use);
                Qualia.placed().onPlacing(placing);
                Qualia.placed().onPlace(placing);
            });
            final double loaded = nanos(() -> Qualia.placed().onChunkLoad(load));
            final double pushed = nanos(() -> Qualia.placed().onPiston(piston));
            // Create's drill, saw and harvester ask for the drops so, block by block.
            final double drops = nanos(() -> Block.getDrops(level.getBlockState(at), level, at, null));
            if (Qualia.placed().held(level, at) != 0) return "a chunk without such a block holds a list";
            LOG.info("[qualia-test] placed cost, nothing graded near by, in ns: a drop rolled {} (of {} for the whole roll), a block placed {}, a chunk loaded {}, a piston moved {}",
                    whole(none), whole(drops), whole(placed), whole(loaded), whole(pushed));
            return null;
        });
        steps.accept(1, () -> {
            // A thousand graded blocks of three grades, as a wall of wool is: written as the place event would.
            final ChunkPos here = new ChunkPos(at);
            final BlockPos from = new BlockPos(here.getMinBlockX(), at.getY() + 10, here.getMinBlockZ());
            final BlockPos to = new BlockPos(here.getMaxBlockX(), at.getY() + 13, here.getMaxBlockZ());
            int n = 0;
            for (final BlockPos p : BlockPos.betweenClosed(from, to)) {
                if (n++ == 1000) break;
                level.setBlock(p, Blocks.WHITE_WOOL.defaultBlockState(), Block.UPDATE_CLIENTS);
                Qualia.placed().keep(level, p, core.stacks().get(pure(Items.WHITE_WOOL, 1, 30 * (n % 3 + 1))));
            }
            final LootContext plain = loot(at);
            final double beside = nanos(() -> PlacedLoot.INSTANCE.apply(new ObjectArrayList<>(), plain));
            final ChunkEvent.Load load = new ChunkEvent.Load(level.getChunkAt(at), false);
            final double loaded = nanos(() -> Qualia.placed().onChunkLoad(load), 200);
            final int[] bytes = bytes(Qualia.placed().list(level, at));
            LOG.info("[qualia-test] placed cost, 1000 graded blocks in the chunk: a plain block's drop {} ns, the chunk loaded {} ns; {} bytes in the save, {} once packed",
                    whole(beside), whole(loaded), bytes[0], bytes[1]);
            final int held = Qualia.placed().held(level, at);
            for (final BlockPos p : BlockPos.betweenClosed(from, to)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                Qualia.placed().keep(level, p, null);
            }
            if (held != 1000) return "the chunk held " + held + ", not 1000";
            return Qualia.placed().list(level, at) == null ? null : "the emptied chunk still has its list";
        });
        // By turns, and the first of each only to warm up.
        for (int round = 0; round < 6; round++) {
            final boolean graded = round % 2 == 1;
            final boolean counts = round > 1;
            steps.accept(1, () -> {
                final int blocks = cube(middle, graded);
                final long began = System.nanoTime();
                level.explode(null, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 10, Level.ExplosionInteraction.TNT);
                final double ms = (System.nanoTime() - began) / 1.0E6;
                int stand = 0;
                for (final BlockPos p : cube(middle)) stand += level.getBlockState(p).isAir() ? 0 : 1;
                int items = 0;
                int pure = 0;
                for (final ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(24))) {
                    items += e.getItem().getCount();
                    if (e.getItem().has(Qualia.placed().values())) pure += e.getItem().getCount();
                    e.discard();
                }
                cube(middle, null);
                if (counts) LOG.info("[qualia-test] placed cost, an explosion: {} {} blocks gone in {} ms, {} items, {} of them graded", blocks - stand, graded ? "graded" : "plain", String.format("%.1f", ms), items, pure);
                if (items != blocks - stand || pure != (graded ? items : 0)) return "the explosion took " + (blocks - stand) + " blocks and left " + items + " items, " + pure + " of them graded";
                return null;
            });
        }
    }

    private static Iterable<BlockPos> cube(final BlockPos middle) {
        return BlockPos.betweenClosed(middle.offset(-CUBE, -CUBE, -CUBE), middle.offset(CUBE, CUBE, CUBE));
    }

    /** Sets the cube, all graded or all plain, or takes it away (null); says how many blocks it has. */
    private int cube(final BlockPos middle, final Boolean graded) {
        final BlockState state = (graded == null ? Blocks.AIR : Blocks.WHITE_WOOL).defaultBlockState();
        final QualiaValues values = Boolean.TRUE.equals(graded) ? core.stacks().get(pure(Items.WHITE_WOOL, 1, 90)) : null;
        int n = 0;
        for (final BlockPos p : cube(middle)) {
            level.setBlock(p, state, Block.UPDATE_CLIENTS);
            Qualia.placed().keep(level, p, values);
            n++;
        }
        return n;
    }

    // ---------- helpers ----------

    private ItemStack pure(final Item item, final int count, final int purity) {
        final ItemStack stack = new ItemStack(item, count);
        core.setWritten(stack, Carrier.ITEM, PURITY, new JsonPrimitive(purity)).getOrThrow();
        return stack;
    }

    /** Uses an item on the top of a block, as a click does. */
    private void place(final ItemStack stack, final BlockPos on) {
        stack.useOn(use(stack, on));
    }

    private UseOnContext use(final ItemStack stack, final BlockPos on) {
        hand.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return new UseOnContext(hand, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(on).add(0, 1, 0), Direction.UP, on, false));
    }

    private void mirrored(final BlockEvent.EntityPlaceEvent e) {
        if (!e.getPos().equals(at)) return;
        final BlockPos other = at.east(2);
        final BlockSnapshot was = BlockSnapshot.create(level.dimension(), level, other);
        level.setBlockAndUpdate(other, e.getPlacedBlock());
        EventHooks.onBlockPlace(hand, was, Direction.UP);
    }

    private String falls(final String what, final Runnable breaks, final String wanted) {
        fallen();
        breaks.run();
        final String is = String.join(", ", fallen());
        return is.equals(wanted) ? null : what + " gives " + is + ", not " + wanted;
    }

    /** What lies about, sorted and written as {@code <count> <item> <purity or ->}, and picks it up. */
    private List<String> fallen() {
        final List<String> all = new ArrayList<>();
        for (final ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(8))) {
            all.add(written(e.getItem()));
            e.discard();
        }
        all.sort(null);
        return all;
    }

    private String written(final List<ItemStack> stacks) {
        return String.join(", ", stacks.stream().map(this::written).sorted().toList());
    }

    private String written(final ItemStack s) {
        return s.getCount() + " " + BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() + " " + (s.has(Qualia.placed().values()) ? core.read(s, core.quale(PURITY).orElseThrow()) : "-");
    }

    private String purity(final BlockPos pos) {
        final Kept.Entry<Block> e = Qualia.placed().at(level, pos);
        return e == null ? "-" : String.valueOf(e.each().getFirst().get(PURITY));
    }

    private static Supplier<String> waited(final int ticks) {
        final int[] left = {ticks};
        return () -> left[0]-- <= 0 ? null : "still waiting";
    }

    private LootContext loot(final BlockPos pos) {
        final BlockState state = level.getBlockState(pos);
        return new LootContext.Builder(new LootParams.Builder(level).withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .create(LootContextParamSets.BLOCK)).create(java.util.Optional.empty());
    }

    private static double nanos(final Runnable what) {
        return nanos(what, TIMES);
    }

    private static double nanos(final Runnable what, final int times) {
        for (int i = 0; i < times; i++) what.run();
        final long from = System.nanoTime();
        for (int i = 0; i < times; i++) what.run();
        return (System.nanoTime() - from) / (double) times;
    }

    private static String whole(final double ns) {
        return String.format("%.0f", ns);
    }

    private static int[] bytes(final Kept<Block> kept) {
        final CompoundTag tag = (CompoundTag) dev.acemagex.qualia.placed.PlacedBlocks.CODEC.encodeStart(NbtOps.INSTANCE, kept).getOrThrow();
        final ByteArrayOutputStream plain = new ByteArrayOutputStream();
        final ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DataOutputStream a = new DataOutputStream(plain); DataOutputStream b = new DataOutputStream(new DeflaterOutputStream(packed))) {
            NbtIo.write(tag, a);
            NbtIo.write(tag, b);
        } catch (final IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return new int[] {plain.size(), packed.size()};
    }
}
