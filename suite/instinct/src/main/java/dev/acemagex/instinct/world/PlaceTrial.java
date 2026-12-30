package dev.acemagex.instinct.world;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.Haunt;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * How a guardian file fares in a real world (test switch only): {@code /instinct test real-places <file> <places>} goes through the squares
 * about the world's beginning as {@link Places} would, has the land of each place made whose middle lies in the file's biomes, and
 * logs what is against it. {@code /instinct test real-squares <file> <squares>} takes every place of a square until one is good, which is
 * how rare a guardian is. Each line begins with {@code [instinct-places]}. It puts no guardian anywhere.
 */
final class PlaceTrial {
    private static final Logger LOG = LogUtils.getLogger();
    /** Ticks that the land of one place may take to be made. */
    private static final int LONGEST = 2400;
    /** How much less of its land may seem to be in the biomes before that land is made: the biome at the ground can be another one. */
    private static final double DOUBT = 0.15;

    private final Minds minds;
    private final Deque<int[]> next = new ArrayDeque<>();
    /** Squares to go through whole; the one under way, how many places of it were good before; how many are done, and how many have a good place. */
    private final Deque<int[]> squares = new ArrayDeque<>();
    private int[] in;
    private int goodBefore;
    private int through;
    private int had;
    private Trees.Haunted by;
    private ServerLevel level;
    private int[] at;
    private Judging now;
    private int waited;
    private int looked;
    private int good;
    private long took;
    private long most;
    /** Collections of garbage in the ticks that took ten times as long as they may, and how many such ticks there were. */
    private long swept;
    private int slow;

    PlaceTrial(final Minds minds) {
        this.minds = minds;
    }

