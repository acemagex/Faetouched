package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Search;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/**
 * Way-finding beside two others that share no code with it: the trial in JavaScript (prototypes/way-finding, whose results lands.js
 * writes to way/trial.txt), and, where floors lie over floors, a plain flood over the drawn blocks.
 */
class WayAgreementTest {
    @Test
    void itFindsWhatTheTrialFindsAndPaysTheSame() throws Exception {
        final String[] lines;
        try (InputStream in = getClass().getResourceAsStream("/way/trial.txt")) {
            assertNotNull(in);
            lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim().split("\\R");
        }
        assertEquals(40, lines.length);
        int found = 0;
        double all = 0;
        double its = 0;
        for (final String line : lines) {
            final String[] p = line.split("\\|");
            final Lands.Heights h = Lands.trial().get(p[0]).apply(Integer.parseInt(p[1]));
            long sum = 0;
            for (int z = 0; z < Lands.WIDE; z++) for (int x = 0; x < Lands.WIDE; x++) sum = (sum * 31 + h.at(x, z)) % 1000003;
            assertEquals(Long.parseLong(p[2]), sum, "another land than the trial's: " + line);
            final Floors map = Lands.floors(h, 112);
            final int[] at = {Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6])};
            double onFoot = Double.MAX_VALUE;
            for (int k = 0; k < 3; k++) {
                final Set<String> ways = k == 0 ? Set.of("walk") : k == 1 ? Set.of("walk", "climb", "down") : null;
                final Search s = new Search(map, Bodies.trial(), new Search.Ask(at[0], top(h, at[0], at[1]), at[1], at[2], top(h, at[2], at[3]), at[3], 0.5, ways, null, 20000));
                s.work(Integer.MAX_VALUE);
                final String which = line + ", " + (ways == null ? "all" : ways);
                assertEquals(Boolean.parseBoolean(p[7 + 2 * k]), s.route().found(), which);
                if (!s.route().found()) continue;
                found++;
                final double trials = Double.parseDouble(p[8 + 2 * k]);
                if (k < 2) {
                    assertEquals(trials, s.ticks(), 0.05, which);
                    onFoot = s.ticks();
                    continue;
                }
                // it leaps only where the rest is half as long again, and only over what cuts it short: never sooner than the trial, never later than without
                assertTrue(s.ticks() > trials - 0.05 && s.ticks() < onFoot + 0.05, which + ": " + s.ticks());
                all += s.ticks();
                its += trials;
            }
        }
        assertTrue(found > 80, "only " + found + " found");
        assertTrue(all < 1.05 * its, "with leaps it takes " + all + " ticks in all, the trial " + its);
    }

    private static int top(final Lands.Heights h, final int x, final int z) {
        return Math.max(Math.max(h.at(x - 1, z - 1), h.at(x, z - 1)), Math.max(h.at(x - 1, z), h.at(x, z)));
    }

    /** Whether any of the blocks from (x0, y0, z0) to (x1, y1, z1) stops a body. */
    private static boolean any(final Lands.Drawn land, final int x0, final int y0, final int z0, final int x1, final int y1, final int z1) {
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) if (land.at(x, y, z) == Floors.SOLID) return true;
        return false;
    }

    /** Every place that a body {@code cells} wide and {@code high} high can walk to, a block up or down at each step: x, y and z of its least column. */
    private static Set<Long> flood(final Lands.Drawn land, final int cells, final int high, final int x, final int y, final int z) {
        final Set<Long> seen = new HashSet<>();
        final ArrayDeque<int[]> next = new ArrayDeque<>();
        next.add(new int[] {x, y, z});
        seen.add(key(x, y, z));
        while (!next.isEmpty()) {
            final int[] p = next.poll();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                final int x0 = Math.min(p[0], p[0] + dx);
                final int z0 = Math.min(p[2], p[2] + dz);
                final int x1 = Math.max(p[0], p[0] + dx) + cells - 1;
                final int z1 = Math.max(p[2], p[2] + dz) + cells - 1;
                // as low as it can be carried over: level, else lifted by one
                int over = p[1];
                if (any(land, x0, over, z0, x1, over + high - 1, z1)) over++;
                if (any(land, x0, over, z0, x1, over + high - 1, z1)) continue;
                if (over > p[1] && any(land, p[0], over, p[2], p[0] + cells - 1, over + high - 1, p[2] + cells - 1)) continue;
                int to = over;
                while (to > over - 2 && !any(land, p[0] + dx, to - 1, p[2] + dz, p[0] + dx + cells - 1, to - 1, p[2] + dz + cells - 1)) to--;
                if (to < over - 1) continue;
                if (seen.add(key(p[0] + dx, to, p[2] + dz))) next.add(new int[] {p[0] + dx, to, p[2] + dz});
            }
        }
        return seen;
    }

    private static long key(final int x, final int y, final int z) {
        return ((long) y << 40) + ((long) (z + 1000) << 20) + x + 1000;
    }

    @Test
    void inCavesAndUnderOverhangsItFindsAWayWhereThereIsOne() {
        final Set<String> walks = Set.of("walk");
        int yes = 0;
        int no = 0;
        for (final Body body : new Body[] {Bodies.trial(), Bodies.humanoid()}) {
            final int cells = (int) Math.ceil(body.wide);
            final int high = (int) Math.ceil(body.paces.stream().mapToDouble(Body.Pace::high).min().orElseThrow());
            for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : Lands.deep().entrySet()) {
                for (int seed = 1; seed <= 4; seed++) {
                    final Lands.Drawn drawn = kind.getValue().apply(seed);
                    // no water here: the flood knows only ground
                    final Lands.Drawn land = (x, y, z) -> drawn.at(x, y, z) == Floors.WATER ? Floors.SOLID : drawn.at(x, y, z);
                    final Floors map = Lands.floors(land, Lands.WIDE, 112, Lands.WIDE);
                    final int[] from = stand(land, map, cells, high, 14 + seed * 5, 20 + seed * 11);
                    final Set<Long> all = flood(land, cells, high, from[0], from[1], from[2]);
                    for (int i = 0; i < 6; i++) {
                        final int[] to = stand(land, map, cells, high, 12 + (seed * 31 + i * 17) % 70, 12 + (seed * 13 + i * 29) % 70);
                        final double mid = cells / 2.0;
                        final Search s = new Search(map, body, new Search.Ask(from[0] + mid, from[1], from[2] + mid, to[0] + mid, to[1], to[2] + mid, 0.1, walks, null, 60000));
                        s.work(Integer.MAX_VALUE);
                        // the search takes a height within two blocks for there: so does this
                        boolean there = false;
                        for (int dy = -1; dy <= 1; dy++) there |= all.contains(key(to[0], to[1] + dy, to[2]));
                        assertEquals(there, s.route().found(), body.name + ", " + kind.getKey() + " " + seed + ", from " + from[0] + " " + from[1] + " " + from[2] + " to " + to[0] + " " + to[1] + " " + to[2] + ": " + s.route().why());
                        if (there) yes++;
                        else no++;
                    }
                }
            }
        }
        assertTrue(yes > 25 && no > 10, "both must come up: " + yes + " with a way, " + no + " without");
    }

    /** A place near a column where the box stands free, on one of its floors. */
    private static int[] stand(final Lands.Drawn land, final Floors map, final int cells, final int high, final int x, final int z) {
        for (int i = 0; i < 400; i++) {
            final int px = x + i % 20;
            final int pz = z + i / 20;
            final int[][] floors = map.of(px, pz);
            for (int k = 0; k < floors.length; k++) {
                final int y = floors[(k + x) % floors.length][0] / 16;
                if (y > 1 && !any(land, px, y, pz, px + cells - 1, y + high - 1, pz + cells - 1) && any(land, px, y - 1, pz, px + cells - 1, y - 1, pz + cells - 1)) return new int[] {px, y, pz};
            }
        }
        throw new IllegalStateException("nowhere to stand");
    }
}
