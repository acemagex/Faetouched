package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Slots;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

/** Four mods that keep something of "the" session for themselves. Asked by name, since Wicket needs none of them. */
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

    /** What Immersive Portals tells its own parts when a world is over. It found nothing to end as the player left, since the land was put aside. */
    static void farewell() throws ReflectiveOperationException {
        if (!portals() || !(Boolean) worlds().getMethod("getIsInitialized").invoke(null)) return;
        for (final String n : List.of("ClientCleanupEvent", "ClientExitEvent")) NeoForge.EVENT_BUS.post((Event) Class.forName("de.nick1st.imm_ptl.events." + n).getConstructor().newInstance());
    }

    /** Immersive Portals' worlds of the session whose values lie in the fields, with the renderers it made for them. */
    static void forgetWorlds() throws ReflectiveOperationException {
        if (portals() && (Boolean) worlds().getMethod("getIsInitialized").invoke(null)) worlds().getMethod("cleanUp").invoke(null);
    }

    /** Where the eye was in the castle says nothing about a step through one of Immersive Portals' portals in the world. */
    static void forgetTheStep() {
        if (!portals()) return;
        try {
            final Field f = Class.forName("qouteall.imm_ptl.core.teleportation.ClientTeleportationManager").getDeclaredField("lastPlayerEyePos");
            f.setAccessible(true);
            f.set(null, null);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Whether ModernFix remembers with what each item group was last built. Without that the game builds all of them anew for everybody
     * who asks. Its settings may switch it off, so what it adds to the group itself is looked for, and not the mod.
     */
    static boolean remembersGroups() {
        return Stream.of(CreativeModeTab.class.getDeclaredFields()).anyMatch(f -> f.getName().equals("mfix$oldParameters"));
    }

    private static Class<?> emi() throws ClassNotFoundException {
        return Class.forName("dev.emi.emi.runtime.EmiReloadManager");
    }

    /** Whether EMI fills its book just now. It does so on a thread of its own, for some seconds after the player has come into a world. */
    static boolean emiReads() {
        if (!ModList.get().isLoaded("emi")) return false;
        try {
            return (Integer) emi().getMethod("getStatus").invoke(null) == 1;
        } catch (final ReflectiveOperationException e) {
            Sessions.LOG.warn("Wicket: this EMI doesn't say whether it fills its book", e);
            return false;
        }
    }

    /** EMI begins its book again. If it still fills it, it does so once it is through. */
    static void emiReadsAgain() {
        try {
            emi().getMethod("reload").invoke(null);
            Sessions.LOG.info("Wicket: EMI filled its book as the player left the world, so it begins again");
        } catch (final ReflectiveOperationException e) {
            Sessions.LOG.warn("Wicket: EMI filled its book as the player left the world, and may lack some of it until the next one", e);
        }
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
