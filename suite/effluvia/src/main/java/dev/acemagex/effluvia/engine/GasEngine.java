package dev.acemagex.effluvia.engine;

import static dev.acemagex.effluvia.engine.CellAccess.AIR;
import static dev.acemagex.effluvia.engine.CellAccess.MAX_LAYERS;
import static dev.acemagex.effluvia.engine.CellAccess.PERMEABLE;

import dev.acemagex.effluvia.engine.GasLevel.Seen;
import dev.acemagex.effluvia.engine.Reactions.Outcome;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import java.util.function.DoubleSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Moves gas. Each tick updates the cells that are due, up to a limit shared by all worlds. "Ahead" is up for a rising gas
 * and down for a sinking one.
 *
 * <p>One update of a cell tries these in order and does the first that works: go off if a blast set it alight, thin out at
 * the ceiling, react, trade places with a gas it passes, go ahead (with a chance to send a share diagonally), go diagonally ahead, spread to the sides, flow
 * toward the nearest way ahead, and last be pushed there through the cloud. A cell that does none of them sleeps until
 * something wakes it.
 *
 * <p>The order of every read, write and random number is part of the behaviour: recorded runs are replayed against it.
 */
public final class GasEngine {

    /** All worlds together. */
    static final int UPDATES_PER_TICK = 64;
    static final int INTERVAL_SCALE = 3;
    /** Cells one pressure search may visit, the permeable ones it crosses included. */
    static final int PRESSURE_REACH = 48;
    /** Cells all pressure searches of one tick may visit; a search that could go over waits a tick. */
    static final int PRESSURE_PER_TICK = 192;

    private static final Logger LOG = LoggerFactory.getLogger(GasEngine.class);

    private final DoubleSupplier random;
    private final Reactions reactions;
    private long ticks;
    private int pressureVisits;

    /** @param random numbers from 0 up to, but not including, 1 */
    public GasEngine(final DoubleSupplier random) {
        this.random = random;
        this.reactions = new Reactions(random);
    }

    /**
     * Runs one tick of every world. The worlds take turns at going first, so a busy one cannot starve the others.
     *
     * @param now the game time, which all worlds share
     * @return the cells updated
     */
    public int tick(final List<GasLevel> levels, final long now) {
        ticks++;
        pressureVisits = 0;
        reactions.newTick();
        int updates = 0;
        for (int i = 0; i < levels.size(); i++) {
            final GasLevel level = levels.get((int) ((ticks + i) % levels.size()));
            level.drainPoured(now);
            while (updates < UPDATES_PER_TICK && level.queue.hasDue(now)) {
                final long p = level.queue.take();
                update(level, p, now);
                level.letGo();
                updates++;
            }
        }
        return updates;
    }

    private void update(final GasLevel level, final long p, final long now) {
        final int cell = level.read(p);
        if (cell < 0) {
            level.forgetStill(p);
            level.takePrimed(p);
            return;
        }
        final int gas = CellAccess.gasOf(cell);
        final int layers = CellAccess.layersOf(cell);
        final boolean settles = level.settles(gas);
        if (settles) {
            if (layers < MAX_LAYERS) {
                level.forgetStill(p);
            } else if (level.settle(p, gas, now)) {
                return;
            }
        }
        if (level.takePrimed(p)) {
            final Outcome out = reactions.ignite(level, p, gas, layers, now);
            if (out == Outcome.WAITS) {
                level.prime(p, now + 1);
            }
            if (out != Outcome.NOTHING) {
                return;
            }
        }
        final Gas g = level.gases.get(gas);
        final Move move = new Move(level, p, gas, g, layers);
        if (g.rising() && level.isAtCeiling(p, gas)) {
            move.moved = 1;
        } else if (!g.rising() && level.isBelowWorld(Pos.y(p) - 1)) {
            move.moved = layers;
        } else {
            final Outcome out = reactions.react(level, p, gas, layers, now);
            if (out == Outcome.WAITS) {
                level.queue.add(p, now + 1);
            }
            if (out == Outcome.WAITS || out == Outcome.FIRED) {
                return;
            }
            if (level.isHeld(p, now)) {
                rest(move, settles, out, now);
                return;
            }
            // Nothing is written before this but by reactions, which claim for themselves.
            level.letGo();
            level.claim(p);
            final Seen ahead = level.beyond(p, 0, g.direction(), 0);
            if (ahead != null && ahead.cell() >= 0 && CellAccess.gasOf(ahead.cell()) != gas && g.passes(level.gases.get(CellAccess.gasOf(ahead.cell())))) {
                swap(level, p, cell, ahead, now + pace(g));
                return;
            }
            if (!goAhead(move, ahead) && !goDiagonally(move, layers) && !spread(move) && !flow(move)) {
                if (pressureVisits + PRESSURE_REACH > PRESSURE_PER_TICK) {
                    level.queue.add(p, now + 1);
                    return;
                }
                if (!press(move)) {
                    rest(move, settles, out, now);
                    return;
                }
            }
        }
        finish(move, cell, now + pace(g));
    }

