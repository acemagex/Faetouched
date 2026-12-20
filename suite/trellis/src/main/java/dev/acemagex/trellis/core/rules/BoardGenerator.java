package dev.acemagex.trellis.core.rules;

import dev.acemagex.trellis.core.rules.Defs.BoardShares;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The board generator: pure and seeded (the contract's "The board generator"). The edge is all empty untilled soil;
 * the interior is drawn from the shares among what the tier has introduced. Blockers (rocks, obstacles) never cut an
 * open tile off from the edge, never stand on the interior's outer ring (obstacles), and stop where the open tiles would
 * fall below the four seeds' plot sizes summed.
 */
public final class BoardGenerator {

    private BoardGenerator() {
    }

    /**
     * @param combinedDifficulty taken and not used: "B for now" (the author, G17); the place a scaling by it plugs in
     * @param plotSum            the four seeds' plot sizes summed: the open interior tiles kept at least
     */
    public static TileState[] generate(final int width, final int depth, final int tier, final int combinedDifficulty,
                                       final int plotSum, final GardenData data, final Rng rng) {
        final TileState[] b = new TileState[width * depth];
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) b[z * width + x] = TileState.soil(x == 0 || z == 0 || x == width - 1 || z == depth - 1);
        }
        final Set<Mechanic> m = data.mechanicsAt(tier);
        final BoardShares s = data.tier(tier).map(t -> t.board()).orElse(data.settings().board());
        final List<Integer> inner = new ArrayList<>();
        for (int i = 0; i < b.length; i++) if (!b[i].edge()) inner.add(i);
        rng.shuffle(inner);
        final int n = inner.size();
        final boolean roomy = n >= plotSum;
        int cursor = 0;

        // Blockers first, each kept only if every open interior tile can still be reached from the edge.
        if (roomy) {
            if (m.contains(Mechanic.OBSTACLES)) cursor = placeBlockers(b, width, depth, inner, cursor, count(n, s.obstacles()),
                    i -> new Top.Obstacle(rng.nextInt(3)), true, plotSum);
            if (m.contains(Mechanic.LARGE_ROCKS)) cursor = placeBlockers(b, width, depth, inner, cursor, count(n, s.largeRocks()),
                    i -> new Top.Rock(3), false, plotSum);
            if (m.contains(Mechanic.MEDIUM_ROCKS)) cursor = placeBlockers(b, width, depth, inner, cursor, count(n, s.mediumRocks()),
                    i -> new Top.Rock(2), false, plotSum);
            if (m.contains(Mechanic.SMALL_ROCKS)) cursor = placeBlockers(b, width, depth, inner, cursor, count(n, s.smallRocks()),
                    i -> new Top.Rock(1), false, plotSum);
        }
        // The rest from the tiles still empty, in the shuffle's order.
        final List<Integer> open = new ArrayList<>();
        for (int k = 0; k < n; k++) if (b[inner.get(k)].empty()) open.add(inner.get(k));
        int at = 0;
        if (m.contains(Mechanic.SHORT_GRASS)) {
            final int g = count(n, s.grass());
            final int tall = m.contains(Mechanic.TALL_GRASS) ? (int) Math.round(g * s.tallGrassPart()) : 0;
            for (int k = 0; k < g && at < open.size(); k++, at++) {
                final int i = open.get(at);
                b[i] = b[i].withTop(new Top.Grass(k < tall));
            }
        }
        if (m.contains(Mechanic.RINGS)) {
            final int r = Math.max(1, (int) Math.round((double) n / s.ringsPer()));
            for (int k = 0; k < r && at < open.size(); k++, at++) {
                final int i = open.get(at);
                b[i] = b[i].withRing(true);
            }
        }
        final int tilled = count(n, s.tilled());
        for (int k = 0; k < tilled && at < open.size(); k++, at++) {
            final int i = open.get(at);
            b[i] = b[i].withTilled(true);
        }
        final Map<String, Integer> weeds = data.tier(tier).map(t -> new TreeMap<>(t.weeds())).orElse(new TreeMap<>());
        if (!weeds.isEmpty()) {
            final int w = Math.min(s.weedsMax(), (int) Math.round(n * s.weedsPer100() / 100.0));
            for (int k = 0; k < w && at < open.size(); k++, at++) {
                final int i = open.get(at);
                final String type = rng.pickWeighted(weeds);
                b[i] = b[i].withTop(new Top.Weed(type, data.weeds().get(type).health()));
            }
        }
        return b;
    }

    static int count(final int n, final double share) {
        return (int) Math.round(n * share);
    }

    private interface Make {
        Top at(int index);
    }

    private static int placeBlockers(final TileState[] b, final int width, final int depth, final List<Integer> inner,
                                     final int start, final int want, final Make make, final boolean offOuterRing,
                                     final int plotSum) {
        int placed = 0;
        int k = start;
        while (placed < want && k < inner.size()) {
            final int i = inner.get(k++);
            if (!b[i].empty()) continue;
            final int x = i % width;
            final int z = i / width;
            if (offOuterRing && (x == 1 || z == 1 || x == width - 2 || z == depth - 2)) continue;
            if (openInterior(b) - 1 < plotSum) break;
            final TileState before = b[i];
            b[i] = before.withTop(make.at(i));
            if (!allReachable(b, width, depth)) {
                b[i] = before;
                continue;
            }
            placed++;
        }
        return k;
    }

    static int openInterior(final TileState[] b) {
        int c = 0;
        for (final TileState t : b) if (!t.edge() && !t.top().blocks()) c++;
        return c;
    }

    /** Every tile not under a blocker is reachable from the edge through tiles not under a blocker (cardinal steps). */
    public static boolean allReachable(final TileState[] b, final int width, final int depth) {
        final boolean[] seen = new boolean[b.length];
        final ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int i = 0; i < b.length; i++) {
            if (b[i].edge() && !b[i].top().blocks()) {
                seen[i] = true;
                q.add(i);
            }
        }
        while (!q.isEmpty()) {
            final int i = q.poll();
            final int x = i % width;
            final int z = i / width;
            for (final int[] d : Tile.DIRS) {
                final int nx = x + d[0];
                final int nz = z + d[1];
                if (nx < 0 || nz < 0 || nx >= width || nz >= depth) continue;
                final int j = nz * width + nx;
                if (!seen[j] && !b[j].top().blocks()) {
                    seen[j] = true;
                    q.add(j);
                }
            }
        }
        for (int i = 0; i < b.length; i++) if (!seen[i] && !b[i].top().blocks()) return false;
        return true;
    }
}
