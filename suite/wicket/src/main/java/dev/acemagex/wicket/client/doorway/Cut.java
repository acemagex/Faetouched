package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * Leaves out the land before a plane while a shader pack draws it. A pack works out from each point's depth where it lies, and
 * the slanting near plane that does this without a pack bends the depths. For its own portals Immersive Portals puts such a
 * plane into the shaders that draw land. It is borrowed by name; without it the slanting plane stays.
 */
final class Cut {

    private static final Logger LOG = LogUtils.getLogger();

    /** The last one is null unless all are there. */
    private MethodHandle plane, begin, end, switchedOn;

    private Cut() {
    }

    static Cut find() {
        final Cut c = new Cut();
        if (!ModList.get().isLoaded(Portals.MOD)) return c;
        try {
            final MethodHandles.Lookup look = MethodHandles.lookup();
            final Class<?> cuts = Portals.named("render.FrontClipping"), p = Class.forName("qouteall.q_misc_util.my_util.Plane", false, Cut.class.getClassLoader());
            c.plane = look.findConstructor(p, MethodType.methodType(void.class, Vec3.class, Vec3.class)).asType(MethodType.methodType(Object.class, Vec3.class, Vec3.class));
            c.begin = look.findStatic(cuts, "setupInnerClipping", MethodType.methodType(void.class, p, Matrix4f.class, double.class)).asType(MethodType.methodType(void.class, Object.class, Matrix4f.class, double.class));
            c.end = look.findStatic(cuts, "disableClipping", MethodType.methodType(void.class));
            c.switchedOn = look.findStaticGetter(Portals.named("IPGlobal"), "enableClippingMechanism", boolean.class);
        } catch (final ReflectiveOperationException e) {
            LOG.warn("Wicket: Immersive Portals has no plane to borrow, so with a shader pack the sky in the doorway is wrong from the side", e);
        }
        return c;
    }

    boolean isThere() {
        try {
            return switchedOn != null && (boolean) switchedOn.invokeExact();
        } catch (final Throwable t) {
            throw Portals.failed(t);
        }
    }

    /** From now on only the land on the side that {@code ahead} points to is drawn. The game's camera and {@code view} are those of the picture. */
    void begin(final Vec3 at, final Vec3 ahead, final Matrix4f view) {
        try {
            begin.invokeExact((Object) plane.invokeExact(at, ahead), view, 0.0);
        } catch (final Throwable t) {
            throw Portals.failed(t);
        }
    }

    void end() {
        try {
            end.invokeExact();
        } catch (final Throwable t) {
            throw Portals.failed(t);
        }
    }
}
