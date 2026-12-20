package dev.acemagex.lode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.acemagex.lode.api.VeinRecord;
import dev.acemagex.lode.data.RodFile;
import dev.acemagex.lode.rod.DowseState;
import dev.acemagex.lode.rod.Dowsing;
import dev.acemagex.lode.rod.DowsingServer;
import dev.acemagex.lode.rod.RodAim;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The dowsing rod's rule (B-173) over a stand-in world, and the rod file's codec. */
class DowsingTest {

    static final ResourceLocation TIN = ResourceLocation.parse("mypack:tin"), COPPER = ResourceLocation.parse("mypack:copper");

    /** A stand-in world: the given records, and a set of centres counted as worked out. */
    record Stand(List<VeinRecord> veins, Set<BlockPos> workedOut) implements Dowsing.World {
        Stand(final VeinRecord... veins) {
            this(List.of(veins), new HashSet<>());
        }

        @Override
        public List<VeinRecord> veinsNear(final BlockPos feet, final int range) {
            return veins;
        }

        @Override
        public boolean worked(final VeinRecord vein, final int radius) {
            return workedOut.contains(vein.centre());
        }
    }

    static VeinRecord vein(final ResourceLocation ore, final int x, final int y, final int z) {
        return new VeinRecord(ore, new BlockPos(x, y, z), 20);
    }

    static final Dowsing.Settings TIN_ROD = new Dowsing.Settings(Set.of(TIN), 48, 1, 3);

    /** Eyes at the middle of block x, y, z, feet two below. */
    static Dowsing.Choice at(final Dowsing.World w, final Dowsing.Settings s, final int x, final int y, final int z, final BlockPos current) {
        return Dowsing.choose(w, x + 0.5, y + 0.5, z + 0.5, new BlockPos(x, y - 2, z), s, current);
    }

    @Test
    void theNearestListedVeinDraws() {
        final Stand w = new Stand(vein(TIN, 30, 0, 0), vein(TIN, 10, 0, 0), vein(COPPER, 3, 0, 0));
        assertEquals(new BlockPos(10, 0, 0), at(w, TIN_ROD, 0, 0, 0, null).target());
        // Control: a rod listing copper is drawn to the copper vein, so the list is what ruled it out.
        assertEquals(new BlockPos(3, 0, 0), at(w, new Dowsing.Settings(Set.of(COPPER), 48, 1, 3), 0, 0, 0, null).target());
    }

    @Test
    void theRangeIsMeasuredAcrossFromColumnToColumn() {
        // 49 blocks across is out of a range of 48; 48 is in
        final Stand w = new Stand(vein(TIN, 49, 0, 0));
        assertNull(at(w, TIN_ROD, 0, 0, 0, null).target());
        assertEquals(new BlockPos(49, 0, 0), at(w, TIN_ROD, 1, 0, 0, null).target());
    }

    @Test
    void depthIsNotCounted() {
        // a vein 120 blocks below and 40 across draws a rod of range 48 (from the surface, as the author walks)
        final Stand w = new Stand(vein(TIN, 40, -50, 0));
        assertEquals(new BlockPos(40, -50, 0), at(w, TIN_ROD, 0, 70, 0, null).target());
        // and the nearer across wins, however deep: 5 across and 120 down beats 20 across at the same height
        final Stand two = new Stand(vein(TIN, 20, 70, 0), vein(TIN, 5, -50, 0));
        assertEquals(new BlockPos(5, -50, 0), at(two, TIN_ROD, 0, 70, 0, null).target());
        // Control: 49 across, at any depth, still does not draw it
        assertNull(at(new Stand(vein(TIN, 49, 70, 0)), TIN_ROD, 0, 70, 0, null).target());
    }

    @Test
    void aVeinPointedAtIsKeptUntilAnotherIsFourBlocksNearer() {
        final Stand w = new Stand(vein(TIN, 20, 0, 0), vein(TIN, -17, 0, 0));
        final BlockPos far = new BlockPos(20, 0, 0);
        assertEquals(far, at(w, TIN_ROD, 0, 0, 0, far).target());
        // Control: with nothing pointed at, the nearer wins; and once it is more than 4 nearer, it wins over the kept one.
        assertEquals(new BlockPos(-17, 0, 0), at(w, TIN_ROD, 0, 0, 0, null).target());
        assertEquals(new BlockPos(-17, 0, 0), at(w, TIN_ROD, -1, 0, 0, far).target());
    }

