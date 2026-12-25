package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import java.util.AbstractList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** set_props' placement rules and the web (docs/api-sketch-0.2.md, sections 4.1 and 6), with no game. */
class VeinRulesTest {

    /** A bar of three members along x at y 0, on a floor of full blocks at y -1 (so their down faces are buried). */
    private static final List<BlockPos> BAR = List.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(2, 0, 0));
    private static final Predicate<BlockPos> FLOOR = p -> p.getY() < 0;

    @Test
    void exposedFacesLeaveOutMembersAndFullBlocks() {
        final List<VeinFaces.FaceRef> faces = VeinFaces.exposed(BAR, FLOOR);
        // each member: up, north, south (3); the ends add west and east; no down (floor), no face between members
        assertEquals(3 * 3 + 2, faces.size(), faces.toString());
        assertTrue(faces.stream().noneMatch(f -> f.face() == Direction.DOWN));
        assertTrue(faces.stream().noneMatch(f -> f.member() == 1 && f.face().getAxis() == Direction.Axis.X));
    }

    @Test
    void theSpacingIsAMinimumThatHoldsAtItsValue() {
        // two cell centres on the top faces, one block apart (grid 1: the face centre)
        final List<Anchor.Face> set = List.of(VeinFaces.cell(BAR.get(0), Direction.UP, 1, 0, 0));
        assertEquals(Optional.empty(), VeinFaces.check(BAR, FLOOR, BAR.get(1), Direction.UP, 1, 0, 0, 1.0, set, null, false), "exactly at the spacing");
        // control: a hair more spacing than the distance refuses it
        assertEquals(Optional.of(VeinFaces.Refusal.TOO_CLOSE), VeinFaces.check(BAR, FLOOR, BAR.get(1), Direction.UP, 1, 0, 0, 1.01, set, null, false));
    }

    @Test
    void aBuriedFaceAndAFaceOffTheVeinAreRefused() {
        assertEquals(Optional.of(VeinFaces.Refusal.BURIED), VeinFaces.check(BAR, FLOOR, BAR.get(0), Direction.DOWN, 2, 0, 0, 0, List.of(), null, false));
        assertEquals(Optional.of(VeinFaces.Refusal.BURIED), VeinFaces.check(BAR, FLOOR, BAR.get(0), Direction.EAST, 2, 0, 0, 0, List.of(), null, false),
                "a face against another member is buried");
        assertEquals(Optional.of(VeinFaces.Refusal.NOT_MEMBER), VeinFaces.check(BAR, FLOOR, new BlockPos(5, 0, 0), Direction.UP, 2, 0, 0, 0, List.of(), null, false));
        assertEquals(Optional.of(VeinFaces.Refusal.OUTSIDE_GRID), VeinFaces.check(BAR, FLOOR, BAR.get(0), Direction.UP, 2, 2, 0, 0, List.of(), null, false));
        assertEquals(Optional.empty(), VeinFaces.check(BAR, FLOOR, BAR.get(0), Direction.UP, 2, 1, 1, 0, List.of(), null, false));
    }

    /**
     * Under strict placement with no take-back every prop set asks each free cell of the open faces whether the next may
     * stand there. The members' set and shell are the same for all of them: worked out for each cell, they cost up to
     * 0.18 s in one tick on a vein of 64.
     */
    @Test
    void lookingForALegalCellReadsTheVeinOnce() {
        final int[] reads = {0};
        final List<BlockPos> vein = new AbstractList<>() {
            @Override
            public BlockPos get(final int i) {
                return BAR.get(i);
            }

            @Override
            public int size() {
                return BAR.size();
            }

            @Override
            public Iterator<BlockPos> iterator() {
                reads[0]++;
                return super.iterator();
            }
        };
        final List<Anchor.Face> set = List.of(VeinFaces.cell(BAR.get(0), Direction.UP, 4, 0, 0));
        assertFalse(SetProps.anyLegal(vein, FLOOR, strict(8), set, null, false), "no cell is 8 blocks from the first");
        assertTrue(reads[0] <= 4, "the members were read " + reads[0] + " times for 176 cells");
        assertTrue(SetProps.anyLegal(vein, FLOOR, strict(1.5), set, null, false), "the control: at a smaller spacing there is one");
    }

    private static SetProps.Settings strict(final double spacing) {
        return new SetProps.Settings(new PropModel.Model(ResourceLocation.parse("test:heddle_prop/spike")), Optional.empty(), 4, spacing, 0, PropPose.DEFAULT, 0,
                Optional.empty(), false, false, 0, false, false, 1.0);
    }

    @Test
    void snappingFindsTheCellAndItsCentre() {
        final int[] c = VeinFaces.cellOf(0.74F, 0.1F, 2);
        assertEquals(1, c[0]);
        assertEquals(0, c[1]);
        final int[] edge = VeinFaces.cellOf(1F, 1F, 4);
        assertEquals(3, edge[0], "u = 1 stays in the last cell");
        final Anchor.Face f = VeinFaces.cell(BAR.get(0), Direction.UP, 2, 1, 0);
        assertEquals(0.75F, f.u(), 1e-6);
        assertEquals(0.25F, f.v(), 1e-6);
    }

    @Test
    void roomCountsWhatTheSpacingLeaves() {
        // 11 exposed faces, one cell each; at spacing 0 all count, at a huge spacing only one
        assertEquals(11, VeinFaces.room(BAR, FLOOR, 1, 0, 100));
        assertEquals(1, VeinFaces.room(BAR, FLOOR, 1, 10, 100));
        assertEquals(4, VeinFaces.room(BAR, FLOOR, 2, 0, 4), "stops at what is wanted");
        // a fully buried member has no room at all
        assertEquals(0, VeinFaces.room(List.of(BlockPos.ZERO), p -> true, 2, 0, 4));
    }

    @Test
    void theWebClosesOverExposedFacesWithItsNotches() {
        final Set<BlockPos> members = new HashSet<>(BAR);
        final var surface = VeinFaces.surface(members, FLOOR);
        final Anchor.Face a = VeinFaces.cell(BAR.get(0), Direction.UP, 1, 0, 0);
        final Anchor.Face b = VeinFaces.cell(BAR.get(2), Direction.UP, 1, 0, 0);
        final Anchor.Face c = VeinFaces.cell(BAR.get(1), Direction.NORTH, 1, 0, 0);
        final Web w = Web.of(surface, List.of(a, b, c), 3, 32).orElseThrow();
        assertEquals(9, w.notches().size(), "3 gaps of 3");
        // notches rise along the loop and stay inside it
        for (int i = 1; i < w.notches().size(); i++) assertTrue(w.notches().get(i) > w.notches().get(i - 1));
        assertTrue(w.notches().get(8) < w.length());
        // never on a buried face, and every point on a member
        for (final Anchor.Face p : w.points()) {
            assertTrue(members.contains(p.pos()), p.toString());
            assertFalse(p.face() == Direction.DOWN, "a buried face carries the web: " + p);
        }
        // the first gap runs a to b over the tops: its middle notch lies on the middle member
        assertEquals(BAR.get(1), w.notchBlock(1));
    }

    @Test
    void twoPropsMakeAThereAndBackLoop() {
        final var surface = VeinFaces.surface(new HashSet<>(BAR), FLOOR);
        final Anchor.Face a = VeinFaces.cell(BAR.get(0), Direction.UP, 1, 0, 0);
        final Anchor.Face b = VeinFaces.cell(BAR.get(2), Direction.UP, 1, 0, 0);
        final Web w = Web.of(surface, List.of(a, b), 2, 32).orElseThrow();
        assertEquals(4, w.notches().size());
        assertEquals(4, w.length(), 1e-4, "2 blocks there and 2 back");
    }

    @Test
    void aWebWithNoPathOrTooManyNotchesIsRefused() {
        final var surface = VeinFaces.surface(new HashSet<>(BAR), FLOOR);
        final Anchor.Face a = VeinFaces.cell(BAR.get(0), Direction.UP, 1, 0, 0);
        final Anchor.Face b = VeinFaces.cell(BAR.get(2), Direction.UP, 1, 0, 0);
        assertTrue(Web.of(surface, List.of(a, b), 2, 1).isEmpty(), "a gap longer than its reach");
        assertTrue(Web.of(surface, List.of(a, b), 32, 32).isEmpty(), "64 notches is past a scene's room beside the ribbon");
        // control: the same loop within reach and bounds is made
        assertTrue(Web.of(surface, List.of(a, b), 2, 32).isPresent());
    }

    @Test
    void aWebRoundTripsThroughItsPackedForm() {
        final var surface = VeinFaces.surface(new HashSet<>(BAR), FLOOR);
        final Web w = Web.of(surface, List.of(VeinFaces.cell(BAR.get(0), Direction.UP, 2, 0, 0), VeinFaces.cell(BAR.get(2), Direction.SOUTH, 2, 1, 1)), 3, 32).orElseThrow();
        final net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        w.write(t);
        final Web back = Web.read(t).orElseThrow();
        assertEquals(w.points().size(), back.points().size());
        assertEquals(w.notches(), back.notches());
        for (int i = 0; i < w.points().size(); i++) {
            assertEquals(w.points().get(i).pos(), back.points().get(i).pos());
            assertEquals(w.points().get(i).face(), back.points().get(i).face());
            assertEquals(w.points().get(i).u(), back.points().get(i).u(), 1e-4);
        }
        for (int i = 0; i < w.notches().size(); i++) assertEquals(w.notchBlock(i), back.notchBlock(i));
        // a broken face byte reads as none (the lengths still agree, so only the face check can refuse it)
        final byte[] faces = t.getByteArray("web_face").clone();
        faces[faces.length - 1] = 9;
        t.putByteArray("web_face", faces);
        assertTrue(Web.read(t).isEmpty());
        // and lengths that disagree too
        t.putByteArray("web_face", new byte[] {1});
        assertTrue(Web.read(t).isEmpty());
    }
}
