package dev.acemagex.stint.replay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.stint.step.Carving;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.20.0: a quarter turn moves cells, points, faces and chips alike, so that a carving comes out the same turned. */
class TurnTest {

    private static final int N = 16;

    private static void near(final Vec3 want, final Vec3 got, final String what) {
        assertEquals(0, want.distanceTo(got), 1e-6, what + ": " + want + " and " + got);
    }

    /** A block two high with holes in it, unlike itself however it is turned. */
    private static CellGrid worn() {
        final CellGrid g = CellGrid.full(N, N, 2 * N, N);
        final IntArrayList out = new IntArrayList();
        for (int i = 0; i < g.size(); i++) if ((g.x(i) * 7 + g.y(i) * 3 + g.z(i) * 11) % 5 == 0 || g.x(i) + 2 * g.z(i) < 9) out.add(i);
        g.remove(out);
        return g;
    }

    private static Vec3 centre(final CellGrid g, final int cell) {
        return new Vec3(g.x(cell) + 0.5, g.y(cell) + 0.5, g.z(cell) + 0.5).scale(1.0 / N);
    }

    @Test
    void aCellGoesWhereItsMiddleGoesAndBack() {
        final CellGrid g = CellGrid.full(N, N, 2 * N, N);
        for (final Rotation r : Rotation.values()) {
            for (int i = 0; i < g.size(); i++) {
                final int c = Turn.cell(i, N, r);
                near(Turn.point(centre(g, i), r), centre(g, c), r + " of cell " + i);
                assertEquals(i, Turn.cell(c, N, Turn.back(r)));
            }
        }
    }

    @Test
    void aPointOnAFaceStaysOnTheFaceThatGoesWithIt() {
        final BlockPos beside = new BlockPos(2, 1, -1);
        for (final Rotation r : Rotation.values()) {
            for (final Direction d : Direction.values()) {
                final Anchor.Face f = new Anchor.Face(beside, d, 0.25F, 0.875F);
                final Anchor.Face t = Turn.face(f, r);
                near(Turn.point(f.world(), r), t.world(), r + " of " + d);
                assertEquals(r.rotate(d), t.face());
                assertEquals(f, Turn.face(t, Turn.back(r)));
            }
        }
    }

    @Test
    void aTurnedChipTakesTheTurnedCells() {
        final CellGrid g = worn();
        int taken = 0;
        for (final Rotation r : Rotation.values()) {
            final CellGrid turned = CellGrid.of(new dev.acemagex.heddle.api.CellSnapshot(7, 0, Turn.cells(g.mask(), r)));
            for (int cell = 0; cell < g.size(); cell += 37) {
                for (final Direction d : Direction.values()) {
                    // sizes 1 to 3, every lean, a plane or not
                    for (int tag = 1; tag < 32; tag++) {
                        if ((tag & 3) == 0) continue;
                        final CellChip c = new CellChip(cell, d, tag);
                        final CellChip t = Carving.turned(c, Turn.cell(cell, N, r), r);
                        final Set<Integer> want = new TreeSet<>();
                        Carving.cells(g, c).forEach(i -> want.add(Turn.cell(i, N, r)));
                        assertEquals(want, new TreeSet<>(Carving.cells(turned, t)), r + " of " + c);
                        assertEquals(c, Carving.turned(t, cell, Turn.back(r)));
                        taken += want.size();
                    }
                }
            }
        }
        // control: the chips do take cells
        assertEquals(true, taken > 100_000, "only " + taken + " cells taken");
    }

    @Test
    void aFrameWritesPlacesAsIfAtTheOriginUnturned() {
        final BlockPos at = new BlockPos(-1204, 71, 993);
        for (final Rotation r : Rotation.values()) {
            final Frame f = new Frame(at, r);
            // a step out of the block's face that faces south in a recording
            final Direction front = r.rotate(Direction.SOUTH);
            final Vec3 world = Vec3.atCenterOf(at).add(front.getStepX() * 2.5, 1.2, front.getStepZ() * 2.5);
            near(new Vec3(0.5, 1.7, 3), f.in(world), r + " in");
            near(world, f.out(f.in(world)), r + " out");
        }
    }
}
