package dev.acemagex.trellis.wiring.client;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.client.LiveClient;
import dev.acemagex.stint.api.client.LiveForgotten;
import dev.acemagex.stint.api.client.LiveReceived;
import dev.acemagex.stint.api.client.RegisterStintClientEvent;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.wiring.GardenMechanic;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.neoforged.bus.api.IEventBus;

/**
 * The last view of each garden this client watches, for the screens and the HUD row (segment 10; nothing draws one yet).
 * The tier's timer is not in it: it is the step's deadline in Stint's own record. Client thread.
 */
public final class GardenViews implements LiveClient<GardenView> {

    private static final GardenViews INSTANCE = new GardenViews();
    private final Map<TargetIdentity, GardenView> views = new HashMap<>();

    private GardenViews() {
    }

    public static void register(final IEventBus modBus) {
        modBus.addListener(RegisterStintClientEvent.class, e -> e.live(GardenMechanic.ID, INSTANCE));
    }

    public static Optional<GardenView> of(final TargetIdentity garden) {
        return Optional.ofNullable(INSTANCE.views.get(garden));
    }

    @Override
    public void received(final LiveReceived<GardenView> received) {
        views.put(received.record().identity(), received.view());
    }

    @Override
    public void forgotten(final LiveForgotten forgotten) {
        views.remove(forgotten.record());
    }
}
