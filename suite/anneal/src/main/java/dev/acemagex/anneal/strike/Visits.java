package dev.acemagex.anneal.strike;

import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.anneal.station.Visit;
import dev.acemagex.heddle.api.TouchKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * A smith's visit to an anvil is a Stint: it begins with the first blow, holds the anvil for that smith, and ends when the
 * piece is finished, lost or lifted off, or the smith leaves. The piece keeps all that was done to it either way.
 */
public final class Visits {

    /** The step a visit's sequence must have, of type {@link StrikeStep}. */
    public static final String STEP = "strike";

    private Visits() {
    }

    /** One press of the attack key with a hammer (server). */
    public static void strike(final ServerPlayer player, final BlockPos pos) {
        if (!(player.level().getBlockEntity(pos) instanceof AnvilEntity anvil) || anvil.reading().isEmpty()) return;
        if (!StationBlock.may(player, pos, TouchKind.INTERACT)) return;
        final Reading lies = anvil.reading().get();
        if (lies.now().forged(lies.work().shaping())) {
            StationBlock.say(player, Component.translatable(lies.wantsQuench() ? "anneal.strike.wants_quench" : "anneal.strike.hard"));
            return;
        }
        // twice: a visit left waiting for its end (its smith was in creative as it ended) ends at the first touch
        for (int tries = 0; tries < 2; tries++) {
            if (!Visit.holds(player, pos) && !Visit.begin(player, pos)) return;
            if (Visit.act(player, pos, STEP, StrikeStep.Act.BLOW)) return;
        }
    }

    /** This smith is done here (server); nothing when the visit is not theirs. */
    public static void end(final ServerPlayer player, final BlockPos pos) {
        Visit.end(player, pos, STEP, StrikeStep.Act.DONE);
    }
}
