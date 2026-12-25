package dev.acemagex.stint.run;

import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * Told of every act a step takes (0.20.0), in the order taken and before the step hears it: an act may be the one that ends the
 * stint. Never of one the engine refuses. What it throws is logged, and the act goes on. No player: a live mechanic's own world act. Internal; nothing listens outside the tests.
 */
@FunctionalInterface
public interface ActNotice {

    ActNotice NONE = (r, step, player, act) -> { };

    void taken(Rec r, StepDef step, Optional<ServerPlayer> player, Object act);
}
