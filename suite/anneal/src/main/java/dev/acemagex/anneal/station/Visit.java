package dev.acemagex.anneal.station;

import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * A smith's visit to a station is a Stint on that one block: it holds the station for them, and is over when they lift the
 * piece off or leave. The piece, never the visit, keeps what was done (server).
 */
public final class Visit {

    private Visit() {
    }

    private static Optional<RecordView> record(final ServerPlayer player, final BlockPos pos) {
        return StintApi.records(player.server).at(player.level().dimension(), pos);
    }

    public static boolean holds(final ServerPlayer player, final BlockPos pos) {
        return record(player, pos).filter(r -> r.holders().contains(player.getUUID())).isPresent();
    }

    /** Whether this smith is in the middle of a line that takes one stroke. */
    public static boolean drawing(final ServerPlayer player, final BlockPos pos) {
        return holds(player, pos) && drawing(record(player, pos).orElseThrow().steps());
    }

    static boolean drawing(final List<StepView> steps) {
        return steps.stream().flatMap(step -> step.stroke().stream()).anyMatch(stroke -> stroke.began().isPresent() && stroke.end().isEmpty());
    }

    /**
     * Heddle's guard over a trough whose own smith digs at it: Stint lets whoever is at a station break it, and a half-drawn line, the
     * only one there is, would be undone with it. Once the stroke is over the break goes through.
     */
    public static Verdict guard(final TouchQuery q) {
        return q.kind() == TouchKind.BREAK && q.level().getBlockState(q.pos()).is(AnnealBlocks.QUENCH_TROUGH) && q.player().filter(p -> drawing(p, q.pos())).isPresent()
                ? Verdict.no(Component.translatable("anneal.trough.drawing")) : Verdict.yes();
    }

    /** Begins a visit, or touches one left waiting; false when the station takes none now, and the player was told why. */
    public static boolean begin(final ServerPlayer player, final BlockPos pos) {
        final StintStart start = StintApi.stints().touch(player, touched(pos));
        if (start instanceof StintStart.Refused no) StationBlock.say(player, no.reason());
        else if (start instanceof StintStart.NotThis) StationBlock.say(player, Component.translatable("anneal.visit.no_target"));
        else return true;
        return false;
    }

    /** An act of the server's own on an open step of this smith's visit. */
    public static boolean act(final ServerPlayer player, final BlockPos pos, final String step, final Object act) {
        return record(player, pos).filter(r -> StintApi.stints().act(player, r.identity(), step, act) instanceof ActResult.Taken).isPresent();
    }

    /** This smith is done here: {@code done} ends {@code step}, and with it the visit; nothing when the visit is not theirs. */
    public static void end(final ServerPlayer player, final BlockPos pos, final String step, final Object done) {
        if (record(player, pos).isEmpty()) return;
        if (!holds(player, pos)) {
            // a finished visit still waiting to be ended is ended by a touch; one another smith holds is left alone
            if (!record(player, pos).get().holders().isEmpty() || !StationBlock.may(player, pos, TouchKind.INTERACT)) return;
            StintApi.stints().touch(player, touched(pos));
        }
        act(player, pos, step, done);
    }

    private static Touched touched(final BlockPos pos) {
        return new Touched.Block(pos, Direction.UP, Vec3.upFromBottomCenterOf(pos, 1));
    }
}
