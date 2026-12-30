package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Optional;

/**
 * A body's cells on this client (0.13.0, suite/heddle/docs/scenes-cell-bodies.md): the server's grid as last confirmed, the
 * server's changes applied to it, and this client's predicted chips, each gone until a change confirms it, the grid is
 * replaced, or {@code PREDICT_MILLIS} pass. Pure (no game class but the api's), so a plain test drives it with its own
 * clock. {@link #stamp()} moves whenever the drawn cells change, which is when a mesh is rebuilt. Client thread only.
 */
final class BodyCells implements CellMesher.Cells {

    private final CellGrid grid;
    private final Optional<CellMask> guide;
    private final long predictNanos;
    /** Predicted cells and when each prediction ends, in nanoseconds of the caller's clock. */
    private final Int2LongOpenHashMap predicted = new Int2LongOpenHashMap();
    private int stamp;
    private CellMask drawnCache;
    private int drawnStamp = -1;

    BodyCells(final CellSnapshot confirmed, final Optional<CellMask> guide, final long predictMillis) {
        this.grid = CellGrid.of(confirmed);
        this.guide = guide;
        this.predictNanos = predictMillis * 1_000_000L;
    }

    /** Whether a put's snapshot is this grid as confirmed (the same identity and version): then this state is kept. */
    boolean same(final CellSnapshot s) {
        return s.id() == grid.id() && s.version() == grid.version();
    }

    CellSnapshot confirmed() {
        return grid.snapshot();
    }

    CellGrid grid() {
        return grid;
    }

    /** The server's change; see {@code BodyHandle.apply}. */
    boolean apply(final CellChanges changes) {
        if (!grid.apply(changes)) return false;
        if (changes.isEmpty()) return true;
        if (!changes.added().isEmpty()) {
            predicted.clear();
        } else {
            for (int i = 0; i < changes.removed().size(); i++) predicted.remove(changes.removed().getInt(i));
        }
        stamp++;
        return true;
    }

    /** This client's chips: each solid, not yet predicted cell is drawn and picked as gone until {@code now + PREDICT_MILLIS}. */
    void predict(final IntList cells, final long nowNanos) {
        boolean changed = false;
        for (int i = 0; i < cells.size(); i++) {
            final int c = cells.getInt(i);
            if (!grid.solid(c) || predicted.containsKey(c)) continue;
            predicted.put(c, nowNanos + predictNanos);
            changed = true;
        }
        if (changed) stamp++;
    }

    /** Ends the predictions whose time is up (the server never confirmed them): those cells are drawn again. */
    void expire(final long nowNanos) {
        if (predicted.isEmpty()) return;
        if (predicted.values().removeIf(deadline -> deadline - nowNanos <= 0)) stamp++;
    }

    int predictions() {
        return predicted.size();
    }

    /** Moves whenever the drawn cells change. */
    int stamp() {
        return stamp;
    }

    @Override
    public int nx() {
        return grid.nx();
    }

    @Override
    public int ny() {
        return grid.ny();
    }

    @Override
    public int nz() {
        return grid.nz();
    }

    @Override
    public boolean solid(final int x, final int y, final int z) {
        if (!grid.solid(x, y, z)) return false;
        return predicted.isEmpty() || !predicted.containsKey(grid.index(x, y, z));
    }

    /** Whether the cell is drawn solid (index form). */
    boolean solid(final int index) {
        return grid.solid(index) && (predicted.isEmpty() || !predicted.containsKey(index));
    }

    @Override
    public boolean guide(final int x, final int y, final int z) {
        return guide.isPresent() && guide.get().has(x, y, z);
    }

    Optional<CellMask> guideMask() {
        return guide;
    }

    /** What the player sees, as a mask: the confirmed cells less the predictions. Cached per stamp. */
    CellMask drawn() {
        if (drawnStamp != stamp || drawnCache == null) {
            if (predicted.isEmpty()) {
                drawnCache = grid.mask();
            } else {
                final CellGrid g = grid.copy();
                final IntArrayList all = new IntArrayList(predicted.keySet());
                // in steps of one change's cap: remove() refuses more at once
                for (int from = 0; from < all.size(); from += CellChanges.MAX_CELLS) {
                    g.remove(all.subList(from, Math.min(all.size(), from + CellChanges.MAX_CELLS)));
                }
                drawnCache = g.mask();
            }
            drawnStamp = stamp;
        }
        return drawnCache;
    }
}
