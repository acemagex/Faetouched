package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Slots;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModList;

/** Two mods that keep something of "the" session for themselves. Asked by name, since Wicket needs neither. */
final class OtherMods {

    private OtherMods() {
    }

    private static boolean portals() {
        return ModList.get().isLoaded("immersive_portals_core");
    }

    private static Class<?> worlds() throws ClassNotFoundException {
        return Class.forName("qouteall.imm_ptl.core.ClientWorldLoader");
    }

    /** Immersive Portals keeps the client's worlds by dimension, and both sessions may have an overworld. */
    static void collect(final Slots s) throws ReflectiveOperationException {
        if (!portals()) return;
        s.field(null, Class.forName("qouteall.q_misc_util.dimension.DimensionIntId"), "clientRecord", null);
        s.field(null, worlds(), "dimIdToDimTypeId", null);
        s.field(null, worlds(), "isInitialized", false);
        s.field(null, Class.forName("qouteall.imm_ptl.core.network.ImmPtlNetworkConfig"), "serverVersion", null);
        for (final String n : List.of("CLIENT_WORLD_MAP", "WORLD_RENDERER_MAP", "RENDER_HELPER_MAP")) s.map(worlds(), n);
    }

    /** Immersive Portals' worlds of the session whose values lie in the fields, with the renderers it made for them. */
    static void forgetWorlds() throws ReflectiveOperationException {
        if (portals() && (Boolean) worlds().getMethod("getIsInitialized").invoke(null)) worlds().getMethod("cleanUp").invoke(null);
    }

    /**
     * SpectreLib keeps the settings a server sent in one place for the whole game. The world would go on with the castle's, and
     * its player's arrival fails. They are let go when a world is chosen: the castle is nearly over by then.
     */
    static void forgetTheCastlesSettings() throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("spectrelib")) return;
        final Class<?> tracker = Class.forName("com.illusivesoulworks.spectrelib.config.SpectreConfigTracker");
        final Map<?, ?> byMod = (Map<?, ?>) tracker.getMethod("getConfigsByMod").invoke(tracker.getField("INSTANCE").get(null));
        for (final Object kinds : byMod.values()) {
            for (final Object configs : ((Map<?, ?>) kinds).values()) {
                for (final Object c : (Set<?>) configs) c.getClass().getMethod("clearServerConfigData").invoke(c);
            }
        }
    }
}
