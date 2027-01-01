package net.faetouched.fixes.fix.worldpreview;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Fix {@code world_preview_running_world}: some mods take whatever data was read last, or whatever server or level was
 * constructed last, for the running world's, with no announcement at all. World Preview reads all data anew for a map
 * and constructs both for its stand-in. What those mods had noted is put back after the reading, and again as soon as
 * the stand-in is made.
 *
 * <p>With no world running only {@link #READ} is put back. The rest is set anew by the next world that starts, and the
 * maps of the Nether and the End ask Wover and BetterEnd for the stand-in's data.
 */
public final class RunningWorld {

    /** One noted thing: a static field, or a field of the object that a static field holds. */
    record Place(String owner, String holder, String field) {
        Place(String owner, String field) {
            this(owner, null, field);
        }
    }

    /** Written by a reading alone. The world made after a map plays on with these, from the data its own screen had read. */
    static final List<Place> READ = List.of(
            // KubeJS: the registries that its scripts read and write items with.
            new Place("dev.latvian.mods.kubejs.util.RegistryAccessContainer", "current"),
            new Place("com.httpedro.attributesetter.Attributesetter", "ra"),
            new Place("com.httpedro.attributesetter.api.RemovalRegistry", "recipeManager"),
            new Place("com.httpedro.attributesetter.api.RemovalRegistry", "registries"),
            new Place("snownee.kiwi.util.KUtil", "recipeManager"));

    /** What belongs to the world that runs. */
    static final List<Place> WORLD = List.of(
            // Wover: the world's registries, its folder, and the settings it writes back into that folder.
            new Place("org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", "currentRegistryAccess"),
            new Place("org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", "currentAllStageRegistryAccess"),
            new Place("org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", "currentStorageAccess"),
            new Place("org.betterx.wover.state.impl.WorldConfigImpl", "dataDir"),
            new Place("org.betterx.wover.state.impl.WorldConfigImpl", "TAGS"),
            // BetterEnd: where which cave biome lies in the End, by the seed.
            new Place("org.betterx.betterend.registry.EndBiomes", "CAVE_BIOMES"),
            new Place("org.betterx.betterend.registry.EndBiomes", "caveBiomeMap"),
            new Place("org.betterx.betterend.registry.EndBiomes", "lastSeed"),
            new Place("com.lowdragmc.lowdraglib2.Platform", "SERVER_REGISTRY_ACCESS"),
            // Structurify: asked when its settings are saved in the game.
            new Place("com.faboslav.structurify.common.registry.StructurifyRegistryManagerProvider", "registryManager"),
            // Immersive Portals: the server its portals belong to.
            new Place("qouteall.q_misc_util.MiscGlobals", "refMinecraftServer"));

    private RunningWorld() {
    }

    /** Notes what the mods hold, before a map's data is read or its stand-in is made, and gives back how to restore it. */
    public static Runnable remember() {
        final MinecraftServer running = ServerLifecycleHooks.getCurrentServer();
        final ClassLoader loader = RunningWorld.class.getClassLoader();
        final Runnable read = remember(READ, loader);
        final Runnable world = running == null ? null : remember(WORLD, loader);
        return () -> {
            read.run();
            // A world that began meanwhile has these of its own.
            if (world != null && ServerLifecycleHooks.getCurrentServer() == running) {
                world.run();
            }
        };
    }

    static Runnable remember(List<Place> places, ClassLoader loader) {
        final List<Runnable> back = new ArrayList<>();
        for (Place place : places) {
            try {
                back.add(note(place, loader));
            } catch (ClassNotFoundException e) {
                // The gate asks for Wover and BetterEnd. Each of the others may be missing.
                FixesMixinPlugin.LOG.debug("Fix world_preview_running_world: no {}", place.owner());
            } catch (ReflectiveOperationException | RuntimeException e) {
                FixesMixinPlugin.LOG.error("Fix world_preview_running_world cannot keep {}", place, e);
            }
        }
        return () -> back.forEach(Runnable::run);
    }

    private static Runnable note(Place place, ClassLoader loader) throws ReflectiveOperationException {
        final Class<?> owner = Class.forName(place.owner(), true, loader);
        final Object of = place.holder() == null ? null : open(owner, place.holder()).get(null);
        final Field field = open(owner, place.field());
        final Object value = field.get(of);
        // A fixed table is filled anew for each world.
        if (value instanceof Map<?, ?> map && Modifier.isFinal(field.getModifiers())) {
            return refill(map, new HashMap<>(map));
        }
        return () -> {
            try {
                field.set(of, value);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(place.toString(), e);
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static Runnable refill(Map<?, ?> map, Map<?, ?> before) {
        return () -> {
            map.keySet().retainAll(before.keySet());
            ((Map<Object, Object>) map).putAll(before);
        };
    }

    private static Field open(Class<?> owner, String name) throws NoSuchFieldException {
        final Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
