package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.ShapeHit;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * 0.16.0 (B-187): the picker's own path for a faces volume (a review of 1583f4bb, findings 1 and 2): the ray in world
 * doubles, the point where it crosses the face's plane, and the sample's anchor exact on that face, far from the
 * world's origin and on a slanted ray.
 */
class PickerFacesTest {

    /** Where a ray from {@code eye} through {@code end} crosses the plane x = {@code x}. */
    private static Vec3 crossX(final Vec3 eye, final Vec3 end, final double x) {
        final double t = (x - eye.x) / (end.x - eye.x);
        return eye.add(end.subtract(eye).scale(t));
    }

    private static void exactAt(final double bx, final double by, final double bz) {
        final BlockPos pos = BlockPos.containing(bx, by, bz);
        final BlockFace east = new BlockFace(pos, Direction.EAST);
        final PickShape.Faces faces = new PickShape.Faces(List.of(new BlockFace(pos.north(), Direction.EAST), east, new BlockFace(pos.south(), Direction.EAST)));
        // a slanted ray from the east, down and to the side: about 35 degrees off the face's normal
        final Vec3 eye = new Vec3(pos.getX() + 3.7, pos.getY() + 2.3, pos.getZ() + 1.9);
        final Vec3 aimed = new Vec3(pos.getX() + 1, pos.getY() + 0.37, pos.getZ() + 0.62);
        final Vec3 end = eye.add(aimed.subtract(eye).scale(1.5));
        final ShapeHit hit = Picker.aimFaces(faces, eye, end).orElseThrow();
        assertEquals(1, hit.part(), "the middle face");
        final Vec3 crossed = crossX(eye, end, pos.getX() + 1);
        assertEquals(crossed.y, hit.point().y, 1e-9, "the point is where the ray crosses the face, not 0.01 in front");
        assertEquals(crossed.z, hit.point().z, 1e-9);
        assertEquals(pos.getX() + 1, hit.point().x, 0, "on the face's plane");
        final Anchor.Face at = Picker.facesSampleAnchor(faces, hit);
        assertEquals(pos, at.pos(), "the face hit's own block");
        assertEquals(Direction.EAST, at.face());
        // east face: u = 1 - z, v = 1 - y (Anchor.Face.local), to far better than the wire's step of 1/65535
        assertEquals(1 - 0.62, at.u(), 1e-5, "u at " + bx);
        assertEquals(1 - 0.37, at.v(), 1e-5, "v at " + bx);
    }

    @Test
    void theSampleIsExactOnTheFaceNearTheOrigin() {
        exactAt(3, 64, -7);
    }

    @Test
    void theSampleIsExactOnTheFaceFarFromTheOrigin() {
        exactAt(29_000, 70, -12_345);
        exactAt(1_000_000, 70, -1_000_000);
    }

    @Test
    void aHeldStrokeStopsAtRockOnlyForASetOfFaces() {
        // whichever volume of the scene a held ray tests, its own or another it moves onto (a review of de414a4e, finding 1)
        final PickShape faces = new PickShape.Faces(List.of(new BlockFace(BlockPos.ZERO, Direction.UP)));
        final PickShape box = new PickShape.Box(new net.minecraft.world.phys.AABB(0, 0, 0, 1, 1, 1));
        assertEquals(3.5, Picker.heldBlockFor(faces, 3.5), 0, "a set of faces: the nearer solid block stops it");
        assertEquals(Double.MAX_VALUE, Picker.heldBlockFor(box, 3.5), 0, "any other shape: the stroke goes through, as before");
    }

    @Test
    void aRayAlongTheFacesPlaneKeepsTheEntryPoint() {
        final BlockFace up = new BlockFace(new BlockPos(10, 64, 10), Direction.UP);
        final PickShape.Faces faces = new PickShape.Faces(List.of(up));
        // level with the top face's plane, inside its slab: no crossing, the slab's entry point stands
        final ShapeHit hit = Picker.aimFaces(faces, new Vec3(5, 65.005, 10.5), new Vec3(15, 65.005, 10.5)).orElseThrow();
        assertEquals(10, hit.point().x, 1e-9);
        assertTrue(Picker.facesSampleAnchor(faces, hit).u() == 0F, "at the face's west edge");
    }
}
