package net.faetouched.fixes.fix.unium;

import com.dtteam.dynamictrees.api.worldgen.LevelContext;
import com.dtteam.dynamictrees.api.worldgen.PoissonDiscProvider;
import com.dtteam.dynamictrees.systems.poissondisc.LevelPoissonDiscProvider;
import com.dtteam.dynamictrees.systems.poissondisc.PoissonDisc;
import com.dtteam.dynamictrees.systems.poissondisc.PoissonDiscChunkSet;
import com.dtteam.dynamictrees.worldgen.BiomeRadiusCoordinator;
import com.dtteam.dynamictrees.worldgen.feature.DynamicTreeFeature;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Where a preview chunk's Poisson discs (Dynamic Trees' tree spots) come from, so that the preview never changes what
 * a real chunk holds (the review of {@code 7f738147}).
 *
 * <ol>
 *   <li><b>Read:</b> a chunk whose discs Dynamic Trees has already laid out (its set marked generated, or the chunk
 *   loaded at or past the features step) gives those discs, read under the provider's own lock, nothing made.</li>
 *   <li><b>Lay out:</b> the previewed chunk itself, and only it, is laid out by Dynamic Trees' shared provider, as
 *   Dynamic Trees will do when it decorates the chunk, but only when the chunk is new: nothing for it on disk (the
 *   chunk storage's own scan, under 100 ms), not loaded at or past the features step, and each of its eight neighbours
 *   loaded, laid out or new too ({@link #neighboursKnown}). Dynamic Trees then grows the
 *   real chunk's trees on those very discs. A saved chunk is never laid out: one loaded from disk gets its saved discs
 *   back without being marked generated, and laying it out would add discs to it.</li>
 *   <li><b>Private:</b> otherwise a private provider of ours, the same code and seed, which Dynamic Trees never reads:
 *   trees of the right kind and spacing, not on the real spots.</li>
 * </ol>
 *
 * <p>Neighbours are only ever read. Layouts made for chunks that are never generated stay in Dynamic Trees' map until
 * the level unloads (it frees a chunk's set when a loaded chunk is saved and unloaded), so no layout is made while that
 * map holds {@link #LAYOUT_CAP} sets or more (each a small object holding a 16-byte array); the private provider is replaced past
 * {@link #PRIVATE_CAP} chunks.
 */
final class DiscSource {

    static final int LAYOUT_CAP = 60_000;
    static final int PRIVATE_CAP = 50_000;

    static final LongAdder read = new LongAdder();
    static final LongAdder laidOut = new LongAdder();
    static final LongAdder privately = new LongAdder();
    static final LongAdder refused = new LongAdder();

    private static final Map<ResourceLocation, LevelPoissonDiscProvider> PRIVATE = new ConcurrentHashMap<>();
    private static final AtomicBoolean CAP_LOGGED = new AtomicBoolean();
    private static volatile Field chunkDiscs;

    private DiscSource() {
    }

    /** A chunk's discs for a preview, and whether the chunk is real land a preview cannot paint (loaded and decorated):
     * a tree reaching it is left out whole. */
    record Layout(List<PoissonDisc> discs, boolean real) {
    }

    /**
     * The layout a preview uses for chunk (cx, cz), centre or neighbour alike (B-230's third round, so that both sides of
     * a chunk border see the same trees whatever order their previews are built in): what Dynamic Trees holds, else what
     * the private provider holds, else a new layout, shared when it is safe (nothing on disk, its neighbours known) and
     * private otherwise. Only a loaded, decorated chunk is real land.
     */
    static Layout layout(ServerLevel level, ResourceLocation dim, long seed, int cx, int cz)
            throws ReflectiveOperationException {
        final PoissonDiscProvider shared = DynamicTreeFeature.DISC_PROVIDER.getProvider(LevelContext.create(level));
        final ChunkStatus status = status(level, cx, cz);
        final boolean decorated = status != null && status.isOrAfter(ChunkStatus.FEATURES);
        final List<PoissonDisc> known = read(shared, cx, cz, decorated);
        if (known != null) {
            read.increment();
            return new Layout(known, decorated);
        }
        if (decorated) {
            return new Layout(null, true);
        }
        final LevelPoissonDiscProvider priv = PRIVATE.get(dim);
        final List<PoissonDisc> mine = priv == null ? null : read(priv, cx, cz, false);
        if (mine != null) {
            read.increment();
            return new Layout(mine, false);
        }
        // A new chunk: shared when safe, else private; a saved chunk: private (discs() never lays out a saved chunk in
        // Dynamic Trees' map), as its own preview has used since 1.12.0.
        return new Layout(discs(level, dim, seed, cx, cz, true), false);
    }

    /** Whether chunk (cx, cz) is real land for a preview: loaded and decorated, so its real trees are there. */
    static boolean real(ServerLevel level, int cx, int cz) {
        final ChunkStatus status = status(level, cx, cz);
        return status != null && status.isOrAfter(ChunkStatus.FEATURES);
    }

    /**
     * The discs of chunk (cx, cz) for a preview: {@code null} for a neighbour with no layout yet.
     *
     * @param centre whether this is the previewed chunk (which may be laid out) or a neighbour (read only)
     */
    static List<PoissonDisc> discs(ServerLevel level, ResourceLocation dim, long seed, int cx, int cz, boolean centre)
            throws ReflectiveOperationException {
        final PoissonDiscProvider shared = DynamicTreeFeature.DISC_PROVIDER.getProvider(LevelContext.create(level));
        final ChunkStatus status = status(level, cx, cz);
        final boolean decorated = status != null && status.isOrAfter(ChunkStatus.FEATURES);
        final List<PoissonDisc> known = read(shared, cx, cz, decorated);
        if (known != null) {
            read.increment();
            return known;
        }
        if (!centre) {
            return null;
        }
        final boolean roomy = shared instanceof LevelPoissonDiscProvider lp && size(lp) < LAYOUT_CAP;
        if (DtPreviewTrees.SHARE && !decorated && roomy && notOnDisk(level, cx, cz) && neighboursKnown(shared, level, cx, cz)) {
            laidOut.increment();
            return shared.getPoissonDiscs(cx, 0, cz);
        }
        if (DtPreviewTrees.SHARE && !roomy && CAP_LOGGED.compareAndSet(false, true)) {
            FixesMixinPlugin.LOG.info("Fix {}: Dynamic Trees holds {} or more chunk disc sets; previews of new chunks use a "
                    + "private layout from now on", DtPreviewTrees.FIX_ID, LAYOUT_CAP);
        }
        privately.increment();
        return privateProvider(level, dim, seed).getPoissonDiscs(cx, 0, cz);
    }

    /**
     * Our own provider for the dimension, one for all of Unium's threads: a second one would not know the layouts the
     * first gave, and the crowns of neighbouring previews would not meet.
     */
    static LevelPoissonDiscProvider privateProvider(ServerLevel level, ResourceLocation dim, long seed)
            throws ReflectiveOperationException {
        synchronized (PRIVATE) {
            LevelPoissonDiscProvider p = PRIVATE.get(dim);
            if (p == null || size(p) > PRIVATE_CAP) {
                p = new LevelPoissonDiscProvider(new BiomeRadiusCoordinator(dim, level)).setSeed(seed);
                PRIVATE.put(dim, p);
            }
            return p;
        }
    }

    /**
     * Whether Dynamic Trees' map holds what a layout of (cx, cz) must avoid: each of the eight neighbours is loaded (its
     * saved discs are back in the map), or its set is marked generated, or it is new (nothing on disk). A neighbour saved
     * on disk and not loaded has no set in the map, and a layout made now would ignore its trees (the review of
     * {@code 8f45d05a}); Dynamic Trees itself lays a chunk out only once its neighbours are loaded.
     */
    static boolean neighboursKnown(PoissonDiscProvider shared, ServerLevel level, int cx, int cz)
            throws ReflectiveOperationException {
        if (!(shared instanceof LevelPoissonDiscProvider p)) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                final int nx = cx + dx;
                final int nz = cz + dz;
                if (status(level, nx, nz) != null) {
                    continue;
                }
                final PoissonDiscChunkSet set;
                synchronized (p) {
                    set = map(p).get(new ChunkPos(nx, nz));
                }
                if (set != null && set.generated) {
                    continue;
                }
                if (!notOnDisk(level, nx, nz)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The chunk's latest generation step, or {@code null} when it is not loaded. */
    static ChunkStatus status(ServerLevel level, int cx, int cz) {
        final ChunkHolder h = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(cx, cz));
        return h == null ? null : h.getLatestStatus();
    }

    /**
     * The discs Dynamic Trees already holds for the chunk, or {@code null}: a set counts when it is marked generated, or
     * when the chunk is loaded past the features step (a set loaded from disk is not marked).
     */
    static List<PoissonDisc> read(PoissonDiscProvider provider, int cx, int cz, boolean decorated)
            throws ReflectiveOperationException {
        if (!(provider instanceof LevelPoissonDiscProvider p)) {
            return null;
        }
        synchronized (p) {
            final PoissonDiscChunkSet set = map(p).get(new ChunkPos(cx, cz));
            if (set == null || !(set.generated || decorated)) {
                return null;
            }
            return set.getDiscs(new ArrayList<>(16), cx, cz);
        }
    }

    private static final Map<ResourceLocation, Map<Long, Long>> DISK = new ConcurrentHashMap<>();
    private static final long ON_DISK = -1L;

    /**
     * Whether the chunk storage holds nothing for the chunk (a scan of its status field, at most 100 ms). Only "on disk"
     * is cached, since it never reverts; a chunk found new is scanned again next time (it may have been saved since).
     */
    static boolean notOnDisk(ServerLevel level, int cx, int cz) {
        final Map<Long, Long> cache = DISK.computeIfAbsent(level.dimension().location(), k -> new ConcurrentHashMap<>());
        final long key = ChunkPos.asLong(cx, cz);
        if (cache.containsKey(key)) {
            return false;
        }
        final boolean isNew = scanNotOnDisk(level, cx, cz);
        if (!isNew) {
            if (cache.size() >= (1 << 16)) {
                cache.clear();
            }
            cache.put(key, ON_DISK);
        }
        return isNew;
    }

    private static boolean scanNotOnDisk(ServerLevel level, int cx, int cz) {
        final CollectFields fields = new CollectFields(new FieldSelector(StringTag.TYPE, "Status"));
        try {
            level.getChunkSource().chunkMap.chunkScanner().scanChunk(new ChunkPos(cx, cz), fields).get(100, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            refused.increment();
            return false; // unknown: treat as saved
        }
        if (fields.getResult() != null) {
            refused.increment();
            return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static Map<ChunkPos, PoissonDiscChunkSet> map(LevelPoissonDiscProvider p) throws ReflectiveOperationException {
        Field f = chunkDiscs;
        if (f == null) {
            f = LevelPoissonDiscProvider.class.getDeclaredField("chunkDiscs");
            f.setAccessible(true);
            chunkDiscs = f;
        }
        return (Map<ChunkPos, PoissonDiscChunkSet>) f.get(p);
    }

    private static int size(LevelPoissonDiscProvider p) throws ReflectiveOperationException {
        synchronized (p) {
            return map(p).size();
        }
    }

    /** A copy of the disc data Dynamic Trees holds for a chunk, or {@code null} (the probe's guard). */
    static byte[] heldData(ServerLevel level, int cx, int cz) throws ReflectiveOperationException {
        final PoissonDiscProvider provider = DynamicTreeFeature.DISC_PROVIDER.getProvider(LevelContext.create(level));
        if (!(provider instanceof LevelPoissonDiscProvider p)) {
            return null;
        }
        synchronized (p) {
            final PoissonDiscChunkSet set = map(p).get(new ChunkPos(cx, cz));
            return set == null ? null : set.getDiscData().clone();
        }
    }

    static void clear() {
        PRIVATE.clear();
        DISK.clear();
        CAP_LOGGED.set(false);
    }

    static String summary() {
        return String.format("discs: %d read, %d laid out, %d private (%d saved or unknown chunks refused)", read.sum(),
                laidOut.sum(), privately.sum(), refused.sum());
    }
}
