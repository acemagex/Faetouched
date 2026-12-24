package dev.acemagex.pollard.fell;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintApi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Hands what a player did on a tree or a log to the step of its stint that waits for it. */
public final class Acts {

    private Acts() {
    }

    public static void act(final ServerPlayer player, final TargetIdentity tree, final ResourceLocation type, final Object act) {
        StintApi.records(player.server).get(tree).flatMap(r -> r.steps().stream().filter(s -> s.type().equals(type) && s.state() == StepState.PENDING).findFirst()).ifPresent(step -> {
            if (StintApi.stints().act(player, tree, step.id(), act) instanceof ActResult.Refused no) player.displayClientMessage(no.reason(), true);
        });
    }
}
