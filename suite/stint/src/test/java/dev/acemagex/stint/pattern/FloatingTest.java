package dev.acemagex.stint.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;

/** B-197 (docs/api-sketch-patterns.md, sections 3 and 4.5): moving, turning and mirroring a piece, merging it, and undo. */
class FloatingTest {

    private static final Size LOG = Size.LOG;

    /** A box of cells with one corner cell missing, so no turn or mirror of it looks like another. */
    private static IntList piece(final int x, final int y, final int z, final int dx, final int dy, final int dz) {
        final IntArrayList out = new IntArrayList();
        for (int i = 0; i < dx; i++) for (int j = 0; j < dy; j++) for (int k = 0; k < dz; k++) out.add(LOG.index(x + i, y + j, z + k));
        if (out.size() > 2) out.removeInt(0);
        return out;
    }

    private static Set<Integer> set(final IntList l) {
        return new IntOpenHashSet(l);
    }

    @Test
    void aPositiveQuarterGoesCounterClockwise() {
        assertEquals(new Vec3i(0, 0, -1), Turn.about(Direction.Axis.Y, 1).apply(new Vec3i(1, 0, 0)));
        assertEquals(new Vec3i(0, 0, 1), Turn.about(Direction.Axis.X, 1).apply(new Vec3i(0, 1, 0)));
        assertEquals(new Vec3i(0, 1, 0), Turn.about(Direction.Axis.Z, 1).apply(new Vec3i(1, 0, 0)));
        assertEquals(Turn.about(Direction.Axis.Z, 3), Turn.about(Direction.Axis.Z, -1));
    }

    @Test
    void thenIsOneAfterTheOther() {
        final Vec3i v = new Vec3i(1, 2, 3);
        final Set<Vec3i> all = new HashSet<>();
        for (final Direction.Axis a : Direction.Axis.values()) {
            for (int q = 0; q < 4; q++) {
                for (final Direction.Axis b : Direction.Axis.values()) {
                    for (int r = 0; r < 4; r++) {
                        for (final Turn m : new Turn[] {Turn.NONE, Turn.mirror(a)}) {
                            final Turn first = Turn.about(a, q).then(m);
                            final Turn second = Turn.about(b, r);
                            assertEquals(second.apply(first.apply(v)), first.then(second).apply(v));
                            all.add(first.then(second).apply(v));
                        }
                    }
                }
            }
        }
        assertEquals(48, all.size(), "every turn and mirror is reached");
    }

    @Test
    void fourQuartersAndTwoMirrorsGiveTheFirstCellsBackWhateverTheSides() {
        int pieces = 0;
        for (int dx = 1; dx <= 4; dx++) {
            for (int dy = 1; dy <= 4; dy++) {
                for (int dz = 1; dz <= 4; dz++) {
                    final IntList cells = piece(6, 14, 6, dx, dy, dz);
                    for (final Direction.Axis axis : Direction.Axis.values()) {
                        Floating f = Floating.lift(LOG, cells);
                        for (int q = 1; q <= 4; q++) {
                            f = f.rotate(axis, 1);
                            assertEquals(cells.size(), set(f.placed()).size(), "no two cells meet, none is lost");
                        }
                        assertEquals(set(cells), set(f.placed()));
                        assertEquals(set(cells), set(Floating.lift(LOG, cells).mirror(axis).mirror(axis).placed()));
                        assertEquals(set(cells), set(Floating.lift(LOG, cells).rotate(axis, 1).rotate(axis, -1).placed()));
                        pieces++;
                    }
                }
            }
        }
        assertEquals(64 * 3, pieces);
    }

    @Test
    void turningAtAWallComesBackToo() {
        // a bar lying against the west wall, turned upright: it is pushed back inside while it needs to be, and no longer
        final IntList bar = piece(0, 10, 0, 1, 1, 8);
        Floating f = Floating.lift(LOG, bar);
        for (int q = 0; q < 4; q++) {
            f = f.rotate(Direction.Axis.Y, 1);
            assertEquals(0, f.outside());
        }
        assertEquals(set(bar), set(f.placed()));
        assertNotEquals(set(bar), set(f.rotate(Direction.Axis.Y, 1).placed()), "a quarter turn does move it");
    }

