package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a drawing sits (suite/heddle/docs/scenes-props-and-drawings.md): the frame of an anchor, a posed frame, and a world point turned
 * back into an anchor. Pure maths on values (an entity's frame is handed in, already worked out and interpolated by the
 * caller), so it runs on either side and in a plain test. Implemented by Heddle only.
 *
 * <p><b>The face frame:</b> on a block face its x runs along the face's u, its y out of the face (the normal), its z
 * along the face's v ({@link Anchor.Face}): right-handed on all six faces, so a prop's own x and z follow the face's
 * u and v. A zone point's normal is a direction too and takes the same frame. An entity point's frame is the entity's
 * frame, then the turn of +y onto the anchor's normal ({@link #normalTurn}).
 *
 * <p>Since 0.10.0.
 */
public final class AnchorFrames {

    private AnchorFrames() {
    }

    /** The u axis of a face in the world (the way u grows), see {@link Anchor.Face#local()}. */
    public static Vec3 uAxis(final Direction face) {
        return switch (face) {
            case NORTH -> new Vec3(-1, 0, 0);
            case SOUTH -> new Vec3(1, 0, 0);
            case WEST -> new Vec3(0, 0, 1);
            case EAST -> new Vec3(0, 0, -1);
            case UP, DOWN -> new Vec3(1, 0, 0);
        };
    }

    /** The v axis of a face in the world (the way v grows). */
    public static Vec3 vAxis(final Direction face) {
        return switch (face) {
            case UP -> new Vec3(0, 0, 1);
            case DOWN -> new Vec3(0, 0, -1);
            default -> new Vec3(0, -1, 0);
        };
    }

    /** The turn from a frame's own axes to the face frame of a direction (x along u, y the normal, z along v). */
    public static Quaternionf faceTurn(final Direction face) {
        final Vec3 u = uAxis(face);
        final Vec3 v = vAxis(face);
        final Matrix3f m = new Matrix3f(
                new Vector3f((float) u.x, (float) u.y, (float) u.z),
                new Vector3f(face.getStepX(), face.getStepY(), face.getStepZ()),
                new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Quaternionf().setFromNormalized(m);
    }

    /** The frame of an entity by vanilla's rotations: yaw (degrees, 0 facing +z) about y, then pitch about the turned x. */
    public static AnchorFrame.Frame vanillaFrame(final Vec3 position, final float yawDegrees, final float pitchDegrees) {
        return new AnchorFrame.Frame(position, new Quaternionf().rotationY((float) Math.toRadians(-yawDegrees)).rotateX((float) Math.toRadians(pitchDegrees)));
    }

    /** A face point's frame: at the point, the face frame. */
    public static AnchorFrame.Frame of(final Anchor.Face face) {
        return new AnchorFrame.Frame(face.world(), faceTurn(face.face()));
    }

    /** A zone point's frame: at the corner plus the offset, the face frame of its normal. */
    public static AnchorFrame.Frame of(final Anchor.ZonePoint point, final BlockPos corner) {
        return new AnchorFrame.Frame(Vec3.atLowerCornerOf(corner).add(point.offset()), faceTurn(point.normal()));
    }

    /** A free point's frame (0.11.0): at its position, the turn of its normal (up when none), by {@link #normalTurn}. */
    public static AnchorFrame.Frame of(final Anchor.Point point) {
        return new AnchorFrame.Frame(point.pos(), normalTurn(point.normalOrUp()));
    }

    /** An entity point's frame, in its entity's frame (or the part's: the caller hands the frame the point is in). */
    public static AnchorFrame.Frame of(final Anchor.EntityPoint point, final AnchorFrame.Frame entity) {
        final Quaternionf base = entity.rotation();
        final Vec3 origin = entity.origin().add(rotate(base, point.local()));
        return new AnchorFrame.Frame(origin, base.mul(normalTurn(point.normal())));
    }

    /**
     * The turn that lays +y along a normal given as a vector: the face frame of its direction when it lies within 0.001 of
     * an axis (so its twist about the normal is fixed, as on a block face), else the shortest turn.
     */
    public static Quaternionf normalTurn(final Vec3 normal) {
        final double len = normal.length();
        if (len < 1e-6) return new Quaternionf();
        final Vec3 n = normal.scale(1 / len);
        final Direction d = Direction.getNearest(n.x, n.y, n.z);
        if (n.distanceTo(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())) < 1e-3) return faceTurn(d);
        return new Quaternionf().rotationTo(0, 1, 0, (float) n.x, (float) n.y, (float) n.z);
    }

