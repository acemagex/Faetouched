package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * The server rows of the kept land and the shared budget (test switch only), each on a passage of stone high over the ground:
 * {@code /instinct test way-kept}, {@code way-edge} and {@code way-crowd}. They look for ways through a {@link Finder} of their own, whose
 * clock goes on by {@link #LOOK} each time somebody looks at it: so a row says the same on every computer.
 */
final class LandRows {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int Y = 208;
    /** Ticks a look may take before a row gives up on it. */
    private static final int LONGEST = 400;
    private static final int CROWD = 40;
    /** What each look at the clock is worth, in nanoseconds, and how much a tick may go over its sum: some looks. */
    private static final long LOOK = 10_000;
    private static final long OVER = 5 * LOOK;

    /** What a row is still to do: each step is called every tick until it answers "", or what is wrong; null to be called again. */
    private final Deque<Supplier<String>> steps = new ArrayDeque<>();
    private String row = "";
    private Finder finder;
    private ServerLevel level;
    /** The corner of the chunk that the passage begins in. */
    private BlockPos o;
    private int waited;
    private long clock;
    /** What is left of a tick for the looks, and what they took of the last one. */
    private long left;
    private long spent;

    void register(final IEventBus game) {
        game.addListener(RegisterCommandsEvent.class, e -> {
            for (final String name : List.of("way-kept", "way-edge", "way-crowd")) {
                e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(2)).then(Commands.literal("test").then(Commands.literal(name).executes(c -> {
                    if (!steps.isEmpty()) return 0;
                    begin(c.getSource().getServer().overworld(), name);
                    return 1;
                }))));
            }
        });
        game.addListener(ServerTickEvent.Post.class, e -> {
            if (steps.isEmpty()) return;
            spent = finder.tick(left);
            String said;
            try {
                said = steps.peek().get();
                if (said == null && ++waited > LONGEST) said = "a step took more than " + LONGEST + " ticks, " + steps.size() + " were left";
            } catch (final RuntimeException ex) {
                LOG.error("Instinct: row {} threw", row, ex);
                said = "threw " + ex;
            }
            if (said == null) return;
            waited = 0;
            if (said.isEmpty()) steps.poll();
            else steps.clear();
            if (!steps.isEmpty()) return;
            LOG.info("[instinct-test] {} {}", row, said.isEmpty() ? "ok" : "FAIL " + said);
            finder.clear();
            clear();
            Settings.back();
        });
        game.addListener(ServerStoppingEvent.class, e -> {
            steps.clear();
            Settings.back();
        });
    }

    private void begin(final ServerLevel on, final String name) {
        level = on;
        row = name;
        waited = 0;
        finder = new Finder(() -> clock += LOOK);
        left = Long.MAX_VALUE;
        o = new BlockPos(((level.getSharedSpawnPos().getX() >> 4) + 100) << 4, Y, ((level.getSharedSpawnPos().getZ() >> 4) + 80) << 4);
        level.setChunkForced(o.getX() >> 4, o.getZ() >> 4, true);
        steps.add(() -> Ground.ready(level, (o.getX() >> 4) + 2, o.getZ() >> 4) ? "" : null); // a chunk that is held brings two more each way with it
        steps.add(() -> {
            clear();
            fill(0, -1, 5, 47, 3, 9, Blocks.STONE.defaultBlockState());
            fill(1, 0, 6, 47, 2, 8, Blocks.AIR.defaultBlockState()); // shut in the west, open in the east, where the land that is loaded ends
            return "";
        });
        try {
            switch (name) {
                case "way-kept" -> kept();
                case "way-edge" -> edge();
                default -> crowd();
            }
        } catch (final RuntimeException ex) {
            steps.addFirst(() -> "threw before it began, " + ex);
        }
        steps.add(() -> {
            level.setChunkForced(o.getX() >> 4, o.getZ() >> 4, false);
            return "";
        });
    }

    private void clear() {
        fill(0, -1, 5, 47, 3, 9, Blocks.AIR.defaultBlockState());
    }

    private void fill(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1, final BlockState with) {
        for (final BlockPos p : BlockPos.betweenClosed(o.offset(x0, y0, z0), o.offset(x1, y1, z1))) level.setBlock(p, with, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private Finder.Seek look(final double from, final double to) {
        return finder.seek(level, Bodies.humanoid(), new Search.Ask(o.getX() + from, Y, o.getZ() + 7.5, o.getX() + to, Y, o.getZ() + 7.5), 1, () -> false);
    }

    /** Looks for a way through the passage, until it has its answer. */
    private void asks(final String when, final boolean found) {
        final Finder.Seek[] s = new Finder.Seek[1];
        steps.add(() -> {
            if (s[0] == null) s[0] = look(3.5, 13.5);
            if (!s[0].done()) return null;
            return s[0].route().found() == found ? "" : when + ": " + (found ? "no way, " + s[0].route().why() : "a way, " + s[0].route().legs());
        });
    }

    /** A band across the passage, laid into the section itself: no neighbour, no light and nobody else hears of it. */
    private void band(final BlockState with) {
        final LevelChunk chunk = level.getChunk(o.getX() >> 4, o.getZ() >> 4);
        for (int y = 0; y <= 2; y++) for (int z = 6; z <= 8; z++) chunk.getSection(chunk.getSectionIndex(Y + y)).setBlockState(8, Y + y & 15, z, with, false);
    }

    private void rest(final int ticks) {
        steps.add(() -> waited >= ticks ? "" : null);
    }

    /** Land is made once and kept, and made anew once its blocks are others: also in the map of whoever looked before. */
    private void kept() {
        final int[] made = new int[1];
        final Land.View[] old = new Land.View[1];
        asks("an open passage", true);
        steps.add(() -> {
            made[0] = finder.land(level).made;
            old[0] = finder.land(level).view(new Search.Ask(o.getX() + 3.5, Y, o.getZ() + 7.5, o.getX() + 13.5, Y, o.getZ() + 7.5));
            old[0].fill();
            made[0] = finder.land(level).made;
            return "";
        });
        rest(Land.SURE + 1);
        asks("the same passage again", true);
        steps.add(() -> finder.land(level).made == made[0] ? "" : finder.land(level).made - made[0] + " cubes were made anew, and no block had changed");
        steps.add(() -> {
            band(Blocks.STONE.defaultBlockState());
            return "";
        });
        for (int i = 0; i < 2 * Land.SURE + 1; i++) {
            steps.add(() -> {
                old[0].renew(() -> false);
                return "";
            });
        }
        asks("walled up", false);
        steps.add(() -> {
            final Search s = new Search(old[0].map, Bodies.humanoid(), new Search.Ask(o.getX() + 3.5, Y, o.getZ() + 7.5, o.getX() + 13.5, Y, o.getZ() + 7.5));
            if (s.work(Integer.MAX_VALUE) != Search.Now.DONE) return "a map that was full lacks a cube";
            if (s.route().found()) return "whoever had a map before the wall was built goes through the wall";
            return finder.land(level).again == 1 ? "" : finder.land(level).again + " cubes were made anew for a wall in one";
        });
        steps.add(() -> {
            band(Blocks.AIR.defaultBlockState());
            return "";
        });
        rest(Land.SURE + 1);
        asks("opened again", true);
        steps.add(() -> {
            band(Blocks.LAVA.defaultBlockState()); // nothing that a body runs against
            return "";
        });
        rest(Land.SURE + 1);
        asks("lava in it", false);
    }

    /** Land that is not loaded is where the way ends, and looking there loads none of it. */
    private void edge() {
        final int x = (o.getX() >> 4) + 3;
        final int z = o.getZ() >> 4;
        final Finder.Seek[] s = new Finder.Seek[1];
        steps.add(() -> {
            if (s[0] == null) {
                if (Ground.ready(level, x, z)) return "the chunk past the end is loaded: the row shows nothing";
                s[0] = look(3.5, 60.5);
            }
            if (!s[0].done()) return null;
            if (s[0].route().why() != Route.Why.NOT_LOADED) return "it ended with " + s[0].route().why() + " and not at the land that is not loaded";
            if (s[0].view.map.get(x, Y >> 4, z) != Floors.Cube.GONE) return "it never asked for the land that is not loaded";
            return Ground.ready(level, x, z) ? "looking there loaded it" : "";
        });
        rest(20); // a chunk that was asked for would be there by then
        steps.add(() -> Ground.ready(level, x, z) ? "looking there had it loaded" : "");
    }

    /** Forty that ask at once: together they take no more of a tick than there is, one short turn if nothing is left, and everyone has an answer. */
    private void crowd() {
        final List<Finder.Seek> all = new ArrayList<>();
        final List<Long> took = new ArrayList<>();
        final int[] looked = new int[1];
        steps.add(() -> {
            fill(12, 0, 6, 12, 2, 8, Blocks.STONE.defaultBlockState()); // no way leads through: those looks are the long ones
            for (int i = 0; i < CROWD; i++) all.add(look(i % 2 == 0 ? 3.5 : 14.5, i % 2 == 0 ? 40.5 : 44.5));
            left = 0;
            return "";
        });
        steps.add(() -> {
            if (spent > OVER) return "nothing of the tick was left, and they took " + spent + " ns";
            if (waited < 4) return null;
            left = Long.MAX_VALUE;
            return "";
        });
        steps.add(() -> {
            took.add(spent);
            if (spent > Finder.MOMENT + OVER) return "together they took " + spent + " ns of a tick";
            final long open = all.stream().filter(s -> !s.done()).count();
            if (open != finder.waiting()) return open + " are not done and " + finder.waiting() + " wait in the line";
            if (open > 0) return null;
            for (int i = 0; i < CROWD; i++) {
                if (all.get(i).route().found() == (i % 2 == 0)) return "number " + i + " ended with " + all.get(i).route().why();
                looked[0] += all.get(i).looked();
            }
            LOG.info("[instinct-test] {} looked at {} places in {} ticks", row, looked[0], took.size());
            return took.size() < 2 ? "all " + CROWD + " had their answers in one tick, after " + looked[0] + " places" : "";
        });
        final long[] most = new long[1];
        steps.add(() -> {
            Settings.tries(3, 1); // the server gives them three times as much of a tick
            for (int i = 0; i < CROWD; i++) look(i % 2 == 0 ? 3.5 : 14.5, i % 2 == 0 ? 40.5 : 44.5);
            return "";
        });
        steps.add(() -> {
            most[0] = Math.max(most[0], spent);
            if (spent > 3 * Finder.MOMENT + OVER) return "with 3 ms of a tick they took " + spent + " ns";
            if (finder.waiting() > 0) return null;
            return most[0] > 2 * Finder.MOMENT ? "" : "with 3 ms of a tick they took no more than " + most[0] + " ns";
        });
    }
}
