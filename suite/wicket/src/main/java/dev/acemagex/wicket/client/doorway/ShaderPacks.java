package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Whether Iris draws the worlds with a shader pack at the moment. It then draws into pictures of its own and throws away what
 * another mod's shader draws before it has finished. It is asked by the names of its public API.
 */
public final class ShaderPacks {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String MOD = "iris", API = "net.irisshaders.iris.api.v0.IrisApi";

    /** Null without Iris. */
    private MethodHandle api, inUse, inShadow;

    private ShaderPacks() {
    }

    public static ShaderPacks find() {
        final ShaderPacks p = new ShaderPacks();
        if (!ModList.get().isLoaded(MOD)) return p;
        try {
            // not started by looking at it: the game is still loading
            final Class<?> c = Class.forName(API, false, ShaderPacks.class.getClassLoader());
            final MethodHandles.Lookup look = MethodHandles.publicLookup();
            final MethodHandle of = look.findStatic(c, "getInstance", MethodType.methodType(c)).asType(MethodType.methodType(Object.class));
            p.inUse = look.findVirtual(c, "isShaderPackInUse", MethodType.methodType(boolean.class)).asType(MethodType.methodType(boolean.class, Object.class));
            p.inShadow = look.findVirtual(c, "isRenderingShadowPass", MethodType.methodType(boolean.class)).asType(MethodType.methodType(boolean.class, Object.class));
            p.api = of;
        } catch (final ReflectiveOperationException e) {
            LOG.error("Wicket: Iris can't be asked for its shader pack, so with one the doorway may stay dark", e);
        }
        return p;
    }

    public boolean inUse() {
        return ask(inUse);
    }

    /** Whether it draws the world as the sun sees it just now, to know where shadows fall. */
    boolean inShadow() {
        return ask(inShadow);
    }

    private boolean ask(final MethodHandle what) {
        if (api == null) return false;
        try {
            return (boolean) what.invokeExact((Object) api.invokeExact());
        } catch (final Throwable t) {
            if (t instanceof Error e) throw e;
            LOG.error("Wicket: Iris doesn't answer what it does with a shader pack", t);
            api = null;
            return false;
        }
    }
}
