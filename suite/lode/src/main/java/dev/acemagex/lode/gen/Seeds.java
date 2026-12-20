package dev.acemagex.lode.gen;

/**
 * The seed of one ore's random source in one chunk (sketch section 4): from the world seed, the chunk and the ore's ID,
 * each folded in through SplitMix64's finaliser, so an ore's draws depend on neither the other ores nor the order chunks
 * are made in.
 */
public final class Seeds {

    private Seeds() {
    }

    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** A 64-bit hash of a text (FNV-1a), steadier across versions than {@code String.hashCode} mixing. */
    static long hash(final String s) {
        long h = 0xCBF29CE484222325L;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x100000001B3L;
        }
        return h;
    }

    /**
     * @param dimension the level's ID, so two dimensions with the same ore files differ (the analyst's finding, B-166)
     */
    public static long of(final long worldSeed, final String dimension, final int chunkX, final int chunkZ, final String ore) {
        long h = mix(worldSeed + 0x9E3779B97F4A7C15L);
        h = mix(h ^ hash(dimension));
        h = mix(h ^ (chunkX * 0x9E3779B97F4A7C15L));
        h = mix(h ^ (chunkZ * 0xC2B2AE3D27D4EB4FL));
        return mix(h ^ hash(ore));
    }
}
