package dev.acemagex.knack.behaviour.speed;

import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackView;

/**
 * A behaviour whose speed reaches the client as an attribute modifier (Knack's ramp and burst). The same answer is read
 * on both sides from that side's view: on the server it sets the modifier (a fall reaching it a margin late, as Knack
 * holds the server's data and speed); on a client it is the most the guard lets the modifier give, so the client is
 * never the faster side (behaviours-plan-0.2.md, section 2).
 */
public interface SpeedSource<S> {

    /** The break-speed multiplier this knack gives now, 1 for none; never below 1. */
    double multiplier(S settings, KnackView view);

    /** The multiplier of a knack in a context, if its behaviour is a speed source; empty otherwise. */
    @SuppressWarnings("unchecked")
    static <S> java.util.OptionalDouble of(final KnackContext<S> knack, final KnackView view) {
        if (!(knack.knack().behaviour() instanceof SpeedSource<?> source)) return java.util.OptionalDouble.empty();
        final double m = ((SpeedSource<S>) source).multiplier(knack.settings(), view);
        return java.util.OptionalDouble.of(Double.isFinite(m) ? Math.max(1, m) : 1);
    }
}
