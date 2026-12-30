package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.pollard.fell.WedgesPicks;
import dev.acemagex.pollard.fell.WedgesStep;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.tree.Trunk;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientProps;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;

/** Where the wedges of a tree that leans away from its notch go: a ghost at each place still empty, for the one who fells it. The wedges that are set, Stint draws. */
final class WedgesView implements StepClient<WedgesStep.Place>, SceneListener {

    static final WedgesView INSTANCE = new WedgesView();

    private static final float GHOST = 0.4F;

    private WedgesView() {
    }

    @Override
    public void shown(final ClientStepQuery q) {
        final Minecraft mc = Minecraft.getInstance();
        final Optional<WedgesStep.Shown> shown = WedgesStep.Shown.read(q.step().shown());
        final Optional<Bark> bark = mc.level == null ? Optional.empty() : Trunk.seen(mc.level, q.record().members().get(0));
        final boolean mine = mc.player != null && q.record().holders().contains(mc.player.getUUID());
        if (!mine || q.step().state() != StepState.PENDING || shown.isEmpty() || bark.isEmpty()) {
            forgotten(q);
            return;
        }
        final Set<String> set = ClientProps.of(q.step()).stream().map(PropLine::key).collect(Collectors.toSet());
        final List<PropLine> ghosts = new ArrayList<>();
        final List<PickVolume> places = new ArrayList<>();
        for (int n = 0; n < shown.get().places(); n++) {
            if (set.contains(WedgesStep.key(n))) continue;
            ghosts.add(WedgesStep.wedge(bark.get(), shown.get().side(), n, shown.get().places()).withAlpha(GHOST));
            places.add(WedgesStep.place(bark.get(), shown.get().side(), n, shown.get().places()));
        }
        HeddleClientApi.scenes().put(WedgesPicks.SCENE, Scene.of(q.record().identity()).withProps(ghosts).withPicks(places));
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        HeddleClientApi.scenes().remove(WedgesPicks.SCENE, q.record().identity());
    }
}
