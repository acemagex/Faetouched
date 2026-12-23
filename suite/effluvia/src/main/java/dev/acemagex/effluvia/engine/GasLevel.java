package dev.acemagex.effluvia.engine;

import static dev.acemagex.effluvia.engine.CellAccess.AIR;
import static dev.acemagex.effluvia.engine.CellAccess.MAX_LAYERS;
import static dev.acemagex.effluvia.engine.CellAccess.PERMEABLE;

import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One world's gas: its cells, the queue of those due an update, and what puts gas in, takes it out and wakes it. How a
 * cell moves is in {@link GasEngine}. Every {@code now} is the world's game time.
 */
public final class GasLevel {

    /** 1 layer of a cloud is this much gas in a tank. */
    public static final int LAYER_MB = 125;
    /** How far a cell that is stuck looks along each side for a way ahead. */
    static final int FLOW_REACH = 4;
    /** The longest run of permeable blocks gas passes through. */
    static final int PERMEABLE_MAX = 64;

    private static final Logger LOG = LoggerFactory.getLogger(GasLevel.class);
    private static final long NEVER = Long.MIN_VALUE;

    final List<Gas> gases;
    final DueQueue queue = new DueQueue();
    private final CellAccess cells;
    private final int bottom;
    private final boolean settling;
    private final int[] ceilings;
    /** Full cells of a settling gas, and since when each has lain still. */
    private final Long2LongOpenHashMap stillSince = new Long2LongOpenHashMap();
    private final Long2LongOpenHashMap heldUntil = new Long2LongOpenHashMap();
    /** Gas poured in that has not made a whole layer yet, or found no room: position, then gas, then mB. */
    private final Map<Long, Int2IntLinkedOpenHashMap> poured = new LinkedHashMap<>();

    /**
     * @param gases     every gas, in the order of the indexes {@code cells} uses
     * @param dimension the dimension's id, for {@link Gas#ceilings()}
     * @param bottom    the lowest cell of the world
     * @param top       its highest cell
     * @param ultraWarm whether water dries up here, so nothing settles
     */
    public GasLevel(final CellAccess cells, final List<Gas> gases, final String dimension, final int bottom, final int top, final boolean ultraWarm) {
        this.cells = cells;
        this.gases = List.copyOf(gases);
        this.bottom = bottom;
        this.settling = !ultraWarm;
        this.ceilings = this.gases.stream().mapToInt(g -> g.ceilingIn(dimension, top)).toArray();
        stillSince.defaultReturnValue(NEVER);
        heldUntil.defaultReturnValue(NEVER);
    }

    // --- Gas in and out ---

    /**
     * Puts gas at a cell, and what does not fit into the cell ahead of it, then its four sides.
     *
     * @return the layers that found no room
     */
    public int add(final int x, final int y, final int z, final int gas, final int layers, final long now) {
        final long pos = Pos.of(x, y, z);
        int left = put(pos, gas, layers, now);
        left = put(Pos.offset(pos, 0, gases.get(gas).direction(), 0), gas, left, now);
        for (int s = 0; s < 4; s++) {
            left = put(Pos.side(pos, s), gas, left, now);
        }
        return left;
    }

    private int put(final long pos, final int gas, final int layers, final long now) {
        if (layers <= 0) {
            return layers;
        }
        final int cell = read(pos);
        final int fits = Math.min(layers, room(cell, gas));
        if (fits <= 0 || !write(pos, gas, CellAccess.layersOf(cell) + fits, cell)) {
            return layers;
        }
        queue.add(pos, now + 1);
        return layers - fits;
    }

    /**
     * Takes up to {@code layers} from a cell and wakes what lies around it.
     *
     * @return the layers taken
     */
    public int take(final int x, final int y, final int z, final int layers, final long now) {
        final long pos = Pos.of(x, y, z);
        final int cell = read(pos);
        final int had = CellAccess.layersOf(cell);
        final int taken = Math.min(had, layers);
        if (taken <= 0 || !write(pos, CellAccess.gasOf(cell), had - taken, cell)) {
            return 0;
        }
        if (taken < had) {
            queue.add(pos, now + 1);
        }
        wakeAround(pos, now + 1);
        return taken;
    }

