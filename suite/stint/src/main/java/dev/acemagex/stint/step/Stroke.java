package dev.acemagex.stint.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.stint.api.StrokeEnd;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * The one stroke of a trace with a {@code "stroke"} (0.16.0), as its state keeps it: whose it is and its number, for a number is
 * counted by each client and says nothing alone; when the server heard the press; since when the ray has been off what is traced;
 * and how it ended. {@code live} is not saved: a stroke read back after a restart has nobody behind it. Pure.
 */
public record Stroke(UUID by, int number, long at, Optional<Long> off, Optional<StrokeEnd> end, boolean live) {

    /** For how many ticks the ray may miss what is traced: a slip over an edge is not looking away. */
    public static final int AWAY = 4;

    private static final Codec<StrokeEnd> END = Codec.STRING.comapFlatMap(Stroke::end, e -> e.name().toLowerCase(Locale.ROOT));
    static final Codec<Stroke> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("by").forGetter(Stroke::by),
            Codec.INT.fieldOf("number").forGetter(Stroke::number),
            Codec.LONG.fieldOf("at").forGetter(Stroke::at),
            Codec.LONG.optionalFieldOf("off").forGetter(Stroke::off),
            END.optionalFieldOf("end").forGetter(Stroke::end)).apply(i, (by, number, at, off, end) -> new Stroke(by, number, at, off, end, false)));

    private static DataResult<StrokeEnd> end(final String name) {
        for (final StrokeEnd e : StrokeEnd.values()) if (e.name().toLowerCase(Locale.ROOT).equals(name)) return DataResult.success(e);
        return DataResult.error(() -> "no end of a stroke is called " + name);
    }

    static Stroke pressed(final UUID by, final int number, final long now) {
        return new Stroke(by, number, now, Optional.empty(), Optional.empty(), true);
    }

    /** What an act made of the stroke, and whether the act is a sample that counts in it. */
    record Heard(Stroke stroke, boolean counts) { }

    /** What {@code who}'s act does to the stroke, not begun or begun; empty when it is nothing to it. */
    static Optional<Heard> hear(final Optional<Stroke> begun, final UUID who, final TraceStep.Act act, final long now, final int within) {
        // a button already down as the step opened tells nothing but samples: only a press begins the stroke
        if (begun.isEmpty()) return act instanceof TraceStep.Pressed ? Optional.of(new Heard(pressed(who, act.stroke(), now), false)) : Optional.empty();
        final Stroke s = begun.get();
        if (!s.goes(who, act.stroke())) return Optional.empty();
        // the deadline is looked at once a tick, and once a second when many wait: what comes after it never counts
        if (now - s.at >= within) return Optional.of(new Heard(s.ended(StrokeEnd.OUT_OF_TIME), false));
        return Optional.of(switch (act) {
            case TraceStep.Over o -> new Heard(s.ended(o.how()), false);
            case TraceStep.Missed m -> new Heard(s.missed(now), false);
            case TraceStep.Sample p -> new Heard(s.off(Optional.empty()), true);
            case TraceStep.Pressed p -> new Heard(s, false);
        });
    }

    /** Whether a report of this player's stroke {@code number} belongs to this one, and it goes on. */
    private boolean goes(final UUID who, final int n) {
        return end.isEmpty() && number == n && by.equals(who);
    }

    /**
     * The ray is off what is traced: from the first miss on, however long ago the line was last seen, for reports come in twos and
     * threes and may come late.
     */
    private Stroke missed(final long now) {
        final long since = off.orElse(now);
        return now - since >= AWAY ? ended(StrokeEnd.LOOKED_AWAY) : off(Optional.of(since));
    }

    private Stroke off(final Optional<Long> since) {
        return new Stroke(by, number, at, since, end, live);
    }

    Stroke ended(final StrokeEnd how) {
        return new Stroke(by, number, at, off, Optional.of(how), live);
    }

    /** Whether this player is drawing it, and has been since they pressed. */
    boolean drawnBy(final UUID who) {
        return live && by.equals(who);
    }
}
