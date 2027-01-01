package net.faetouched.fixes.fix.worldpreview;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.stream.Stream;

import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.Resource;

/**
 * Fix {@code world_preview_one_reading}: the data of a map is read in the background, recipes and commands included, and
 * World Preview then opened all files and read all of that a second time for its stand-in, while the game stood still.
 * Here the stand-in gets the open files and what was read from them. KubeJS, which runs all server scripts whenever the
 * files are opened, runs them once.
 */
public final class OneReading {

    /**
     * The last reading. The land's registries are made anew by each one and stay the same object on the way to the
     * stand-in, so they tell whether it is the one that is asked for. Only the files are kept alive by being noted here.
     */
    record Read<T>(WeakReference<Object> land, WeakReference<T> resources, AtomicReference<CloseableResourceManager> files) {
        Read(Object land, T resources, CloseableResourceManager files) {
            this(new WeakReference<>(land), new WeakReference<>(resources), new AtomicReference<>(files));
        }

        T of(Object asked) {
            return asked != null && land.get() == asked ? resources.get() : null;
        }

        /** Whoever gets them has them for good. */
        CloseableResourceManager filesOf(Object asked) {
            return asked != null && land.get() == asked ? files.getAndSet(null) : null;
        }

        /** No stand-in came for it. */
        void forget() {
            final CloseableResourceManager open = files.getAndSet(null);
            if (open != null) {
                open.close();
            }
        }
    }

    private static final AtomicReference<Read<ReloadableServerResources>> LAST = new AtomicReference<>(new Read<>((Object) null, null, null));

    private OneReading() {
    }

    /** The same result, but the files stay open for the stand-in, and what was read is noted. */
    public static <D, R> WorldLoader.ResultFactory<D, R> keeping(WorldLoader.ResultFactory<D, R> result) {
        return (files, resources, layers, land) -> {
            LAST.getAndSet(new Read<>(layers.getLayer(RegistryLayer.WORLDGEN), resources, files)).forget();
            return result.create(new StayOpen(files), resources, layers, land);
        };
    }

    /** What was read together with this land, or null. */
    public static ReloadableServerResources with(LayeredRegistryAccess<RegistryLayer> layers) {
        return LAST.get().of(layers.getLayer(RegistryLayer.WORLDGEN));
    }

    /** The files this land was read from, still open, or null. They are given once. */
    public static CloseableResourceManager filesOf(LayeredRegistryAccess<RegistryLayer> layers) {
        return LAST.get().filesOf(layers.getLayer(RegistryLayer.WORLDGEN));
    }

    /** World Preview closes the files as soon as they are read. */
    private record StayOpen(CloseableResourceManager files) implements CloseableResourceManager {
        @Override
        public void close() {
        }

        @Override
        public Set<String> getNamespaces() {
            return files.getNamespaces();
        }

        @Override
        public Optional<Resource> getResource(ResourceLocation id) {
            return files.getResource(id);
        }

        @Override
        public List<Resource> getResourceStack(ResourceLocation id) {
            return files.getResourceStack(id);
        }

        @Override
        public Map<ResourceLocation, Resource> listResources(String path, Predicate<ResourceLocation> filter) {
            return files.listResources(path, filter);
        }

        @Override
        public Map<ResourceLocation, List<Resource>> listResourceStacks(String path, Predicate<ResourceLocation> filter) {
            return files.listResourceStacks(path, filter);
        }

        @Override
        public Stream<PackResources> listPacks() {
            return files.listPacks();
        }
    }
}
