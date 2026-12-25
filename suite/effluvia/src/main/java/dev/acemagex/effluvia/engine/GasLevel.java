package dev.acemagex.effluvia.engine;

import static dev.acemagex.effluvia.engine.CellAccess.AIR;
import static dev.acemagex.effluvia.engine.CellAccess.MAX_LAYERS;
import static dev.acemagex.effluvia.engine.CellAccess.PERMEABLE;

import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongPredicate;
import it.unimi.dsi.fastutil.longs.LongSet;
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

    final Rules rules;
    final List<Gas> gases;
    final Surroundings around;
    /** Nothing settles here, and some reactions never fire. */
    final boolean ultraWarm;
    final DueQueue queue;
    private final CellAccess cells;
    private final String dimension;
    private final int bottom;
    private final int top;
    private final int[] ceilings;
    /** Full cells of a settling gas, and since when each has lain still. */
    private final Long2LongOpenHashMap stillSince;
    private final Long2LongOpenHashMap heldUntil;
    /** Cells a blast has set alight: each goes off at its next update. */
    private final LongOpenHashSet primed;
    final Grading grading;
    /** The grade of each cell whose gas is not plain, by chunk. */
    private final Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<Object>> grades;
    /** The cells the update under way has read and has yet to write: see {@link #claim}. */
    private final LongArrayList claimed = new LongArrayList(3);
    /** Gas poured in that has not made a whole layer yet, or found no room: position, then gas, then mB. */
    private final Map<Long, Int2IntLinkedOpenHashMap> poured = new LinkedHashMap<>();

    /**
     * @param rules     every gas, in the order of the indexes {@code cells} uses, and the reactions
     * @param dimension the dimension's id, for {@link Gas#ceilings()}
     * @param bottom    the lowest cell of the world
     * @param top       its highest cell
     * @param ultraWarm whether water dries up here
     */
    public GasLevel(final CellAccess cells, final Surroundings around, final Rules rules, final String dimension, final int bottom, final int top,
                    final boolean ultraWarm) {
        this(cells, around, rules, dimension, bottom, top, ultraWarm, Grading.UNKNOWN);
    }

    public GasLevel(final CellAccess cells, final Surroundings around, final Rules rules, final String dimension, final int bottom, final int top,
                    final boolean ultraWarm, final Grading grading) {
        this.cells = cells;
        this.around = around;
        this.rules = rules;
        this.gases = rules.gases;
        this.dimension = dimension;
        this.bottom = bottom;
        this.top = top;
        this.ultraWarm = ultraWarm;
        this.ceilings = ceilings(rules, dimension, top);
        this.queue = new DueQueue();
        this.stillSince = new Long2LongOpenHashMap();
        this.heldUntil = new Long2LongOpenHashMap();
        this.primed = new LongOpenHashSet();
        this.grading = grading;
        this.grades = new Long2ObjectOpenHashMap<>();
        stillSince.defaultReturnValue(NEVER);
        heldUntil.defaultReturnValue(NEVER);
    }

    /**
     * The same world under new rules, after a data load. All that waits, lies still or is held goes on; {@code before} is
     * not to be used again. Gas poured in is known by the gas's name, so what belongs to a gas that is gone is lost.
     */
    public GasLevel(final GasLevel before, final CellAccess cells, final Surroundings around, final Rules rules) {
        this.cells = cells;
        this.around = around;
        this.rules = rules;
        this.gases = rules.gases;
        this.dimension = before.dimension;
        this.bottom = before.bottom;
        this.top = before.top;
        this.ultraWarm = before.ultraWarm;
        this.ceilings = ceilings(rules, dimension, top);
        this.queue = before.queue;
        this.stillSince = before.stillSince;
        this.heldUntil = before.heldUntil;
        this.primed = before.primed;
        this.grading = before.grading;
        this.grades = before.grades;
        before.poured.forEach((pos, byGas) -> byGas.int2IntEntrySet().forEach(e -> {
            final int gas = rules.gasNamed(before.gases.get(e.getIntKey()).key());
            if (gas >= 0) {
                pour(Pos.x(pos), Pos.y(pos), Pos.z(pos), gas, e.getIntValue());
            }
        }));
    }

    private static int[] ceilings(final Rules rules, final String dimension, final int top) {
        return rules.gases.stream().mapToInt(g -> g.ceilingIn(dimension, top)).toArray();
    }

    // --- Gas in and out ---

    /**
     * Puts gas at a cell, and what does not fit into the cell ahead of it, then its four sides.
     *
     * @return the layers that found no room
     */
    public int add(final int x, final int y, final int z, final int gas, final int layers, final long now) {
        return add(Pos.of(x, y, z), gas, layers, null, now);
    }

    /** @param grade the grade of what is put in */
    public int add(final int x, final int y, final int z, final int gas, final int layers, final Object grade, final long now) {
        return add(Pos.of(x, y, z), gas, layers, grade, now);
    }

    int add(final long pos, final int gas, final int layers, final Object grade, final long now) {
        final LongArrayList cells = cellsToFill(pos, gas);
        int left = layers;
        for (int i = 0; i < cells.size(); i++) {
            left = put(cells.getLong(i), gas, left, grade, now);
        }
        return left;
    }

    /** The layers {@link #add} would find room for at a cell. */
    public int roomAround(final int x, final int y, final int z, final int gas) {
        final LongArrayList cells = cellsToFill(Pos.of(x, y, z), gas);
        int sum = 0;
        for (int i = 0; i < cells.size(); i++) {
            sum += Math.max(0, roomFor(cells.getLong(i), read(cells.getLong(i)), gas));
        }
        return sum;
    }

    /** What is at a cell, as {@link CellAccess} codes it. */
    public int cellAt(final int x, final int y, final int z) {
        return cells.read(x, y, z);
    }

    /** The layers of a gas that would go into this cell alone. */
    public int roomAt(final int x, final int y, final int z, final int gas) {
        return Math.max(0, roomFor(Pos.of(x, y, z), cellAt(x, y, z), gas));
    }

    /** Where gas put in at a cell goes, in order. */
    LongArrayList cellsToFill(final long pos, final int gas) {
        final LongArrayList cells = new LongArrayList(6);
        cells.add(pos);
        cells.add(Pos.offset(pos, 0, gases.get(gas).direction(), 0));
        for (int s = 0; s < 4; s++) {
            cells.add(Pos.side(pos, s));
        }
        return cells;
    }

    private int put(final long pos, final int gas, final int layers, final Object grade, final long now) {
        if (layers <= 0) {
            return layers;
        }
        final int cell = read(pos);
        final int fits = Math.min(layers, roomFor(pos, cell, gas));
        if (fits <= 0 || !join(pos, gas, fits, grade, cell)) {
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
        final int taken = claimed.contains(pos) ? 0 : Math.min(had, layers);
        if (taken <= 0 || !write(pos, CellAccess.gasOf(cell), had - taken, cell)) {
            return 0;
        }
        if (taken < had) {
            queue.add(pos, now + 1);
        }
        wakeAround(pos, now + 1);
        return taken;
    }

    /**
     * Moves gas out of one cell into exactly another, with its grade. The two need not touch, what lies between them is not
     * looked at, and gas that has no room there stays where it is.
     *
     * @return the layers moved
     */
    public int move(final long from, final long to, final int layers, final long now) {
        final int cell = read(from);
        final int gas = CellAccess.gasOf(cell);
        if (gas < 0 || from == to || claimed.contains(from)) {
            return 0;
        }
        final int there = read(to);
        final int moved = Math.min(Math.min(layers, CellAccess.layersOf(cell)), roomFor(to, there, gas));
        if (moved <= 0) {
            return 0;
        }
        claim(from);
        final boolean went = join(to, gas, moved, gradeOf(from), there);
        // This one alone: a block told of an update's write may call here while that update still counts on its own cells.
        claimed.rem(from);
        if (!went) {
            return 0;
        }
        final int left = CellAccess.layersOf(cell) - moved;
        if (!write(from, gas, left, cell)) {
            LOG.warn("{} layer(s) of {} moved from {} {} {} could not be taken away there, so they are there twice",
                    moved, gases.get(gas).key(), Pos.x(from), Pos.y(from), Pos.z(from));
        }
        final long due = now + GasEngine.pace(gases.get(gas));
        queue.add(to, due);
        wakeIfGas(from, due);
        wakeBeside(from, due);
        return moved;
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
        // Over copies: a block told of the gas may pour in more at once.
        for (final long pos : List.copyOf(poured.keySet())) {
            final Int2IntLinkedOpenHashMap at = poured.get(pos);
            for (final int gas : at.keySet().toIntArray()) {
                final int layers = at.get(gas) / LAYER_MB;
                if (layers == 0) {
                    continue;
                }
                final int placed = layers - add(Pos.x(pos), Pos.y(pos), Pos.z(pos), gas, layers, now);
                at.addTo(gas, -placed * LAYER_MB);
                if (at.get(gas) == 0) {
                    at.remove(gas);
                }
            }
            if (at.isEmpty()) {
                poured.remove(pos);
            }
        }
    }

    /**
     * Closes a cell to {@link #add} and {@link #take} until {@link #letGo}. An update writes several cells, and each write
     * may tell the blocks beside it. If one of those took gas from a cell the update has read and not yet written, that gas
     * would be there twice; what it put in there would be lost.
     */
    void claim(final long pos) {
        claimed.add(pos);
    }

    /** The update under way counts on no cell any more. */
    void letGo() {
        claimed.clear();
    }

    private int roomFor(final long pos, final int cell, final int gas) {
        return claimed.contains(pos) ? 0 : room(cell, gas);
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

    /** Keeps a cell from moving by itself until a game time. Of several holds the longest counts. */
    public void hold(final int x, final int y, final int z, final long until) {
        heldUntil.mergeLong(Pos.of(x, y, z), until, Math::max);
    }

    /**
     * Wakes the gas whose hold has run out. Once a tick, before the engine's. In a chunk that does not tick a hold goes on
     * until it does: gas there cannot be woken.
     *
     * @param ticks as for {@link #sortChunks}
     */
    public void endHolds(final LongPredicate ticks, final long now) {
        final var all = heldUntil.long2LongEntrySet().fastIterator();
        while (all.hasNext()) {
            final Long2LongMap.Entry hold = all.next();
            if (hold.getLongValue() <= now && ticks.test(Pos.chunk(hold.getLongKey()))) {
                final long pos = hold.getLongKey();
                all.remove();
                goOn(pos, now);
            }
        }
    }

    /** Has gas that was held looked at now, also if it waits for something far off by now, such as its time to settle. */
    private void goOn(final long pos, final long now) {
        if (queue.due(pos, now) > now) {
            queue.drop(pos);
        }
        wakeIfGas(pos, now);
    }

    /** Ends a hold early, or cleans up one that ran out, and wakes the gas there. */
    public void release(final int x, final int y, final int z, final long now) {
        heldUntil.remove(Pos.of(x, y, z));
        goOn(Pos.of(x, y, z), now);
    }

    /** Forgets all that waits, is held or was poured in at a cell. What gas is there stays, asleep until something wakes it. */
    public void still(final int x, final int y, final int z) {
        final long pos = Pos.of(x, y, z);
        queue.drop(pos);
        stillSince.remove(pos);
        heldUntil.remove(pos);
        primed.remove(pos);
        poured.remove(pos);
    }

    // --- Grades ---

    /** The grade of a cell's gas; null for plain gas, and where there is none. */
    public Object gradeAt(final int x, final int y, final int z) {
        return gradeOf(Pos.of(x, y, z));
    }

    /** A cell that its chunk was saved with, graded. For a cell that still holds its gas. */
    public void restoreGrade(final long pos, final Object grade) {
        grades.computeIfAbsent(Pos.chunk(pos), c -> new Long2ObjectOpenHashMap<>()).put(pos, grade);
    }

    /** The cloud of a cell was taken away by something other than the engine: what comes there next is other gas. */
    public void cloudGone(final int x, final int y, final int z) {
        grade(Pos.of(x, y, z), null);
    }

    /** The graded cells of a chunk. Not to be kept or changed. */
    public Long2ObjectMap<Object> gradesIn(final long chunk) {
        final Long2ObjectMap<Object> in = grades.get(chunk);
        return in == null ? Long2ObjectMaps.emptyMap() : in;
    }

    Object gradeOf(final long pos) {
        final Long2ObjectOpenHashMap<Object> in = grades.get(Pos.chunk(pos));
        return in == null ? null : in.get(pos);
    }

    void grade(final long pos, final Object grade) {
        final long chunk = Pos.chunk(pos);
        final Long2ObjectOpenHashMap<Object> in = grades.get(chunk);
        if (grade != null) {
            if (grade == (in == null ? null : in.get(pos))) {
                return;
            }
            restoreGrade(pos, grade);
        } else if (in == null || in.remove(pos) == null) {
            return;
        } else if (in.isEmpty()) {
            grades.remove(chunk);
        }
        queue.changed().add(chunk);
    }

    /** The cells waiting for an update. */
    public int queued() {
        return queue.size();
    }

    /** The game time a cell's update is due, or {@code otherwise} if it is not waiting for one. */
    public long dueAt(final int x, final int y, final int z, final long otherwise) {
        return queue.due(Pos.of(x, y, z), otherwise);
    }

    // --- Chunks ---

    /**
     * Cells of chunks that do not tick are set aside, and those of chunks that tick again are brought back. Once a tick,
     * before the engine's: an update there would find the cell blocked and forget it.
     *
     * @param ticks whether a chunk, as {@link Pos#chunk} numbers it, ticks
     */
    public void sortChunks(final LongPredicate ticks, final long now) {
        for (final long chunk : queue.chunks()) {
            if (!ticks.test(chunk)) {
                queue.setAside(chunk);
            } else if (queue.isAside(chunk)) {
                queue.bringBack(chunk, now);
            }
        }
    }

    /** A cell that its chunk was saved with, waiting. It goes on when the chunk ticks. No cell is read for it. */
    public void restore(final long pos, final long due) {
        queue.restore(pos, due);
    }

    /** The waiting cells of a chunk and when each is due. Not to be kept or changed. */
    public Long2LongMap waitingIn(final long chunk) {
        return queue.cells(chunk);
    }

    /** The chunks whose waiting cells or grades have changed. The caller takes out each one it has saved. */
    public LongSet unsaved() {
        return queue.changed();
    }

    /** A chunk was unloaded: nothing of it waits or is held here any more. What was poured in there stays, or it would be lost. */
    public void forgetChunk(final long chunk) {
        for (final long pos : queue.cells(chunk).keySet()) {
            stillSince.remove(pos);
            primed.remove(pos);
        }
        heldUntil.keySet().removeIf((final long pos) -> Pos.chunk(pos) == chunk);
        grades.remove(chunk);
        queue.forget(chunk);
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

    /** Leaves {@code layers} of the gas a cell holds, of the grade it has, or air for none. {@code had} is what it held. */
    boolean write(final long pos, final int gas, final int layers, final int had) {
        return write(pos, gas, layers, had, layers == 0 ? null : gradeOf(pos));
    }

    /** Any gas, with a grade for what is there then. The grade comes first, since a block told of the write may take the gas at once. */
    boolean write(final long pos, final int gas, final int layers, final int had, final Object grade) {
        stillSince.remove(pos);
        final Object before = gradeOf(pos);
        grade(pos, grade);
        if (set(pos, layers == 0 ? AIR : CellAccess.gas(gas, layers), had)) {
            return true;
        }
        grade(pos, before);
        return false;
    }

    /** Puts {@code n} more layers of a gas and of one grade into a cell that held {@code had}: air, or the same gas. */
    boolean join(final long pos, final int gas, final int n, final Object grade, final int had) {
        final int layers = CellAccess.layersOf(had);
        final Object there = layers == 0 ? null : gradeOf(pos);
        return write(pos, gas, layers + n, had, layers == 0 || there == null && grade == null ? grade : grading.merge(there, layers, grade, n));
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
        final Object fromP = gradeOf(p);
        grade(p, gradeOf(q));
        grade(q, fromP);
        return true;
    }

    private boolean set(final long pos, final int cell, final int had) {
        return cells.write(Pos.x(pos), Pos.y(pos), Pos.z(pos), cell, had);
    }

    void vibrate(final long pos, final String event) {
        around.vibrate(Pos.x(pos), Pos.y(pos), Pos.z(pos), event);
    }

    // --- Explosions ---

    /**
     * An explosion is about to clear these cells. The gas around them is woken. A cell of a gas that explodes goes off by
     * itself instead, at its next update.
     *
     * @param reached cells as {@link Pos} numbers them
     * @return the cells to take out of the explosion
     */
    public LongArrayList exploded(final LongList reached, final long now) {
        final LongArrayList spared = new LongArrayList();
        final LongOpenHashSet seen = new LongOpenHashSet();
        for (int i = 0; i < reached.size(); i++) {
            final long pos = reached.getLong(i);
            final int cell = read(pos);
            if (cell >= 0 && rules.ignition(CellAccess.gasOf(cell)) != null) {
                spared.add(pos);
                prime(pos, now);
            }
            for (int a = 0; a < 6; a++) {
                wakeOnce(Pos.offset(pos, Pos.DX[a], Pos.DY[a], Pos.DZ[a]), seen, now);
            }
            for (int s = 0; s < 4; s++) {
                wakeOnce(Pos.offset(Pos.side(pos, s), 0, -1, 0), seen, now);
            }
        }
        return spared;
    }

    private void wakeOnce(final long pos, final LongOpenHashSet seen, final long now) {
        if (seen.add(pos)) {
            wakeIfGas(pos, now);
        }
    }

    void prime(final long pos, final long due) {
        primed.add(pos);
        queue.add(pos, due);
    }

    /** Whether a blast has set the cell alight, which this ends. */
    boolean takePrimed(final long pos) {
        return primed.remove(pos);
    }

    // --- Settling ---

    boolean settles(final int gas) {
        return !ultraWarm && gases.get(gas).settles();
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
        grade(pos, null);
        wakeWide(pos, now + 1);
        vibrate(pos, Rule.FLUID_PLACED);
        return true;
    }
}
