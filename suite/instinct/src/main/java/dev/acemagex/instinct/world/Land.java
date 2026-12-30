package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Reaches;
import dev.acemagex.instinct.way.Search;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.function.BooleanSupplier;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * The land of a level as way-finding keeps it, one for all creatures: each cube is made as somebody first asks for it, and again
 * once the blocks in it are others. That is looked at only as a cube is used, by its {@link Print}, so land that nobody walks on
 * costs nothing, and a change is seen whoever made it, but for a shape that hangs on a block entity alone. It loads no chunk.
 * Server thread.
 */
final class Land {
    /** Ticks for which a cube is taken as it is, without a look at its blocks. A placeholder. */
    static final int SURE = 10;
    /** Ticks after which a cube that nobody used is thrown away, and how often that is looked for. */
    private static final int KEPT = 1200;
    private static final int SWEEP = 200;
    /** Cubes that a map reaches beyond where its way begins and ends. */
    private static final int MARGIN = 2;

    private static final class Plot {
        final Floors.Cube cube;
        final long print;
        /** When its blocks were last looked at, and when it was last used. */
        int seen;
        int used;

        Plot(final Floors.Cube cube, final long print) {
            this.cube = cube;
            this.print = print;
        }
    }

    private final ServerLevel level;
    private final Cubes cubes;
    private final Print print = new Print();
    private final Long2ObjectOpenHashMap<Plot> plots = new Long2ObjectOpenHashMap<>();
    /** Where searches that found nothing came to, for the next ones. */
    final Reaches reaches = new Reaches(this::take, this::now);
    /** How many it made, and how many of them in place of an old one. */
    int made;
    int again;

    Land(final ServerLevel level) {
        this.level = level;
        cubes = new Cubes(level);
    }

    private int now() {
        return level.getServer().getTickCount();
    }

    /** The cube there as the land is now, or was at the most {@link #SURE} ticks ago. */
    Floors.Cube take(final int x, final int y, final int z) {
        final LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
        if (chunk == null) return Floors.Cube.GONE;
        final int i = chunk.getSectionIndexFromSectionY(y);
        if (i < 0 || i >= chunk.getSectionsCount()) return Floors.Cube.AIR;
        final LevelChunkSection section = chunk.getSection(i);
        if (section.hasOnlyAir()) return Floors.Cube.AIR;
        final int now = now();
        final long at = SectionPos.asLong(x, y, z);
        final Plot old = plots.get(at);
        if (old != null) {
            old.used = now;
            if (now - old.seen < SURE) return old.cube;
        }
        final long is = print.of(section);
        if (old == null || is != old.print) {
            final Floors.Cube cube = cubes.make(section, x, y, z);
            final Plot p = new Plot(old != null && old.cube.same(cube) ? old.cube : cube, is); // grass that grows makes no other land
            p.seen = now;
            p.used = now;
            plots.put(at, p);
            made++;
            if (old != null) again++;
            return p.cube;
        }
        old.seen = now;
        return old.cube;
    }

    /** Throws away what nobody used for a minute, now and then. */
    void tick() {
        final int now = now();
        if (now % SWEEP != 0) return;
        plots.values().removeIf(p -> now - p.used > KEPT);
        reaches.tidies();
    }

    int kept() {
        return plots.size();
    }

    /** Bytes that the cubes take, about. */
    long size() {
        return plots.values().stream().mapToLong(p -> 80 + (p.cube == Cubes.ROCK ? 0 : p.cube.size())).sum();
    }

    /**
     * The land about a way from one place to another, empty yet, that holds a body too which stands at bx, by, bz. Where they lie too
     * far apart it ends short of the goal.
     */
    View view(final Search.Ask ask, final double bx, final double by, final double bz) {
        return view(bx, by, bz, ask.x0(), ask.y0(), ask.z0(), ask.x1(), ask.y1(), ask.z1());
    }

    /** The same from one point to another. */
    View view(final double bx, final double by, final double bz, final double x0, final double y0, final double z0, final double x1, final double y1, final double z1) {
        final int[] x = span(bx, x0, x1);
        final int[] y = span(by, y0, y1);
        final int[] z = span(bz, z0, z1);
        return new View(new Floors(x[0], y[0], z[0], x[1], y[1], z[1]));
    }

    /** The first cube and how many: all three with a margin, or as far as they go from the first on. */
    private static int[] span(final double from, final double by, final double to) {
        final int a = (int) Math.floor(from) >> 4;
        final int b = (int) Math.floor(to) >> 4;
        final int c = (int) Math.floor(by) >> 4;
        final int least = Math.min(a, Math.min(b, c));
        final int greatest = Math.max(a, Math.max(b, c));
        if (greatest - least + 1 + 2 * MARGIN <= Floors.MOST) return new int[] {least - MARGIN, greatest - least + 1 + 2 * MARGIN};
        final int many = Math.min(Floors.MOST, Math.abs(b - a) + 1 + 2 * MARGIN);
        return new int[] {a <= b ? a - MARGIN : a + MARGIN - many + 1, many};
    }

    /** One creature's map: the cubes it asked for, and the new ones in their place as the land changes. */
    final class View {
        final Floors map;
        private final LongArrayList given = new LongArrayList();
        private int next;
        /** Cubes to be taken anew by now. */
        private int due;
        private int renewed = now();

        private View(final Floors map) {
            this.map = map;
        }

        /** Gives it a cube it wants: x, y and z, in cubes. */
        void give(final int... at) {
            map.set(at[0], at[1], at[2], take(at[0], at[1], at[2]));
            given.add(SectionPos.asLong(at[0], at[1], at[2]));
        }

        Land land() {
            return Land.this;
        }

        int cubes() {
            return given.size();
        }

        /** Gives it all there are. */
        void fill() {
            for (int y = map.y0; y < map.y0 + map.high; y++) for (int z = map.z0; z < map.z0 + map.deep; z++) for (int x = map.x0; x < map.x0 + map.wide; x++) if (map.get(x, y, z) == null) give(x, y, z);
        }

        /**
         * Once a tick, or as often as it has a turn: takes some of its cubes anew, so that each has its turn within {@link #SURE} ticks.
         * As the kept one may be as old, a change is in the map after twice as many.
         *
         * @param late whether its time is up: the others are due the next time
         */
        void renew(final BooleanSupplier late) {
            final int now = now();
            due = Math.min(given.size(), due + (given.size() * Math.min(SURE, now - renewed) + SURE - 1) / SURE);
            renewed = now;
            while (due > 0) {
                due--;
                if (next >= given.size()) next = 0;
                final long at = given.getLong(next++);
                map.set(SectionPos.x(at), SectionPos.y(at), SectionPos.z(at), take(SectionPos.x(at), SectionPos.y(at), SectionPos.z(at)));
                if (late.getAsBoolean()) return;
            }
        }
    }
}