    @Test
    void overIsWithinTheColumnsAndBelowTheFeet() {
        final Stand w = new Stand(vein(TIN, 0, -10, 0));
        assertTrue(at(w, TIN_ROD, 1, 5, -1, null).over());
        assertFalse(at(w, TIN_ROD, 2, 5, 0, null).over());
        assertFalse(at(w, TIN_ROD, 0, -15, 0, null).over());
        assertTrue(at(w, new Dowsing.Settings(Set.of(TIN), 48, 2, 3), 2, 5, 0, null).over());
        assertFalse(at(w, new Dowsing.Settings(Set.of(TIN), 48, 0, 3), 1, 5, 0, null).over());
    }

    @Test
    void overTakesTheVeinBelowOverANearerOne() {
        // the vein in the player's own column but above the feet is nearer across (0) and not over; the one a column off
        // below (1 across) is over, so it wins
        final Stand w = new Stand(vein(TIN, 0, 10, 0), vein(TIN, 1, -20, 0));
        final Dowsing.Choice c = at(w, TIN_ROD, 0, 5, 0, null);
        assertTrue(c.over());
        assertEquals(new BlockPos(1, -20, 0), c.target());
        // Control: with over 0 the vein a column off is not over, and the nearer across wins
        final Dowsing.Choice none = at(w, new Dowsing.Settings(Set.of(TIN), 48, 0, 3), 0, 5, 0, null);
        assertFalse(none.over());
        assertEquals(new BlockPos(0, 10, 0), none.target());
    }

    @Test
    void aWorkedVeinNoLongerDrawsUnlessWorkedIsZero() {
        final Stand w = new Stand(vein(TIN, 5, 0, 0), vein(TIN, 15, 0, 0));
        w.workedOut().add(new BlockPos(5, 0, 0));
        assertEquals(new BlockPos(15, 0, 0), at(w, TIN_ROD, 0, 0, 0, null).target());
        assertEquals(new BlockPos(5, 0, 0), at(w, new Dowsing.Settings(Set.of(TIN), 48, 1, 0), 0, 0, 0, null).target());
    }

    static final Codec<RodFile<List<String>>> CODEC = RodFile.codec(Codec.STRING.listOf(), List::isEmpty);

