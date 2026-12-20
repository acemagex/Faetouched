package dev.acemagex.knack.run;

import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.knack.api.KnackEndReason;
import java.util.Optional;

/** Heddle's end reasons as Knack's fixed list (api-sketch-0.1.md, section 3.1). Pure. */
public final class EndReasons {

    private EndReasons() {
    }

    /**
     * @param recorded what Knack recorded before it called {@code Activity.end()} itself ({@code ACTIVATED_AGAIN},
     *        {@code STOPPED}, {@code GONE}); for an {@code OWNER} end with none, {@code STOPPED}
     * @param unexpected told when a reason arrives that Knack's kinds never get (logout, travel, idle, distance)
     */
    public static KnackEndReason of(final EndReason reason, final Optional<KnackEndReason> recorded, final Runnable unexpected) {
        return switch (reason) {
            case OWNER -> recorded.orElse(KnackEndReason.STOPPED);
            case EXPIRED -> KnackEndReason.RAN_OUT;
            case OUTRANKED -> KnackEndReason.OUTRANKED;
            case DEATH -> KnackEndReason.DEATH;
            case GAME_MODE -> KnackEndReason.GAME_MODE;
            case RELOAD -> KnackEndReason.RELOAD;
            case KIND_GONE -> KnackEndReason.GONE; // Heddle drops a gone kind without reporting it today; mapped as the sketch says
            default -> {
                unexpected.run();
                yield KnackEndReason.STOPPED;
            }
        };
    }

    /** Whether an end or pause is followed by mining at the old speed, so the server holds it for the margin: every
     *  reason but its end by time (the run's own end already holds it), death and leaving survival. */
    public static boolean holdsMargin(final KnackEndReason reason) {
        return switch (reason) {
            case RAN_OUT, DEATH, GAME_MODE -> false;
            default -> true;
        };
    }
}