    /** The cell stays as it is. It is looked at again only if a reaction may still fire, or to settle. */
    private static void rest(final Move m, final boolean settles, final Outcome out, final long now) {
        if (out == Outcome.MISSED) {
            m.level.queue.add(m.from, now + Math.max(pace(m.g), Reactions.RETRY));
        } else if (settles && m.layers == MAX_LAYERS) {
            m.level.layStill(m.from, m.gas, now);
        }
    }

    static int pace(final Gas g) {
        return g.interval() * INTERVAL_SCALE;
    }

    private static void swap(final GasLevel level, final long p, final int cell, final Seen ahead, final long due) {
        level.claim(ahead.pos());
        if (level.swap(p, cell, ahead.pos(), ahead.cell())) {
            level.queue.add(p, due);
            level.queue.add(ahead.pos(), due);
            level.wakeWide(p, due);
            level.wakeWide(ahead.pos(), due);
        }
    }

    /** The cell gives up what its moves placed elsewhere, and everything that may move next is woken. */
    private static void finish(final Move m, final int cell, final long due) {
        final int left = m.layers - m.moved;
        // This write is the last: what is told of it finds the cell as it is.
        m.level.letGo();
        if (!m.level.write(m.from, m.gas, left, cell)) {
            LOG.warn("{} layer(s) of {} at {} {} {} were moved but could not be taken away, so they are there twice",
                    m.moved, m.g.key(), Pos.x(m.from), Pos.y(m.from), Pos.z(m.from));
            return;
        }
        if (left > 0) {
            m.level.queue.add(m.from, due);
        }
        for (int i = 0; i < m.filled.size(); i++) {
            m.level.queue.add(m.filled.getLong(i), due);
            m.level.wakeBeside(m.filled.getLong(i), due);
        }
        m.level.wakeWide(m.from, due);
        for (int i = 0; i < m.pushed.size(); i++) {
            m.level.queue.add(m.pushed.getLong(i), due);
        }
    }

    /** One cell's update as it goes: the cells it has filled so far, and the layers it owes for them. */
    private static final class Move {
        final GasLevel level;
        final long from;
        final int gas;
        final Gas g;
        final int layers;
        final LongArrayList filled = new LongArrayList();
        /** After a push, the cells of the same gas it went through. */
        LongArrayList pushed = LongArrayList.of();
        int moved;

        Move(final GasLevel level, final long from, final int gas, final Gas g, final int layers) {
            this.level = level;
            this.from = from;
            this.gas = gas;
            this.g = g;
            this.layers = layers;
        }

        /** Puts up to {@code n} layers into a cell that holds {@code cell}. The target is always written before the source. */
        boolean give(final long to, final int cell, final int n) {
            final int fits = Math.min(n, GasLevel.room(cell, gas));
            if (fits <= 0 || !level.write(to, gas, CellAccess.layersOf(cell) + fits, cell)) {
                return false;
            }
            moved += fits;
            filled.add(to);
            return true;
        }
    }

    /**
     * Straight ahead, through any permeable run. Into the very next cell, the gas may drift: half of it, at least one layer,
     * goes diagonally first.
     */
    private boolean goAhead(final Move m, final Seen ahead) {
        if (ahead == null || GasLevel.room(ahead.cell(), m.gas) <= 0) {
            return false;
        }
        if (m.g.drift() > 0 && Pos.y(ahead.pos()) == Pos.y(m.from) + m.g.direction() && random.getAsDouble() < m.g.drift()) {
            goDiagonally(m, Math.max(1, m.layers / 2));
        }
        // A block told of the drift may have changed what lies ahead.
        m.give(ahead.pos(), m.moved > 0 ? m.level.read(ahead.pos()) : ahead.cell(), m.layers - m.moved);
        return m.moved > 0;
    }