    @Test
    void aRodFileReadsWithItsDefaults() {
        final RodFile<List<String>> f = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"veins\": [\"a:b\"]}")).getOrThrow();
        assertEquals(new RodFile<>(List.of("a:b"), 64, 1, 3, 8, 6), f);
    }

    @Test
    void aRodFileRefusesUnknownKeysRangesAndNoVeins() {
        assertTrue(refused("{'veins': ['a:b'], 'reach': 4}"));
        assertTrue(refused("{'veins': ['a:b'], 'range': 129}"));
        assertTrue(refused("{'veins': ['a:b'], 'over': 5}"));
        assertTrue(refused("{'veins': ['a:b'], 'worked': 9}"));
        assertTrue(refused("{'veins': []}"));
        assertTrue(refused("{'veins': ['a:b'], 'close': 33}"));
        assertTrue(refused("{'veins': ['a:b'], 'close': -1}"));
        assertTrue(refused("{'veins': ['a:b'], 'blend': 33}"));
        assertFalse(refused("{'veins': ['a:b'], 'blend': 0}"));
        // Control: the same file in range, naming a vein file, reads.
        assertFalse(refused("{'veins': ['a:b'], 'range': 128, 'over': 4, 'worked': 8, 'close': 32}"));
        assertFalse(refused("{'veins': ['a:b'], 'close': 0}"));
    }

    @Test
    void theRodsTurnTowardTheVeinCrossOverItAndSwayWithNone() {
        // B-180: the angles the drawing is given. A vein due east (+x) of a player facing north (yaw 180) is on the right,
        // so both tips turn right (negative); facing south (yaw 0) it is on the left (positive); behind is held at 90.
        // The player stands 20 above it, 10 across: outside over 1 and close 8 (closing starts 9.5 across), so not closing.
        final BlockPos east = new BlockPos(10, 20, 0);
        final DowseState.Snapshot s = new DowseState.Snapshot(east, false, 1, 8);
        final float[] north = RodAim.want(s, 0.5, 40.0, 0.5, 180.0F, 0.0);
        assertEquals(-90.0F, north[0], 0.01F);
        assertEquals(-90.0F, north[1], 0.01F);
        assertEquals(90.0F, RodAim.want(s, 0.5, 40.0, 0.5, 0.0F, 0.0)[0], 0.01F);
        assertEquals(-45.0F, RodAim.relativeBearing(0.5, 0.5, 180.0F + 45.0F, new BlockPos(0, 0, -10)) - 0.0F, 0.01F);
        assertEquals(90.0F, Math.abs(RodAim.relativeBearing(0.5, 0.5, 0.0F, new BlockPos(0, 0, -10))), 0.01F);
        // one column off, above: fully crossed
        final float[] over = RodAim.want(s, 9.5, 40.0, 0.5, 180.0F, 0.0);
        assertEquals(RodAim.CROSS, over[0], 0.01F);
        assertEquals(-RodAim.CROSS, over[1], 0.01F);
        for (double t = 0; t < 10; t += 0.37) {
            final float[] none = RodAim.want(new DowseState.Snapshot(null, false, 1, 8), 0.5, 40.0, 0.5, 90.0F, t);
            assertTrue(Math.abs(none[0]) <= RodAim.SWAY && none[0] == none[1]);
        }
    }

    @Test
    void theRodsCloseGraduallyAsThePlayerNearsTheVein() {
        // B-191: over 1, close 8 for a vein centred in column (10, 0): fully crossed within 1.5 across (the farther axis),
        // open from 9.5, an S-shaped ease between (0.5 at the midpoint, 5.5 across), never decreasing as the player nears.
        final DowseState.Snapshot s = new DowseState.Snapshot(new BlockPos(10, 20, 0), false, 1, 8);
        final double cx = 10.5, cz = 0.5;
        assertEquals(0.0F, RodAim.closing(s, cx - 9.5, 40.0, cz), 1e-6F);
        assertEquals(0.0F, RodAim.closing(s, cx - 30.0, 40.0, cz), 1e-6F);
        assertEquals(0.5F, RodAim.closing(s, cx - 5.5, 40.0, cz), 1e-6F);
        assertEquals(1.0F, RodAim.closing(s, cx - 1.5, 40.0, cz), 1e-6F);
        assertEquals(1.0F, RodAim.closing(s, cx, 40.0, cz), 1e-6F);
        // the farther axis counts: 1.5 off on both axes is still within the square of columns
        assertEquals(1.0F, RodAim.closing(s, cx - 1.5, 40.0, cz + 1.5), 1e-6F);
        float before = -1.0F;
        for (double m = 12.0; m >= 0.0; m -= 0.25) {
            final float c = RodAim.closing(s, cx - m, 40.0, cz);
            assertTrue(c >= before && c >= 0.0F && c <= 1.0F, "closing at " + m + " across: " + c + " after " + before);
            before = c;
        }
        // halfway closed, the angles are halfway from pointing (-90 facing north, the vein east) to crossed
        final float[] half = RodAim.want(s, cx - 5.5, 40.0, cz, 180.0F, 0.0);
        assertEquals(-20.0F, half[0], 0.01F);
        assertEquals(-70.0F, half[1], 0.01F);
        // not below the vein (feet at or under its centre's height): no closing, even in its column
        assertEquals(0.0F, RodAim.closing(s, cx, 20.0, cz), 1e-6F);
        assertEquals(0.0F, RodAim.closing(s, cx, 5.0, cz), 1e-6F);
        // close 0: crossed at once at the edge, as before 0.2.2 (control: the gradual rule is the data's, not fixed)
        final DowseState.Snapshot snap = new DowseState.Snapshot(new BlockPos(10, 20, 0), false, 1, 0);
        assertEquals(0.0F, RodAim.closing(snap, cx - 1.6, 40.0, cz), 1e-6F);
        assertEquals(1.0F, RodAim.closing(snap, cx - 1.5, 40.0, cz), 1e-6F);
    }

    @Test
    void theReportNamesCompassPoints() {
        assertEquals("south", DowsingServer.compass(0.0F));
        assertEquals("west", DowsingServer.compass(90.0F));
        assertEquals("north", DowsingServer.compass(180.0F));
        assertEquals("north", DowsingServer.compass(-180.0F));
        assertEquals("east", DowsingServer.compass(-90.0F));
        assertEquals("north-east", DowsingServer.compass(-135.0F));
    }

    @Test
    void theRodsEaseBetweenTwoVeinsNearATie() {
        // B-193: P at column (0, 0), Q at (12, 0), blend 6; the player walks along z = 10.5, facing north (yaw 180).
        final BlockPos p = new BlockPos(0, 20, 0), q = new BlockPos(12, 20, 0);
        final DowseState.Snapshot pq = new DowseState.Snapshot(p, false, 1, 8, q, 6);
        final DowseState.Snapshot qp = new DowseState.Snapshot(q, false, 1, 8, p, 6);
        final double z = 10.5;
        // a tie: half and half, straight ahead, whichever the server names as target
        assertEquals(0.5F, RodAim.weight(pq, 6.5, z), 1e-6F);
        assertEquals(0.0F, RodAim.relativeTurn(pq, 6.5, z, 180.0F), 1e-4F);
        assertEquals(0.0F, RodAim.relativeTurn(qp, 6.5, z, 180.0F), 1e-4F);
        // far past the blend: the nearer alone, the same as pointing at it with no second vein (no drift)
        final DowseState.Snapshot alone = new DowseState.Snapshot(p, false, 1, 8);
        assertEquals(1.0F, RodAim.weight(pq, -6.5, z), 1e-6F);
        assertEquals(RodAim.relativeTurn(alone, -6.5, z, 180.0F), RodAim.relativeTurn(pq, -6.5, z, 180.0F), 1e-4F);
        // the same answer whichever vein is the target: the drawing does not care which the server named
        for (double x = -8.0; x <= 20.0; x += 0.5) {
            assertEquals(RodAim.relativeTurn(pq, x, z, 180.0F), RodAim.relativeTurn(qp, x, z, 180.0F), 1e-3F, "at x " + x);
            assertEquals(RodAim.weight(pq, x, z), 1.0F - RodAim.weight(qp, x, z), 1e-6F, "at x " + x);
        }
        // no jump: across the hand-over the turn changes little between steps of a tenth of a block
        float prev = RodAim.relativeTurn(pq, -8.0, z, 180.0F);
        for (double x = -7.9; x <= 20.0; x += 0.1) {
            final float now = RodAim.relativeTurn(pq, x, z, 180.0F);
            assertTrue(Math.abs(now - prev) < 2.0F, "the turn jumped from " + prev + " to " + now + " at x " + x);
            prev = now;
        }
        // control: with blend 0 the target alone, so the turn does jump where the target changes from P to Q
        final DowseState.Snapshot snapP = new DowseState.Snapshot(p, false, 1, 8, q, 0), snapQ = new DowseState.Snapshot(q, false, 1, 8, p, 0);
        assertTrue(Math.abs(RodAim.relativeTurn(snapP, 6.5, z, 180.0F) - RodAim.relativeTurn(snapQ, 6.5, z, 180.0F)) > 40.0F);
    }

    @Test
    void closingHoldsThroughAHandOver() {
        // B-193: two veins 4 apart, both below; standing in P's column the rods are fully crossed whichever is the target
        // and however the blend weighs them, since the closing is the greater of the two
        final BlockPos p = new BlockPos(0, 20, 0), q = new BlockPos(4, 20, 0);
        final DowseState.Snapshot pq = new DowseState.Snapshot(p, true, 1, 8, q, 6);
        final DowseState.Snapshot qp = new DowseState.Snapshot(q, false, 1, 8, p, 6);
        assertEquals(1.0F, RodAim.closing(pq, 0.5, 40.0, 0.5), 1e-6F);
        assertEquals(1.0F, RodAim.closing(qp, 0.5, 40.0, 0.5), 1e-6F);
        final float[] crossed = RodAim.want(qp, 0.5, 40.0, 0.5, 180.0F, 0.0);
        assertEquals(RodAim.CROSS, crossed[0], 0.01F);
        assertEquals(-RodAim.CROSS, crossed[1], 0.01F);
        // between them (2.5 across from each), both close alike: no step in the closing as the target changes
        assertEquals(RodAim.closing(pq, 2.5, 40.0, 0.5), RodAim.closing(qp, 2.5, 40.0, 0.5), 1e-6F);
    }

    /** True when the codec refuses this file (written with single quotes for double). */
    static boolean refused(final String text) {
        return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(text.replace('\'', '"'))).error().isPresent();
    }
}
