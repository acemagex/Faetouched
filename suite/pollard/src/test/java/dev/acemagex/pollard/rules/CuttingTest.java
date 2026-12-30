package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Cuts begun, let be and gone on with; and the line a cut draws round the wood. */
class CuttingTest {

    private static final int WHOLE = 40;

    @Test
    void aHoldCutsATickATick() {
        final Cutting cutting = Cutting.NONE.on(3, 1000);
        assertTrue(cutting.goes());
        assertEquals(0, cutting.done(3, 1000));
        assertEquals(12.5, cutting.done(3, 1012.5));
        assertEquals(0, cutting.done(2, 1012), "nobody cuts there");
        assertEquals(0, cutting.done(3, 990), "a clock behind the server's undoes nothing");
    }

    @Test
    void aCutLetBeKeepsItsDepth() {
        final Cutting one = Cutting.NONE.on(3, 1000).still(1012, WHOLE);
        assertFalse(one.goes());
        assertEquals(12, one.done(3, 5000));
        final Cutting two = one.on(5, 2000).still(2007, WHOLE).on(3, 3000);
        assertEquals(17, two.done(3, 3005));
        assertEquals(7, two.done(5, 3005));
    }

    /** Only a hold cuts through: let go a tick too early, however late the server hears of it, it hangs by a tick. */
    @Test
    void lettingGoNeverCutsThrough() {
        assertEquals(WHOLE - 1, Cutting.NONE.on(1, 0).still(WHOLE + 100, WHOLE).done(1, 0));
    }

    @Test
    void aHoldNobodyEndedCountsForNothing() {
        final Cutting cutting = Cutting.NONE.on(1, 0).still(5, WHOLE).on(1, 100).unheld();
        assertFalse(cutting.goes());
        assertEquals(5, cutting.done(1, 1_000_000));
    }

    @Test
    void whatIsGoneIsForgotten() {
        final Cutting cutting = new Cutting(Map.of(2, 5, 4, 6, 6, 7), 4, 100).without(place -> place >= 4);
        assertEquals(new Cutting(Map.of(2, 5), 0, 0), cutting);
    }

    @Test
    void itIsReadBackAsItWasWritten() {
        final Cutting cutting = new Cutting(Map.of(2, 5, 4, 6), 4, 1234567890123L);
        assertEquals(cutting, Cutting.read(cutting.write()));
        assertEquals(Cutting.NONE, Cutting.read(Cutting.NONE.write()));
    }

    // ---- the line round it -----------------------------------------------------------------------------------------------

    private static final Vec3 MIDDLE = new Vec3(1, 2, 3);
    private static final double HALF = 0.5;

    @Test
    void theLineGoesRoundAllFourFaces() {
        for (final Direction along : Direction.values()) {
            final List<Girth.Point> round = new Girth(MIDDLE, along, HALF).round();
            assertEquals(8, round.size());
            assertEquals(4, round.stream().map(Girth.Point::faces).distinct().count());
            for (int n = 0; n < 8; n++) {
                final Girth.Point p = round.get(n);
                final Vec3 out = p.at().subtract(MIDDLE);
                assertEquals(HALF, out.dot(Vec3.atLowerCornerOf(p.faces().getNormal())), 1e-9, along + ": point " + n + " lies on its face");
                assertEquals(0, out.dot(Vec3.atLowerCornerOf(along.getNormal())), 1e-9, along + ": point " + n + " lies in the cut");
                // from one face to the next at one corner
                if (n % 2 == 1) assertTrue(p.at().distanceTo(round.get((n + 1) % 8).at()) < 1e-9, along + ": corner " + n);
            }
        }
    }

    @Test
    void aCutGoesInFromAbove() {
        final Girth girth = new Girth(MIDDLE, Direction.EAST, HALF);
        for (final double share : new double[] {0, 0.25, 0.5, 1}) {
            final List<Girth.Point> cut = girth.through(share);
            assertEquals(MIDDLE.y + HALF - share, cut.get(0).at().y, 1e-9);
            assertEquals(MIDDLE.y + HALF - share, cut.get(5).at().y, 1e-9);
            assertTrue(cut.get(1).at().distanceTo(cut.get(2).at()) < 1e-9 && cut.get(3).at().distanceTo(cut.get(4).at()) < 1e-9, "its corners meet");
            assertEquals(Direction.UP, cut.get(2).faces());
            assertEquals(cut.get(0).faces(), cut.get(5).faces().getOpposite());
        }
        assertEquals(girth.through(1), girth.through(1.5));
    }
}
