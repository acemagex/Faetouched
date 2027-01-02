package net.faetouched.fixes.fix.worldpreview;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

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
 *
 * <p>Nothing is put back over what is newer: a world or a page for a new world that began to read its own data meanwhile, or
 * a world that has ended.
 */
public final class RunningWorld {

    /** One noted thing of a mod: a static field, or a field of the object that a static field holds. */
    record Place(String mod, String owner, String holder, String field) {
        Place(String mod, String owner, String field) {
            this(mod, owner, null, field);
        }
    }

    /** Written by each reading. The world made after a map plays on with these, from the data its own screen had read. */
    static final List<Place> READ = List.of(
            // KubeJS: the registries that its scripts read and write items with.
            new Place("kubejs", "dev.latvian.mods.kubejs.util.RegistryAccessContainer", "current"),
            new Place("attributesetter", "com.httpedro.attributesetter.Attributesetter", "ra"),
            new Place("attributesetter", "com.httpedro.attributesetter.api.RemovalRegistry", "recipeManager"),
            new Place("attributesetter", "com.httpedro.attributesetter.api.RemovalRegistry", "registries"),
            new Place("kiwi", "snownee.kiwi.util.KUtil", "recipeManager"));

    /** What belongs to the world that runs. */
    static final List<Place> WORLD = List.of(
            // Wover: the world's registries, its folder, and the settings it writes back into that folder.
            new Place("wover", "org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", "currentRegistryAccess"),
            new Place("wover", "org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", "currentAllStageRegistryAccess"),
            new Place("wover", "org.betterx.wover.state.impl.WorldStateImpl", "INSTANCE", "currentStorageAccess"),
            new Place("wover", "org.betterx.wover.state.impl.WorldConfigImpl", "dataDir"),
            new Place("wover", "org.betterx.wover.state.impl.WorldConfigImpl", "TAGS"),
            // BetterEnd: where which cave biome lies in the End, by the seed.
            new Place("betterend", "org.betterx.betterend.registry.EndBiomes", "CAVE_BIOMES"),
            new Place("betterend", "org.betterx.betterend.registry.EndBiomes", "caveBiomeMap"),
            new Place("betterend", "org.betterx.betterend.registry.EndBiomes", "lastSeed"),
            new Place("ldlib2", "com.lowdragmc.lowdraglib2.Platform", "SERVER_REGISTRY_ACCESS"),
            // Structurify: asked when its settings are saved in the game.
            new Place("structurify", "com.faboslav.structurify.common.registry.StructurifyRegistryManagerProvider", "registryManager"),
            // Immersive Portals: the server its portals belong to.
            new Place("q_misc_util", "qouteall.q_misc_util.MiscGlobals", "refMinecraftServer"));

    /** How often anybody in this game began to read all data. */
    private static final AtomicInteger READINGS = new AtomicInteger();
    /** So many maps have their data read now. */
    private static final AtomicInteger FOR_MAPS = new AtomicInteger();

    private RunningWorld() {
    }

    public static void aReadingBegins() {
        READINGS.incrementAndGet();
    }

    /**
     * Whether data is being read for a map or its stand-in is being made, also for one that was put away meanwhile. A world made
     * before that is over would keep the map's registries in some of these places.
     */
    public static boolean readsForAMap() {
        return FOR_MAPS.get() > 0 || Preparation.runs();
    }

    /** Notes what the mods hold, before the data of a map is read, and gives back how to restore it afterwards. */
    public static Runnable aroundAReading() {
        FOR_MAPS.incrementAndGet();
        final Runnable back = remember(1);
        return () -> {
            try {
                back.run();
            } finally {
                FOR_MAPS.decrementAndGet();
            }
        };
    }

    /** The same around the making of its stand-in, which reads nothing that counts. */
    public static Runnable aroundAStandIn() {
        return remember(0);
    }

    private static Runnable remember(int ownReadings) {
        final MinecraftServer running = ServerLifecycleHooks.getCurrentServer();
        final ClassLoader loader = RunningWorld.class.getClassLoader();
        final int newest = READINGS.get() + ownReadings;
        // Whoever began to read later has written, or will write, what is right for what comes next. And a world that ended has
        // taken its own away. Who the current server is doesn't tell that: without the quiet fix it is the stand-in.
        final BooleanSupplier runs = () -> running != null && running.isRunning();
        final Runnable read = remember(READ, loader, () -> READINGS.get() <= newest && (running == null || runs.getAsBoolean()));
        final Runnable world = running == null ? () -> {
        } : remember(WORLD, loader, runs);
        return () -> {
            read.run();
            world.run();
        };
    }

    /** Places that can't be read though their mod is there: with one of them a map would not leave a running world alone. */
    public static List<String> missing(Predicate<String> loaded) {
        final List<Place> all = new ArrayList<>(READ);
        all.addAll(WORLD);
        return missing(all, loaded, RunningWorld.class.getClassLoader());
    }

    static List<String> missing(List<Place> places, Predicate<String> loaded, ClassLoader loader) {
        final List<String> missing = new ArrayList<>();
        for (Place place : places) {
            try {
                final Class<?> owner = Class.forName(place.owner(), false, loader);
                owner.getDeclaredField(place.field());
                if (place.holder() != null) {
                    owner.getDeclaredField(place.holder());
                }
            } catch (ClassNotFoundException e) {
                if (loaded.test(place.mod())) {
                    missing.add(place.toString());
                }
            } catch (NoSuchFieldException | LinkageError e) {
                missing.add(place.toString());
            }
        }
        return missing;
    }

    /** What is given back does nothing once {@code wanted} says no. */
    static Runnable remember(List<Place> places, ClassLoader loader, BooleanSupplier wanted) {
        final Runnable back = remember(places, loader);
        return () -> {
            if (wanted.getAsBoolean()) {
                back.run();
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
