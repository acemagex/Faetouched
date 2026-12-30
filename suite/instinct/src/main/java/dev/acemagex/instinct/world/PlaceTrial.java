package dev.acemagex.instinct.world;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.logging.LogUtils;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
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
 * logs what is against it. Each line begins with {@code [instinct-places]}. It puts no guardian anywhere.
 */
final class PlaceTrial {
    private static final Logger LOG = LogUtils.getLogger();
    /** Ticks that the land of one place may take to be made. */
    private static final int LONGEST = 2400;

    private final Minds minds;
    private final Deque<int[]> next = new ArrayDeque<>();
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
                .then(Commands.literal("test").then(Commands.literal("real-places").then(Commands.argument("file", ResourceLocationArgument.id()).then(Commands.argument("places", IntegerArgumentType.integer(1, 500)).executes(c -> {
                    final ResourceLocation file = ResourceLocationArgument.getId(c, "file");
                    by = minds.trees.haunts().stream().filter(h -> h.name().equals(file)).findFirst().orElse(null);
                    if (by == null || at != null || !next.isEmpty()) {
                        LOG.info("[instinct-places] done: nothing, for {}", by == null ? "there is no file " + file : "it is under way");
                        return 0;
                    }
                    level = c.getSource().getServer().overworld();
                    begins(IntegerArgumentType.getInteger(c, "places"));
                    return 1;
                })))))));
        game.addListener(ServerTickEvent.Post.class, e -> tick());
        game.addListener(ServerStoppingEvent.class, e -> {
            next.clear();
            at = null;
        });
    }

    /** The squares in rings about the beginning, and of each the first two places in its biomes. */
    private void begins(final int most) {
        looked = 0;
        good = 0;
        took = 0;
        this.most = 0;
        swept = 0;
        slow = 0;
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
            if (at == null) return;
            waited = 0;
            force(true);
            now = new Judging(level, by, minds.trees.of(by), minds.finder, at[0], at[1], true);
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
        if (now.against.isEmpty()) good++;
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
        if (next.isEmpty()) LOG.info("[instinct-places] done: {} looked at, {} good, {} ms each, {} ms at the most in a tick; {} ticks took over {} ms, {} of them with a collection of garbage", looked, good, looked == 0 ? 0 : took / looked / 1_000_000, most / 1e6, slow, 10 * Places.TIME / 1e6, swept);
    }

    /** The chunks of its land: one that is held brings two more each way with it. */
    private void force(final boolean on) {
        final int far = (int) Math.ceil(now == null ? minds.trees.of(by).tree().area.get("radius") + 16 : now.wide());
        for (int cx = at[0] - far >> 4; cx <= at[0] + far >> 4; cx++) for (int cz = at[1] - far >> 4; cz <= at[1] + far >> 4; cz++) level.setChunkForced(cx, cz, on);
    }
}