    /** Pours an amount of gas in at a cell. Whole layers appear on the next tick; the rest waits for more. */
    public void pour(final int x, final int y, final int z, final int gas, final int mb) {
        if (mb > 0) {
            poured.computeIfAbsent(Pos.of(x, y, z), p -> new Int2IntLinkedOpenHashMap())
                    .mergeInt(gas, mb, (had, more) -> (int) Math.min(Integer.MAX_VALUE, (long) had + more));
        }
    }

    /** What was poured in at a cell and has not appeared yet, in mB. */
    public int pouredAt(final int x, final int y, final int z, final int gas) {
        final Int2IntLinkedOpenHashMap at = poured.get(Pos.of(x, y, z));
        return at == null ? 0 : at.get(gas);
    }

    void drainPoured(final long now) {
        for (final Iterator<Map.Entry<Long, Int2IntLinkedOpenHashMap>> i = poured.entrySet().iterator(); i.hasNext(); ) {
            final Map.Entry<Long, Int2IntLinkedOpenHashMap> at = i.next();
            final long pos = at.getKey();
            for (final ObjectIterator<Int2IntMap.Entry> j = at.getValue().int2IntEntrySet().iterator(); j.hasNext(); ) {
                final Int2IntMap.Entry one = j.next();
                final int layers = one.getIntValue() / LAYER_MB;
                if (layers == 0) {
                    continue;
                }
                final int placed = layers - add(Pos.x(pos), Pos.y(pos), Pos.z(pos), one.getIntKey(), layers, now);
                final int mb = one.getIntValue() - placed * LAYER_MB;
                if (mb == 0) {
                    j.remove();
                } else {
                    one.setValue(mb);
                }
            }
            if (at.getValue().isEmpty()) {
                i.remove();
            }
        }
    }

    // --- Waking ---

    /**
     * Queues one cell for an update at game time {@code due}, unless it is waiting already. An update spent on a cell without
     * gas is lost to the others: use {@link #wakeIfGas} where there may be none.
     */
    public void wake(final int x, final int y, final int z, final long due) {
        queue.add(Pos.of(x, y, z), due);
    }

    /** A block was placed or taken here: wakes every cell whose next move could be another because of it. */
    public void blockChanged(final int x, final int y, final int z, final long now) {
        wakeWide(Pos.of(x, y, z), now);
    }

    /** Keeps a cell from moving by itself until a game time. Nothing wakes it then: see {@link #release}. */
    public void hold(final int x, final int y, final int z, final long until) {
        heldUntil.put(Pos.of(x, y, z), until);
    }

    /** Ends a hold early, or cleans up one that ran out, and wakes the gas there. */
    public void release(final int x, final int y, final int z, final long now) {
        heldUntil.remove(Pos.of(x, y, z));
        wakeIfGas(x, y, z, now);
    }

    /** The cells waiting for an update. */
    public int queued() {
        return queue.size();
    }

    boolean isHeld(final long pos, final long now) {
        final long until = heldUntil.get(pos);
        if (until != NEVER && until <= now) {
            heldUntil.remove(pos);
        }
        return until > now;
    }

    /** Queues a cell as {@link #wake} does, if it holds gas. */
    public void wakeIfGas(final int x, final int y, final int z, final long due) {
        wakeIfGas(Pos.of(x, y, z), due);
    }

    private void wakeIfGas(final long pos, final long due) {
        if (read(pos) >= 0) {
            queue.add(pos, due);
        }
    }

    /** The gas on the six sides, seen through permeable runs. */
    void wakeBeside(final long pos, final long due) {
        for (int a = 0; a < 6; a++) {
            final Seen seen = beyond(pos, Pos.DX[a], Pos.DY[a], Pos.DZ[a]);
            if (seen != null && seen.cell >= 0) {
                queue.add(seen.pos, due);
            }
        }
    }

