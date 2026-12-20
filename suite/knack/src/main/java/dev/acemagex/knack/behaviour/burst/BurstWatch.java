package dev.acemagex.knack.behaviour.burst;

import dev.acemagex.knack.api.KnackView;
import java.util.EnumSet;
import java.util.Set;

/**
 * What the client plays for one burst knack, from tick to tick of the client's view (the sketch's example 4): {@code end}
 * when a run reaches its stated end with the run still there (a stop, a death or a reload ends the run early, and the
 * server plays {@code end} for those), {@code ready} when the cooldown has run out and the run is gone. Nothing at the first look, so a login
 * or a new world plays nothing. Plain state, tested without a game.
 */
public final class BurstWatch {

    public enum Sound { END, READY }

    private boolean seen;
    private boolean timing;
    private boolean cooling;

    /** The sounds to play now, given the view this tick. */
    public Set<Sound> observe(final KnackView view) {
        final boolean running = view.run().isPresent();
        final boolean timingNow = running && view.timeLeft().orElse(0) > 0;
        // ready only once a press would start a burst: the cooldown over and the run gone (Knack's margin can outlast a
        // cooldown shorter than 10 ticks)
        final boolean coolingNow = view.cooldownLeft() > 0 || running;
        final Set<Sound> out = EnumSet.noneOf(Sound.class);
        if (seen) {
            if (timing && !timingNow && running) out.add(Sound.END);
            if (cooling && !coolingNow) out.add(Sound.READY);
        }
        seen = true;
        timing = timingNow;
        cooling = coolingNow;
        return out;
    }
}