    void register(final IEventBus game) {
        game.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(2))
                .then(Commands.literal("test")
                        .then(Commands.literal("real-places").then(Commands.argument("file", ResourceLocationArgument.id()).then(Commands.argument("places", IntegerArgumentType.integer(1, 500)).executes(c -> starts(c, "places")))))
                        .then(Commands.literal("real-squares").then(Commands.argument("file", ResourceLocationArgument.id()).then(Commands.argument("squares", IntegerArgumentType.integer(1, 100)).executes(c -> starts(c, "squares"))))))));
        game.addListener(ServerTickEvent.Post.class, e -> tick());
        game.addListener(ServerStoppingEvent.class, e -> {
            next.clear();
            squares.clear();
            at = null;
            in = null;
        });
    }

    private int starts(final CommandContext<CommandSourceStack> c, final String what) {
        final ResourceLocation file = ResourceLocationArgument.getId(c, "file");
        final Trees.Haunted named = minds.trees.haunts().stream().filter(h -> h.name().equals(file)).findFirst().orElse(null);
        if (named == null || at != null || in != null || !next.isEmpty() || !squares.isEmpty()) {
            LOG.info("[instinct-places] done: nothing, for {}", named == null ? "there is no file " + file : "it is under way");
            return 0;
        }
        by = named;
        level = c.getSource().getServer().overworld();
        looked = 0;
        good = 0;
        took = 0;
        most = 0;
        swept = 0;
        slow = 0;
        through = 0;
        had = 0;
        final int many = IntegerArgumentType.getInteger(c, what);
        if (what.equals("places")) begins(many);
        else for (int ring = 2; squares.size() < many; ring++) for (final int[] s : ring(ring)) if (squares.size() < many) squares.add(s);
        return 1;
    }

    /** The square under way is done with, and the places of the next one are thought of. */
    private void turns() {
        if (in != null) {
            through++;
            if (good > goodBefore) had++;
            LOG.info("[instinct-places] square {}, {}: {}; that is {} of {} squares, with {} places looked at", in[0], in[1], good > goodBefore ? "has one" : "has none", had, through, looked);
            in = null;
            if (squares.isEmpty()) LOG.info("[instinct-places] done: {} of {} squares have a good place; {} looked at, {} ms each, {} ms at the most in a tick; {} ticks took over {} ms, {} of them with a collection of garbage", had, through, looked, looked == 0 ? 0 : took / looked / 1_000_000, most / 1e6, slow, 10 * Places.TIME / 1e6, swept);
        }
        in = squares.poll();
        if (in == null) return;
        goodBefore = good;
        final Haunt h = by.haunt();
        final double radius = minds.trees.of(by).tree().area.get("radius");
        final Judging.Named<Biome> biomes = Judging.Named.of(Registries.BIOME, h.biomes);
        final int[] places = h.middles(level.getSeed(), Math.floorDiv(level.getSharedSpawnPos().getX(), h.square) + in[0], Math.floorDiv(level.getSharedSpawnPos().getZ(), h.square) + in[1], radius);
        for (int i = 0; i < places.length; i += 2) if (share(biomes, places[i], places[i + 1], radius) >= h.biomeShare - DOUBT) next.add(new int[] {places[i], places[i + 1]});
    }

    /** About which share of the land there lies in the biomes, asked before that land is made. */
    private double share(final Judging.Named<Biome> biomes, final int x, final int z, final double radius) {
        int of = 0;
        int within = 0;
        for (int dx = -(int) radius; dx <= radius; dx += 12) for (int dz = -(int) radius; dz <= radius; dz += 12) {
            if (dx * dx + dz * dz > radius * radius) continue;
            of++;
            if (biomes.has(level.getUncachedNoiseBiome(x + dx >> 2, level.getSeaLevel() + 8 >> 2, z + dz >> 2))) within++;
        }
        return (double) within / of;
    }

    /** The squares in rings about the beginning, and of each the first two places in its biomes. */
    private void begins(final int most) {
        final int square = by.haunt().square;
        final double radius = minds.trees.of(by).tree().area.get("radius");
        final int bx = Math.floorDiv(level.getSharedSpawnPos().getX(), square);
        final int bz = Math.floorDiv(level.getSharedSpawnPos().getZ(), square);
        final Judging.Named<Biome> biomes = Judging.Named.of(Registries.BIOME, by.haunt().biomes);
        int thought = 0;
        int squares = 0;
        for (int ring = 2; next.size() < most && ring < 12; ring++) {
            for (final int[] s : ring(ring)) {
                if (next.size() >= most) break;
                squares++;
                final int[] places = by.haunt().middles(level.getSeed(), bx + s[0], bz + s[1], radius);
                int of = 0;
                for (int i = 0; i < places.length && of < 2; i += 2) {
                    thought++;
                    if (!biomes.has(level.getUncachedNoiseBiome(places[i] >> 2, level.getSeaLevel() + 8 >> 2, places[i + 1] >> 2))) continue;
                    next.add(new int[] {places[i], places[i + 1]});
                    of++;
                }
            }
        }
        LOG.info("[instinct-places] {} places in the biomes of {}, of {} thought of in {} squares", next.size(), by.file(), thought, squares);
    }

    private static List<int[]> ring(final int far) {
        final List<int[]> out = new ArrayList<>();
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) if (Math.max(Math.abs(x), Math.abs(z)) == far) out.add(new int[] {x, z});
        return out;
    }

    private void tick() {
        if (at == null) {
            at = next.poll();
            if (at == null) {
                if (in != null || !squares.isEmpty()) turns();
                return;
            }
            waited = 0;
            force(true);
            now = new Judging(level, by, minds.trees.of(by), minds.finder, at[0], at[1], in == null);
        }
        if (!now.ready()) {
            if (++waited > LONGEST) ends("its land is not made after " + LONGEST + " ticks");
            return;
        }
        final long sweeps = sweeps();
        final long before = now.took;
        final boolean done = now.go(System::nanoTime, System.nanoTime() + Places.TIME);
        if (now.took - before > 10 * Places.TIME) {
            slow++;
            if (sweeps() > sweeps) swept++;
        }
        if (!done) return;
        looked++;
        if (now.against.isEmpty()) {
            good++;
            if (in != null) next.clear();
        }
        took += now.took;
        most = Math.max(most, now.most);
        ends((now.against.isEmpty() ? "good" : "against it: " + String.join("; ", now.against)) + " | " + String.join("; ", now.says));
    }

    private static long sweeps() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionCount).sum();
    }

    private void ends(final String what) {
        LOG.info("[instinct-places] {}, {}: {}", at[0], at[1], what);
        force(false);
        at = null;
        now = null;
        if (in == null && next.isEmpty()) LOG.info("[instinct-places] done: {} looked at, {} good, {} ms each, {} ms at the most in a tick; {} ticks took over {} ms, {} of them with a collection of garbage", looked, good, looked == 0 ? 0 : took / looked / 1_000_000, most / 1e6, slow, 10 * Places.TIME / 1e6, swept);
    }

    /** The chunks of its land: one that is held brings two more each way with it. */
    private void force(final boolean on) {
        final int far = (int) Math.ceil(now == null ? minds.trees.of(by).tree().area.get("radius") + 16 : now.wide());
        for (int cx = at[0] - far >> 4; cx <= at[0] + far >> 4; cx++) for (int cz = at[1] - far >> 4; cz <= at[1] + far >> 4; cz++) level.setChunkForced(cx, cz, on);
    }
}
