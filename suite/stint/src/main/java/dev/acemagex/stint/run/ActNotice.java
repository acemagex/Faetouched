package dev.acemagex.stint.run;

import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Told of every act a step takes (0.20.0), in the order taken and before the step hears it: an act may be the one that ends the
 * stint. Never of one the engine refuses. What it throws is logged, and the act goes on. No player: a live mechanic's own world act. Internal: the recorder listens.
 */
@FunctionalInterface
public interface ActNotice {

    ActNotice NONE = (r, step, player, act) -> { };

    void taken(Rec r, StepDef step, Optional<ServerPlayer> player, Object act);

    /** 0.25.0: a step has drawn these inputs. */
    default void drew(final Rec r, final List<ItemStack> stacks) { }
}
