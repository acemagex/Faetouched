package wicketlook;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

/**
 * How Sodium gets on with the land while Wicket's arrival waits for it, a line for each picture, by its own lists: how long a wait has to
 * be until nothing more comes can be read from it. And which pieces were late, where the trial counts them.
 */
final class LandTrace {

    private static final StringBuilder KEPT = new StringBuilder();
    private static long begun;

    private LandTrace() {
    }

    static void clear() {
        KEPT.setLength(0);
        begun = 0;
    }

    static void note(final String stage, final int look, final double second) {
        if (!ModList.get().isLoaded("sodium")) return;
        final long now = System.nanoTime();
        if (begun == 0) {
            begun = now;
            KEPT.append("ms,stage,look,second,nothing to do,jobs,busy,tasks held back,pieces drawn,ms a picture\n");
        }
        try {
            final Object manager = field(Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer").getMethod("instance").invoke(null), "renderSectionManager");
            final Object builder = manager.getClass().getMethod("getBuilder").invoke(manager);
            int held = 0;
            final StringBuilder which = new StringBuilder();
            for (final Object list : ((Map<?, ?>) field(manager, "taskLists")).values()) {
                held += ((Collection<?>) list).size();
                // in the flight itself there should be none but those whose blocks have changed, as the gate's do
                if (stage.equals("FLIGHT")) for (final Object o : (Collection<?>) list) which.append("held,").append(place(o)).append('\n');
            }
            KEPT.append(String.format(Locale.ROOT, "%.1f,%s,%d,%.3f,%s,%s,%s,%d,%d,%.1f%n", (now - begun) / 1e6, stage, look, second, builder.getClass().getMethod("isBuildQueueEmpty").invoke(builder),
                builder.getClass().getMethod("getScheduledJobCount").invoke(builder), builder.getClass().getMethod("getBusyThreadCount").invoke(builder), held,
                Minecraft.getInstance().levelRenderer.countRenderedSections(), (long) field(manager, "averageFrameDuration") / 1e6)).append(which);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }

    /** @param section a piece of Sodium's that isn't built yet, or that still fades in */
    static void late(final Object section, final boolean raw, final float fade) throws ReflectiveOperationException {
        KEPT.append(String.format(Locale.ROOT, "late,%s,%s,%.2f%n", place(section), raw ? "not built" : "fading", fade));
    }

    private static String place(final Object section) throws ReflectiveOperationException {
        final Class<?> c = section.getClass();
        return c.getMethod("getOriginX").invoke(section) + "," + c.getMethod("getOriginY").invoke(section) + "," + c.getMethod("getOriginZ").invoke(section);
    }

    static void write(final String file) {
        if (KEPT.isEmpty()) return;
        try { Files.writeString(WicketLook.shared(file), KEPT); } catch (java.io.IOException x) { throw new IllegalStateException(x); }
    }

    private static Object field(final Object of, final String name) throws ReflectiveOperationException {
        final Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }
}
