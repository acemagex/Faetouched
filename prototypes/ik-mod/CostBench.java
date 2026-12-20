package dev.acemagex.tendon;

import dev.acemagex.tendon.client.LevelGround;
import dev.acemagex.tendon.core.Ground;
import dev.acemagex.tendon.core.Pose;
import dev.acemagex.tendon.core.Walker;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * What one creature costs a frame, on the mod's own code with GeckoLib's bones and the game's block shapes (B-214, 2026-12-17). Put beside the
 * tests of suite/tendon to run it (prototypes/ik-mod/cost-bench.js does); not one of them, since a time is no pass or fail.
 * Two ways: "warm", run flat out until Java has made its best of it; and "paced", as a game runs it, so many creatures 60 times
 * a second, each on ground of its own, where the code is slow to warm and the blocks are cold.
 */
class CostBench {

    private static final int CHUNKS = 32;
    private static final int WIDE = CHUNKS * 16;
    /** Chunks of two sections, each a packed store of palette numbers, as the game keeps them: the registries do not start outside the game, so a block is its shape. */
    private static AtomicReferenceArray<Section[]> chunks;
    private static long reads;
    private static long columns;

    private record Section(byte[] cells, VoxelShape[] palette) {}

    private static void world() {
        final Random random = new Random(1);
        final VoxelShape slab = Shapes.box(0, 0, 0, 1, 0.5, 1);
        final VoxelShape[] palette = {null, Shapes.block(), Shapes.or(slab, Shapes.box(0, 0.5, 0, 1, 1, 0.5)), slab, Shapes.empty(), Shapes.box(0, 0, 0, 1, 0.125, 1)};
        chunks = new AtomicReferenceArray<>(CHUNKS * CHUNKS);
        for (int c = 0; c < CHUNKS * CHUNKS; c++) {
            final Section[] sections = {new Section(new byte[4096], palette.clone()), new Section(new byte[4096], palette.clone())};
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                final int h = height(c % CHUNKS * 16 + x, c / CHUNKS * 16 + z);
                for (int y = 0; y <= h; y++) sections[y >> 4].cells[(y & 15) << 8 | z << 4 | x] = 1;
                if (random.nextInt(4) == 0) sections[h + 1 >> 4].cells[(h + 1 & 15) << 8 | z << 4 | x] = (byte) (2 + random.nextInt(4));
            }
            chunks.set(c, sections);
        }
    }

    /** Rolling hills: the top full block at a place. */
    private static int height(final int x, final int z) {
        return 12 + (int) Math.round(4 * Math.sin(x / 11.0) + 3 * Math.cos(z / 13.0));
    }

    private static LevelGround level() {
        return new LevelGround((x, y, z) -> {
            reads++;
            if (y < 0 || y > 31) return null;
            final int bx = Math.floorMod(x, WIDE);
            final int bz = Math.floorMod(z, WIDE);
            final Section s = chunks.get((bz >> 4) * CHUNKS + (bx >> 4))[y >> 4];
            return s.palette[s.cells[(y & 15) << 8 | (bz & 15) << 4 | bx & 15]];
        });
    }

    /** One creature running or walking over the hills. */
    private static final class One {
        final Giant g;
        final Pose pose;
        final double speed;
        final double z;
        final double from;
        final Matrix4d frame;
        double y = Double.NaN;

        One(final String clip, final double speed, final int at) {
            g = Giant.beast(clip, RunTest.file(true));
            g.walker.measured = false;
            pose = g.rig.newPose();
            this.speed = speed;
            z = 7.5 + at % 20 * 24;
            from = at / 20 * 31 + 3;
            frame = g.frame(-90, new Matrix4f());
        }

        /** One drawing, as Creatures.fit makes it; gives its nanoseconds. {@code part}: 0 all, 1 the bones read and written only. */
        long frame(final double time, final Ground ground, final int part) {
            g.animate(time);
            final double x = from + speed * time;
            double top = 0;
            for (int k = -1; k <= 1; k++) top = Math.max(top, height(Math.floorMod((int) Math.floor(x + k), WIDE), (int) z) + 1);
            y = Double.isNaN(y) ? top : y + (top - y) * 0.2;
            final Vector3d at = new Vector3d(x, y, z);
            final long t = System.nanoTime();
            READ;
            if (part == 0) g.walker.step(pose, new Walker.Moment(time, at, frame, true, true, false, true), ground);
            WRITE;
            return System.nanoTime() - t;
        }
    }

    private static void warm(final String clip, final double speed) {
        final Ground real = level();
        final Ground counted = (x, z, highest, lowest) -> {
            columns++;
            return real.top(x, z, highest, lowest);
        };
        final Ground flat = (x, z, highest, lowest) -> Math.floor(highest) - 1;
        final String[] names = {"all of it", "ground that costs nothing", "bones read and written only"};
        final double[] best = {1e18, 1e18, 1e18};
        for (int round = 0; round < 6; round++) {
            for (int v = 0; v < 3; v++) {
                final One one = new One(clip, speed, v);
                long all = 0;
                final int n = 30_000;
                for (int i = 0; i < n; i++) {
                    NEWFRAME;
                    all += one.frame(i / 60.0, v == 1 ? flat : real, v == 2 ? 1 : 0);
                }
                best[v] = Math.min(best[v], all / (double) n);
            }
        }
        final One one = new One(clip, speed, 5);
        reads = 0;
        columns = 0;
        for (int i = 0; i < 6000; i++) {
            NEWFRAME;
            one.frame(i / 60.0, counted, 0);
        }
        System.out.printf("cost: warm  %-6s %s %.2f us, %s %.2f us, %s %.2f us; ground asked %.0f times, %.0f block reads%n", clip, names[0], best[0] / 1e3, names[1], best[1] / 1e3, names[2], best[2] / 1e3, columns / 6000.0, reads / 6000.0);
    }

    private static void paced(final String clip, final double speed, final int many, final int seconds) {
        final Ground real = level();
        final One[] all = new One[many];
        for (int i = 0; i < many; i++) all[i] = new One(clip, speed, i);
        final StringBuilder out = new StringBuilder();
        // what the rest of a frame does to the caches: it walks 8 MB
        final long[] rest = new long[1 << 20];
        long sum = 0;
        long worst = 0;
        long kept = 0;
        for (int i = 0; i < seconds * 60; i++) {
            final long start = System.nanoTime();
            NEWFRAME;
            long frame = 0;
            for (final One one : all) frame += one.frame(i / 60.0, real, 0);
            sum += frame;
            worst = Math.max(worst, frame);
            if (i % 120 == 119) {
                final int s = (i + 1) / 60;
                if (s == 2 || s == 10 || s == 20 || s == seconds) out.append(String.format("  at %ds %.3f ms, worst %.3f", s, sum / 120 / 1e6, worst / 1e6));
                sum = 0;
                worst = 0;
            }
            // never asleep: an idle processor slows its clock, and a game does not idle
            for (int k = 0; System.nanoTime() - start < 16_600_000; k += 8) kept += rest[k & rest.length - 1]++;
        }
        System.out.printf("cost: paced %-6s %3d creatures:%s%s%n", clip, many, out, kept == 42 ? "!" : "");
    }

    @Test
    void cost() {
        world();
        // one creature first, with nothing warmed by what came before, as in his game
        paced("sprint", 7.005, 1, 30);
        paced("walk", 0.917, 1, 10);
        paced("sprint", 7.005, 10, 10);
        paced("sprint", 7.005, 30, 20);
        paced("walk", 0.917, 30, 10);
        paced("sprint", 7.005, 100, 20);
        paced("walk", 0.917, 100, 10);
        warm("walk", 0.917);
        warm("sprint", 7.005);
    }
}
