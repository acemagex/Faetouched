package dev.acemagex.trellis.wiring;

import dev.acemagex.stint.api.RegisterStintEvent;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.world.Boards;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;

/**
 * The garden on Stint, and its rings of choices in Helve: the only package of Trellis that names either (its
 * ArchitectureTest holds that). Registers the live mechanic, and tells the world side how Stint's gardens are found.
 */
public final class TrellisWiring {

    /** The plot's target file, in Trellis's own jar: {@code data/trellis/stint/target/plot.json}. */
    static final ResourceLocation PLOT = Trellis.id("plot");
    /** The one step of its sequence, {@code data/trellis/stint/sequence/garden.json}. */
    static final String STEP = "session";

    private TrellisWiring() {
    }

    public static void register(final IEventBus modBus) {
        modBus.addListener(RegisterStintEvent.class, e -> e.liveMechanic(GardenMechanic.ID, GardenMechanic.INSTANCE));
        Boards.finder(StintBoard::at);
        GardenRings.register();
        Boards.onStaked(SeedSockets::open);
        SeedSockets.register();
        if (Trellis.TEST) GardenRows.register();
    }
}
