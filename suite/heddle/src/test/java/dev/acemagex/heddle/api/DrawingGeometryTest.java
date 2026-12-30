package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.10.0's geometry with no client (suite/heddle/docs/scenes-props-and-drawings.md): an anchor to a world position and back for
 * each anchor type, the face frame on all six faces, an entity frame at a yaw and pitch and between two ticks, a pick
 * shape's clip and its hit turned into each anchor type, ribbons over faces with their corners, a shortest path over a
 * blob's exposed faces, and a pose between two.
 */
class DrawingGeometryTest {

    private static final double E = 1e-4;

    private static void near(final Vec3 want, final Vec3 got) {
        assertTrue(want.distanceTo(got) < E, "want " + want + ", got " + got);
    }

    @Test
    void faceFrameFollowsUAndVOnEverySide() {
        final BlockPos pos = new BlockPos(10, 64, -3);
        for (final Direction face : Direction.values()) {
            final AnchorFrame.Frame f = AnchorFrames.of(new Anchor.Face(pos, face, 0.25F, 0.75F));
            // local x is u, local y the normal, local z is v
            near(AnchorFrames.uAxis(face), AnchorFrames.directionToWorld(f, new Vec3(1, 0, 0)));
            near(new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()), AnchorFrames.directionToWorld(f, new Vec3(0, 1, 0)));
            near(AnchorFrames.vAxis(face), AnchorFrames.directionToWorld(f, new Vec3(0, 0, 1)));
            // moving along u by 0.25 reaches u = 0.5 on the same face
            final Anchor.Face back = AnchorFrames.faceAnchor(pos, face, AnchorFrames.toWorld(f, new Vec3(0.25, 0, 0)));
            assertEquals(0.5F, back.u(), 1e-5, face + " u");
            assertEquals(0.75F, back.v(), 1e-5, face + " v");
        }
    }

    @Test
    void faceAnchorRoundTripsThroughTheWorld() {
        final BlockPos pos = new BlockPos(-7, 3, 1000);
        for (final Direction face : Direction.values()) {
            for (final float[] uv : new float[][] {{0, 0}, {1, 1}, {0.3F, 0.6F}}) {
                final Anchor.Face a = new Anchor.Face(pos, face, uv[0], uv[1]);
                final Anchor.Face b = AnchorFrames.faceAnchor(pos, face, a.world());
                assertEquals(a.u(), b.u(), 1e-5, face + " u");
                assertEquals(a.v(), b.v(), 1e-5, face + " v");
            }
        }
    }

    @Test
    void zonePointSitsFromItsCorner() {
        final BlockPos corner = new BlockPos(100, 70, 100);
        final Anchor.ZonePoint z = new Anchor.ZonePoint(new Vec3(3.5, 1, 2.5), Direction.UP);
        final AnchorFrame.Frame f = AnchorFrames.of(z, corner);
        near(new Vec3(103.5, 71, 102.5), f.origin());
        final Anchor back = AnchorFrames.toAnchor(z, corner, null, new Vec3(104, 71, 101), new Vec3(0, 1, 0));
        assertEquals(new Anchor.ZonePoint(new Vec3(4, 1, 1), Direction.UP), back);
    }

    @Test
    void entityPointFollowsYawAndPitch() {
        final UUID id = UUID.randomUUID();
        // yaw 90: vanilla's forward (+z local) is -x in the world
        final AnchorFrame.Frame e = AnchorFrames.vanillaFrame(new Vec3(5, 60, 5), 90F, 0F);
        final Anchor.EntityPoint p = new Anchor.EntityPoint(id, -1, new Vec3(0, 0, 2), new Vec3(0, 1, 0));
        near(new Vec3(3, 60, 5), AnchorFrames.of(p, e).origin());
        // pitch 90 (looking down): forward is -y
        final AnchorFrame.Frame down = AnchorFrames.vanillaFrame(Vec3.ZERO, 0F, 90F);
        near(new Vec3(0, -2, 0), AnchorFrames.of(p, down).origin());
        // and back: a world point in the entity's frame, keeping uuid and part
        final Anchor back = AnchorFrames.toAnchor(p, null, e, new Vec3(3, 61, 5), new Vec3(-1, 0, 0));
        final Anchor.EntityPoint ep = assertInstanceOf(Anchor.EntityPoint.class, back);
        assertEquals(id, ep.uuid());
        near(new Vec3(0, 1, 2), ep.local());
        near(new Vec3(0, 0, 1), ep.normal());
    }

    @Test
    void entityPointBetweenTwoTicks() {
        // the client interpolates the entity's place and yaw; the frame maths takes the result as it is
        final Vec3 old = new Vec3(0, 0, 0);
        final Vec3 now = new Vec3(1, 0, 0);
        final Vec3 mid = old.lerp(now, 0.5);
        final AnchorFrame.Frame f = AnchorFrames.vanillaFrame(mid, 0F, 0F);
        final Anchor.EntityPoint p = new Anchor.EntityPoint(UUID.randomUUID(), -1, new Vec3(0, 1, 0), new Vec3(0, 1, 0));
        near(new Vec3(0.5, 1, 0), AnchorFrames.of(p, f).origin());
    }

    @Test
    void anEntityThatGivesItsOwnFrame() {
        final AnchorFrame.Frame given = new AnchorFrame.Frame(new Vec3(1, 2, 3), new Quaternionf().rotationZ((float) Math.PI / 2));
        final Anchor.EntityPoint p = new Anchor.EntityPoint(UUID.randomUUID(), -1, new Vec3(1, 0, 0), new Vec3(1, 0, 0));
        final AnchorFrame.Frame f = AnchorFrames.of(p, given);
        near(new Vec3(1, 3, 3), f.origin());
        // the anchor's +y lies along its normal, turned by the entity: local +x turned 90 about z is +y
        near(new Vec3(0, 1, 0), AnchorFrames.directionToWorld(f, new Vec3(0, 1, 0)));
    }

    @Test
    void posedModelPointsRoundTrip() {
        final AnchorFrame.Frame a = AnchorFrames.of(new Anchor.Face(new BlockPos(0, 0, 0), Direction.NORTH, 0.5F, 0.5F));
        final PropPose pose = new PropPose(new Vec3(0, 0.1, 0), new Vector3f(0, 45, 0), 0.5F, new Vec3(0.5, 0, 0.5));
        final AnchorFrame.Frame posed = AnchorFrames.posed(a, pose.offset(), pose.rotation());
        final Vec3 model = new Vec3(0.5, 1, 0.5);
        final Vec3 world = AnchorFrames.modelToWorld(posed, pose.scale(), pose.pivot(), model);
        // the model's top centre, half a block up the normal (scale 0.5) and 0.1 offset: 0.6 out of the north face
        near(new Vec3(0.5, 0.5, -0.6), world);
        near(model, AnchorFrames.worldToModel(posed, pose.scale(), pose.pivot(), world));
    }

    @Test
    void boxClipsNearestAndNamesItsFace() {
        final PickShape box = new PickShape.Box(new AABB(0, 0, 0, 1, 1, 1));
        final ShapeHit h = box.clip(new Vec3(-1, 0.5, 0.5), new Vec3(2, 0.5, 0.5)).orElseThrow();
        near(new Vec3(0, 0.5, 0.5), h.point());
        assertEquals(Direction.WEST, h.face());
        assertEquals(1.0 / 3, h.fraction(), E);
        assertTrue(box.clip(new Vec3(-1, 2, 0.5), new Vec3(2, 2, 0.5)).isEmpty(), "a miss");
        assertTrue(box.clip(new Vec3(-2, 0.5, 0.5), new Vec3(-1, 0.5, 0.5)).isEmpty(), "short of it");
        final ShapeHit inside = box.clip(new Vec3(0.5, 0.5, 0.5), new Vec3(0.5, 3, 0.5)).orElseThrow();
        assertEquals(0, inside.fraction());
        assertEquals(Direction.UP, inside.face());
    }

    @Test
    void boxesNameThePartHit() {
        final PickShape boxes = new PickShape.Boxes(List.of(new AABB(5, 0, 0, 6, 1, 1), new AABB(2, 0, 0, 3, 1, 1)));
        final ShapeHit h = boxes.clip(new Vec3(0, 0.5, 0.5), new Vec3(10, 0.5, 0.5)).orElseThrow();
        assertEquals(1, h.part(), "the nearer box");
        assertThrows(IllegalArgumentException.class, () -> new PickShape.Boxes(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PickShape.Box(new AABB(0, 0, 0, 100, 1, 1)));
    }

    /** A world of solid blocks given by a set. */
    private static FacePath.Surface solid(final Set<BlockPos> blocks) {
        return blocks::contains;
    }

    @Test
    void aWalkOnFlatGroundStaysOnItsFace() {
        final Set<BlockPos> ground = new HashSet<>();
        for (int x = -2; x < 10; x++) ground.add(new BlockPos(x, 0, 0));
        final List<RibbonPoint> path = FacePath.walk(solid(ground), new Anchor.Face(new BlockPos(0, 0, 0), Direction.UP, 0.5F, 0.5F), Direction.EAST, 3);
        final Anchor.Face end = (Anchor.Face) path.get(path.size() - 1).at();
        near(new Vec3(3.5, 1, 0.5), end.world());
        for (final RibbonPoint p : path) assertEquals(Direction.UP, ((Anchor.Face) p.at()).face());
        assertEquals(3, FacePath.length(path), E);
    }

    @Test
    void aWalkClimbsAStepAndWrapsItsTop() {
        // ground along x, and a one-block wall at x = 2: concave at its foot, convex at its top
        final Set<BlockPos> world = new HashSet<>();
        for (int x = -2; x < 10; x++) world.add(new BlockPos(x, 0, 0));
        world.add(new BlockPos(2, 1, 0));
        final List<RibbonPoint> path = FacePath.walk(solid(world), new Anchor.Face(new BlockPos(0, 0, 0), Direction.UP, 0.5F, 0.5F), Direction.EAST, 3.5);
        final List<Direction> faces = path.stream().map(p -> ((Anchor.Face) p.at()).face()).toList();
        assertTrue(faces.contains(Direction.WEST), "climbed the wall's west face: " + faces);
        assertEquals(Direction.UP, faces.get(faces.size() - 1), "ends on the wall's top: " + faces);
        // two corners, each two points at one world position
        int corners = 0;
        for (int i = 1; i < path.size(); i++) {
            final Anchor.Face a = (Anchor.Face) path.get(i - 1).at();
            final Anchor.Face b = (Anchor.Face) path.get(i).at();
            if (a.face() != b.face()) {
                corners++;
                near(a.world(), b.world());
            }
        }
        assertEquals(2, corners);
        assertEquals(3.5, FacePath.length(path), E);
    }

    @Test
    void aWalkOffAnEdgeWrapsDown() {
        final Set<BlockPos> world = Set.of(new BlockPos(0, 0, 0));
        final List<RibbonPoint> path = FacePath.walk(solid(world), new Anchor.Face(new BlockPos(0, 0, 0), Direction.UP, 0.5F, 0.5F), Direction.EAST, 1);
        final Anchor.Face end = (Anchor.Face) path.get(path.size() - 1).at();
        assertEquals(Direction.EAST, end.face());
        near(new Vec3(1, 0.5, 0.5), end.world());
    }

    @Test
    void betweenGoesRoundABlobAndNeverUnderground() {
        // a 2 by 2 by 1 blob on stone; from the top of one corner block to the south face of the opposite one
        final Set<BlockPos> blob = Set.of(new BlockPos(0, 1, 0), new BlockPos(1, 1, 0), new BlockPos(0, 1, 1), new BlockPos(1, 1, 1));
        final Set<BlockPos> stone = new HashSet<>();
        for (int x = -3; x < 4; x++) for (int z = -3; z < 4; z++) stone.add(new BlockPos(x, 0, z));
        final FacePath.Surface s = new FacePath.Surface() {
            @Override
            public boolean opaque(final BlockPos p) {
                return blob.contains(p) || stone.contains(p);
            }

            @Override
            public boolean carries(final BlockPos p) {
                return blob.contains(p);
            }
        };
        final Anchor.Face from = new Anchor.Face(new BlockPos(0, 1, 0), Direction.UP, 0.5F, 0.5F);
        final Anchor.Face to = new Anchor.Face(new BlockPos(1, 1, 1), Direction.SOUTH, 0.5F, 0.5F);
        final List<RibbonPoint> path = FacePath.between(s, from, to, 8).orElseThrow();
        for (final RibbonPoint p : path) {
            final Anchor.Face f = (Anchor.Face) p.at();
            assertTrue(blob.contains(f.pos()), "only the blob's faces: " + f);
            assertFalse(s.opaque(f.pos().relative(f.face())), "only exposed faces: " + f);
        }
        assertEquals(from, path.get(0).at());
        assertEquals(to, path.get(path.size() - 1).at());
        // a face buried by stone is refused
        assertTrue(FacePath.between(s, from, new Anchor.Face(new BlockPos(1, 1, 1), Direction.DOWN, 0.5F, 0.5F), 8).isEmpty());
        // too short a bound
        assertTrue(FacePath.between(s, from, to, 0.5).isEmpty());
    }

    @Test
    void easesAndMoves() {
        for (final Ease e : Ease.values()) {
            assertEquals(0, e.apply(0), E);
            assertEquals(1, e.apply(1), E);
            assertEquals(1, e.apply(5), E, "clamped");
        }
        final PropPose from = PropPose.DEFAULT.withOffset(new Vec3(0, 0.6, 0));
        final PropMove m = new PropMove(from, 100, 10, Ease.LINEAR);
        assertEquals(0, m.share(90), E);
        assertEquals(0.5, m.share(105), E);
        assertTrue(m.moving(109.9));
        assertFalse(m.moving(110));
        near(new Vec3(0, 0.3, 0), m.at(PropPose.DEFAULT, 105).offset());
        assertEquals(1, new PropMove(from, 5, 0, Ease.LINEAR).share(5), E);
    }

    @Test
    void layersLiftAboveTheCue() {
        assertEquals(0.004, Layer.DECAL.lift(), 1e-9);
        assertEquals(0.012, Layer.FILL.lift(), 1e-9);
        assertTrue(Optional.of(Layer.RIBBON.lift()).get() > Layer.DECAL.lift());
    }
}
