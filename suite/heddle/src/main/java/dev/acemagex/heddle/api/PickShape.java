package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A pick volume's shape, in its volume's posed frame (suite/heddle/docs/scenes-picking-and-effects.md; interface point 2): the
 * picker asks only {@link #clip} and {@link #outline}, so a new shape is a new case and nothing else changes.
 * Implemented by Heddle only.
 *
 * <p><b>Not frozen:</b> a grid of cells joined in 0.13.0 ({@link Cells}) and a set of block faces in 0.16.0
 * ({@link Faces}), a bent sheet in 0.34.0 ({@link Surface}); a switch over it needs a default branch. Stored with a type
 * tag: {@code { "type": "box", "box": [minX, minY, minZ, maxX, maxY, maxZ] }}, {@code { "type": "boxes", "boxes": [...] }},
 * since 0.13.0 {@code { "type": "cells", "cells": <CellSnapshot> }}, and since 0.16.0
 * {@code { "type": "faces", "faces": [{ "pos": [x, y, z], "face": "up" }, ...] }}, and since 0.34.0
 * {@code { "type": "sheet", "sheet": <Sheet> }}.
 *
 * <p>Since 0.10.0.
 */
public sealed interface PickShape {

    /** The nearest hit of the segment from {@code from} to {@code to} (both in the shape's frame), if any. */
    Optional<ShapeHit> clip(Vec3 from, Vec3 to);

    /** The boxes outlined when the shape is hovered. */
    List<AABB> outline();

    /** One box. */
    record Box(AABB box) implements PickShape {
        public Box {
            Objects.requireNonNull(box, "box");
            checkBox(box);
        }

        @Override
        public Optional<ShapeHit> clip(final Vec3 from, final Vec3 to) {
            return clipBox(box, 0, from, to);
        }

        @Override
        public List<AABB> outline() {
            return List.of(box);
        }
    }

    /** Up to {@link #MAX} boxes; the nearest hit wins, and its index is the hit's part. */
    record Boxes(List<AABB> boxes) implements PickShape {
        public static final int MAX = 16;

        public Boxes {
            boxes = List.copyOf(boxes);
            if (boxes.isEmpty() || boxes.size() > MAX) throw new IllegalArgumentException("a pick shape holds 1 to " + MAX + " boxes, not " + boxes.size());
            boxes.forEach(PickShape::checkBox);
        }

        @Override
        public Optional<ShapeHit> clip(final Vec3 from, final Vec3 to) {
            ShapeHit best = null;
            for (int i = 0; i < boxes.size(); i++) {
                final Optional<ShapeHit> h = clipBox(boxes.get(i), i, from, to);
                if (h.isPresent() && (best == null || h.get().fraction() < best.fraction())) best = h.get();
            }
            return Optional.ofNullable(best);
        }

        @Override
        public List<AABB> outline() {
            return boxes;
        }
    }

    /**
     * A grid of cells (since 0.13.0, suite/heddle/docs/scenes-picking-and-effects.md): one cell is {@code 1 / resolution} of a unit of the
     * shape's frame, the grid's corner at the frame's origin. A ray is stepped cell to cell (the second drawing trial's
     * walk, Amanatides and Woo's); the hit is the first solid cell, its part the cell's index and its face the face it
     * was entered by, in the shape's own frame. Its outline is no box: a body draws its chip's outline instead.
     */
    record Cells(CellSnapshot cells) implements PickShape {
        public Cells {
            Objects.requireNonNull(cells, "cells");
        }

        @Override
        public Optional<ShapeHit> clip(final Vec3 from, final Vec3 to) {
            return CellRay.cast(cells.cells(), from, to);
        }

        @Override
        public List<AABB> outline() {
            return List.of();
        }
    }

    /**
     * A set of block faces, picked as one volume (since 0.16.0, B-187, for a trace along a vein's web): each face a thin
     * slab ({@link #HALF} either side of the face's plane) on its block's face, up to {@link #MAX}; the nearest face hit
     * wins, its index in the list is the hit's part, and the hit's face is that face's own direction. <b>Its faces are
     * world blocks, so its frame is the world:</b> the volume's anchor and pose place nothing; the anchor only ties the
     * volume to its scene. A sample on it carries {@code Anchor.Face(face.pos(), face.face(), u, v)} of the face actually
     * hit, exact on that face, not the volume's own anchor. A face behind a nearer solid block is not picked, as for any
     * volume. Its outline is no box: the caller draws its own (a {@code FaceOutline}, say).
     */
    record Faces(List<BlockFace> faces) implements PickShape {
        /** Faces at most: a web wrapped over a vein's whole outer shell crosses about 120. */
        public static final int MAX = 512;
        /** How far each face's slab reaches either side of its plane, in blocks. */
        public static final double HALF = 0.01;

        public Faces {
            faces = List.copyOf(faces);
            if (faces.isEmpty() || faces.size() > MAX) throw new IllegalArgumentException("a pick shape holds 1 to " + MAX + " faces, not " + faces.size());
        }

        /**
         * The nearest face whose slab the segment enters; the hit's point is where the segment crosses that face's own
         * plane (so a slanted ray's point is on the face, not 0.01 in front of it), or where it entered the slab when it
         * runs along the plane. All in doubles, in world coordinates.
         */
        @Override
        public Optional<ShapeHit> clip(final Vec3 from, final Vec3 to) {
            ShapeHit best = null;
            for (int i = 0; i < faces.size(); i++) {
                final Optional<ShapeHit> h = clipBox(slab(faces.get(i)), i, from, to);
                if (h.isPresent() && (best == null || h.get().fraction() < best.fraction())) best = h.get();
            }
            if (best == null) return Optional.empty();
            final BlockFace f = faces.get(best.part());
            return Optional.of(new ShapeHit(onPlane(f, from, to, best.point()), f.face(), best.part(), best.fraction()));
        }

        /** Where the segment crosses the face's plane, kept within the face's square; the entry point if it runs along it. */
        public static Vec3 onPlane(final BlockFace f, final Vec3 from, final Vec3 to, final Vec3 entry) {
            final int a = f.face().getAxis().ordinal();
            final double plane = (a == 0 ? f.pos().getX() : a == 1 ? f.pos().getY() : f.pos().getZ())
                    + (f.face().getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
            final double[] o = {from.x, from.y, from.z};
            final double[] d = {to.x - from.x, to.y - from.y, to.z - from.z};
            if (Math.abs(d[a]) < 1e-12) return entry;
            final double t = (plane - o[a]) / d[a];
            final double[] p = {o[0] + d[0] * t, o[1] + d[1] * t, o[2] + d[2] * t};
            p[a] = plane;
            final double[] lo = {f.pos().getX(), f.pos().getY(), f.pos().getZ()};
            for (int i = 0; i < 3; i++) if (i != a) p[i] = Math.max(lo[i], Math.min(lo[i] + 1, p[i]));
            return new Vec3(p[0], p[1], p[2]);
        }

        @Override
        public List<AABB> outline() {
            return List.of();
        }

        /** A face's slab: its block's face square, {@link #HALF} either side of the face's plane. */
        public static AABB slab(final BlockFace f) {
            final BlockPos p = f.pos();
            final Direction d = f.face();
            final double plane = switch (d.getAxis()) {
                case X -> p.getX() + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
                case Y -> p.getY() + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
                case Z -> p.getZ() + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
            };
            return switch (d.getAxis()) {
                case X -> new AABB(plane - HALF, p.getY(), p.getZ(), plane + HALF, p.getY() + 1, p.getZ() + 1);
                case Y -> new AABB(p.getX(), plane - HALF, p.getZ(), p.getX() + 1, plane + HALF, p.getZ() + 1);
                case Z -> new AABB(p.getX(), p.getY(), plane - HALF, p.getX() + 1, p.getY() + 1, plane + HALF);
            };
        }
    }

    /**
     * A bent sheet (since 0.34.0, suite/heddle/docs/scenes-sheets.md), met from either side: the hit's part is the square's place
     * in its grid (row by row), its face the direction nearest to the way that square faces. To hear the exact point, set it in a
     * zone's frame: on a block face's anchor a sample is flattened onto the face. Its outline is no box.
     */
    record Surface(Sheet sheet) implements PickShape {
        public Surface {
            Objects.requireNonNull(sheet, "sheet");
        }

        @Override
        public Optional<ShapeHit> clip(final Vec3 from, final Vec3 to) {
            return sheet.clip(from, to);
        }

        @Override
        public List<AABB> outline() {
            return List.of();
        }
    }

    /** The type tag stored for each case. */
    default String type() {
        return switch (this) {
            case Box b -> "box";
            case Boxes b -> "boxes";
            case Cells c -> "cells";
            case Faces f -> "faces";
            case Surface s -> "sheet";
        };
    }

    private static void checkBox(final AABB b) {
        final double[] all = {b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ};
        for (final double d : all) if (!Double.isFinite(d) || Math.abs(d) > 64) throw new IllegalArgumentException("a pick box reaches at most 64 blocks from its frame: " + b);
    }

    /**
     * The slab test: the first point where the segment enters the box, with the face it enters through. A segment that
     * starts inside hits at once (fraction 0) and names the face its strongest heading leaves through, so a sample taken
     * from inside a volume still names a face.
     */
    private static Optional<ShapeHit> clipBox(final AABB box, final int part, final Vec3 from, final Vec3 to) {
        final double[] o = {from.x, from.y, from.z};
        final double[] d = {to.x - from.x, to.y - from.y, to.z - from.z};
        final double[] min = {box.minX, box.minY, box.minZ};
        final double[] max = {box.maxX, box.maxY, box.maxZ};
        double tEnter = 0;
        double tExit = 1;
        int enterAxis = -1;
        boolean enterFromMin = false;
        for (int a = 0; a < 3; a++) {
            if (Math.abs(d[a]) < 1e-12) {
                if (o[a] < min[a] || o[a] > max[a]) return Optional.empty();
                continue;
            }
            double t1 = (min[a] - o[a]) / d[a];
            double t2 = (max[a] - o[a]) / d[a];
            boolean fromMin = true;
            if (t1 > t2) {
                final double t = t1;
                t1 = t2;
                t2 = t;
                fromMin = false;
            }
            if (t1 > tEnter) {
                tEnter = t1;
                enterAxis = a;
                enterFromMin = fromMin;
            }
            if (t2 < tExit) tExit = t2;
            if (tEnter > tExit) return Optional.empty();
        }
        final Vec3 point = new Vec3(o[0] + d[0] * tEnter, o[1] + d[1] * tEnter, o[2] + d[2] * tEnter);
        final Direction face;
        if (enterAxis < 0) {
            // started inside: name the face behind the strongest heading
            int a = 0;
            for (int i = 1; i < 3; i++) if (Math.abs(d[i]) > Math.abs(d[a])) a = i;
            face = faceOf(a, d[a] < 0);   // heading up leaves through the top
        } else {
            face = faceOf(enterAxis, enterFromMin);
        }
        return Optional.of(new ShapeHit(point, face, part, tEnter));
    }

    /** The face of an axis: entered from the minimum side is the negative face. */
    private static Direction faceOf(final int axis, final boolean minSide) {
        return switch (axis) {
            case 0 -> minSide ? Direction.WEST : Direction.EAST;
            case 1 -> minSide ? Direction.DOWN : Direction.UP;
            default -> minSide ? Direction.NORTH : Direction.SOUTH;
        };
    }

    MapCodec<Box> BOX_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(FormCodecs.AABB_CODEC.fieldOf("box").forGetter(Box::box)).apply(i, Box::new));
    MapCodec<Boxes> BOXES_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.capped(FormCodecs.AABB_CODEC, Boxes.MAX, "boxes").fieldOf("boxes").forGetter(Boxes::boxes)).apply(i, Boxes::new));
    MapCodec<Cells> CELLS_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            CellSnapshot.CODEC.fieldOf("cells").forGetter(Cells::cells)).apply(i, Cells::new));
    MapCodec<Faces> FACES_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FormCodecs.capped(BlockFace.CODEC, Faces.MAX, "faces").fieldOf("faces").forGetter(Faces::faces)).apply(i, Faces::new));

    MapCodec<Surface> SURFACE_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Sheet.CODEC.fieldOf("sheet").forGetter(Surface::sheet)).apply(i, Surface::new));

    /** The stored form, tagged by {@code type}. */
    Codec<PickShape> CODEC = FormCodecs.refusing(Codec.STRING.validate(t -> t.equals("box") || t.equals("boxes") || t.equals("cells") || t.equals("faces") || t.equals("sheet")
            ? DataResult.success(t) : DataResult.error(() -> "unknown pick shape " + t)).dispatch("type", PickShape::type, t -> switch (t) {
                case "box" -> BOX_CODEC;
                case "cells" -> CELLS_CODEC;
                case "faces" -> FACES_CODEC;
                case "sheet" -> SURFACE_CODEC;
                default -> BOXES_CODEC;
            }));

    /**
     * The sent form: a type byte (0 box, 1 boxes, 2 cells since 0.13.0, 3 faces since 0.16.0, 4 a sheet since 0.34.0), then the
     * boxes as floats, the cells' snapshot, the faces (a count, then each face's position and face byte), or the sheet.
     */
    StreamCodec<ByteBuf, PickShape> STREAM_CODEC = StreamCodec.of((b, s) -> {
        switch (s) {
            case Box x -> {
                b.writeByte(0);
                FormCodecs.AABB_FLOATS.encode(b, x.box());
            }
            case Boxes x -> {
                b.writeByte(1);
                FormCodecs.cappedList(FormCodecs.AABB_FLOATS, Boxes.MAX, "boxes").encode(b, x.boxes());
            }
            case Cells x -> {
                b.writeByte(2);
                CellSnapshot.STREAM_CODEC.encode(b, x.cells());
            }
            case Faces x -> {
                b.writeByte(3);
                FormCodecs.cappedList(BlockFace.STREAM_CODEC, Faces.MAX, "faces").encode(b, x.faces());
            }
            case Surface x -> {
                b.writeByte(4);
                Sheet.STREAM_CODEC.encode(b, x.sheet());
            }
        }
    }, b -> {
        final int type = b.readByte();
        return switch (type) {
            case 0 -> new Box(FormCodecs.AABB_FLOATS.decode(b));
            case 1 -> new Boxes(FormCodecs.cappedList(FormCodecs.AABB_FLOATS, Boxes.MAX, "boxes").decode(b));
            case 2 -> new Cells(CellSnapshot.STREAM_CODEC.decode(b));
            case 3 -> new Faces(FormCodecs.cappedList(BlockFace.STREAM_CODEC, Faces.MAX, "faces").decode(b));
            case 4 -> new Surface(Sheet.STREAM_CODEC.decode(b));
            default -> throw new IllegalArgumentException("a pick shape of unknown type " + type + " (this Heddle reads 0 to 4)");
        };
    });
}
