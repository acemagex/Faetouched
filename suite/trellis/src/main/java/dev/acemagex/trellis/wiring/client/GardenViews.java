package dev.acemagex.trellis.wiring.client;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.client.LiveClient;
import dev.acemagex.stint.api.client.LiveForgotten;
import dev.acemagex.stint.api.client.LiveReceived;
import dev.acemagex.stint.api.client.RegisterStintClientEvent;
import dev.acemagex.stint.api.client.StintClientApi;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.wiring.GardenMechanic;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;

/**
 * The last view of each garden this client watches, for the HUD row and the screens to come. The tier's timer is not in
 * it: it is the step's deadline in Stint's own record. Client thread.
 */
public final class GardenViews implements LiveClient<GardenView> {

    private static final GardenViews INSTANCE = new GardenViews();
    private final Map<TargetIdentity, Shown> views = new HashMap<>();

    /** A view and the world's time as it came: its charges come nearer by what has passed since. */
    public record Shown(GardenView view, long at) {
    }

    private GardenViews() {
    }

    public static void register(final IEventBus modBus) {
        modBus.addListener(RegisterStintClientEvent.class, e -> e.live(GardenMechanic.ID, INSTANCE));
    }

    public static Optional<GardenView> of(final TargetIdentity garden) {
        return Optional.ofNullable(INSTANCE.views.get(garden)).map(Shown::view);
    }

    /** The garden this player is a gardener of; empty for one who only watches. */
    public static Optional<Shown> held(final UUID player) {
        for (final Map.Entry<TargetIdentity, Shown> e : INSTANCE.views.entrySet()) {
            if (StintClientApi.records().get(e.getKey()).filter(r -> r.holders().contains(player)).isPresent()) return Optional.of(e.getValue());
        }
        return Optional.empty();
    }

    @Override
    public void received(final LiveReceived<GardenView> received) {
        final var level = Minecraft.getInstance().level;
        views.put(received.record().identity(), new Shown(received.view(), level == null ? 0 : level.getGameTime()));
    }

    @Override
    public void forgotten(final LiveForgotten forgotten) {
        views.remove(forgotten.record());
    }
}
