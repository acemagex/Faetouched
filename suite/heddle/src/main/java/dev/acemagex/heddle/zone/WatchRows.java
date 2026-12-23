package dev.acemagex.heddle.zone;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.WatchRequest;
import dev.acemagex.heddle.api.ZoneDisturbance;
import dev.acemagex.heddle.api.ZoneWatch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.slf4j.Logger;

/**
 * The zone watch's server rows (0.18.1, B-202), under the test switch: {@code /heddle test row <name>}, for a bare server.
 * Each watches a box far from the spawn chunks, held loaded only by the row's own forced chunks, and logs
 * {@code [heddle-test] <name> ok} or {@code [heddle-test] <name> FAIL <why>}, which the console rows in
 * {@code suite/heddle/testing/world.json} wait for. The rows ask whether a chunk is there without taking a ticket
 * ({@link ZoneWatchesImpl#loadedState}'s way), or they would keep it loaded themselves. One row at a time. Internal: test only.
 */
public final class WatchRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation OWNER = ResourceLocation.fromNamespaceAndPath("heddle", "test_watch_rows");
    private static final int SPAN = 56;
    /**
     * watch-unloads: 56 x 2 x 8, a plot of 896 positions, read through every tick. Its layer must stay within the budget of
     * 1,024 a tick: a ticket lasts one tick, so in a wider box each chunk is read too seldom to be kept, and the old read passes.
     */
    private static final int[] SMALL = {2, 8};
    /** watch-catches-up: 56 x 16 x 56, about 49 ticks a round, so a change can be missed before its chunk unloads again. */
    private static final int[] BIG = {16, SPAN};
    /** How long the chunks may take to load, and to unload once nothing forces them. */
    private static final int LOAD_TICKS = 600;
    private static final int UNLOAD_TICKS = 600;
    /** How long the unloaded zone is watched for a chunk coming back: past many full checks of the plot. */
    private static final int AWAY_TICKS = 100;
    /** Past two full checks of the box. */
    private static final int HEAR_TICKS = 120;
    private static final int TRIES = 8;
    /**
     * A row says ok only once its zone has been let go and gone for this long: a server told to stop while chunks just let go
     * are still held by a generation step spins for ever in {@code ChunkMap.processUnloads} (the game's own fault, seen with no
     * watch at all, B-202), and the console stops the server right after the last row.
     */
    private static final int SETTLE_TICKS = 100;

    /** Something to wait for, at most {@code limit} ticks; {@code what} says what did not happen. */
    private record Step(String what, int limit, BooleanSupplier done) { }

    private final ZoneWatchesImpl watches;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final List<ZoneDisturbance> heard = new ArrayList<>();
    private String row;
    private ServerLevel level;
    private BoundingBox box;
    private ZoneWatch watch;
    private BlockState put;
    private int age;
    private int away;
    private int gone;

    public WatchRows(final ZoneWatchesImpl watches) {
        this.watches = watches;
    }

    /** Joins {@code /heddle}, whose own commands are registered before it. */
    public void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("watch-unloads").executes(c -> start(c.getSource(), "watch-unloads", 4096, SMALL)))
                        .then(Commands.literal("watch-catches-up").executes(c -> start(c.getSource(), "watch-catches-up", 8192, BIG))))));
    }

    private int start(final CommandSourceStack source, final String name, final int x, final int[] tallAndDeep) {
        if (row != null) {
            LOG.info("[heddle-test] {} FAIL row {} is still running", name, row);
            return 0;
        }
        row = name;
        level = source.getServer().overworld();
        final int y = level.getMinBuildHeight();
        box = new BoundingBox(x, y, 0, x + SPAN - 1, y + tallAndDeep[0] - 1, tallAndDeep[1] - 1);
        heard.clear();
        steps.clear();
        age = 0;
        away = 0;
        gone = 0;
        try {
            force(true);
        } catch (final RuntimeException ex) {
            // without this the row would have no steps, and say ok
            LOG.error("Heddle: row {} threw as it began", row, ex);
            LOG.info("[heddle-test] {} FAIL threw {}", row, ex.toString());
            end();
            return 0;
        }
        steps.add(new Step("the forced chunks did not load", LOAD_TICKS, () -> {
            if (present() < chunks()) return false;
            watch = watches.watch(new WatchRequest(OWNER, level, box, heard::add));
            return true;
        }));
        if (name.equals("watch-unloads")) unloads();
        else catchesUp();
        return 1;
    }

    /** The watch hears a change, then its chunks unload once nothing else holds them, and it does not bring them back. */
    private void unloads() {
        final BlockPos changed = new BlockPos(box.minX() + 20, box.minY() + 1, 4);
        steps.add(new Step("a block could not be changed", 1, () -> change(changed)));
        steps.add(new Step("a change in the loaded zone was not heard", HEAR_TICKS, () -> {
            if (heard.isEmpty()) return false;
            force(false);
            return true;
        }));
        steps.add(new Step("the zone stayed loaded under its watch, with nothing else holding it", UNLOAD_TICKS, () -> present() == 0));
        steps.add(new Step("a chunk came back while the zone was watched", AWAY_TICKS + 1, () -> present() == 0 && ++away >= AWAY_TICKS));
        steps.add(new Step("the watch heard more than the one change", 1, () -> heard.size() == 1));
    }

    /**
     * A change made while the zone is away is heard when it loads again. The change itself loads its chunk for a moment,
     * when the watch's round may see it; then it was heard at once, which says nothing here, and another position is tried.
     */
    private void catchesUp() {
        steps.add(new Step("", 1, () -> {
            force(false);
            return true;
        }));
        steps.add(new Step("the zone did not unload", UNLOAD_TICKS, () -> present() == 0));
        attempt(1);
    }

    private void attempt(final int attempt) {
        final BlockPos pos = new BlockPos(box.minX() + 5 * attempt, box.minY() + 8, 5 * attempt);
        steps.add(new Step("a block could not be changed", 1, () -> {
            heard.clear();
            return change(pos);
        }));
        steps.add(new Step("the zone did not unload after a change", UNLOAD_TICKS, () -> {
            if (present() > 0) return false;
            if (heard.isEmpty()) {
                force(true);
                steps.add(new Step("the change made while the zone was unloaded was not heard once it loaded", LOAD_TICKS + HEAR_TICKS, () -> !heard.isEmpty()));
                steps.add(new Step("not heard once, at its place, as what was put there", 1,
                        () -> heard.size() == 1 && heard.get(0).pos().equals(pos) && heard.get(0).found() == put));
            } else if (attempt < TRIES) {
                attempt(attempt + 1);
            } else {
                steps.add(new Step("every change was heard before its chunk unloaded, so the row shows nothing", 1, () -> false));
            }
            return true;
        }));
    }

    /** Changes a block with no neighbour updates, so only the watch's own check can find it; never to what a run before left. */
    private boolean change(final BlockPos pos) {
        put = (level.getBlockState(pos).is(Blocks.GOLD_BLOCK) ? Blocks.IRON_BLOCK : Blocks.GOLD_BLOCK).defaultBlockState();
        return level.setBlock(pos, put, Block.UPDATE_CLIENTS);
    }

    /** Each server tick, after the watches' own. */
    public void tick() {
        if (row == null) return;
        final Step s = steps.peek();
        try {
            if (s == null) {
                if (watch != null) letGo();
                if (present() > 0) {
                    gone = 0;
                    if (++age >= UNLOAD_TICKS) {
                        LOG.info("[heddle-test] {} FAIL the zone did not unload once the watch had ended", row);
                        end();
                    }
                } else if (++gone >= SETTLE_TICKS) {
                    LOG.info("[heddle-test] {} ok", row);
                    end();
                }
            } else if (s.done().getAsBoolean()) {
                steps.remove(s);
                age = 0;
            } else if (++age >= s.limit()) {
                LOG.info("[heddle-test] {} FAIL {} ({} of {} chunks loaded, {} changes heard)", row, s.what(), present(), chunks(), heard.size());
                end();
            }
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: row {} threw", row, ex);
            LOG.info("[heddle-test] {} FAIL threw {}", row, ex.toString());
            end();
        }
    }

    private void letGo() {
        if (watch != null) watch.stop();
        force(false);
        watch = null;
    }

    private void end() {
        letGo();
        row = null;
        steps.clear();
    }

    private void force(final boolean on) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.setChunkForced(x, z, on);
    }

    private int chunks() {
        return ((box.maxX() >> 4) - (box.minX() >> 4) + 1) * ((box.maxZ() >> 4) - (box.minZ() >> 4) + 1);
    }

    /** How many of the zone's chunks are there now, asked without a ticket. */
    private int present() {
        int n = 0;
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) if (level.getChunkSource().getChunkNow(x, z) != null) n++;
        }
        return n;
    }
}
