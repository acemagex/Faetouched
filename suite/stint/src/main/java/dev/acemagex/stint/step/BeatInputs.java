package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.TimedEnd;
import dev.acemagex.heddle.api.TimedHit;
import dev.acemagex.heddle.api.TimedInput;
import dev.acemagex.heddle.api.TimedInputHandler;
import dev.acemagex.heddle.api.TimedResults;
import dev.acemagex.heddle.api.TimedTarget;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * Stint's timed input handler for {@code stint:beat} (docs/api-sketch-0.2.md, section 4.2): finds the record from the
 * run's data (the identity's key and the step's ID) and hands the step what Heddle reports, as server acts through
 * {@code Stints.act}, so the record is checked (the player holds the session, the step is open) as for any act. It
 * applies at the record's members; the notch, where the step asks for one, is judged by the step itself.
 */
public final class BeatInputs implements TimedInputHandler {

    @Override
    public boolean applies(final TimedTarget target) {
        return record(target.player(), target.input()).map(r -> r.target().members().contains(target.pos())).orElse(false);
    }

    @Override
    public void hit(final TimedHit hit) {
        act(hit.player(), hit.input(), new BeatStep.BeatAct.Hit(hit.beat(), hit.pos()));
    }

    @Override
    public void results(final TimedResults results) {
        final List<Long> missed = new ArrayList<>();
        final List<Long> hit = new ArrayList<>();
        for (final BeatResult r : results.results()) (r.kind() == BeatResult.Kind.HIT ? hit : missed).add(r.beat());
        act(results.player(), results.input(), new BeatStep.BeatAct.Results(missed, hit));
    }

    @Override
    public void ended(final TimedEnd end) {
        if (end.why() == TimedEnd.Why.COUNTED_OUT) act(end.player(), end.input(), new BeatStep.BeatAct.Ended());
        // STOPPED: a run is stopped only once its step has passed (on the server's next task, or at once by the next
        // beat's begin), so the drain's reports that come with the stop (results) find the step resolved and are
        // refused; OWNER_ENDED and LOGOUT: the session ended, and the step hears it as leaving
    }

    private static Optional<RecordView> record(final ServerPlayer player, final TimedInput input) {
        final String key = input.spec().data().getString("key");
        if (key.isEmpty()) return Optional.empty();
        try {
            return StintApi.records(player.server).byKey(key);
        } catch (final IllegalStateException ex) {
            return Optional.empty();
        }
    }

    private static void act(final ServerPlayer player, final TimedInput input, final BeatStep.BeatAct act) {
        final String step = input.spec().data().getString("step");
        record(player, input).ifPresent(r -> StintApi.stints().act(player, r.identity(), step, act));
    }
}
