package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

/**
 * The two clocks of a world. Both count ticks, read the same in every dimension, and stand still while the server is
 * stopped, paused or frozen ({@code /tick freeze}). A client keeps its own copy of both, which the server corrects once a
 * second, backwards too. <b>Not frozen:</b> a switch over it needs a default branch. Stored as its lower-case name, sent as its ordinal.
 *
 * <p>Since 0.23.0. Documentation: suite/heddle/docs/clocks-and-curves.md.
 */
public enum TimeClock implements StringRepresentable {
    /** One a tick, and on the server always forwards: how long something really took. Cooling, burning, a timed window. */
    GAME,
    /**
     * The day, as players see it in the sky: a mod may run it slower or faster, sleeping makes it race, and a command or a
     * mod may set it back. What takes days: drying, seasoning, bleaching. It stands still without the daylight cycle.
     */
    DAY;

    public static final Codec<TimeClock> CODEC = StringRepresentable.fromEnum(TimeClock::values);
    public static final StreamCodec<ByteBuf, TimeClock> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], TimeClock::ordinal);

    /** What it says now, on either side. */
    public long now(final Level level) {
        return this == GAME ? level.getGameTime() : level.getDayTime();
    }

    /** How much of a clock passed between two readings: none if it was set back, and never more than a long holds. */
    public static long elapsed(final long then, final long now) {
        if (now <= then) return 0;
        final long passed = now - then;
        return passed < 0 ? Long.MAX_VALUE : passed;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
