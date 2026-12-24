package dev.acemagex.heddle.effect;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One showing of an effect in the preview, in ticks. Pure. Internal.
 *
 * @param begins when each moment begins; empty for a plain effect, which begins at 0
 * @param ends   when it starts over
 */
public record Showing(Map<EffectMoment, Integer> begins, int ends) {

    public static final int CHARGE = 30;
    public static final int FLIGHT = 16;
    public static final int LINGER = 60;
    private static final int PAUSE = 20;
    private static final int LONGEST = 100;

    /** A whole effect: a spell from its charge to its fade. */
    public static Showing of(final LayeredEffect file) {
        final Map<EffectMoment, Integer> out = new EnumMap<>(EffectMoment.class);
        int ends = 0;
        if (file.moments().isEmpty()) {
            for (final EffectLayer l : file.plain()) ends = Math.max(ends, l.start() + l.ticks(0));
        } else {
            final int leaves = file.moments().containsKey(EffectMoment.CHARGE) ? CHARGE : 0;
            final int lands = leaves + (file.moments().containsKey(EffectMoment.FLIGHT) ? FLIGHT : 0);
            if (leaves > 0) out.put(EffectMoment.CHARGE, 0);
            out.put(EffectMoment.RELEASE, leaves);
            if (lands > leaves) out.put(EffectMoment.FLIGHT, leaves);
            out.put(EffectMoment.IMPACT, lands);
            if (file.moments().containsKey(EffectMoment.LINGER)) out.put(EffectMoment.LINGER, lands);
            ends = lands + (file.moments().containsKey(EffectMoment.LINGER) ? LINGER : 0);
        }
        return new Showing(Collections.unmodifiableMap(out), ends + PAUSE + longest(file));
    }

    /** One moment by itself. */
    public static Showing of(final LayeredEffect file, final EffectMoment only) {
        return new Showing(Map.of(only, 0), lasts(only) + PAUSE + longest(file));
    }

    /** How long a moment is played for: 0 for one that does not last by itself. */
    public static int lasts(final EffectMoment m) {
        return switch (m) {
            case CHARGE -> CHARGE;
            case FLIGHT -> FLIGHT;
            case LINGER -> LINGER;
            default -> 0;
        };
    }

    private static int longest(final LayeredEffect file) {
        float out = 0;
        for (final EffectLayer l : file.plain()) out = Math.max(out, l.longest());
        for (final List<EffectLayer> m : file.moments().values()) for (final EffectLayer l : m) out = Math.max(out, l.longest());
        return (int) Math.min(out, LONGEST);
    }
}
