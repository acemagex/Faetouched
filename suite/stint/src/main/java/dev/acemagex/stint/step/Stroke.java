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
 * counted by each client and says nothing alone; when the server heard the press, and when the ray was last on what is traced;
 * and how it ended. Pure.
 */
public record Stroke(UUID by, int number, long at, long seen, Optional<StrokeEnd> end) {

    /** For how many ticks the ray may miss what is traced: a slip over an edge is not looking away. */
    public static final int AWAY = 4;

    private static final Codec<StrokeEnd> END = Codec.STRING.comapFlatMap(Stroke::end, e -> e.name().toLowerCase(Locale.ROOT));
    static final Codec<Stroke> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("by").forGetter(Stroke::by),
            Codec.INT.fieldOf("number").forGetter(Stroke::number),
            Codec.LONG.fieldOf("at").forGetter(Stroke::at),
            Codec.LONG.fieldOf("seen").forGetter(Stroke::seen),
            END.optionalFieldOf("end").forGetter(Stroke::end)).apply(i, Stroke::new));

    private static DataResult<StrokeEnd> end(final String name) {
        for (final StrokeEnd e : StrokeEnd.values()) if (e.name().toLowerCase(Locale.ROOT).equals(name)) return DataResult.success(e);
        return DataResult.error(() -> "no end of a stroke is called " + name);
    }

    static Stroke pressed(final UUID by, final int number, final long now) {
        return new Stroke(by, number, now, now, Optional.empty());
    }

    /** Whether a report of this player's stroke {@code number} belongs to this one, and it goes on. */
    boolean goes(final UUID who, final int n) {
        return end.isEmpty() && number == n && by.equals(who);
    }

    Stroke seen(final long now) {
        return new Stroke(by, number, at, now, end);
    }

    Stroke ended(final StrokeEnd how) {
        return new Stroke(by, number, at, seen, Optional.of(how));
    }

    /** Whether the server's ticks for it have passed. */
    boolean late(final long now, final int within) {
        return now - at >= within;
    }

    /** Whether the ray has been off what is traced for longer than a slip. */
    boolean away(final long now) {
        return now - seen >= AWAY;
    }
}
