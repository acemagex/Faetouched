package dev.acemagex.stint.pattern;

import com.google.gson.JsonElement;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A pattern being edited, with undo and redo (docs/api-sketch-patterns.md, section 3): the cells, and the whole mask as it
 * was before each stroke. The edits of one stroke (a held drag) undo together. Pure; one thread.
 */
public final class EditHistory {

    /** Strokes kept to undo (a mask is 1 KiB). */
    public static final int MAX = 200;
    /** No stroke is open: the next edit begins an entry whatever its number. */
    private static final long NONE = Long.MIN_VALUE;

    /** Which pattern the cells are: its name, and the other mods' keys of its file. */
    public record Label(Optional<ResourceLocation> name, Map<String, JsonElement> others) {
        public static final Label NONE = new Label(Optional.empty(), Map.of());

        public Label {
            others = Map.copyOf(others);
        }
    }

    private record Held(CellMask cells, Label label) { }

    private Deque<Held> undo = new ArrayDeque<>();
    private Deque<Held> redo = new ArrayDeque<>();
    private CellMask cells;
    private Label label;
    private long stroke = NONE;

    public EditHistory(final CellMask cells, final Label label) {
        this.cells = cells;
        this.label = label;
    }

    public CellMask cells() {
        return cells;
    }

    /** Which pattern the cells are now: an undo past a load brings back the name they had before it. */
    public Label label() {
        return label;
    }

    /** The pattern was saved under a name: every state of the same pattern goes by it, so an undo after a save keeps it. */
    public void relabel(final Label now) {
        final Label was = label;
        undo = relabelled(undo, was, now);
        redo = relabelled(redo, was, now);
        label = now;
    }

    private static Deque<Held> relabelled(final Deque<Held> all, final Label was, final Label now) {
        final Deque<Held> out = new ArrayDeque<>(all.size());
        for (final Held h : all) out.addLast(h.label().equals(was) ? new Held(h.cells(), now) : h);
        return out;
    }

    /** Another pattern in place of this one, as a stroke of its own. */
    public void open(final CellMask other, final Label as) {
        push();
        stroke = NONE;
        cells = other;
        label = as;
    }

    private void push() {
        undo.addLast(new Held(cells, label));
        while (undo.size() > MAX) undo.removeFirst();
        redo.clear();
    }

    /** Takes {@code off} away, then puts {@code on} in, as part of a stroke; false, with nothing kept, when no cell changed. */
    public boolean edit(final long strokeNow, final IntList off, final IntList on) {
        final CellMask next = changed(cells, off, on);
        if (next.equals(cells)) return false;
        if (strokeNow != stroke) {
            push();
            stroke = strokeNow;
        }
        redo.clear();
        cells = next;
        return true;
    }

    public boolean undo() {
        stroke = NONE;
        if (undo.isEmpty()) return false;
        redo.addLast(new Held(cells, label));
        take(undo.removeLast());
        return true;
    }

    public boolean redo() {
        stroke = NONE;
        if (redo.isEmpty()) return false;
        undo.addLast(new Held(cells, label));
        take(redo.removeLast());
        return true;
    }

    private void take(final Held h) {
        cells = h.cells();
        label = h.label();
    }

    public int undos() {
        return undo.size();
    }

    public int redos() {
        return redo.size();
    }

    /** A mask less some cells, then with others. */
    public static CellMask changed(final CellMask cells, final IntList off, final IntList on) {
        final CellGrid g = CellGrid.of(new CellSnapshot(0, 0, cells));
        g.remove(off);
        g.add(on);
        return g.mask();
    }
}
