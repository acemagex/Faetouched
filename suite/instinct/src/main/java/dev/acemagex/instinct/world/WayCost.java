package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Surface;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * What way-finding costs in the game, {@code /instinct test way-cost} (test switch only): on land the game makes, and on a piece of
 * the pack's own if its file lies in the server's folder {@code local/way-land}, it makes the cubes, looks for ways with the test bodies a
 * little every tick, as creatures would, and then goes every way it found with the game's own collisions. It says each figure on a
 * line of its own, {@code [instinct-way] ...}. No creature is changed by it.
 */
final class WayCost {
    private static final Logger LOG = LogUtils.getLogger();
    private static final List<GarbageCollectorMXBean> COLLECTORS = ManagementFactory.getGarbageCollectorMXBeans();
    private static final ResourceKey<Level> LAND = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("instinct_test", "land"));
    /** Chunks kept loaded each way round a spot. */
    private static final int ROUND = 6;
    /** Cubes that a search's map reaches beyond its two ends. */
    private static final int MARGIN = 2;
    /** Places looked at between two looks at the clock. */
    private static final int BIT = 10;
    private static final int[] FAR = {20, 40, 70};
    /** Searches for each body and distance: with a way there, and with none. */
    private static final int WITH = 6;
    private static final int WITHOUT = 2;
    private static final int CROWD = 40;
    private static final double BOSS = 0.3;
    private static final double COMMON = 0.03;
    private static final long LONGEST_WAIT = 600_000_000_000L;

    /** A kind of land, and where some of it is. */
    private record Spot(String name, boolean deep, ResourceKey<Level> level, Function<ServerLevel, BlockPos> where) {
    }

    private static final List<Spot> SPOTS = List.of(
            biome("open ground", false, Biomes.PLAINS),
            new Spot("village", false, LAND, l -> l.findNearestMapStructure(StructureTags.VILLAGE, BlockPos.ZERO, 100, false)),
            biome("forest", false, Biomes.DARK_FOREST),
            biome("bamboo jungle", false, Biomes.BAMBOO_JUNGLE),
            biome("river", false, Biomes.RIVER),
            biome("hills", false, Biomes.WINDSWEPT_HILLS),
            biome("lush cave", true, Biomes.LUSH_CAVES),
            biome("dripstone cave", true, Biomes.DRIPSTONE_CAVES),
            new Spot("the pack's own land", false, Level.OVERWORLD, WayCost::own));

    private static Spot biome(final String name, final boolean deep, final ResourceKey<Biome> which) {
        return new Spot(name, deep, LAND, l -> {
            final var found = l.findClosestBiome3d(b -> b.is(which), new BlockPos(0, deep ? 0 : 70, 0), 6400, 32, 64);
            return found == null ? null : found.getFirst();
        });
    }

    private final Deque<BooleanSupplier> todo = new ArrayDeque<>();
    private boolean failed;

    // the spot it is at
    private Spot spot;
    private ServerLevel level;
    private BlockPos middle;
    private final Print print = new Print();
    private Cubes maker;
    private Long2ObjectOpenHashMap<Floors.Cube> all;
    /** The blocks as they were when the land was read. */
    private Long2ObjectOpenHashMap<PalettedContainer<BlockState>> blocks;
    private long since;
    private int waited;
    private boolean first;

    void register(final IEventBus game) {
        game.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(2)).then(Commands.literal("test").then(Commands.literal("way-cost").executes(c -> {
            if (!todo.isEmpty()) return 0;
            begin(c.getSource().getServer());
            return 1;
        })))));
        game.addListener(ServerTickEvent.Post.class, e -> {
            if (todo.isEmpty()) return;
            try {
                final BooleanSupplier now = todo.peek();
                if (now.getAsBoolean()) todo.remove(now);
            } catch (final RuntimeException ex) {
                LOG.error("[instinct-way] threw at {}", spot == null ? "the start" : spot.name, ex);
                failed = true;
                todo.clear();
            }
            if (!todo.isEmpty()) return;
            e.getServer().tickRateManager().stopSprinting();
            LOG.info("[instinct-test] way-cost {}", failed ? "FAIL see above" : "ok");
        });
        game.addListener(ServerStoppingEvent.class, e -> todo.clear());
        game.addListener(EntityEvent.Size.class, e -> {
            if (goer != null && e.getEntity() == goer) e.setNewSize(size);
        });
    }

    private void begin(final MinecraftServer server) {
        failed = false;
        first = true;
        for (final Spot s : SPOTS) {
            todo.add(() -> go(server, s));
            todo.add(this::ready);
            todo.add(this::measure);
        }
        server.tickRateManager().requestGameToSprint(100_000_000);
        say("machine", Runtime.version(), Runtime.getRuntime().availableProcessors() + " threads", Runtime.getRuntime().maxMemory() / 1048576 + " MB");
    }

    private static void say(final Object... what) {
        final StringBuilder s = new StringBuilder();
        for (final Object o : what) s.append(" | ").append(o instanceof Double d ? String.format(Locale.ROOT, "%.4f", d) : String.valueOf(o));
        LOG.info("[instinct-way]{}", s);
    }

    /** These steps next, before all others. */
    private void next(final List<BooleanSupplier> steps) {
        final BooleanSupplier now = todo.poll(); // the one that says so stays first until its tick is over
        for (int i = steps.size() - 1; i >= 0; i--) todo.addFirst(steps.get(i));
        todo.addFirst(now);
    }

    // ---- the land ----

    private boolean go(final MinecraftServer server, final Spot to) {
        spot = to;
        level = server.getLevel(to.level);
        if (level == null) throw new IllegalStateException("there is no level " + to.level.location());
        middle = to.where.apply(level);
        if (middle == null) {
            say("missing", to.name);
            final BooleanSupplier now = todo.poll();
            todo.poll(); // to wait for it, and to measure there
            todo.poll();
            todo.addFirst(now);
            return true;
        }
        force(true);
        since = System.nanoTime();
        waited = 0;
        return true;
    }

    private void force(final boolean on) {
        for (int x = -ROUND; x <= ROUND; x++) for (int z = -ROUND; z <= ROUND; z++) level.setChunkForced((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z, on);
    }

    private boolean ready() {
        for (int x = -ROUND; x <= ROUND; x++) {
            for (int z = -ROUND; z <= ROUND; z++) {
                if (Ground.ready(level, (middle.getX() >> 4) + x, (middle.getZ() >> 4) + z)) continue;
                if (System.nanoTime() - since > LONGEST_WAIT) throw new IllegalStateException("the land was not made in ten minutes");
                return false;
            }
        }
        return ++waited > 100; // what was just made settles first
    }

    /** The piece of the pack's land that prototypes/way-finding/real-land holds, put where it was in the author's world, on rock and in walls of rock. */
    private static BlockPos own(final ServerLevel level) {
        final Path file = FMLPaths.GAMEDIR.get().resolve("local").resolve("way-land").resolve("land.txt");
        if (!Files.exists(file)) return null;
        final List<String> lines;
        try {
            lines = Files.readAllLines(file);
        } catch (final IOException ex) {
            throw new IllegalStateException("the pack's land could not be read", ex);
        }
        final int[] head = Arrays.stream(lines.get(0).trim().split(" ")).mapToInt(Integer::parseInt).toArray();
        final int x0 = head[0];
        final int y0 = head[2];
        final int z0 = head[4];
        final Pattern run = Pattern.compile("(\\D)(\\d+)");
        for (int z = -1; z < lines.size(); z++) {
            final List<String> row = new ArrayList<>();
            if (z >= 0 && z < lines.size() - 1) for (final String c : lines.get(z + 1).trim().split(" ")) {
                if (c.charAt(0) == '=') for (int k = Integer.parseInt(c.substring(1)); k > 0; k--) row.add(row.get(row.size() - 1));
                else row.add(run.matcher(c).replaceAll(m -> Matcher.quoteReplacement(m.group(1).repeat(Integer.parseInt(m.group(2))))));
            }
            final int wide = head[1] - x0 + 1;
            for (int x = -1; x <= wide; x++) {
                final String column = x < 0 || x == wide || row.isEmpty() ? "#".repeat(head[3] - y0 + 9) : row.get(x);
                final LevelChunk chunk = level.getChunk(x0 + x >> 4, z0 + z >> 4);
                for (int y = -1; y < column.length(); y++) {
                    final BlockState state = switch (y < 0 ? '#' : column.charAt(y)) {
                        case '#' -> Blocks.STONE.defaultBlockState();
                        case '~' -> Blocks.WATER.defaultBlockState();
                        case '!' -> Blocks.MAGMA_BLOCK.defaultBlockState();
                        case 't' -> Blocks.BAMBOO.defaultBlockState();
                        case 'l' -> Blocks.OAK_LEAVES.defaultBlockState();
                        default -> null;
                    };
                    // into the section itself: no light, no neighbours, and nothing begins to flow
                    if (state != null) chunk.getSection(chunk.getSectionIndex(y0 + y)).setBlockState(x0 + x & 15, y0 + y & 15, z0 + z & 15, state, false);
                }
            }
        }
        for (int cx = x0 - 1 >> 4; cx <= head[1] + 1 >> 4; cx++) {
            for (int cz = z0 - 1 >> 4; cz <= z0 + lines.size() - 1 >> 4; cz++) Heightmap.primeHeightmaps(level.getChunk(cx, cz), EnumSet.of(Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES));
        }
        return new BlockPos((x0 + head[1]) / 2, 70, z0 + lines.size() / 2);
    }

    // ---- making cubes ----

    private static double at(final List<Long> nanos, final double share) {
        if (nanos.isEmpty()) return 0;
        final long[] sorted = nanos.stream().mapToLong(n -> n).sorted().toArray();
        return sorted[(int) Math.min(sorted.length - 1, sorted.length * share)] / 1e3;
    }

    private static double mean(final List<Long> nanos) {
        return nanos.stream().mapToLong(n -> n).average().orElse(0) / 1e3;
    }

    /** Says of a single thing that took long whether the machine collected its garbage meanwhile. */
    private void slow(final String what, final long nanos, final long gone) {
        if (nanos > 500_000) say("slow", spot.name, what, nanos / 1e6, collected() == gone ? "nothing collected" : "garbage collected");
    }

    private static long collected() {
        long n = 0;
        for (final GarbageCollectorMXBean g : COLLECTORS) n += g.getCollectionCount();
        return n;
    }

    /** The bare land as a creature with an area of 48 reads it, a chunk in a tick, each timed; and the surface asked over a place. Microseconds. */
    private void land() {
        final Surface surface = new Surface(middle.getX(), middle.getZ(), 48, null);
        final Bare bare = new Bare(level);
        final List<Long> chunks = new ArrayList<>();
        final StringBuilder begins = new StringBuilder();
        while (surface.unread() > 0) {
            final long gone = collected();
            final long t0 = System.nanoTime();
            surface.more(bare);
            chunks.add(System.nanoTime() - t0);
            slow("a chunk of bare land", chunks.getLast(), gone);
            if (chunks.size() <= 10) begins.append(String.format(Locale.ROOT, " %.0f", chunks.getLast() / 1e3));
        }
        double low = 0;
        final long t0 = System.nanoTime();
        for (int i = 0; i < 1000; i++) low += surface.lowest(middle.getX() + i % 40, middle.getZ() - i % 30);
        final long t = System.nanoTime() - t0;
        say("bare land", spot.name, chunks.size(), mean(chunks), at(chunks, 0.5), at(chunks, 1), t / 1e6, "begins" + begins, low / 1000);
    }

    /** Every cube round here, each timed: the first time this maker sees such land, and again. Microseconds. */
    private void cubes(final String pass) {
        final List<Long> mixed = new ArrayList<>();
        final List<Long> plain = new ArrayList<>();
        final List<Long> prints = new ArrayList<>();
        int rock = 0;
        int air = 0;
        long bytes = 0;
        int most = 0;
        final StringBuilder begins = new StringBuilder();
        for (int x = -ROUND; x <= ROUND; x++) {
            for (int z = -ROUND; z <= ROUND; z++) {
                final int cx = (middle.getX() >> 4) + x;
                final int cz = (middle.getZ() >> 4) + z;
                for (int cy = level.getMinSection(); cy < level.getMaxSection(); cy++) {
                    final long gone = collected();
                    final long t0 = System.nanoTime();
                    final Floors.Cube c = maker.make(cx, cy, cz);
                    final long t = System.nanoTime() - t0;
                    slow("a cube", t, gone);
                    all.put(SectionPos.asLong(cx, cy, cz), c);
                    if (pass.equals("again")) blocks.put(SectionPos.asLong(cx, cy, cz), level.getChunk(cx, cz).getSection(level.getSectionIndexFromSectionY(cy)).getStates().copy());
                    if (c == Floors.Cube.AIR) air++;
                    else if (c == Cubes.ROCK) rock++;
                    if (c == Floors.Cube.AIR || c == Cubes.ROCK) {
                        plain.add(t);
                        continue;
                    }
                    mixed.add(t);
                    if (mixed.size() <= 10) begins.append(String.format(Locale.ROOT, " %.0f", t / 1e3));
                    bytes += c.size();
                    most = Math.max(most, c.size());
                    final LevelChunkSection section = level.getChunk(cx, cz).getSection(level.getSectionIndexFromSectionY(cy));
                    final long t1 = System.nanoTime();
                    print.of(section);
                    prints.add(System.nanoTime() - t1);
                }
            }
        }
        say("cubes", spot.name, pass, mixed.size() + plain.size(), air, rock, mixed.size(), mean(mixed), at(mixed, 0.5), at(mixed, 0.99), at(mixed, 1), mean(plain), (double) bytes / Math.max(1, mixed.size()), most, mean(prints), at(prints, 0.99), all.size(), bytes);
        if (first && pass.equals("first")) say("first cubes", begins.toString().trim());
    }

    // ---- where from and where to ----

    /** One thing to look for. */
    private record Case(Body body, int far, boolean found, Search.Ask ask) {
    }

    private Floors map(final Search.Ask a) {
        final int x0 = ((int) Math.floor(Math.min(a.x0(), a.x1())) >> 4) - MARGIN;
        final int y0 = ((int) Math.floor(Math.min(a.y0(), a.y1())) >> 4) - MARGIN;
        final int z0 = ((int) Math.floor(Math.min(a.z0(), a.z1())) >> 4) - MARGIN;
        return new Floors(x0, y0, z0, ((int) Math.floor(Math.max(a.x0(), a.x1())) >> 4) + MARGIN - x0 + 1, ((int) Math.floor(Math.max(a.y0(), a.y1())) >> 4) + MARGIN - y0 + 1, ((int) Math.floor(Math.max(a.z0(), a.z1())) >> 4) + MARGIN - z0 + 1);
    }

    private Floors full(final Search.Ask a) {
        return full(all, a);
    }

    private Floors full(final Long2ObjectOpenHashMap<Floors.Cube> kept, final Search.Ask a) {
        final Floors m = map(a);
        for (int y = m.y0; y < m.y0 + m.high; y++) for (int z = m.z0; z < m.z0 + m.deep; z++) for (int x = m.x0; x < m.x0 + m.wide; x++) m.set(x, y, z, cube(kept, x, y, z));
        return m;
    }

    private Floors.Cube cube(final Long2ObjectOpenHashMap<Floors.Cube> kept, final int x, final int y, final int z) {
        final long key = SectionPos.asLong(x, y, z);
        Floors.Cube c = kept.get(key);
        if (c == null) kept.put(key, c = maker.make(x, y, z));
        return c;
    }

    /** The nearest place to that column where the body stands free: on the ground, or on some floor deep under it. */
    private Vec3 stands(final Body body, final int x, final int z, final Random random) {
        final double off = Math.ceil(body.wide) % 2 == 0 ? 0 : 0.5;
        for (int far = 0; far < 12; far += 2) {
            for (int i = 0; i < 8; i++) {
                final int px = x + (far == 0 ? 0 : random.nextInt(2 * far + 1) - far);
                final int pz = z + (far == 0 ? 0 : random.nextInt(2 * far + 1) - far);
                if (!Ground.ready(level, px >> 4, pz >> 4)) continue;
                int ground = Integer.MAX_VALUE;
                for (int dx = -4; dx <= 4; dx += 2) for (int dz = -4; dz <= 4; dz += 2) ground = Math.min(ground, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px + dx, pz + dz));
                final Floors column = new Floors(px >> 4, level.getMinSection(), pz >> 4, 1, level.getSectionsCount(), 1);
                for (int cy = level.getMinSection(); cy < level.getMaxSection(); cy++) column.set(px >> 4, cy, pz >> 4, cube(all, px >> 4, cy, pz >> 4));
                final List<Double> floors = new ArrayList<>();
                for (final int[] f : column.of(px, pz)) {
                    final double y = f[0] / 16.0;
                    if (f[1] < body.paces.get(0).high() * 16 || (spot.deep ? y > ground - 12 || y < level.getMinBuildHeight() + 8 : y < ground - 1)) continue;
                    final AABB box = new AABB(px + off - body.wide / 2, y, pz + off - body.wide / 2, px + off + body.wide / 2, y + body.paces.get(0).high(), pz + off + body.wide / 2).deflate(1e-3);
                    final BlockState under = level.getBlockState(BlockPos.containing(px, y - 0.01, pz));
                    if (!under.is(BlockTags.LOGS) && !under.is(BlockTags.LEAVES) && level.noBlockCollision(null, box) && !level.containsAnyLiquid(box)) floors.add(y);
                }
                if (!floors.isEmpty()) return new Vec3(px + off, floors.get(spot.deep ? random.nextInt(floors.size()) : 0), pz + off);
            }
        }
        return null;
    }

    private Search.Ask ask(final Body body, final int far, final Random random) {
        final Vec3 a = stands(body, middle.getX() + random.nextInt(31) - 15, middle.getZ() + random.nextInt(31) - 15, random);
        if (a == null) return null;
        final double way = random.nextDouble() * Math.PI * 2;
        final Vec3 b = stands(body, (int) Math.floor(a.x + Math.cos(way) * far), (int) Math.floor(a.z + Math.sin(way) * far), random);
        if (b == null || Math.abs(Math.hypot(b.x - a.x, b.z - a.z) - far) > 8) return null;
        return new Search.Ask(a.x, a.y, a.z, b.x, b.y, b.z);
    }

    // ---- searches ----

    /** One search, which goes on a little each tick; the cubes it wants are made at once, out of the same time. */
    private final class Run {
        final Case what;
        final Long2ObjectOpenHashMap<Floors.Cube> kept;
        Floors map;
        Search search;
        Search.Now now = Search.Now.LOOKS;
        Route route;
        int ticks;
        int asked;
        int made;
        long looks;
        long makes;
        long worst;
        long longest;

        Run(final Case what, final Long2ObjectOpenHashMap<Floors.Cube> kept) {
            this.what = what;
            this.kept = kept;
        }

        /** Whether it is done, after so many nanoseconds, or what it began in them. */
        boolean slice(final long most) {
            final long gone = collected();
            final long begun = System.nanoTime();
            long last = begun;
            if (search == null) {
                map = map(what.ask);
                search = new Search(map, what.body, what.ask);
            }
            do {
                if (now == Search.Now.WANTS) {
                    final int[] w = search.wants();
                    final int before = kept.size();
                    map.set(w[0], w[1], w[2], cube(kept, w[0], w[1], w[2]));
                    asked++;
                    made += kept.size() - before;
                    now = Search.Now.LOOKS;
                    final long t = System.nanoTime();
                    makes += t - last;
                    slow("a cube for a search", t - last, gone);
                    longest = Math.max(longest, t - last);
                    last = t;
                } else {
                    now = search.work(BIT);
                    if (now == Search.Now.DONE) route = search.route();
                    final long t = System.nanoTime();
                    looks += t - last;
                    slow("a bit of a search", t - last, gone);
                    longest = Math.max(longest, t - last);
                    last = t;
                }
            } while (now != Search.Now.DONE && last - begun < most);
            ticks++;
            worst = Math.max(worst, last - begun);
            return now == Search.Now.DONE;
        }
    }

    private static final class Sum {
        final List<Double> look = new ArrayList<>();
        final List<Double> make = new ArrayList<>();
        final List<Double> ticks = new ArrayList<>();
        double asked;
        double made;
        double places;
        int most;
        long worst;
        long longest;
        long bytes;
        long map;

        void add(final Run r) {
            look.add(r.looks / 1e6);
            make.add(r.makes / 1e6);
            ticks.add((double) r.ticks);
            asked += r.asked;
            made += r.made;
            places += r.search.looked();
            most = Math.max(most, r.search.looked());
            worst = Math.max(worst, r.worst);
            longest = Math.max(longest, r.longest);
            bytes = Math.max(bytes, r.search.size());
            map = Math.max(map, r.map.size());
        }

        static double mean(final List<Double> of) {
            return of.stream().mapToDouble(d -> d).average().orElse(0);
        }

        static double max(final List<Double> of) {
            return of.stream().mapToDouble(d -> d).max().orElse(0);
        }
    }

    private boolean measure() {
        maker = new Cubes(level);
        all = new Long2ObjectOpenHashMap<>();
        blocks = new Long2ObjectOpenHashMap<>();
        land();
        cubes("first");
        cubes("again");
        final List<BooleanSupplier> steps = new ArrayList<>();
        final List<Case> found = new ArrayList<>();
        for (final Body body : List.of(Bodies.leshy(), Bodies.humanoid(), Bodies.hound())) {
            for (final int far : FAR) {
                final Random random = new Random(far * 31L + body.name.hashCode());
                final List<Case> with = new ArrayList<>();
                final List<Case> without = new ArrayList<>();
                int none = 0;
                int tried = 0;
                for (int i = 0; i < 400 && tried < 40 && (with.size() < WITH || without.size() < WITHOUT); i++) {
                    final Search.Ask ask = ask(body, far, random);
                    if (ask == null) continue;
                    tried++;
                    final Run r = new Run(new Case(body, far, true, ask), all);
                    r.slice(Long.MAX_VALUE);
                    if (first) say("first search", spot.name, body.name, far, r.looks / 1e6, r.longest / 1e6, r.search.looked());
                    first = false;
                    if (!r.route.found()) none++;
                    if (r.route.found() && with.size() < WITH) with.add(r.what);
                    if (!r.route.found() && without.size() < WITHOUT) without.add(new Case(body, far, false, ask));
                }
                say("asks", spot.name, body.name, far, tried, none);
                for (final List<Case> of : List.of(with, without)) {
                    if (of.isEmpty()) continue;
                    for (final boolean full : new boolean[] {false, true}) searches(steps, of, full);
                }
                found.addAll(with);
            }
        }
        steps.add(() -> walks(found));
        crowd(steps);
        steps.add(() -> {
            force(false);
            all = null;
            blocks = null;
            maker = null;
            return true;
        });
        next(steps);
        return true;
    }

    /** One after another, each over as many ticks as its budget needs. */
    private void searches(final List<BooleanSupplier> steps, final List<Case> of, final boolean full) {
        final Sum sum = new Sum();
        final double budget = of.get(0).body.name.equals("leshy") ? BOSS : COMMON;
        for (final Case c : of) {
            final Run[] r = new Run[1];
            steps.add(() -> {
                if (r[0] == null) r[0] = new Run(c, full ? all : new Long2ObjectOpenHashMap<>());
                if (!r[0].slice((long) (budget * 1e6))) return false;
                if (r[0].route.found() == c.found) sum.add(r[0]);
                else say("changed", spot.name, c.body.name, from(c.ask)); // leaves decay and water flows meanwhile
                r[0] = null;
                return true;
            });
        }
        steps.add(() -> {
            final Case c = of.get(0);
            final int n = Math.max(1, sum.ticks.size());
            say("search", spot.name, c.body.name, c.far, c.found ? "way" : "none", full ? "kept" : "empty", sum.ticks.size(), sum.asked / n, sum.made / n, sum.places / n, sum.most, Sum.mean(sum.look), Sum.max(sum.look), Sum.mean(sum.make), Sum.max(sum.make), budget, Sum.mean(sum.ticks), Sum.max(sum.ticks), sum.worst / 1e6, sum.longest / 1e6, sum.bytes, sum.map);
            return true;
        });
    }

    // ---- many at once ----

    /**
     * Forty that begin in the same tick, through the server's own {@link Finder}: on land that nobody asked for yet, and again on
     * what it keeps by then. Then each takes its cubes anew tick after tick, as it will while it walks.
     */
    private void crowd(final List<BooleanSupplier> steps) {
        final List<Search.Ask> who = new ArrayList<>();
        final Random random = new Random(40);
        final Body body = Bodies.humanoid();
        for (int i = 0; i < 400 && who.size() < CROWD; i++) {
            final Search.Ask ask = ask(body, 40, random);
            if (ask != null) who.add(ask);
        }
        if (who.isEmpty()) return;
        final Finder finder = new Finder();
        final List<Finder.Seek> seeks = new ArrayList<>();
        for (final String land : List.of("empty", "kept")) {
            final List<Double> spent = new ArrayList<>();
            final List<Integer> answers = new ArrayList<>();
            steps.add(() -> {
                if (spent.isEmpty()) {
                    seeks.clear();
                    for (final Search.Ask ask : who) seeks.add(finder.seek(level, body, ask, 1, () -> false));
                }
                final int before = finder.waiting();
                final long gone = collected();
                final long begun = System.nanoTime();
                finder.tick(Long.MAX_VALUE);
                final long took = System.nanoTime() - begun;
                spent.add(took / 1e6);
                if (took > Finder.MOMENT + 200_000) say("slow", spot.name, "a tick of the crowd", took / 1e6, collected() == gone ? "nothing collected" : "garbage collected");
                for (int i = finder.waiting(); i < before; i++) answers.add(spent.size());
                if (finder.waiting() > 0) return false;
                final double[] sorted = spent.stream().mapToDouble(d -> d).sorted().toArray();
                final Land kept = finder.land(level);
                say("crowd", spot.name, who.size(), "one for all", land, spent.size(), answers.stream().mapToInt(i -> i).average().orElse(0), answers.get(answers.size() / 2), Sum.mean(spent), sorted[(int) (sorted.length * 0.99)], sorted[sorted.length - 1], spent.stream().mapToDouble(d -> d).sum(), kept.made, kept.again, kept.kept(), kept.size(), seeks.stream().mapToInt(Finder.Seek::looked).sum());
                return true;
            });
        }
        final List<Double> renews = new ArrayList<>();
        steps.add(() -> {
            final long begun = System.nanoTime();
            for (final Finder.Seek s : seeks) s.view.renew(() -> false);
            renews.add((System.nanoTime() - begun) / 1e6);
            if (renews.size() < 100) return false;
            say("renews", spot.name, seeks.size(), seeks.stream().mapToInt(s -> s.view.cubes()).average().orElse(0), Sum.mean(renews), Sum.max(renews));
            return true;
        });
    }

    // ---- going there ----

    /** A creature of the game with the body's box, never put into the world, moved by the game's own collisions; and the size it takes now. */
    private Mob goer;
    private EntityDimensions size;

    /** Goes every way that was found. */
    private boolean walks(final List<Case> of) {
        final Long2ObjectOpenHashMap<Floors.Cube> was = new Long2ObjectOpenHashMap<>(all);
        all.clear(); // the land may have changed since: leaves decay, and water and lava flow
        int there = 0;
        int again = 0;
        int bumps = 0;
        int inside = 0;
        int harmed = 0;
        int ticks = 0;
        int moves = 0;
        for (final Case c : of) {
            final Floors map = full(c.ask);
            goer = null;
            final Mob mob = EntityType.HUSK.create(level);
            mob.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(c.body.step);
            mob.setSilent(true);
            mob.setInvulnerable(true);
            goer = mob;
            fits(c.body, c.body.paces.get(0).high());
            mob.setPos(c.ask.x0(), c.ask.y0(), c.ask.z0());
            mob.setOnGround(true);
            double yaw = 0;
            double falls = 0;
            Search.Ask ask = c.ask;
            Follower f = null;
            int asks = 0;
            String end = "went on for ever";
            int rubs = 0;
            String where = "";
            for (int i = 0; i < 6000; i++) {
                if (f == null) {
                    final Search s = new Search(map, c.body, ask);
                    s.work(Integer.MAX_VALUE);
                    if (!s.route().found()) {
                        end = "then no way, " + s.route().why();
                        if (ask == c.ask) say("no way now", spot.name, c.body.name, c.far, changes(was, c));
                        break;
                    }
                    f = new Follower(map, c.body, ask, s.route());
                }
                final Follower.Now now = f.tick(mob.getX(), mob.getY(), mob.getZ(), yaw);
                if (now == Follower.Now.THERE) {
                    end = null;
                    break;
                }
                if (now == Follower.Now.ASKS) {
                    say("asks again", spot.name, c.body.name, f.why(), mob.position(), "from " + from(c.ask));
                    again++;
                    if (++asks > 5) {
                        end = "asked again and again, " + f.why();
                        break;
                    }
                    ask = new Search.Ask(mob.getX(), mob.getY(), mob.getZ(), c.ask.x1(), c.ask.y1(), c.ask.z1());
                    f = null;
                    continue;
                }
                ticks++;
                if (now == Follower.Now.CROSSES) {
                    final Leg leg = f.crossing();
                    mob.setPos(leg.x1(), leg.y1(), leg.z1());
                    mob.setOnGround(true);
                    falls = 0;
                    moves++;
                    f.crossed();
                    continue;
                }
                yaw = f.yaw();
                fits(c.body, f.pose().high());
                falls = (falls + 0.08) * 0.98;
                final double way = Math.toRadians(f.course());
                mob.move(MoverType.SELF, new Vec3(-Math.sin(way) * f.pace(), -falls, Math.cos(way) * f.pace()));
                mob.resetFallDistance();
                if (mob.onGround()) falls = 0;
                if (mob.horizontalCollision && ++rubs == 1) where = String.format(Locale.ROOT, "%s course %.0f pace %.3f %s", mob.position(), f.course(), f.pace(), near(mob));
                if (!level.noBlockCollision(mob, mob.getBoundingBox().deflate(1e-3)) && ++inside <= 3) say("inside", spot.name, c.body.name, mob.position(), mob.getBbHeight(), near(mob), "from " + from(c.ask));
                if (Cubes.harms(level, mob.blockPosition()) || mob.onGround() && Cubes.harms(level, BlockPos.containing(mob.position().add(0, -0.01, 0)))) {
                    if (++harmed <= 3) say("harmed", spot.name, c.body.name, level.getBlockState(mob.blockPosition()), level.getBlockState(mob.blockPosition().below()), mob.position(), "from " + from(c.ask));
                }
            }
            bumps += rubs;
            if (rubs > 5) say("bumps", spot.name, c.body.name, c.far, rubs, where, "from " + from(c.ask));
            if (end == null) there++;
            else say("lost", spot.name, c.body.name, c.far, end, mob.position(), "from " + from(c.ask));
        }
        goer = null;
        say("walks", spot.name, of.size(), there, again, bumps, inside, harmed, ticks, moves);
        return true;
    }

    /** Whether the land as it was still has that way, and which blocks along it are others now. */
    private String changes(final Long2ObjectOpenHashMap<Floors.Cube> was, final Case c) {
        final Search s = new Search(full(was, c.ask), c.body, c.ask);
        s.work(Integer.MAX_VALUE);
        if (!s.route().found()) return "none on the land as it was either, " + s.route().why();
        final Set<BlockPos> others = new LinkedHashSet<>();
        final double wide = c.body.wide / 2 + 1;
        for (final Leg leg : s.route().legs()) {
            final AABB box = new AABB(leg.x0(), leg.y0(), leg.z0(), leg.x1(), leg.y1(), leg.z1()).inflate(wide, 1, wide).expandTowards(0, c.body.paces.get(0).high(), 0);
            for (final BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                if (before(p) != null && before(p) != level.getBlockState(p)) others.add(p.immutable());
            }
        }
        final StringBuilder t = new StringBuilder("the land as it was has one, and " + others.size() + " blocks along it are others now:");
        others.stream().limit(6).forEach(p -> t.append(' ').append(p.toShortString()).append(' ').append(before(p)).append(" -> ").append(level.getBlockState(p)).append(';'));
        return t.toString();
    }

    private BlockState before(final BlockPos p) {
        final PalettedContainer<BlockState> c = blocks.get(SectionPos.asLong(p));
        return c == null ? null : c.get(p.getX() & 15, p.getY() & 15, p.getZ() & 15);
    }

    /** What the body touches, but for the ground it stands on. */
    private String near(final Mob mob) {
        final StringBuilder s = new StringBuilder();
        final AABB box = mob.getBoundingBox();
        for (final BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX - 0.1, box.minY + 0.01, box.minZ - 0.1), BlockPos.containing(box.maxX + 0.1, box.maxY, box.maxZ + 0.1))) {
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) s.append(p.toShortString()).append(' ').append(level.getBlockState(p)).append("; ");
        }
        return s.toString();
    }

    private static String from(final Search.Ask a) {
        return String.format(Locale.ROOT, "%.1f %.2f %.1f to %.1f %.2f %.1f", a.x0(), a.y0(), a.z0(), a.x1(), a.y1(), a.z1());
    }

    private void fits(final Body body, final double high) {
        if (goer.getBbWidth() == (float) body.wide && goer.getBbHeight() == (float) high) return;
        size = EntityDimensions.scalable((float) body.wide, (float) high);
        goer.refreshDimensions();
    }
}
