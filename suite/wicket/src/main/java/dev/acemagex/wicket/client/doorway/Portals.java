package dev.acemagex.wicket.client.doorway;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * What the doorway asks of Immersive Portals, which hangs its own work round the picture of a frame. Asked by name, since
 * Wicket doesn't need it, and all of it looked up at the start: a part that is missing is known before a door opens.
 */
final class Portals {

    static final String MOD = "immersive_portals_core";
    private static final String CORE = "qouteall.imm_ptl.core.";

    /** Null without the mod. */
    private MethodHandle preparePicture, chooseRenderer, renderer, prepare, finish, endPicture, inside, lastEye;

    private Portals() {
    }

    static Portals find() throws ReflectiveOperationException {
        final Portals p = new Portals();
        if (!ModList.get().isLoaded(MOD)) return p;
        final MethodHandles.Lookup look = MethodHandles.lookup();
        final MethodType nothing = MethodType.methodType(void.class);
        final Class<?> states = named("render.context_management.RenderStates"), drawer = named("render.renderer.PortalRenderer");
        p.preparePicture = look.findStatic(states, "updatePreRenderInfo", MethodType.methodType(void.class, float.class));
        p.endPicture = look.findStatic(states, "onTotalRenderEnd", nothing);
        p.chooseRenderer = look.findStatic(drawer, "switchToCorrectRenderer", nothing);
        p.renderer = look.findStaticGetter(named("IPCGlobal"), "renderer", drawer).asType(MethodType.methodType(Object.class));
        p.prepare = look.findVirtual(drawer, "prepareRendering", nothing).asType(MethodType.methodType(void.class, Object.class));
        p.finish = look.findVirtual(drawer, "finishRendering", nothing).asType(MethodType.methodType(void.class, Object.class));
        p.inside = look.findStatic(named("render.context_management.PortalRendering"), "isRendering", MethodType.methodType(boolean.class));
        final Field eye = named("teleportation.ClientTeleportationManager").getDeclaredField("lastPlayerEyePos");
        eye.setAccessible(true);
        p.lastEye = look.unreflectSetter(eye).asType(MethodType.methodType(void.class, Vec3.class));
        return p;
    }

    /** Not started by looking at it: the game is still loading. */
    static Class<?> named(final String name) throws ClassNotFoundException {
        return Class.forName(CORE + name, false, Portals.class.getClassLoader());
    }

    /** What it does before and after the game's own picture of the world. */
    void before(final float partialTick) {
        if (inside == null) return;
        try {
            preparePicture.invokeExact(partialTick);
            chooseRenderer.invokeExact();
            prepare.invokeExact((Object) renderer.invokeExact());
        } catch (final Throwable t) {
            throw failed(t);
        }
    }

    void after() {
        if (inside == null) return;
        try {
            finish.invokeExact((Object) renderer.invokeExact());
            endPicture.invokeExact();
        } catch (final Throwable t) {
            throw failed(t);
        }
    }

    /** Whether the picture inside one of its portals is being drawn. */
    boolean insideAPortal() {
        if (inside == null) return false;
        try {
            return (boolean) inside.invokeExact();
        } catch (final Throwable t) {
            throw failed(t);
        }
    }

    /** Where the eye was in the castle says nothing about a step through a portal in the world. */
    void forgetTheStep() {
        if (inside == null) return;
        try {
            lastEye.invokeExact((Vec3) null);
        } catch (final Throwable t) {
            throw failed(t);
        }
    }

    static RuntimeException failed(final Throwable t) {
        if (t instanceof RuntimeException r) return r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }
}
