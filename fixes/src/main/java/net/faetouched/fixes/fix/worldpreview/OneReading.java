package net.faetouched.fixes.fix.worldpreview;

import java.lang.ref.WeakReference;

import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;

/**
 * Fix {@code world_preview_one_reading}: the data of a map is read in the background, recipes and commands included, and
 * World Preview then read all of that a second time for its stand-in, while the game stood still. Here the stand-in gets
 * what was read already.
 */
public final class OneReading {

    /**
     * The last reading. The land's registries are made anew by each one and stay the same object on the way to the
     * stand-in, so they tell whether it is the one that is asked for. Nothing is kept alive by being noted here.
     */
    record Read<T>(WeakReference<Object> land, WeakReference<T> resources) {
        Read(Object land, T resources) {
            this(new WeakReference<>(land), new WeakReference<>(resources));
        }

        T of(Object asked) {
            return asked != null && land.get() == asked ? resources.get() : null;
        }
    }

    private static volatile Read<ReloadableServerResources> last = new Read<>((Object) null, null);

    private OneReading() {
    }

    public static void note(LayeredRegistryAccess<RegistryLayer> layers, ReloadableServerResources resources) {
        last = new Read<>(layers.getLayer(RegistryLayer.WORLDGEN), resources);
    }

    /** What was read together with this land, or null. */
    public static ReloadableServerResources with(LayeredRegistryAccess<RegistryLayer> layers) {
        return last.of(layers.getLayer(RegistryLayer.WORLDGEN));
    }
}
