package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How a {@link TimeCurve}'s value runs over the ticks that have passed. Pure arithmetic, the same on every machine.
 * <b>Not frozen:</b> a switch over its cases needs a default branch.
 *
 * <p>Since 0.23.0. Provisional until its first user ships. Documentation: suite/heddle/docs/clocks-and-curves.md.
 */
public sealed interface CurveShape {

    /** The value after so many ticks; 0 is where the curve begins, and less counts as 0. */
    double at(double ticks);

    /** The word it is stored under. */
    String type();

    /**
     * Fast at first, then ever slower, towards a value it never quite reaches: something hot left in the cold. After
     * {@code slow} ticks about two thirds of the way are done. Only where it stands matters for what follows: one begun
     * anew from its value at any moment runs on exactly as it would have.
     */
    record Approach(double from, double to, double slow) implements CurveShape {
        static final MapCodec<Approach> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.DOUBLE.fieldOf("from").forGetter(Approach::from),
                Codec.DOUBLE.fieldOf("to").forGetter(Approach::to),
                Codec.DOUBLE.fieldOf("slow").forGetter(Approach::slow)).apply(i, Approach::new));

        public Approach {
            // finite only if both are
            if (!Double.isFinite(to - from)) throw new IllegalArgumentException("a curve's values are finite numbers, and not too far apart to subtract");
            if (!(slow > 0) || Double.isInfinite(slow)) throw new IllegalArgumentException("slow is a number of ticks above 0, not " + slow);
        }

        @Override
        public double at(final double ticks) {
            return to + (from - to) * StrictMath.exp(-Math.max(0, ticks) / slow);
        }

        @Override
        public String type() {
            return "approach";
        }
    }

    /** From point to point in order of time, level before the first and after the last. */
    record Points(List<Point> points) implements CurveShape {
        public static final int MOST = 64;
        static final MapCodec<Points> CODEC = FormCodecs.capped(Point.CODEC, MOST, "points").fieldOf("points").xmap(Points::new, Points::points);

        public Points {
            points = List.copyOf(points);
            if (points.isEmpty() || points.size() > MOST) throw new IllegalArgumentException("a curve has 1 to " + MOST + " points, not " + points.size());
            for (int i = 1; i < points.size(); i++) {
                if (!(points.get(i).after() > points.get(i - 1).after())) throw new IllegalArgumentException("each point of a curve comes later than the one before it");
                if (!Double.isFinite(points.get(i).value() - points.get(i - 1).value())) throw new IllegalArgumentException("two points of a curve are too far apart");
            }
        }

        @Override
        public double at(final double ticks) {
            Point last = points.getFirst();
            for (final Point p : points) {
                if (ticks < p.after()) {
                    if (p == last) return p.value();
                    final double share = (ticks - last.after()) / (p.after() - last.after());
                    return last.value() + (p.value() - last.value()) * p.ease().apply(share);
                }
                last = p;
            }
            return last.value();
        }

        @Override
        public String type() {
            return "points";
        }
    }

    /**
     * @param after the ticks from the curve's beginning
     * @param ease  how it comes here from the point before
     */
    record Point(double after, double value, Ease ease) {
        static final Codec<Point> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.fieldOf("after").forGetter(Point::after),
                Codec.DOUBLE.fieldOf("value").forGetter(Point::value),
                Ease.CODEC.optionalFieldOf("ease", Ease.LINEAR).forGetter(Point::ease)).apply(i, Point::new));
        static final StreamCodec<ByteBuf, Point> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Point::after, ByteBufCodecs.DOUBLE, Point::value, Ease.STREAM_CODEC, Point::ease, Point::new);

        public Point {
            if (!(after >= 0) || Double.isInfinite(after) || !Double.isFinite(value)) throw new IllegalArgumentException("a point is a finite value at 0 ticks or later");
            Objects.requireNonNull(ease, "ease");
        }

        /** One reached in a straight line. */
        public Point(final double after, final double value) {
            this(after, value, Ease.LINEAR);
        }
    }

    /** The stored form, tagged by {@code type}; a bad one is refused as an error, never thrown. */
    Codec<CurveShape> CODEC = FormCodecs.refusing(Codec.STRING.validate(t -> t.equals("approach") || t.equals("points")
            ? DataResult.success(t) : DataResult.error(() -> "unknown curve shape " + t))
            .dispatch("type", CurveShape::type, t -> t.equals("approach") ? Approach.CODEC : Points.CODEC));

    /** The sent form: a type byte (0 approach, 1 points), then the case. */
    StreamCodec<ByteBuf, CurveShape> STREAM_CODEC = StreamCodec.of((b, s) -> {
        switch (s) {
            case Approach a -> {
                b.writeByte(0);
                b.writeDouble(a.from());
                b.writeDouble(a.to());
                b.writeDouble(a.slow());
            }
            case Points p -> {
                b.writeByte(1);
                FormCodecs.cappedList(Point.STREAM_CODEC, Points.MOST, "points").encode(b, p.points());
            }
        }
    }, b -> {
        final byte type = b.readByte();
        return switch (type) {
            case 0 -> new Approach(b.readDouble(), b.readDouble(), b.readDouble());
            case 1 -> new Points(FormCodecs.cappedList(Point.STREAM_CODEC, Points.MOST, "points").decode(b));
            default -> throw new IllegalArgumentException("unknown curve shape " + type);
        };
    });
}
