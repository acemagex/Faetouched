package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A value that changes by itself as a clock runs: worked out from the clock whenever it is wanted, never stepped, by the
 * same code on the server and on every client. Send it once, and everybody sees the same value until something changes
 * it. A plain value, saved and sent by the mod that owns it (a block entity, an item's component, a packet).
 *
 * <p>It holds how far it had got ({@code done}) when its clock said {@code at}, not when it began, because the day can be
 * set back. What has passed since {@code at} is read off the clock, so setting the day back takes that away again;
 * {@link #settled} puts it behind the curve, where nothing takes it away.
 *
 * <p>Since 0.23.0. Provisional until its first user ships. Documentation: suite/heddle/docs/clocks-and-curves.md.
 *
 * @param at   what the clock said when it was last settled
 * @param done the ticks of it that had passed by then
 */
public record TimeCurve(TimeClock clock, long at, long done, CurveShape shape) {

    /** The stored form; a bad one is refused as an error, never thrown. */
    public static final Codec<TimeCurve> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            TimeClock.CODEC.fieldOf("clock").forGetter(TimeCurve::clock),
            Codec.LONG.fieldOf("at").forGetter(TimeCurve::at),
            Codec.LONG.optionalFieldOf("done", 0L).forGetter(TimeCurve::done),
            CurveShape.CODEC.fieldOf("shape").forGetter(TimeCurve::shape)).apply(i, TimeCurve::new)));

    public static final StreamCodec<ByteBuf, TimeCurve> STREAM_CODEC = StreamCodec.composite(
            TimeClock.STREAM_CODEC, TimeCurve::clock,
            ByteBufCodecs.VAR_LONG, TimeCurve::at,
            ByteBufCodecs.VAR_LONG, TimeCurve::done,
            CurveShape.STREAM_CODEC, TimeCurve::shape,
            TimeCurve::new);

    public TimeCurve {
        Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(shape, "shape");
        if (done < 0) throw new IllegalArgumentException("a curve cannot have less than no time behind it: " + done);
    }

    /** One that starts now. */
    public static TimeCurve from(final TimeClock clock, final long now, final CurveShape shape) {
        return new TimeCurve(clock, now, 0, shape);
    }

    /** How many ticks of it have passed when its clock says {@code now}. */
    public long passed(final long now) {
        final long sum = done + TimeClock.elapsed(at, now);
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    /** Its value when its clock says {@code now}. */
    public double value(final long now) {
        return shape.at(passed(now));
    }

    /**
     * Its value a part of a tick later, to draw one on the game clock smoothly: hand in the frame's partial tick, and never
     * add the two yourself (a long and a float make a float, which loses whole ticks in an old world). Not for the day
     * clock, which may stand still or run at any speed between two ticks.
     */
    public double value(final long now, final float partialTick) {
        return shape.at(now < at ? done : passed(now) + (double) partialTick);
    }

    /**
     * The same curve, with what has passed put behind it, where setting the clock back cannot take it away. It changes no
     * value. While the clock is behind {@code at} the curve stands still; settling it again makes it go on. On the server
     * only: a client's clocks are corrected backwards, and each settling would count the corrected ticks again.
     */
    public TimeCurve settled(final long now) {
        return new TimeCurve(clock, now, passed(now), shape);
    }
}
