package net.faetouched.fixes.fix.minecraft;

import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;

/**
 * Fix {@code surface_stored_biomes}: while a chunk's SURFACE step runs, a biome lookup that goes
 * straight to the biome source is answered from the biomes the BIOMES step already stored, where
 * that is the same answer.
 *
 * <p>Oh The Biomes We've Gone 2.6.3 adds two terrain extensions to the SURFACE step that ask for
 * biomes through a {@code BiomeManager} whose source is the level's biome source itself, position by
 * position, because they also look past the chunks a generation region may read. In this pack every
 * such lookup runs all of Lithostitched's injectors: 32% of worldgen worker time in the profile of
 * 2026-12-03. Most of those positions lie in the chunk itself or its eight neighbours, whose biomes
 * the BIOMES step has computed and stored (SURFACE requires BIOMES at radius 1).
 *
 * <p>A stored biome is used only when all of this holds, and the lookup is passed on otherwise:
 * <ul>
 *   <li>the lookup is on the thread that is generating the surface, on the level's own biome source
 *       and with the level's own climate sampler (what the extensions pass);
 *   <li>its chunk is this chunk or one the step may read at BIOMES or later, and is present;
 *   <li>its quart Y is inside the world's height (a chunk clamps Y to its sections, the source does
 *       not);
 *   <li>no old chunk lies within {@link #OLD_CHUNK_RANGE} chunks, so neither this chunk's nor a
 *       neighbour's biomes were blended towards old terrain when they were stored (the source alone
 *       never blends).
 * </ul>
 * What cannot be shown from the code is that the BIOMES step, which samples the climate through the
 * chunk's caches (and here through other mods' rewrites of that step), stores exactly what the
 * source answers on its own: verify mode measures that.
 */
public final class SurfaceBiomes {

    public static final String FIX_ID = "surface_stored_biomes";

    /** Verify mode: the source answers every lookup, and each stored answer is compared with it. */
    public static final boolean VERIFY = FixSwitches.verify(FIX_ID);
    public static final VerifyCounter VERIFIED = new VerifyCounter(FIX_ID);

    /**
     * Blender.HEIGHT_BLENDING_RANGE_CHUNKS (7 in Minecraft 1.21.1: a chunk's biomes are blended only
     * when an old chunk lies within 7 chunks of it) plus one, for the neighbours whose biomes are read.
     */
    public static final int OLD_CHUNK_RANGE = 8;

    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    /** One running SURFACE step on this thread. */
    public static final class Scope {
        private final Scope outer;
        private final Object biomeSource;
        private final Climate.Sampler sampler;
        private final ChunkAccess center;
        private final ChunkPos centerPos;
        private final ChunkStep step;
        private final StaticCache2D<GenerationChunkHolder> cache;
        private final int minQuartY;
        private final int maxQuartY;
        /** False when an old chunk is near: every lookup is passed on. */
        private final boolean usable;
        // The neighbour found last (lookups come in runs inside one chunk).
        private int lastX;
        private int lastZ;
        private ChunkAccess last;

        private Scope(Scope outer, WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess center) {
            final ServerLevel level = context.level();
            this.outer = outer;
            this.biomeSource = context.generator().getBiomeSource();
            this.sampler = level.getChunkSource().randomState().sampler();
            this.center = center;
            this.centerPos = center.getPos();
            this.step = step;
            this.cache = cache;
            this.minQuartY = QuartPos.fromBlock(center.getMinBuildHeight());
            this.maxQuartY = this.minQuartY + QuartPos.fromBlock(center.getHeight()) - 1;
            this.usable = !level.getChunkSource().chunkMap.isOldChunkAround(this.centerPos, OLD_CHUNK_RANGE);
            this.lastX = this.centerPos.x;
            this.lastZ = this.centerPos.z;
            this.last = center;
        }

        // WorldGenRegion.getChunk's rule: a chunk at this distance may be read at the status the step
        // depends on there, if it is present; here only when that status has biomes.
        private ChunkAccess chunk(int chunkX, int chunkZ) {
            if (chunkX == lastX && chunkZ == lastZ) {
                return last;
            }
            ChunkAccess found = null;
            if (chunkX == centerPos.x && chunkZ == centerPos.z) {
                found = center;
            } else {
                final int distance = centerPos.getChessboardDistance(chunkX, chunkZ);
                if (distance < step.directDependencies().size()) {
                    final ChunkStatus available = step.directDependencies().get(distance);
                    if (ChunkStatus.BIOMES.isOrBefore(available)) {
                        found = cache.get(chunkX, chunkZ).getChunkIfPresentUnchecked(available);
                    }
                }
            }
            lastX = chunkX;
            lastZ = chunkZ;
            last = found;
            return found;
        }
    }

    private SurfaceBiomes() {
    }

    /** Called as a chunk's SURFACE step starts; the result goes to {@link #exit} when it ends. */
    public static Scope enter(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk) {
        final Scope scope = new Scope(CURRENT.get(), context, step, cache, chunk);
        CURRENT.set(scope);
        return scope;
    }

    public static void exit(Scope scope) {
        if (scope.outer == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(scope.outer);
        }
    }

    /**
     * The stored biome for a lookup on {@code biomeSource}, or null when the lookup must be passed on
     * (no SURFACE step on this thread, another source or sampler, a chunk the step may not read, a Y
     * outside the world, an old chunk near).
     */
    public static Holder<Biome> stored(Object biomeSource, int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        final Scope scope = CURRENT.get();
        if (scope == null || !scope.usable || scope.biomeSource != biomeSource || scope.sampler != sampler) {
            return null;
        }
        if (quartY < scope.minQuartY || quartY > scope.maxQuartY) {
            return null;
        }
        final ChunkAccess chunk = scope.chunk(QuartPos.toSection(quartX), QuartPos.toSection(quartZ));
        return chunk == null ? null : chunk.getNoiseBiome(quartX, quartY, quartZ);
    }

    /** Verify mode: records one comparison of a stored biome with the source's answer. */
    public static void verified(Holder<Biome> stored, Holder<Biome> fromSource, int quartX, int quartY, int quartZ) {
        VERIFIED.check(stored == fromSource, () -> "biome at quart " + quartX + ", " + quartY + ", " + quartZ + ": stored "
                + name(stored) + ", source " + name(fromSource));
    }

    private static String name(Holder<Biome> biome) {
        return biome == null ? "null" : biome.unwrapKey().map(key -> key.location().toString()).orElse("(unregistered)");
    }
}
