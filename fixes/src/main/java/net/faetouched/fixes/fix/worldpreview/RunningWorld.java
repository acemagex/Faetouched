package net.faetouched.fixes.fix.worldpreview;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Fix {@code world_preview_running_world}: some mods take whatever server or level is constructed last for the running
 * one, with no announcement at all, and World Preview's stand-in constructs both. While a world runs, what they had
 * noted of it is put back as soon as the stand-in is made. With no world running nothing is touched: the maps of the
 * Nether and the End ask these mods for the stand-in's data.
 */
public final class RunningWorld {

    /** One noted thing: a static field, or a field of the object that a static field holds. */
    record Place(String owner, String holder, String field) {
        Place(String owner, String field) {
            this(owner, null, field);
        }
    }

    static final List<Place> PLACES = List.of(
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
            // Immersive Portals: the server its portals belong to.
            new Place("qouteall.q_misc_util.MiscGlobals", "refMinecraftServer"));

    private static final Runnable NOTHING = () -> {
    };

    private RunningWorld() {
    }

    /** Notes what the mods hold of the running world, and gives back how to restore it. */
    public static Runnable remember() {
        return ServerLifecycleHooks.getCurrentServer() == null ? NOTHING : remember(PLACES, RunningWorld.class.getClassLoader());
    }

    static Runnable remember(List<Place> places, ClassLoader loader) {
        final List<Runnable> back = new ArrayList<>();
        for (Place place : places) {
            try {
                back.add(note(place, loader));
            } catch (ClassNotFoundException e) {
                // Immersive Portals may be missing. The other two are there: the gate asks for them.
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
