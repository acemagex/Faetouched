package dev.acemagex.heddle.hold;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.HoldLimit;
import dev.acemagex.heddle.api.HoldListener;
import dev.acemagex.heddle.api.HoldRequest;
import dev.acemagex.heddle.api.HoldView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.slf4j.Logger;

/**
 * The chunk holds' server rows (0.22.0), under the test switch: {@code /heddle test row <name>}, for a bare server with
 * nobody on it. Each answers {@code [heddle-test] <name> ok} or {@code [heddle-test] <name> FAIL <why>}, which
 * {@code suite/heddle/testing/world.json} waits for, and lets go of every hold it made. {@code hold-restart-before} and
 * {@code hold-restart-after} are one test over a stop and a start ({@code world-again.json}); in between, this class asks
 * again for its saved holds as their chunks load, as a block entity would. One row at a time. Internal: test only.
 */
public final class HoldRows implements HoldListener {

    public static final ResourceLocation SERVICE = ResourceLocation.fromNamespaceAndPath("heddle", "test_hold");
    private static final Logger LOG = LogUtils.getLogger();
    /** Whose holds the caps count; nobody real. */
    private static final UUID SOMEBODY = new UUID(0x4845444C45L, 0x484F4C44L);
    /** The rows' chunks along x, far from the spawn chunks and from the zone watch's rows (blocks 4096 and 8192), all at z 0. */
    private static final int TICKS_AT = 1000;
    private static final int CAP_AT = 1200;
    private static final int NEW_LAND_AT = 1600;
    private static final int RESTART_AT = 1800;
    /** Chunks between two places of a row: past what a held one keeps loaded, two rings and the half-made ones beyond. */
    private static final int APART = 16;
    private static final int LOAD_TICKS = 600;
    private static final int UNLOAD_TICKS = 600;
    /** A row is over once its chunks are gone for this long: a server stopped while chunks unload can hang (see WatchRows). */
    private static final int SETTLE_TICKS = 100;

    /** Something to wait for, at most {@code limit} ticks; {@code what} says what did not happen. */
    private record Step(String what, int limit, BooleanSupplier done) { }

    private final ChunkHoldsImpl holds;
    private final IntSupplier perPlayer;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final List<HoldView> thawed = new ArrayList<>();
    private final List<HoldView> frozen = new ArrayList<>();
    private final List<HoldView> dropped = new ArrayList<>();
    /** The chunks whose unloading ends the row. */
    private final List<ChunkPos> used = new ArrayList<>();
    private String row;
    private ServerLevel level;
    private boolean keep;
    private int age;
    private int gone;
    private int still;

    public HoldRows(final ChunkHoldsImpl holds, final IntSupplier perPlayer) {
        this.holds = holds;
        this.perPlayer = perPlayer;
    }

