package dev.acemagex.lode.gen;

import com.mojang.logging.LogUtils;
import dev.acemagex.lode.api.GeneratorStats;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.data.VeinFile;
import dev.acemagex.lode.data.VeinSpec;
import it.unimi.dsi.fastutil.shorts.ShortList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/**
 * Places veins when a new chunk is first complete (sketch sections 3 to 6). Every call runs on the server's main thread,
 * inside {@code ChunkEvent.Load} (posted by NeoForge's {@code ChunkStatusTasks.full}, or under C2ME by its
 * {@code ServerAccessible.postUpgradeToThis}); it reads and writes only the chunk it is given, before any player has it.
 */
public final class Generator {

    private static final Logger LOG = LogUtils.getLogger();

    /** Blocks a pack wants treated as openings, never cover: {@code #lode:not_cover} (empty in Lode). */
    public static final TagKey<Block> NOT_COVER = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("lode", "not_cover"));

    /**
     * Test only: {@code -Dlode.test.failOnce=<chunk x>,<chunk z>} makes planning that chunk throw once, so the test
     * world can see a chunk marked and finished on its next load (L1). Off unless the property is set.
     */
    private static final String FAIL_ONCE = System.getProperty("lode.test.failOnce", "");
    private final AtomicBoolean failedOnce = new AtomicBoolean();

    /** One ore as this server uses it: the file, its numbers, and each host line's vein block state. */
    record Ore(ResourceLocation id, VeinFile<HolderSet<Biome>, HolderSet<Block>, Block> file, OreParams params, BlockState[] veins) {
    }

    /**
     * The ores and every vein block, compiled once per server from the registry: for each vein block, the largest
     * spacing of any ore that places it (what a vein block already in a chunk keeps).
     */
    record Ores(MinecraftServer server, List<Ore> list, Map<Block, Integer> veinSpacing) {
    }

    private final Supplier<AttachmentType<ChunkVeins>> attachment;
    private volatile Ores ores;
    private volatile boolean warnedOffThread;
    /** The ore being planned, named in the log if planning throws. Main thread only. */
    private ResourceLocation current;

    // The numbers (sketch section 10); touched only on the main thread, except the marks, which a chunk completed off
    // it also counts.
    private long chunks, chunksWithVeins, veins, pendingFinished, gaveUp, writeFailures, totalNanos, maxNanos;
    private final AtomicLong pendingMarked = new AtomicLong();
    private final VeinPlanner.Counters counters = new VeinPlanner.Counters();

    public Generator(final Supplier<AttachmentType<ChunkVeins>> attachment) {
        this.attachment = attachment;
    }

    /** Resets for each server, and once it has stopped: the ores name their server, which they would keep in memory. */
    public void listen(final IEventBus bus) {
        // Before the levels load, so the spawn area's chunks are counted (ServerStartingEvent comes after them).
        bus.addListener(ServerAboutToStartEvent.class, e -> reset());
        bus.addListener(ServerStoppedEvent.class, e -> reset());
    }

    /** Forgets a server's ores and numbers. */
    public void reset() {
        ores = null;
        warnedOffThread = false;
        failedOnce.set(false);
        chunks = chunksWithVeins = veins = pendingFinished = gaveUp = writeFailures = totalNanos = maxNanos = 0;
        pendingMarked.set(0);
        counters.failedSearches = counters.recheckFailures = 0;
    }

    public GeneratorStats stats() {
        return new GeneratorStats(chunks, chunksWithVeins, veins, counters.failedSearches, counters.recheckFailures,
                pendingMarked.get(), pendingFinished, gaveUp, writeFailures, totalNanos, maxNanos);
    }

    private ChunkVeins record(final LevelChunk chunk) {
        final ChunkVeins v = chunk.getExistingDataOrNull(attachment.get());
        return v == null ? ChunkVeins.NONE : v;
    }

    public List<VeinRecord> veinsIn(final LevelChunk chunk) {
        return record(chunk).veins();
    }

    public boolean pending(final LevelChunk chunk) {
        return record(chunk).pending();
    }

    /** NeoForge's chunk load: a new chunk is planned; a chunk read from disk with the mark is tried again. */
    public void onChunkLoad(final ServerLevel level, final LevelChunk chunk, final boolean newChunk) {
        final ChunkVeins before = record(chunk);
        if (!newChunk && !before.pending()) {
            return;
        }
        if (!level.getServer().isSameThread()) {
            // Never write from a worker thread: mark it, and the next load on the main thread finishes it.
            if (!warnedOffThread) {
                warnedOffThread = true;
                LOG.warn("Lode: a chunk was completed off the server's main thread ({}); its veins wait for its next load", chunk.getPos());
            }
            if (!before.pending()) {
                pendingMarked.incrementAndGet();
            }
            chunk.setData(attachment.get(), new ChunkVeins(ChunkVeins.FORMAT, true, before.attempts(), before.veins()));
            return;
        }
        final long t0 = System.nanoTime();
        final List<PlannedVein> plan;
        current = null;
        try {
            plan = plan(level, chunk);
        } catch (final Exception | LinkageError e) {
            // Planning writes nothing, so a throw here leaves the chunk as generation left it: try again on its next load.
            final int attempts = before.attempts() + 1;
            if (attempts >= ChunkVeins.MAX_ATTEMPTS) {
                gaveUp++;
                LOG.error("Lode: planning veins in chunk {} of {} failed (ore {}), try {} of {}; given up, the chunk keeps no Lode veins",
                        chunk.getPos(), level.dimension().location(), current, attempts, ChunkVeins.MAX_ATTEMPTS, e);
                chunk.setData(attachment.get(), new ChunkVeins(ChunkVeins.FORMAT, false, attempts, before.veins()));
            } else {
                if (!before.pending()) {
                    pendingMarked.incrementAndGet();
                }
                LOG.error("Lode: planning veins in chunk {} of {} failed (ore {}); marked to try again when it loads again",
                        chunk.getPos(), level.dimension().location(), current, e);
                chunk.setData(attachment.get(), new ChunkVeins(ChunkVeins.FORMAT, true, attempts, before.veins()));
            }
            return;
        }
        // Writing: each vein's record is kept once its blocks are written, so a throw part way leaves the record
        // matching what is in the chunk but for the vein being written (logged); the chunk is not tried again.
        final List<VeinRecord> placed = new ArrayList<>(before.veins());
        final ChunkPos cp = chunk.getPos();
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int written = 0;
        try {
            for (final PlannedVein p : plan) {
                final BlockState state = p.ore().veins()[p.vein().line()];
                for (int i = 0; i < p.vein().size(); i++) {
                    pos.set(cp.getMinBlockX() + p.vein().x(i), p.vein().y(i), cp.getMinBlockZ() + p.vein().z(i));
                    chunk.setBlockState(pos, state, false);
                }
                final int c = p.vein().centre();
                placed.add(new VeinRecord(p.ore().id(), new BlockPos(cp.getMinBlockX() + p.vein().x(c), p.vein().y(c),
                        cp.getMinBlockZ() + p.vein().z(c)), p.vein().size()));
                written++;
            }
        } catch (final Exception | LinkageError e) {
            writeFailures++;
            LOG.error("Lode: writing veins in chunk {} of {} failed after {} of {} veins; the one being written may be partial",
                    cp, level.dimension().location(), written, plan.size(), e);
        }
        if (!placed.isEmpty() || before.pending() || before.attempts() > 0) {
            chunk.setData(attachment.get(), new ChunkVeins(ChunkVeins.FORMAT, false, before.attempts(), placed));
        }
        if (!newChunk) {
            pendingFinished++;
        }
        final long dt = System.nanoTime() - t0;
        chunks++;
        totalNanos += dt;
        maxNanos = Math.max(maxNanos, dt);
        if (written > 0) {
            chunksWithVeins++;
            veins += written;
        }
    }

    private Ores ores(final ServerLevel level) {
        final MinecraftServer server = level.getServer();
        Ores o = ores;
        if (o != null && o.server() == server) {
            return o;
        }
        final Registry<VeinSpec> registry = server.registryAccess().registryOrThrow(VeinSpec.REGISTRY);
        final List<Ore> list = new ArrayList<>();
        final Map<Block, Integer> spacing = new HashMap<>();
        final List<Map.Entry<ResourceKey<VeinSpec>, VeinSpec>> entries = new ArrayList<>(registry.entrySet());
        entries.sort(Comparator.comparing(e -> e.getKey().location().toString()));
        for (final Map.Entry<ResourceKey<VeinSpec>, VeinSpec> e : entries) {
            final VeinFile<HolderSet<Biome>, HolderSet<Block>, Block> f = e.getValue().file();
            // Each vein block passed VeinSpec's check when the file was read (a full opaque block that is cover-like).
            final BlockState[] states = new BlockState[f.hosts().size()];
            for (int i = 0; i < states.length; i++) {
                states[i] = f.hosts().get(i).vein().defaultBlockState();
                spacing.merge(states[i].getBlock(), f.spacing(), Math::max);
            }
            list.add(new Ore(e.getKey().location(), f, f.params(), states));
        }
        // Every ore's margin comes from the widest spacing of all (OreParams.margin): veins of two ores in
        // neighbouring chunks then keep the larger of their two spacings too.
        final int widest = list.stream().mapToInt(x -> x.params().spacing()).max().orElse(2);
        final List<Ore> widened = list.stream()
                .map(x -> new Ore(x.id(), x.file(), x.params().withWidest(widest), x.veins())).toList();
        LOG.info("Lode: {} ore(s): {}; widest spacing {}", widened.size(), widened.stream().map(Ore::id).toList(), widest);
        o = new Ores(server, widened, Map.copyOf(spacing));
        ores = o;
        return o;
    }

    /** Plans every ore's veins for the chunk in memory, writing nothing. Ores roll in ID order, each its own random. */
    private List<PlannedVein> plan(final ServerLevel level, final LevelChunk chunk) {
        final Ores o = ores(level);
        final ChunkPos cp = chunk.getPos();
        if (!FAIL_ONCE.isEmpty() && FAIL_ONCE.equals(cp.x + "," + cp.z) && failedOnce.compareAndSet(false, true)) {
            throw new IllegalStateException("lode.test.failOnce: a planned failure in chunk " + cp);
        }
        final List<PlannedVein> plan = new ArrayList<>();
        LevelView view = null;
        final String dimension = level.dimension().location().toString();
        for (final Ore ore : o.list()) {
            current = ore.id();
            final RandomSource random = new XoroshiroRandomSource(Seeds.of(level.getSeed(), dimension, cp.x, cp.z, ore.id().toString()));
            if (random.nextInt(ore.params().chance()) != 0) {
                continue;
            }
            if (view == null) {
                // The caches are made only when some ore wins its roll: most chunks need none.
                view = new LevelView(chunk, o.veinSpacing());
            }
            view.ore(ore);
            for (int c = 0; c < ore.params().count(); c++) {
                final VeinPlanner.Vein v = VeinPlanner.plan(view, ore.params(), random, counters);
                if (v == null) {
                    continue;
                }
                view.plan(v, ore.params().spacing());
                plan.add(new PlannedVein(ore, v));
            }
        }
        return plan;
    }

    record PlannedVein(Ore ore, VeinPlanner.Vein vein) {
    }

    /**
     * Whether a block state is cover by the parts of the rule that need no position (sketch section 4): a full block
     * you cannot see through is checked with the position; this is the rest. Not a fluid, not falling ({@link Fallable},
     * suspicious sand and gravel included), not melting ({@link IceBlock}), not infested (silverfish break those), not
     * burnt by lava, not something endermen carry off, blocking motion (so no fluid flows in), not in
     * {@code #lode:not_cover}.
     */
    public static boolean coverLike(final BlockState s) {
        final Block b = s.getBlock();
        return s.getFluidState().isEmpty() && !(b instanceof Fallable) && !(b instanceof IceBlock)
                && !(b instanceof InfestedBlock) && !s.ignitedByLava() && !s.is(BlockTags.ENDERMAN_HOLDABLE)
                && !s.is(NOT_COVER) && s.blocksMotion();
    }

    /** The planner's view of a real chunk: one ore at a time, with the veins planned so far laid over it. */
    static final class LevelView implements ChunkView {
        private final LevelChunk chunk;
        private final Map<Block, Integer> veinBlocks;
        private final int minY, maxY, baseX, baseZ;
        /** Per block: 0 not read yet, 1 cover, 2 not cover. Cover does not depend on the ore. */
        private final byte[] cover;
        /**
         * Per block, what the chunk held before this pass: 0 not read yet, 1 no vein block, else the vein block's
         * spacing plus 1. Read once a block: the spacing search reads each block many times.
         */
        private final byte[] veinHere;
        /** Blocks of veins planned for this chunk earlier in this pass, each with its vein's spacing. */
        private final Map<Integer, Integer> planned = new HashMap<>();
        /**
         * Blocks generation marked for post-processing (fluids to tick, shapes to update when the chunk starts ticking):
         * neither cover nor host, since they may change after Lode.
         */
        private final Set<Integer> postProcessed = new HashSet<>();
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private Ore ore;

        LevelView(final LevelChunk chunk, final Map<Block, Integer> veinBlocks) {
            this.chunk = chunk;
            this.veinBlocks = veinBlocks;
            this.minY = chunk.getMinBuildHeight();
            this.maxY = chunk.getMaxBuildHeight();
            this.baseX = chunk.getPos().getMinBlockX();
            this.baseZ = chunk.getPos().getMinBlockZ();
            this.cover = new byte[16 * 16 * (maxY - minY)];
            this.veinHere = new byte[16 * 16 * (maxY - minY)];
            final ShortList[] lists = chunk.getPostProcessing();
            for (int i = 0; i < lists.length; i++) {
                if (lists[i] == null) {
                    continue;
                }
                final int sectionY = chunk.getSectionYFromSectionIndex(i);
                for (int k = 0; k < lists[i].size(); k++) {
                    final BlockPos p = ProtoChunk.unpackOffsetCoordinates(lists[i].getShort(k), sectionY, chunk.getPos());
                    postProcessed.add(VeinPlanner.pack(p.getX() & 15, p.getY(), p.getZ() & 15, minY));
                }
            }
        }

        void ore(final Ore o) {
            this.ore = o;
        }

        void plan(final VeinPlanner.Vein v, final int spacing) {
            for (final int p : v.members()) {
                planned.put(p, spacing);
            }
        }

        private BlockState state(final int x, final int y, final int z) {
            return chunk.getBlockState(pos.set(baseX + x, y, baseZ + z));
        }

        @Override
        public int minY() {
            return minY;
        }

        @Override
        public int maxY() {
            return maxY;
        }

        @Override
        public int hostLine(final int x, final int y, final int z) {
            if (postProcessed.contains(VeinPlanner.pack(x, y, z, minY))) {
                return -1;
            }
            final BlockState s = state(x, y, z);
            if (s.hasBlockEntity()) {
                return -1;
            }
            final List<VeinFile.HostLine<HolderSet<Block>, Block>> hosts = ore.file().hosts();
            for (int i = 0; i < hosts.size(); i++) {
                if (s.is(hosts.get(i).host())) {
                    return i;
                }
            }
            return -1;
        }

        @Override
        public boolean cover(final int x, final int y, final int z) {
            final int p = VeinPlanner.pack(x, y, z, minY);
            if (planned.containsKey(p) || postProcessed.contains(p)) {
                return false;
            }
            final int i = ((y - minY) * 16 + z) * 16 + x;
            if (cover[i] == 0) {
                cover[i] = isCover(state(x, y, z), x, y, z) ? (byte) 1 : (byte) 2;
            }
            return cover[i] == 1;
        }

        private boolean isCover(final BlockState s, final int x, final int y, final int z) {
            if (veinBlocks.containsKey(s.getBlock()) || !coverLike(s)) {
                return false;
            }
            pos.set(baseX + x, y, baseZ + z);
            return s.isSolidRender(chunk, pos) && !s.isFlammable(chunk, pos, Direction.UP);
        }

        @Override
        public int veinSpacing(final int x, final int y, final int z) {
            final Integer p = planned.get(VeinPlanner.pack(x, y, z, minY));
            if (p != null) {
                return p;
            }
            final int i = ((y - minY) * 16 + z) * 16 + x;
            if (veinHere[i] == 0) {
                final Integer s = veinBlocks.get(state(x, y, z).getBlock());
                veinHere[i] = (byte) (s == null ? 1 : s + 1);
            }
            return veinHere[i] - 1;
        }

        @Override
        public boolean biome(final int x, final int y, final int z) {
            return ore.file().biomes().contains(chunk.getNoiseBiome(QuartPos.fromBlock(baseX + x), QuartPos.fromBlock(y), QuartPos.fromBlock(baseZ + z)));
        }
    }
}