    /**
     * Up to {@code n} layers into the first cell with room that is ahead of a side neighbour, else ahead of a horizontal
     * diagonal, each kind in random order. Only along an open path, so gas never slips through the seam where a wall meets
     * a roof: the side must be passable, and for a diagonal both it and one of the sides next to it.
     */
    private boolean goDiagonally(final Move m, final int n) {
        final boolean[] open = new boolean[4];
        for (int s = 0; s < 4; s++) {
            open[s] = isPassable(m, Pos.side(m.from, s));
        }
        final LongArrayList edges = new LongArrayList(4);
        final LongArrayList corners = new LongArrayList(4);
        for (int s = 0; s < 4; s++) {
            final int next = (s + 1) % 4;
            if (open[s]) {
                edges.add(Pos.offset(Pos.side(m.from, s), 0, m.g.direction(), 0));
            }
            if (open[s] || open[next]) {
                final long diagonal = Pos.side(Pos.side(m.from, s), next);
                if (isPassable(m, diagonal)) {
                    corners.add(Pos.offset(diagonal, 0, m.g.direction(), 0));
                }
            }
        }
        shuffle(edges);
        shuffle(corners);
        edges.addAll(corners);
        for (int i = 0; i < edges.size(); i++) {
            final long to = edges.getLong(i);
            if (m.give(to, m.level.read(to), n)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPassable(final Move m, final long pos) {
        return GasLevel.room(m.level.read(pos), m.gas) >= 0;
    }

    /**
     * One layer to each side that has fewer, through any permeable run. The last layer goes only where it can then go on
     * ahead, out from under an edge.
     */
    private boolean spread(final Move m) {
        final LongArrayList order = LongArrayList.of(0, 1, 2, 3);
        shuffle(order);
        for (int i = 0; i < 4 && m.moved < m.layers; i++) {
            final int a = Pos.SIDES + (int) order.getLong(i);
            final Seen to = m.level.beyond(m.from, Pos.DX[a], 0, Pos.DZ[a]);
            if (to == null) {
                continue;
            }
            final int left = m.layers - m.moved;
            final boolean takes = to.cell() == AIR ? left >= 2 || m.level.hasRoomAhead(to.pos(), m.gas)
                    : CellAccess.gasOf(to.cell()) == m.gas && CellAccess.layersOf(to.cell()) <= left - 2;
            if (takes) {
                m.give(to.pos(), to.cell(), 1);
            }
        }
        return m.moved > 0;
    }

    /** One layer one step toward the nearest way ahead along a side. The search looks through permeable blocks. */
    private boolean flow(final Move m) {
        int best = GasLevel.FLOW_REACH;
        final LongArrayList sides = new LongArrayList(4);
        for (int s = 0; s < 4; s++) {
            if (GasLevel.room(m.level.read(Pos.side(m.from, s)), m.gas) <= 0) {
                continue;
            }
            for (int k = 1; k <= best; k++) {
                final long at = Pos.offset(m.from, Pos.DX[Pos.SIDES + s] * k, 0, Pos.DZ[Pos.SIDES + s] * k);
                final int cell = m.level.read(at);
                if (cell == PERMEABLE) {
                    continue;
                }
                final int room = GasLevel.room(cell, m.gas);
                if (room < 0) {
                    break;
                }
                if (room > 0 && m.level.hasRoomAhead(at, m.gas)) {
                    if (k < best) {
                        best = k;
                        sides.clear();
                    }
                    sides.add(s);
                    break;
                }
            }
        }
        if (sides.isEmpty()) {
            return false;
        }
        final long to = Pos.side(m.from, (int) sides.getLong(pick(sides.size())));
        return m.give(to, m.level.read(to), 1);
    }

    /**
     * Communicating vessels: one layer to the nearest cell with room that is strictly further ahead, through connected cells
     * of air or the same gas. It never searches behind the cell, and crosses a permeable run only in a straight line and
     * never backward. Every push raises the cloud's weight ahead, so pushing ends.
     */
    private boolean press(final Move m) {
        final LongOpenHashSet seen = new LongOpenHashSet();
        final LongArrayList open = new LongArrayList();
        final LongArrayList through = new LongArrayList();
        final int dir = m.g.direction();
        final int level = Pos.y(m.from);
        seen.add(m.from);
        open.add(m.from);
        int visits = 0;
        for (int head = 0; head < open.size() && visits < PRESSURE_REACH; head++) {
            for (int a = 0; a < 6 && visits < PRESSURE_REACH; a++) {
                long at = Pos.offset(open.getLong(head), Pos.DX[a], Pos.DY[a], Pos.DZ[a]);
                if (dir * (Pos.y(at) - level) < 0 || seen.contains(at)) {
                    continue;
                }
                int cell = m.level.read(at);
                if (cell == PERMEABLE) {
                    if (dir * Pos.DY[a] < 0) {
                        continue;
                    }
                    for (int run = 0; cell == PERMEABLE && run < GasLevel.PERMEABLE_MAX && visits < PRESSURE_REACH; run++) {
                        visits++;
                        at = Pos.offset(at, Pos.DX[a], Pos.DY[a], Pos.DZ[a]);
                        cell = m.level.read(at);
                    }
                    if (visits >= PRESSURE_REACH || seen.contains(at)) {
                        continue;
                    }
                }
                final int room = GasLevel.room(cell, m.gas);
                if (room < 0) {
                    continue;
                }
                seen.add(at);
                visits++;
                if (cell >= 0) {
                    through.add(at);
                }
                if (room > 0 && dir * (Pos.y(at) - level) > 0) {
                    pressureVisits += visits;
                    m.pushed = through;
                    return m.give(at, cell, 1);
                }
                open.add(at);
            }
        }
        pressureVisits += visits;
        return false;
    }

    private int pick(final int n) {
        return (int) (random.getAsDouble() * n);
    }

    private void shuffle(final LongArrayList list) {
        for (int i = list.size() - 1; i > 0; i--) {
            final int j = pick(i + 1);
            final long t = list.getLong(i);
            list.set(i, list.getLong(j));
            list.set(j, t);
        }
    }
}