    /** Joins {@code /heddle}, whose own commands are registered before it. */
    public void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("hold-ticks").executes(c -> start(c.getSource(), "hold-ticks", this::ticks)))
                        .then(Commands.literal("hold-cap").executes(c -> start(c.getSource(), "hold-cap", this::cap)))
                        .then(Commands.literal("hold-new-land").executes(c -> start(c.getSource(), "hold-new-land", this::newLand)))
                        .then(Commands.literal("hold-restart-before").executes(c -> start(c.getSource(), "hold-restart-before", this::beforeRestart)))
                        .then(Commands.literal("hold-restart-after").executes(c -> start(c.getSource(), "hold-restart-after", this::afterRestart))))));
    }

    private int start(final CommandSourceStack source, final String name, final Runnable what) {
        if (row != null) {
            LOG.info("[heddle-test] {} FAIL row {} is still running", name, row);
            return 0;
        }
        row = name;
        level = source.getServer().overworld();
        keep = false;
        age = 0;
        gone = 0;
        still = 0;
        steps.clear();
        used.clear();
        thawed.clear();
        // what was told since the start counts for the row after it
        if (!name.equals("hold-restart-after")) {
            frozen.clear();
            dropped.clear();
        }
        try {
            what.run();
        } catch (final RuntimeException ex) {
            // without this a row that failed before its first step would have none left, and say ok
            LOG.error("Heddle: row {} threw as it began", row, ex);
            fail("threw " + ex);
            return 0;
        }
        return 1;
    }

    // ---------- the rows ----------

    /** With nobody near, a held place and its margin get random ticks, and unload once it is released. */
    private void ticks() {
        final BlockPos at = block(TICKS_AT);
        final BlockPos beside = at.offset(16, 0, 16);
        // the place, its margin and two rings around that exist before anything is held
        area(TICKS_AT, 3, true);
        steps.add(new Step("the land did not load", LOAD_TICKS, () -> present(TICKS_AT, 3) == 49));
        steps.add(new Step("the place was not held at once", 1, () -> {
            level.setWeatherParameters(24000, 0, false, false);
            farmland(at);
            farmland(beside);
            final boolean held = holds.request(new HoldRequest(SERVICE, level, at, 1)).held();
            area(TICKS_AT, 3, false);
            return held;
        }));
        // dry farmland turns to dirt by a random tick alone; a layer of 256 gets one about every five ticks
        steps.add(new Step("no random tick reached the held place", 1200, () -> dried(at)));
        steps.add(new Step("no random tick reached the held margin", 1200, () -> dried(beside)));
        steps.add(new Step("a chunk of the held place is not ticking", LOAD_TICKS, () -> {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (!ticking(TICKS_AT + x, z)) return false;
            holds.release(SERVICE, level, at);
            return true;
        }));
        steps.add(new Step("the place stayed loaded after its hold was released", UNLOAD_TICKS, () -> present(TICKS_AT, 1) == 0));
    }

    /**
     * The place past a player's cap is frozen and not kept loaded, and its clock stands still; it is held, and told so,
     * once another is released, and frozen again, and told so, once a place before it becomes that player's.
     */
    private void cap() {
        final int cap = perPlayer.getAsInt();
        line(CAP_AT, cap + 2);
        final BlockPos first = block(CAP_AT);
        final BlockPos last = block(CAP_AT + cap * APART);
        final BlockPos nobodys = block(CAP_AT + (cap + 1) * APART);
        final long[] clocks = new long[2];
        steps.add(new Step("the places within the cap were not all held at once, or the one past it was", 1, () -> {
            boolean right = holds.request(new HoldRequest(SERVICE, level, nobodys, 0)).held();
            for (int i = 0; i <= cap; i++) {
                final HoldView v = holds.request(new HoldRequest(SERVICE, level, block(CAP_AT + i * APART), 0, Optional.of(SOMEBODY)));
                right &= i < cap ? v.held() : !v.held() && v.limit() == HoldLimit.PLAYER && v.why().isPresent();
            }
            return right;
        }));
        steps.add(new Step("the held places are not all ticking", LOAD_TICKS, () -> {
            for (int i = 0; i < cap; i++) if (!ticking(CAP_AT + i * APART, 0)) return false;
            return true;
        }));
        steps.add(new Step("the frozen place stayed loaded", UNLOAD_TICKS, () -> !here(new ChunkPos(last))));
        steps.add(new Step("a clock could not be read", 1, () -> {
            clocks[0] = time(first);
            clocks[1] = time(last);
            return true;
        }));
        steps.add(new Step("the held place's clock stood still with nobody near, or the frozen one's ran", 42,
                () -> ++still > 40 && time(first) >= clocks[0] + 40 && time(last) == clocks[1]));
        steps.add(new Step("a place was told of a change before there was any", 1, () -> {
            final boolean quiet = thawed.isEmpty() && frozen.isEmpty();
            holds.release(SERVICE, level, first);
            return quiet;
        }));
        steps.add(new Step("the frozen place was not held and told once there was room", 5, () -> thawed.size() == 1 && thawed.get(0).at().equals(last) && thawed.get(0).held()));
        steps.add(new Step("the thawed place did not load and tick", LOAD_TICKS, () -> ticking(CAP_AT + cap * APART, 0)));
        steps.add(new Step("a place before the others was not held for its new player", 1,
                () -> holds.request(new HoldRequest(SERVICE, level, nobodys, 0, Optional.of(SOMEBODY))).held()));
        steps.add(new Step("the place that lost its room was not told", 5, () -> frozen.size() == 1 && frozen.get(0).at().equals(last) && !frozen.get(0).held()));
    }

    /** A margin chunk is not forced while the land around it is new, and is once somebody has made that land. */
    private void newLand() {
        used.add(new ChunkPos(NEW_LAND_AT, 0));
        level.getChunk(NEW_LAND_AT, 0);
        steps.add(new Step("the place was not held at once", 1, () -> holds.request(new HoldRequest(SERVICE, level, block(NEW_LAND_AT), 1)).held()));
        steps.add(new Step("the place itself is not ticking", LOAD_TICKS, () -> ticking(NEW_LAND_AT, 0)));
        // forcing any margin chunk would make the third ring; past two lookups of the save
        steps.add(new Step("new land was made for a margin", 2 * Explored.RECHECK + 41, () -> {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 3 && here(new ChunkPos(NEW_LAND_AT + x, z))) {
                        age = Integer.MAX_VALUE - 1;
                        return false;
                    }
                }
            }
            return ++still > 2 * Explored.RECHECK;
        }));
        steps.add(new Step("", 1, () -> {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.getChunk(NEW_LAND_AT + x, z);
            return true;
        }));
        steps.add(new Step("the margin was not held once the land was there", LOAD_TICKS, () -> ticking(NEW_LAND_AT + 1, 1) && ticking(NEW_LAND_AT - 1, -1)));
    }

    /**
     * Fills one player's cap and one more, and leaves them for the next start, with a ticket that has no hold behind it.
     * The server is stopped right after this row, so it ends only once nothing is being made or unloaded any more.
     */
    private void beforeRestart() {
        keep = true;
        final int cap = perPlayer.getAsInt();
        final int stray = RESTART_AT + (cap + 1) * APART;
        line(RESTART_AT, cap + 2);
        steps.add(new Step("the holds were not made", 1, () -> {
            for (int i = 0; i <= cap; i++) holds.request(new HoldRequest(SERVICE, level, block(RESTART_AT + i * APART), 0, Optional.of(SOMEBODY)));
            holds.strayTicket(level, new ChunkPos(stray, 0));
            return holds.get(SERVICE, level, block(RESTART_AT + cap * APART)).map(v -> !v.held()).orElse(false);
        }));
        steps.add(new Step("the held places are not all ticking", LOAD_TICKS, () -> {
            for (int i = 0; i < cap; i++) if (!ticking(RESTART_AT + i * APART, 0)) return false;
            return ticking(stray, 0);
        }));
        steps.add(new Step("the land around the held places was not finished, or the frozen one stayed loaded", 4 * LOAD_TICKS, () -> {
            boolean quiet = whole(stray) && !here(new ChunkPos(RESTART_AT + cap * APART, 0));
            for (int i = 0; i < cap; i++) quiet &= whole(RESTART_AT + i * APART);
            still = quiet ? still + 1 : 0;
            return still > SETTLE_TICKS;
        }));
    }

    /**
     * After the restart: the held places load by themselves and stay held, since each was asked for again when its chunk
     * loaded, except the second, which nobody asks for: it is dropped, and the frozen one takes its room. The ticket with
     * no hold behind it is gone.
     */
    private void afterRestart() {
        final int cap = perPlayer.getAsInt();
        final BlockPos forgotten = block(RESTART_AT + APART);
        final BlockPos waiting = block(RESTART_AT + cap * APART);
        final ChunkPos stray = new ChunkPos(RESTART_AT + (cap + 1) * APART, 0);
        for (int i = 0; i <= cap + 1; i++) used.add(new ChunkPos(RESTART_AT + i * APART, 0));
        steps.add(new Step("the hold nobody asked for again was not dropped", LOAD_TICKS + ChunkHoldsImpl.CONFIRM_TICKS,
                () -> dropped.size() == 1 && dropped.get(0).at().equals(forgotten) && dropped.get(0).held()));
        steps.add(new Step("the frozen hold did not take its room", 5, () -> holds.get(SERVICE, level, waiting).map(HoldView::held).orElse(false)));
        steps.add(new Step("a place was told at the start that it had lost its room", 1, frozen::isEmpty));
        steps.add(new Step("a hold that was asked for again is gone, or not ticking", LOAD_TICKS, () -> {
            for (int i = 0; i <= cap; i++) {
                if (i != 1 && (holds.get(SERVICE, level, block(RESTART_AT + i * APART)).isEmpty() || !ticking(RESTART_AT + i * APART, 0))) return false;
            }
            return true;
        }));
        steps.add(new Step("another hold was dropped", ChunkHoldsImpl.CONFIRM_TICKS + 41, () -> dropped.size() == 1 && ++still > ChunkHoldsImpl.CONFIRM_TICKS + 40));
        steps.add(new Step("a chunk no hold wants was forced again by the restart", 1, () -> !here(stray)));
    }

    // ---------- as a block entity would ----------

    /** A saved hold of the restart test is asked for again as its chunk loads, all but the second. */
    public void onChunkLoad(final ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l != l.getServer().overworld() || e.getChunk().getPos().z != 0) return;
        final int x = e.getChunk().getPos().x;
        if (x < RESTART_AT || (x - RESTART_AT) % APART != 0 || x == RESTART_AT + APART) return;
        final BlockPos at = block(x);
        holds.get(SERVICE, l, at).ifPresent(v -> holds.request(new HoldRequest(SERVICE, l, at, v.margin(), v.player())));
    }

    @Override
    public void thawed(final ServerLevel at, final HoldView hold) {
        thawed.add(hold);
    }

    @Override
    public void frozen(final ServerLevel at, final HoldView hold) {
        frozen.add(hold);
    }

    @Override
    public void dropped(final ServerLevel at, final HoldView hold) {
        dropped.add(hold);
    }

    // ---------- helpers ----------

    private static BlockPos block(final int chunkX) {
        return new BlockPos(chunkX * 16, 100, 0);
    }

    /** Makes the chunks of a row of places, {@link #APART} apart. */
    private void line(final int from, final int count) {
        for (int i = 0; i < count; i++) {
            used.add(new ChunkPos(from + i * APART, 0));
            level.getChunk(from + i * APART, 0);
        }
    }

    /** Forces, or lets go of, the square of chunks around one, by the game's own forced chunks. */
    private void area(final int cx, final int around, final boolean on) {
        for (int x = cx - around; x <= cx + around; x++) {
            for (int z = -around; z <= around; z++) {
                level.setChunkForced(x, z, on);
                if (on) used.add(new ChunkPos(x, z));
            }
        }
    }

    private void farmland(final BlockPos corner) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) level.setBlock(corner.offset(x, 0, z), Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Whether some of the farmland has turned to dirt; read only through a loaded chunk, which takes no ticket. */
    private boolean dried(final BlockPos corner) {
        final var chunk = level.getChunkSource().getChunkNow(corner.getX() >> 4, corner.getZ() >> 4);
        if (chunk == null) return false;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (chunk.getBlockState(corner.offset(x, 0, z)).is(Blocks.DIRT)) return true;
        return false;
    }

    private boolean here(final ChunkPos c) {
        return level.getChunkSource().getChunkNow(c.x, c.z) != null;
    }

    private boolean ticking(final int x, final int z) {
        return here(new ChunkPos(x, z)) && level.shouldTickBlocksAt(ChunkPos.asLong(x, z)) && level.getChunkSource().isPositionTicking(ChunkPos.asLong(x, z));
    }

    private long time(final BlockPos at) {
        return holds.get(SERVICE, level, at).orElseThrow().time();
    }

    /** Whether a ticking chunk and the two rings the game keeps around it are all there. */
    private boolean whole(final int cx) {
        return present(cx, HoldPlan.RINGS) == 25;
    }

    private int present(final int cx, final int around) {
        int n = 0;
        for (int x = cx - around; x <= cx + around; x++) for (int z = -around; z <= around; z++) if (here(new ChunkPos(x, z))) n++;
        return n;
    }

    // ---------- the steps ----------

    /** Each server tick, after the holds' own. */
    public void tick() {
        if (row == null) return;
        final Step s = steps.peek();
        try {
            if (s == null) finish();
            else if (s.done().getAsBoolean()) {
                steps.remove(s);
                age = 0;
                still = 0;
            } else if (++age >= s.limit()) {
                fail(s.what());
            }
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: row {} threw", row, ex);
            fail("threw " + ex);
        }
    }

    /** Every step passed: the row's holds go, and it is ok once its chunks have unloaded. */
    private void finish() {
        if (keep) {
            ok();
            return;
        }
        letGo();
        if (used.stream().anyMatch(this::here)) {
            gone = 0;
            if (++age >= UNLOAD_TICKS) fail("chunks stayed loaded after every hold was released");
        } else if (++gone >= SETTLE_TICKS) {
            ok();
        }
    }

    private void ok() {
        LOG.info("[heddle-test] {} ok", row);
        row = null;
    }

    private void fail(final String why) {
        LOG.info("[heddle-test] {} FAIL {} ({} holds, {} chunks forced, {} thawed, {} dropped)", row, why, holds.all().size(), holds.forcedChunks(), thawed.size(), dropped.size());
        letGo();
        row = null;
        steps.clear();
    }

    private void letGo() {
        for (final HoldView v : holds.all()) if (v.service().equals(SERVICE)) holds.release(SERVICE, level, v.at());
        for (final ChunkPos c : used) if (level.getForcedChunks().contains(c.toLong())) level.setChunkForced(c.x, c.z, false);
    }
}
