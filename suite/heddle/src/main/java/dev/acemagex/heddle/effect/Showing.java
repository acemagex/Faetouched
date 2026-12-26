package dev.acemagex.heddle.effect;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        if (!file.moments().isEmpty()) return of(file.moments().keySet(), longest(file));
        int ends = 0;
        for (final EffectLayer l : file.plain()) ends = Math.max(ends, l.start() + l.ticks(0));
        return new Showing(Map.of(), ends + PAUSE + longest(file));
    }

    /**
     * A spell from its charge to its fade.
     *
     * @param has  the moments its file has
     * @param rest how long what it let go last is still seen
     */
    public static Showing of(final Set<EffectMoment> has, final int rest) {
        final Map<EffectMoment, Integer> out = new EnumMap<>(EffectMoment.class);
        final int leaves = has.contains(EffectMoment.CHARGE) ? CHARGE : 0;
        final int lands = leaves + (has.contains(EffectMoment.FLIGHT) ? FLIGHT : 0);
        if (leaves > 0) out.put(EffectMoment.CHARGE, 0);
        out.put(EffectMoment.RELEASE, leaves);
        if (lands > leaves) out.put(EffectMoment.FLIGHT, leaves);
        out.put(EffectMoment.IMPACT, lands);
        if (has.contains(EffectMoment.LINGER)) out.put(EffectMoment.LINGER, lands);
        return new Showing(Collections.unmodifiableMap(out), lands + (has.contains(EffectMoment.LINGER) ? LINGER : 0) + PAUSE + rest);
    }

    /** One moment by itself. */
    public static Showing of(final LayeredEffect file, final EffectMoment only) {
        return of(only, longest(file));
    }

    /** One moment of a spell by itself; {@code rest} as above. */
    public static Showing of(final EffectMoment only, final int rest) {
        return new Showing(Map.of(only, 0), lasts(only) + PAUSE + rest);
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
