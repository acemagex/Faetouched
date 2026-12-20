package dev.acemagex.lode.api;

/**
 * The generator's numbers since the server started (sketch section 10).
 *
 * @param chunks          new chunks the generator planned, and marked chunks it finished
 * @param chunksWithVeins of those, chunks it placed at least one vein in
 * @param veins           veins placed
 * @param failedSearches  spots tried that did not give a whole vein
 * @param recheckFailures veins grown that then failed the final check (should stay 0)
 * @param pendingMarked   chunks marked to try again (planning threw, or the chunk was completed off the main thread)
 * @param pendingFinished marked chunks finished when they loaded again
 * @param gaveUp          marked chunks given up after their third failed try (each logged)
 * @param writeFailures   chunks whose writing threw part way (the veins written are recorded; each logged)
 * @param totalNanos      time spent in the generator, on the main thread, over all chunks it planned
 * @param maxNanos        the most it spent on one chunk
 */
public record GeneratorStats(long chunks, long chunksWithVeins, long veins, long failedSearches, long recheckFailures,
                             long pendingMarked, long pendingFinished, long gaveUp, long writeFailures, long totalNanos,
                             long maxNanos) {

    /** The mean time per chunk planned, in microseconds (0 before the first). */
    public double meanMicrosPerChunk() {
        return chunks == 0 ? 0 : totalNanos / 1000.0 / chunks;
    }
}