    /** The gas in the cube of 27 cells around. */
    private void wakeAround(final long pos, final long due) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    wakeIfGas(Pos.offset(pos, dx, dy, dz), due);
                }
            }
        }
    }

    /**
     * The gas that could move differently now that this cell changed, except by a pressure search, which sees much further:
     * the cube around it, what lies past permeable runs,
     * the cells whose flow search reaches it (on its own level and the ones above and below), and two more above and below.
     */
    void wakeWide(final long pos, final long due) {
        wakeAround(pos, due);
        wakeBeside(pos, due);
        for (int dy = -1; dy <= 1; dy++) {
            for (int a = Pos.SIDES; a < 6; a++) {
                for (int k = 2; k <= FLOW_REACH; k++) {
                    wakeIfGas(Pos.offset(pos, Pos.DX[a] * k, dy, Pos.DZ[a] * k), due);
                }
            }
        }
        for (int k = 2; k <= 3; k++) {
            wakeIfGas(Pos.offset(pos, 0, k, 0), due);
            wakeIfGas(Pos.offset(pos, 0, -k, 0), due);
        }
    }

    // --- Cells ---

    /** A cell and what it held when it was looked at. */
    record Seen(long pos, int cell) {
    }

    int read(final long pos) {
        return cells.read(Pos.x(pos), Pos.y(pos), Pos.z(pos));
    }

    /** Layers of {@code gas} a cell can still take; -1 if it cannot take that gas at all. */
    static int room(final int cell, final int gas) {
        if (cell == AIR) {
            return MAX_LAYERS;
        }
        return CellAccess.gasOf(cell) == gas ? MAX_LAYERS - CellAccess.layersOf(cell) : -1;
    }

    /** The first cell past a run of permeable blocks, or the neighbour itself; null if the run is too long. */
    Seen beyond(final long pos, final int dx, final int dy, final int dz) {
        long at = Pos.offset(pos, dx, dy, dz);
        int cell = read(at);
        for (int n = 0; cell == PERMEABLE; n++) {
            if (n == PERMEABLE_MAX) {
                return null;
            }
            at = Pos.offset(at, dx, dy, dz);
            cell = read(at);
        }
        return new Seen(at, cell);
    }

    /** Whether {@code gas} could go on ahead from a cell. */
    boolean hasRoomAhead(final long pos, final int gas) {
        final Seen ahead = beyond(pos, 0, gases.get(gas).direction(), 0);
        return ahead != null && room(ahead.cell, gas) > 0;
    }

    boolean isBelowWorld(final int y) {
        return y < bottom;
    }

    boolean isAtCeiling(final long pos, final int gas) {
        return Pos.y(pos) >= ceilings[gas];
    }

    /** Leaves {@code layers} of a gas, or air for none, in a cell that held {@code had}. */
    boolean write(final long pos, final int gas, final int layers, final int had) {
        stillSince.remove(pos);
        return set(pos, layers == 0 ? AIR : CellAccess.gas(gas, layers), had);
    }

    /** Trades what two cells hold. If the second write fails the first is taken back. */
    boolean swap(final long p, final int inP, final long q, final int inQ) {
        stillSince.remove(p);
        stillSince.remove(q);
        if (!set(q, inP, inQ)) {
            return false;
        }
        if (!set(p, inQ, inP)) {
            set(q, inQ, inP);
            LOG.warn("a swap at {} {} {} failed and was taken back", Pos.x(p), Pos.y(p), Pos.z(p));
            return false;
        }
        return true;
    }

    private boolean set(final long pos, final int cell, final int had) {
        return cells.write(Pos.x(pos), Pos.y(pos), Pos.z(pos), cell, had);
    }

    // --- Settling ---

    boolean settles(final int gas) {
        return settling && gases.get(gas).settles();
    }

    void forgetStill(final long pos) {
        stillSince.remove(pos);
    }

    /** A full cell stayed where it is: notes since when, and has it looked at again when its time is up. */
    void layStill(final long pos, final int gas, final long now) {
        final long since = stillSince.putIfAbsent(pos, now);
        queue.add(pos, (since == NEVER ? now : since) + gases.get(gas).settleAfter());
    }

    /** Turns a full cell that has lain still for long enough into its fluid. */
    boolean settle(final long pos, final int gas, final long now) {
        final long since = stillSince.get(pos);
        if (since == NEVER || now < since + gases.get(gas).settleAfter()) {
            return false;
        }
        stillSince.remove(pos);
        if (!cells.settle(Pos.x(pos), Pos.y(pos), Pos.z(pos), gas)) {
            return false;
        }
        wakeWide(pos, now + 1);
        return true;
    }
}
