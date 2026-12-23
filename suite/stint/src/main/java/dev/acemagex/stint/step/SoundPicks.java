package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server half of {@code stint:sound}'s scene (0.17.0): a click on a face of the target, keyed as the spikes' are
 * ({@link SetPropsPicks}), is a tap with the attack button and the blow with the use button.
 */
public final class SoundPicks implements PickHandler {

    public static final ResourceLocation SCENE = SoundStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() != PickPhase.CLICK || r.samples().isEmpty()) return;
        final ServerPlayer player = event.player();
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<SetPropsPicks.Place> place = SetPropsPicks.parse(r.volume(), rec.get().target().members(), r.samples().get(0));
        // a click with no point on its face was never checked for reach
        if (place.isEmpty() || !SetPropsPicks.pointed(place.get(), r.samples().get(0))) return;
        final SetPropsPicks.Place p = place.get();
        for (final StepView s : rec.get().steps()) {
            if (!s.type().equals(SoundStep.ID) || s.state() != StepState.PENDING) continue;
            final ActResult res = StintApi.stints().act(player, rec.get().identity(), s.id(), new SetProps.Place(p.pos(), p.face(), p.u(), p.v(), r.button() == PickButton.ATTACK));
            if (res instanceof ActResult.Refused no) player.displayClientMessage(no.reason(), true);
            return;
        }
    }
}