    /** A point in a frame, in the world. */
    public static Vec3 toWorld(final AnchorFrame.Frame frame, final Vec3 local) {
        return frame.origin().add(rotate(frame.rotation(), local));
    }

    /** A world point in a frame's own coordinates. */
    public static Vec3 toLocal(final AnchorFrame.Frame frame, final Vec3 world) {
        return rotate(frame.rotation().conjugate(), world.subtract(frame.origin()));
    }

    /** A direction in a frame, in the world. */
    public static Vec3 directionToWorld(final AnchorFrame.Frame frame, final Vec3 local) {
        return rotate(frame.rotation(), local);
    }

    /** A pose's place in its anchor's frame: offset, then turn, then scale about the pivot (the model's own point on the anchor). */
    public static AnchorFrame.Frame posed(final AnchorFrame.Frame anchor, final Vec3 offset, final Quaternionf turn) {
        final Vec3 origin = toWorld(anchor, offset);
        return new AnchorFrame.Frame(origin, anchor.rotation().mul(turn));
    }

    /** A point of a posed model (model units, before scale and pivot) in the world. */
    public static Vec3 modelToWorld(final AnchorFrame.Frame posed, final float scale, final Vec3 pivot, final Vec3 model) {
        return toWorld(posed, model.subtract(pivot).scale(scale));
    }

    /** A world point in a posed model's units. */
    public static Vec3 worldToModel(final AnchorFrame.Frame posed, final float scale, final Vec3 pivot, final Vec3 world) {
        if (scale == 0) throw new IllegalArgumentException("a pose of scale 0 has no model space");
        return toLocal(posed, world).scale(1.0 / scale).add(pivot);
    }

    /**
     * A world point turned back into an anchor of the same type as {@code like} (interface point 1): on a face anchor, a
     * face point of that block and face, the point projected onto the face and its u and v clamped to 0 to 1; on a zone
     * point, the offset from the corner, with {@code normal} as the nearest direction; on an entity point, the point and
     * normal in {@code entity}'s frame (the frame the anchor's part is in), keeping its part.
     */
    public static Anchor toAnchor(final Anchor like, final BlockPos zoneCorner, final AnchorFrame.Frame entity, final Vec3 world, final Vec3 normal) {
        Objects.requireNonNull(like, "like");
        return switch (like) {
            case Anchor.Face f -> faceAnchor(f.pos(), f.face(), world);
            case Anchor.ZonePoint z -> new Anchor.ZonePoint(world.subtract(Vec3.atLowerCornerOf(Objects.requireNonNull(zoneCorner, "zoneCorner"))),
                    Direction.getNearest(normal.x, normal.y, normal.z));
            case Anchor.EntityPoint e -> {
                Objects.requireNonNull(entity, "entity");
                yield new Anchor.EntityPoint(e.uuid(), e.part(), toLocal(entity, world), rotate(entity.rotation().conjugate(), normal));
            }
            // 0.11.0: a free point stays free, at the world point, with the normal given (or none, if it is no direction)
            case Anchor.Point p -> new Anchor.Point(p.dimension(), world, normal.lengthSqr() > 1e-12 ? java.util.Optional.of(normal) : java.util.Optional.empty());
        };
    }

    /** The face point of a block and face nearest a world point: u and v by inverting {@link Anchor.Face#local()}, clamped. */
    public static Anchor.Face faceAnchor(final BlockPos pos, final Direction face, final Vec3 world) {
        final double x = world.x - pos.getX();
        final double y = world.y - pos.getY();
        final double z = world.z - pos.getZ();
        final double u;
        final double v;
        switch (face) {
            case NORTH -> { u = 1 - x; v = 1 - y; }
            case SOUTH -> { u = x; v = 1 - y; }
            case WEST -> { u = z; v = 1 - y; }
            case EAST -> { u = 1 - z; v = 1 - y; }
            case UP -> { u = x; v = z; }
            default -> { u = x; v = 1 - z; }
        }
        return new Anchor.Face(pos, face, (float) clamp01(u), (float) clamp01(v));
    }

    static double clamp01(final double d) {
        return d < 0 ? 0 : (d > 1 ? 1 : (Double.isNaN(d) ? 0 : d));
    }

    static Vec3 rotate(final Quaternionf q, final Vec3 v) {
        final Vector3f r = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Vec3(r.x, r.y, r.z);
    }
}
