package dev.acemagex.stint.table;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.BodyLook;
import dev.acemagex.heddle.api.CellMask;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What a piece looks like on a tracing table, as the server works it out and every client is sent it: its cells, what they are
 * drawn with, and which part of its sides may be traced on. Pure.
 *
 * @param around the part of each of the four sides round it
 * @param ends   the part of its top and of its bottom; empty when they only turn up, and nothing is traced there
 */
public record PieceShape(CellMask cells, BodyLook look, Region around, Optional<Region> ends) {

    /** How far a traced line lies off the wood, so that neither hides the other. */
    private static final double OFF = 0.001;

    /** The part of a side that may be traced on: how wide and high it is, and how far its middle lies above the side's own, in blocks. */
    public record Region(double width, double height, double up) {
        public static final Codec<Region> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.fieldOf("width").forGetter(Region::width),
                Codec.DOUBLE.fieldOf("height").forGetter(Region::height),
                Codec.DOUBLE.optionalFieldOf("up", 0.0).forGetter(Region::up)).apply(i, Region::new));
    }

    public static final Codec<PieceShape> CODEC = RecordCodecBuilder.create(i -> i.group(
            CellMask.CODEC.fieldOf("cells").forGetter(PieceShape::cells),
            BodyLook.CODEC.fieldOf("look").forGetter(PieceShape::look),
            Region.CODEC.fieldOf("around").forGetter(PieceShape::around),
            Region.CODEC.optionalFieldOf("ends").forGetter(PieceShape::ends)).apply(i, PieceShape::new));

    /** A side that may be traced on, in the piece's own frame from its middle: the middle of its part, the way it faces, and its up. */
    public record Side(Vec3 centre, Direction normal, Direction up, double width, double height) {
        public Direction right() {
            return Lie.cross(up, normal);
        }

        /** A point so far right of its middle and above it, as seen from in front. */
        public Vec3 at(final double x, final double y) {
            return centre.add(step(right(), x)).add(step(up, y)).add(step(normal, OFF));
        }

        boolean holds(final double x, final double y) {
            return Math.abs(x) <= width / 2 + 1e-6 && Math.abs(y) <= height / 2 + 1e-6;
        }
    }

    private static Vec3 step(final Direction d, final double by) {
        return new Vec3(d.getStepX() * by, d.getStepY() * by, d.getStepZ() * by);
    }

    /** How far it reaches from its middle along a way of the world, in blocks. */
    public double reach(final Lie lie, final Direction world) {
        final Vec3 half = middle();
        return switch (lie.inPiece(world).getAxis()) {
            case X -> half.x;
            case Y -> half.y;
            case Z -> half.z;
        };
    }

    /** The room it takes about its middle as it lies. */
    public AABB box(final Lie lie, final Vec3 middle) {
        final Vec3 half = new Vec3(reach(lie, Direction.EAST), reach(lie, Direction.UP), reach(lie, Direction.SOUTH));
        return new AABB(middle.subtract(half), middle.add(half));
    }

    /** Its middle, in its cells' own frame from their corner, in blocks. */
    public Vec3 middle() {
        return new Vec3(cells.nx(), cells.ny(), cells.nz()).scale(0.5 / cells.resolution());
    }

    /** A side by its number ({@link Lie}); empty when nothing of it may be traced on. */
    public Optional<Side> side(final int number) {
        final Direction normal = Lie.side(number);
        final boolean end = normal.getAxis().isVertical();
        final Region r = end ? ends.orElse(null) : around;
        if (r == null) return Optional.empty();
        // an end's up is the side that lies over it once that end has come before whoever looks at the first side
        final Direction up = end ? normal == Direction.UP ? Direction.NORTH : Direction.SOUTH : Direction.UP;
        final Vec3 off = step(up, r.up());
        return depth(normal, off).map(d -> new Side(off.add(step(normal, d)), normal, up, r.width(), r.height()));
    }

    /** How far from the middle the wood's surface is on a side, where its part's middle lies. */
    private Optional<Double> depth(final Direction normal, final Vec3 off) {
        final int res = cells.resolution();
        final Vec3 at = middle().add(off).scale(res);
        final int[] c = {cell(at.x, cells.nx()), cell(at.y, cells.ny()), cell(at.z, cells.nz())};
        final int axis = normal.getAxis().ordinal();
        final int n = axis == 0 ? cells.nx() : axis == 1 ? cells.ny() : cells.nz();
        final boolean plus = normal.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        for (int k = 0; k < n; k++) {
            c[axis] = plus ? n - 1 - k : k;
            if (cells.has(c[0], c[1], c[2])) return Optional.of((n / 2.0 - k) / res);
        }
        return Optional.empty();
    }

    private static int cell(final double at, final int n) {
        return Math.max(0, Math.min(n - 1, (int) Math.floor(at)));
    }
}