    @Test
    void aMoveIsKeptInsideTheLogAndLeavesTheWallAtOnce() {
        final Floating f = Floating.lift(LOG, piece(4, 4, 4, 2, 2, 2));
        assertEquals(set(piece(7, 3, 4, 2, 2, 2)), set(f.move(new Vec3i(3, -1, 0)).placed()));
        final Floating pushed = f.move(new Vec3i(40, 0, 0));
        assertEquals(set(piece(14, 4, 4, 2, 2, 2)), set(pushed.placed()));
        assertEquals(set(piece(13, 4, 4, 2, 2, 2)), set(pushed.move(new Vec3i(-1, 0, 0)).placed()), "no distance is owed");
    }

    @Test
    void aPieceLongerThanTheLogIsWideSaysHowMuchIsOutside() {
        final IntList shaft = piece(7, 0, 7, 1, 32, 1);
        final Floating lying = Floating.lift(LOG, shaft).rotate(Direction.Axis.Z, 1);
        assertEquals(shaft.size() - 16, lying.outside());
        assertEquals(0, lying.rotate(Direction.Axis.Z, 1).outside());
    }

    @Test
    void mirroringIsNotTurning() {
        // an L in a plane: mirrored along x its foot points the other way
        final IntList l = IntList.of(LOG.index(5, 5, 5), LOG.index(5, 6, 5), LOG.index(5, 7, 5), LOG.index(6, 5, 5));
        assertEquals(Set.of(LOG.index(6, 5, 5), LOG.index(6, 6, 5), LOG.index(6, 7, 5), LOG.index(5, 5, 5)), set(Floating.lift(LOG, l).mirror(Direction.Axis.X).placed()));
    }

    @Test
    void placingMergesAndOneUndoTakesItAllBack() {
        final IntList wall = piece(8, 4, 4, 1, 4, 4);
        final IntList moved = piece(4, 4, 4, 2, 2, 2);
        final IntArrayList all = new IntArrayList(wall);
        all.addAll(moved);
        final CellMask before = LOG.mask(all);
        final EditHistory h = new EditHistory(before, EditHistory.Label.NONE);
        final Floating f = Floating.lift(LOG, moved).move(new Vec3i(3, 0, 0));
        assertTrue(h.edit(1, f.lifted(), f.placed()));
        final Set<Integer> expect = set(wall);
        expect.addAll(f.placed());
        assertEquals(expect, set(Size.cells(h.cells())), "what it landed on stays, its old place is empty");
        assertTrue(h.undo());
        assertEquals(before, h.cells());
        assertFalse(h.undo());
        assertTrue(h.redo());
        assertEquals(expect, set(Size.cells(h.cells())));
        // a paste leaves its source
        final EditHistory p = new EditHistory(before, EditHistory.Label.NONE);
        final Floating copy = Floating.paste(LOG, moved).move(new Vec3i(0, 10, 0));
        p.edit(1, copy.lifted(), copy.placed());
        assertEquals(before.count() + moved.size(), p.cells().count());
    }

    @Test
    void aPieceMovedOverItsOwnPlaceLosesNothing() {
        final IntList bar = piece(4, 4, 4, 4, 1, 1);
        final Floating f = Floating.lift(LOG, bar).move(new Vec3i(1, 0, 0));
        final EditHistory h = new EditHistory(LOG.mask(bar), EditHistory.Label.NONE);
        h.edit(1, f.lifted(), f.placed());
        assertEquals(set(f.placed()), set(Size.cells(h.cells())));
    }

    // ---- the history -----------------------------------------------------------------------------------------------

    @Test
    void aStrokeUndoesWholeAndAnUndoEndsIt() {
        final EditHistory h = new EditHistory(LOG.mask(IntList.of()), EditHistory.Label.NONE);
        h.edit(7, IntList.of(), IntList.of(1));
        h.edit(7, IntList.of(), IntList.of(2));
        h.edit(8, IntList.of(), IntList.of(3));
        assertEquals(2, h.undos());
        h.undo();
        assertEquals(IntList.of(1, 2), Size.cells(h.cells()));
        // the same stroke going on after an undo is an entry of its own, never joined to what was undone
        h.edit(8, IntList.of(), IntList.of(4));
        assertEquals(0, h.redos(), "a new edit drops what could be redone");
        h.undo();
        assertEquals(IntList.of(1, 2), Size.cells(h.cells()));
        h.undo();
        assertEquals(IntList.of(), Size.cells(h.cells()));
        h.redo();
        h.redo();
        assertEquals(IntList.of(1, 2, 4), Size.cells(h.cells()));
        assertFalse(h.redo());
    }

