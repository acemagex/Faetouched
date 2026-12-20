package dev.acemagex.lode;

import dev.acemagex.lode.gen.ChunkView;
import dev.acemagex.lode.gen.VeinPlanner;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * A chunk in memory for the planner's tests: 16 by {@code height} by 16 cells, each a kind. The test's own idea of
 * cover and host lines, kept apart from the game's.
 */
final class Grid implements ChunkView {

    /** Stone: host line 0, cover. */
    static final byte STONE = 0;
    /** Air: an opening. */
    static final byte AIR = 1;
    /** Water: an opening. */
    static final byte WATER = 2;
    /** Sand: host line 1, not cover (it falls). */
    static final byte SAND = 3;
    /** Obsidian: cover, on no host line. */
    static final byte OBSIDIAN = 4;
    /** Sandstone: host line 1, cover. */
    static final byte SANDSTONE = 6;

    final int minY;
    final int height;
    final byte[] cells;
    /** Vein blocks: those of earlier veins, as the generator's plan overlay holds them, each with its vein's spacing. */
    final Map<Long, Integer> veins = new HashMap<>();
    boolean anyBiome = true;

    Grid(final int minY, final int height, final byte fill) {
        this.minY = minY;
        this.height = height;
        this.cells = new byte[16 * 16 * height];
        java.util.Arrays.fill(cells, fill);
    }

    static long key(final int x, final int y, final int z) {
        return ((long) y << 16) | ((long) (z & 0xFF) << 8) | (x & 0xFF);
    }

    int index(final int x, final int y, final int z) {
        if (x < 0 || x > 15 || z < 0 || z > 15 || y < minY || y >= minY + height) {
            throw new IllegalArgumentException("read outside the chunk: " + x + "," + y + "," + z);
        }
        return ((y - minY) * 16 + z) * 16 + x;
    }

    byte get(final int x, final int y, final int z) {
        return cells[index(x, y, z)];
    }

    void set(final int x, final int y, final int z, final byte kind) {
        cells[index(x, y, z)] = kind;
    }

    /** Hollows out random balls of air and water: a cave-riddled chunk. */
    Grid caves(final long seed, final int balls) {
        final Random r = new Random(seed);
        for (int b = 0; b < balls; b++) {
            final int cx = r.nextInt(16), cy = minY + r.nextInt(height), cz = r.nextInt(16);
            final int rad = 1 + r.nextInt(3);
            final byte kind = r.nextInt(4) == 0 ? WATER : AIR;
            for (int x = cx - rad; x <= cx + rad; x++) {
                for (int y = cy - rad; y <= cy + rad; y++) {
                    for (int z = cz - rad; z <= cz + rad; z++) {
                        if (x < 0 || x > 15 || z < 0 || z > 15 || y < minY || y >= minY + height) {
                            continue;
                        }
                        if ((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz) <= rad * rad) {
                            set(x, y, z, kind);
                        }
                    }
                }
            }
        }
        return this;
    }

    void addVein(final VeinPlanner.Vein v, final int spacing) {
        for (int i = 0; i < v.size(); i++) {
            veins.put(key(v.x(i), v.y(i), v.z(i)), spacing);
        }
    }

    @Override
    public int minY() {
        return minY;
    }

    @Override
    public int maxY() {
        return minY + height;
    }

    @Override
    public int hostLine(final int x, final int y, final int z) {
        final byte k = get(x, y, z);
        return k == STONE ? 0 : (k == SAND || k == SANDSTONE) ? 1 : -1;
    }

    @Override
    public boolean cover(final int x, final int y, final int z) {
        final byte k = get(x, y, z);
        return (k == STONE || k == OBSIDIAN || k == SANDSTONE) && !veins.containsKey(key(x, y, z));
    }

    @Override
    public int veinSpacing(final int x, final int y, final int z) {
        get(x, y, z);
        return veins.getOrDefault(key(x, y, z), 0);
    }

    @Override
    public boolean biome(final int x, final int y, final int z) {
        return anyBiome;
    }
}
