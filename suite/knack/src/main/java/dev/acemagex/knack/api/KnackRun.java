package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.Activity;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;

/**
 * A run of a knack: a Heddle activity of kind {@code knack:run} or {@code knack:mode}, keyed by the knack's ID.
 * Implemented by Knack only. Valid until the run ends or the player logs out (a run kept through logout comes back
 * with a new handle, handed to {@link KnackBehaviour#restored}). Server thread. Since 0.1.0.
 */
public interface KnackRun {

    ResourceLocation knack();

    /** Heddle's handle (a timed input's owner). */
    Activity activity();

    /** The stated end, on the player's clock: what the player plays to. Empty for a run with no end. */
    OptionalLong endsAt();

    /** The run's own end, Heddle's {@code Activity.endsAt()}: {@code endsAt() + KnackRuns.MARGIN_TICKS}. The server's
     *  speed lasts until then, and the run ends ({@link KnackEndReason#RAN_OUT}) then. */
    OptionalLong holdsUntil();

    boolean paused();

    boolean running();

    /** Ends it: {@link KnackEndReason#STOPPED}. */
    void stop();
}
