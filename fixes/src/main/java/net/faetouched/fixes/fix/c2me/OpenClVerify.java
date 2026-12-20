package net.faetouched.fixes.fix.c2me;

import java.util.concurrent.atomic.AtomicLong;

import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Fix {@code c2me_opencl_lithostitched}, verify mode ({@code -Dfaetouched.fixes.c2me_opencl_lithostitched.verify=true}):
 * just before a chunk's surface step, when its terrain has been filled (on the card, where the add-on did it),
 * the processor fills the same chunk again into a scratch chunk and every block is compared. One check per
 * chunk; a chunk with any different block is a mismatch, and the most blocks one chunk got wrong is logged with
 * the totals when the server stops. Slow: never timed.
 */
public final class OpenClVerify {

    public static final String FIX_ID = "c2me_opencl_lithostitched";
    public static final boolean VERIFY = FixSwitches.verify(FIX_ID);
    private static final VerifyCounter COUNTER = VERIFY ? new VerifyCounter(FIX_ID) : null;
    private static final AtomicLong WORST = new AtomicLong();
    private static final AtomicLong BLOCKS_WRONG = new AtomicLong();
    private static final AtomicLong BLOCKS_COMPARED = new AtomicLong();

    static {
        if (COUNTER != null) {
            COUNTER.setExtra(() -> BLOCKS_COMPARED.get() + " blocks compared, " + BLOCKS_WRONG.get()
                    + " different, at most " + WORST.get() + " in one chunk");
        }
    }

    private OpenClVerify() {
    }

    public static void compareBeforeSurface(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache,
            ChunkAccess chunk) {
        if (COUNTER == null || !(context.generator() instanceof NoiseBasedChunkGenerator generator)) {
            return;
        }
        final ServerLevel level = context.level();
        final WorldGenRegion region = new WorldGenRegion(level, cache, step, chunk);
        final StructureManager structures = level.structureManager().forWorldGenRegion(region);
        final ChunkPos pos = chunk.getPos();
        final ProtoChunk scratch = new ProtoChunk(pos, UpgradeData.EMPTY, chunk.getHeightAccessorForGeneration(),
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
        final NoiseSettings settings = generator.generatorSettings().value().noiseSettings()
                .clampToHeightAccessor(chunk.getHeightAccessorForGeneration());
        final int minY = settings.minY();
        final int minCellY = Mth.floorDiv(minY, settings.getCellHeight());
        final int cellCount = Mth.floorDiv(settings.height(), settings.getCellHeight());
        if (cellCount <= 0) {
            return;
        }
        // A new world's chunks never blend (the add-on itself leaves a batch with blending to the processor).
        // doFill is the processor's fill (the add-on's copy of vanilla's, on the processor), reached through the
        // verify-only duck interface.
        ((NoiseFillDuck) generator).faetouched_fixes$fillOnProcessor(Blender.empty(), structures,
                level.getChunkSource().randomState(), scratch, minCellY, cellCount);

        long wrong = 0;
        String first = null;
        final int maxY = minY + settings.height();
        for (int y = minY; y < maxY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    final var p = new net.minecraft.core.BlockPos(pos.getMinBlockX() + x, y, pos.getMinBlockZ() + z);
                    final BlockState card = chunk.getBlockState(p);
                    final BlockState cpu = scratch.getBlockState(p);
                    if (card != cpu) {
                        wrong++;
                        if (first == null) {
                            first = p.toShortString() + " card " + card + ", processor " + cpu;
                        }
                    }
                }
            }
        }
        BLOCKS_COMPARED.addAndGet(256L * settings.height());
        BLOCKS_WRONG.addAndGet(wrong);
        WORST.accumulateAndGet(wrong, Math::max);
        final long n = wrong;
        final String at = first;
        COUNTER.check(wrong == 0, () -> "chunk " + pos + ": " + n + " blocks differ, first at " + at);
    }
}
