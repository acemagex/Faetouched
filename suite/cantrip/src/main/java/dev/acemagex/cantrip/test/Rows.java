package dev.acemagex.cantrip.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.staff.Staves;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;

/**
 * Cantrip's server rows ({@code /cantrip test row <name>}, only under {@code -Dcantrip.test=true}; suite/cantrip/testing/):
 * each a few steps on a floor of its own, some ticks apart, that says {@code [cantrip-test] <name> ok} or
 * {@code [cantrip-test] <name> FAIL <why>} in the log. A step that throws fails its row.
 */
public final class Rows {

    private static final Logger LOG = LogUtils.getLogger();

    /** How long a step waits for what it needs, by the clock: a server that has fallen behind runs its missed ticks one after
     *  another, so a count of ticks says nothing of the worker threads that make and load chunks. */
    private static final long PATIENCE = 60_000_000_000L;

    /** A step: what it does and checks, how many ticks after the last one, and what it waits for besides. */
    private record Step(int after, Runnable act, BooleanSupplier ready, String otherwise) { }

    /** One row running: its floor, its stand-ins, what it spawned. */
    static final class Row {
        final String name;
        final ServerLevel level;
        final Staves staves;
        /** The middle of its floor, a 33 by 33 slab of stone with air above. */
        final BlockPos floor;
        private final Deque<Step> steps = new ArrayDeque<>();
        private final List<StandIn> players = new ArrayList<>();
        private final List<Entity> spawned = new ArrayList<>();
        private int wait;
        private long since = System.nanoTime();

        private Row(final String name, final ServerLevel level, final Staves staves, final BlockPos floor) {
            this.name = name;
            this.level = level;
            this.staves = staves;
            this.floor = floor;
            untilTicking(level, floor);                                                   // else nothing put on it is found yet
        }

        /** A step this many ticks after the last; 0 for the same tick. */
        Row then(final int after, final Runnable act) {
            steps.add(new Step(after, act, () -> true, ""));
            return this;
        }

        /** Goes on once this holds, looked at each tick; fails with these words when it never does. */
        Row until(final BooleanSupplier ready, final String otherwise) {
            steps.add(new Step(0, () -> { }, ready, otherwise));
            return this;
        }

        /** Goes on once creatures put there are found: that a chunk is loaded is not enough. */
        Row untilTicking(final ServerLevel in, final BlockPos at) {
            return until(() -> in.isPositionEntityTicking(at), "the level never ticked " + at.toShortString());
        }

        StandIn player(final String who) {
            return player(who, 0, 0);
        }

        StandIn player(final String who, final int dx, final int dz) {
            final StandIn s = StandIn.join(level, who, floor.getX() + dx + 0.5, floor.getY() + 1, floor.getZ() + dz + 0.5);
            players.add(s);
            return s;
        }

        List<StandIn> players() {
            return players;
        }

        <E extends Entity> E keep(final E e) {
            spawned.add(e);
            return e;
        }

        void check(final boolean ok, final String what) {
            if (!ok) throw new IllegalStateException(what);
        }

        void equal(final Object wanted, final Object got, final String what) {
            if (!Objects.equals(wanted, got)) throw new IllegalStateException(what + ": wanted " + wanted + ", got " + got);
        }

        private void end() {
            players.forEach(StandIn::leave);
            spawned.forEach(Entity::discard);
        }
    }

    private static final Map<String, Consumer<Row>> ROWS = new LinkedHashMap<>();

    static {
        StaffRows.add(ROWS);
        WorldRows.add(ROWS);
        KeptRows.add(ROWS);
        SpellRows.add(ROWS);
        CastRows.add(ROWS);
        ChannelRows.add(ROWS);
        StationRows.add(ROWS);
        StandRows.add(ROWS);
        CutRows.add(ROWS);
        AttuneRows.add(ROWS);
        SendRows.add(ROWS);
        ReadingRows.add(ROWS);
        WornRows.add(ROWS);
        MakeRows.add(ROWS);
        ShownRows.add(ROWS);
        LookRows.add(ROWS);
        SpeciesRows.add(ROWS);
    }

    private final Staves staves;
    private final List<Row> running = new ArrayList<>();
    private int floors;

    public Rows(final Staves staves) {
        this.staves = staves;
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    /** Starts a row; false if there is none of that name. */
    public boolean start(final MinecraftServer server, final String name) {
        final Consumer<Row> row = ROWS.get(name);
        if (row == null) return false;
        final ServerLevel level = server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        final Row r = new Row(name, level, staves, floor(level));
        try {
            row.accept(r);
        } catch (final RuntimeException | AssertionError e) {
            fail(r, e);
            return true;
        }
        running.add(r);
        return true;
    }

    /** A new floor for each row, 64 blocks from the last, held loaded. */
    private BlockPos floor(final ServerLevel level) {
        final BlockPos mid = new BlockPos(64 * (++floors), 200, 0);
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) level.setChunkForced((mid.getX() >> 4) + cx, (mid.getZ() >> 4) + cz, true);
        for (final BlockPos p : BlockPos.betweenClosed(mid.offset(-16, 0, -16), mid.offset(16, 0, 16))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        for (final BlockPos p : BlockPos.betweenClosed(mid.offset(-16, 1, -16), mid.offset(16, 6, 16))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        return mid;
    }

    /** At each server tick's end, after Cantrip's own work. */
    public void tick() {
        for (final Row r : List.copyOf(running)) {
            try {
                for (final StandIn s : List.copyOf(r.players)) s.tick();
                r.wait++;
                while (!r.steps.isEmpty() && r.steps.peek().after() <= r.wait) {
                    final Step s = r.steps.peek();
                    if (!s.ready().getAsBoolean()) {
                        if (System.nanoTime() - r.since > PATIENCE) throw new IllegalStateException(s.otherwise());
                        break;
                    }
                    r.steps.remove();
                    r.wait = 0;
                    r.since = System.nanoTime();
                    s.act().run();
                    if (!r.steps.isEmpty() && r.steps.peek().after() > 0) break;
                }
                if (r.steps.isEmpty()) {
                    running.remove(r);
                    r.end();
                    LOG.info("[cantrip-test] {} ok", r.name);
                }
            } catch (final RuntimeException | AssertionError e) {
                running.remove(r);
                fail(r, e);
            }
        }
    }

    private static void fail(final Row r, final Throwable e) {
        LOG.info("[cantrip-test] {} FAIL {}", r.name, e.getMessage(), e);
        r.end();
    }

    /** Under the test switch only. */
    public static boolean on() {
        return Cantrip.TEST;
    }
}
