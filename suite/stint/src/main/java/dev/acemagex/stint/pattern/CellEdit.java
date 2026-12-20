package dev.acemagex.stint.pattern;

import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

/** Cells taken off, then cells put on: what every tool of the pattern editor comes down to. Pure. */
public record CellEdit(IntList off, IntList on) {

    public static final CellEdit NONE = new CellEdit(IntList.of(), IntList.of());

    public boolean isEmpty() {
        return off.isEmpty() && on.isEmpty();
    }

    public CellMask applied(final CellMask cells) {
        return EditHistory.changed(cells, off, on);
    }

    /** This edit and then another as one: a cell the second takes off is not put on by the first. */
    public CellEdit then(final CellEdit next) {
        final IntOpenHashSet offs = new IntOpenHashSet(off);
        offs.addAll(next.off);
        final IntOpenHashSet ons = new IntOpenHashSet(on);
        ons.removeAll(next.off);
        ons.addAll(next.on);
        return new CellEdit(new IntArrayList(offs), new IntArrayList(ons));
    }
}