    @Test
    void anEditThatChangesNothingIsNoEntry() {
        final EditHistory h = new EditHistory(LOG.mask(IntList.of(5)), EditHistory.Label.NONE);
        h.edit(1, IntList.of(5), IntList.of());
        h.undo();
        assertFalse(h.edit(2, IntList.of(9), IntList.of(5)));
        assertEquals(0, h.undos());
        assertEquals(1, h.redos(), "and it keeps what can be redone");
    }

    private static EditHistory.Label named(final String id) {
        return new EditHistory.Label(java.util.Optional.of(net.minecraft.resources.ResourceLocation.parse(id)), java.util.Map.of());
    }

    @Test
    void anUndonePatternTakesItsNameWithIt() {
        // a load undone must not leave the first pattern's cells under the second one's name, or a save would write over it
        final EditHistory h = new EditHistory(LOG.mask(IntList.of(1)), named("pack:a"));
        h.edit(1, IntList.of(), IntList.of(2));
        h.open(LOG.mask(IntList.of(9)), named("pack:b"));
        assertEquals(named("pack:b"), h.label());
        h.edit(1, IntList.of(), IntList.of(10));
        h.undo();
        assertEquals(IntList.of(9), Size.cells(h.cells()), "an edit after a load is a stroke of its own");
        h.undo();
        assertEquals(named("pack:a"), h.label());
        assertEquals(IntList.of(1, 2), Size.cells(h.cells()));
        h.redo();
        assertEquals(named("pack:b"), h.label());
    }

    @Test
    void aSaveNamesEveryStateOfThatPatternAndNoOther() {
        final EditHistory h = new EditHistory(LOG.mask(IntList.of()), EditHistory.Label.NONE);
        h.edit(1, IntList.of(), IntList.of(1));
        h.open(LOG.mask(IntList.of(9)), named("pack:b"));
        h.edit(2, IntList.of(), IntList.of(10));
        h.relabel(named("pack:c"));
        h.undo();
        assertEquals(named("pack:c"), h.label(), "an undo after a save keeps the name");
        h.undo();
        assertEquals(EditHistory.Label.NONE, h.label(), "the pattern before the load is still unnamed");
        h.relabel(named("pack:a"));
        h.undo();
        assertEquals(named("pack:a"), h.label());
        h.redo();
        h.redo();
        assertEquals(named("pack:c"), h.label());
    }

    @Test
    void editsWaitingForTheTickJoinIntoOne() {
        // random runs of edits, each joined to the last, against the same edits made one by one
        final java.util.Random r = new java.util.Random(197);
        for (int run = 0; run < 200; run++) {
            final IntArrayList start = new IntArrayList();
            for (int i = 0; i < 12; i++) if (r.nextBoolean()) start.add(i);
            CellMask one = LOG.mask(start);
            CellEdit all = CellEdit.NONE;
            for (int k = 0; k < 6; k++) {
                final IntArrayList off = new IntArrayList();
                final IntArrayList on = new IntArrayList();
                for (int i = 0; i < 12; i++) {
                    if (r.nextInt(3) == 0) off.add(i);
                    if (r.nextInt(3) == 0) on.add(i);
                }
                final CellEdit next = new CellEdit(off, on);
                one = next.applied(one);
                all = all.then(next);
            }
            assertEquals(one, all.applied(LOG.mask(start)));
        }
    }

    @Test
    void theOldestStrokesGoPastTheCap() {
        final EditHistory h = new EditHistory(LOG.mask(IntList.of()), EditHistory.Label.NONE);
        for (int i = 0; i < EditHistory.MAX + 5; i++) h.edit(i, IntList.of(), IntList.of(i));
        assertEquals(EditHistory.MAX, h.undos());
        while (h.undo()) { }
        assertEquals(5, h.cells().count());
        assertEquals(EditHistory.MAX, h.redos());
    }
}
