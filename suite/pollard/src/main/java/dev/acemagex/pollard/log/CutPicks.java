package dev.acemagex.pollard.log;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.pollard.fell.Acts;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What a button held on a lying log means: cutting where it points, until it is let go or the player looks away. Limbs are cut
 * one after another as the hold goes along the log; a length is cut where the button went down, and nowhere else in that hold.
 * A hold that was refused begins nothing more.
 */
public final class CutPicks implements PickHandler {

    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("pollard", "cut");

    /** The number of each player's stroke that was refused, until they press again: a client that starts anew counts anew. */
    private final Map<UUID, Integer> refused = new HashMap<>();

    @Override
    public void picked(final PickEvent event) {
        final PickReport report = event.report();
        final ServerPlayer player = event.player();
        if (report.phase() == PickPhase.PRESS) refused.remove(player.getUUID());
        final RecordView stint = StintApi.records(player.server).get(report.target()).orElse(null);
        final FelledLog log = LogKind.log(player.server, report.target()).orElse(null);
        final Timber timber = log == null ? null : log.timber().orElse(null);
        if (stint == null || timber == null) return;
        final Vec3 eye = player.getEyePosition().subtract(log.position());
        for (final Cuts cuts : Cuts.values()) {
            for (final StepView step : stint.steps()) {
                if (!step.type().equals(CutStep.type(cuts)) || step.state() != StepState.PENDING) continue;
                final int now = at(step);
                final int meant = meant(report, cuts, timber, eye, now);
                if (meant == now || meant != 0 && Integer.valueOf(report.stroke()).equals(refused.get(player.getUUID()))) return;
                Acts.act(player, report.target(), step.type(), new CutStep.Hold(meant));
                // a limb takes at least a tick, so what was taken up is still being cut
                if (meant != 0 && StintApi.records(player.server).get(report.target()).stream().flatMap(r -> r.steps().stream()).noneMatch(s -> s.id().equals(step.id()) && at(s) == meant)) {
                    refused.put(player.getUUID(), report.stroke());
                }
                return;
            }
        }
    }

    private static int at(final StepView step) {
        return step.numbers().getOrDefault(CutStep.AT, 0.0).intValue();
    }

    private static int meant(final PickReport report, final Cuts cuts, final Timber timber, final Vec3 eye, final int now) {
        if (report.phase() == PickPhase.RELEASE || report.phase() == PickPhase.CANCEL) return 0;
        if (!(report.samples().get(report.samples().size() - 1).at().orElse(null) instanceof Anchor.EntityPoint on)) return 0;
        return cuts == Cuts.LENGTHS && report.phase() != PickPhase.PRESS ? now : cuts.meant(timber, cuts.seen(timber, eye, on.local()), now);
    }
}
