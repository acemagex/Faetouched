package dev.acemagex.anneal.strike;

import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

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
        // twice: a visit left waiting for its end (its smith was in creative as it ended) ends at the first touch
        for (int tries = 0; tries < 2; tries++) {
            if (!holds(player, pos)) {
                final StintStart start = StintApi.stints().touch(player, new Touched.Block(pos, Direction.UP, Vec3.upFromBottomCenterOf(pos, 1)));
                if (start instanceof StintStart.Refused no) {
                    StationBlock.say(player, no.reason());
                    return;
                }
                if (start instanceof StintStart.NotThis) {
                    StationBlock.say(player, Component.translatable("anneal.strike.no_target"));
                    return;
                }
            }
            if (act(player, pos, StrikeStep.Act.BLOW)) return;
        }
    }

    /** This smith is done here (server); nothing when the visit is not theirs. */
    public static void end(final ServerPlayer player, final BlockPos pos) {
        if (record(player, pos).isEmpty()) return;
        if (!holds(player, pos)) {
            // a finished visit still waiting to be ended is ended by a touch; one another smith holds is left alone
            if (!record(player, pos).get().holders().isEmpty() || !StationBlock.may(player, pos, TouchKind.INTERACT)) return;
            StintApi.stints().touch(player, new Touched.Block(pos, Direction.UP, Vec3.upFromBottomCenterOf(pos, 1)));
        }
        act(player, pos, StrikeStep.Act.DONE);
    }

    private static Optional<RecordView> record(final ServerPlayer player, final BlockPos pos) {
        return StintApi.records(player.server).at(player.level().dimension(), pos);
    }

    private static boolean holds(final ServerPlayer player, final BlockPos pos) {
        return record(player, pos).filter(r -> r.holders().contains(player.getUUID())).isPresent();
    }

    private static boolean act(final ServerPlayer player, final BlockPos pos, final StrikeStep.Act act) {
        return record(player, pos).filter(r -> StintApi.stints().act(player, r.identity(), STEP, act) instanceof ActResult.Taken).isPresent();
    }
}
