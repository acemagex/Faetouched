package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.ActivityView;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/** What {@link KnackRuns#start} answers, carrying the run, so a behaviour never looks it up again. Since 0.1.0. */
public sealed interface RunStart {

    record Started(KnackRun run) implements RunStart { }

    record AlreadyRunning(KnackRun run) implements RunStart { }

    /** Heddle's refusal, passed through: its reason names what holds the claim. */
    record Refused(Component reason, Optional<ActivityView> by) implements RunStart { }
}
