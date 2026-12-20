package dev.acemagex.knack.api;

import java.util.Optional;
import net.minecraft.network.chat.Component;

/** What an activation did. <b>Frozen:</b> its cases change only with a new major version. Since 0.1.0. */
public sealed interface ActivationResult {

    /** Acted: Knack takes the activation cost, runs {@code on_activate} and posts {@link KnackActivatedEvent}. The run
     *  it began, or empty for an activation that acts at once and starts nothing. */
    record Started(Optional<KnackRun> run) implements ActivationResult { }

    /** A toggle switched off: costs nothing. */
    record Stopped() implements ActivationResult { }

    /** Nothing done; the click is still Knack's (handled). */
    record Ignored() implements ActivationResult { }

    /** Refused, with a reason shown on the action bar. */
    record Refused(Component reason) implements ActivationResult { }
}
