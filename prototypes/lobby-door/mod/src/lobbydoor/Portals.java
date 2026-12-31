package lobbydoor;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.lang.reflect.Field;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.IPCGlobal;
import qouteall.imm_ptl.core.ducks.IEMinecraftClient;
import qouteall.imm_ptl.core.render.context_management.RenderStates;
import qouteall.imm_ptl.core.render.context_management.PortalRendering;
import qouteall.imm_ptl.core.render.renderer.PortalRenderer;
import qouteall.imm_ptl.core.teleportation.ClientTeleportationManager;

/** All that is asked of Immersive Portals. Its jar stays as it is. */
final class Portals {
    private Portals() {}

    /** What its hooks in GameRenderer.render do around the game's own picture. */
    static void before(float partialTick) {
        RenderStates.updatePreRenderInfo(partialTick);
        PortalRenderer.switchToCorrectRenderer();
        IPCGlobal.renderer.prepareRendering();
    }
    static void after() {
        IPCGlobal.renderer.finishRendering();
        RenderStates.onTotalRenderEnd();
    }
    static void drawInto(RenderTarget t) { ((IEMinecraftClient) Sessions.mc).ip_setFrameBuffer(t); }
    static boolean insideAPortal() { return PortalRendering.isRendering(); }

    /** Where the eye was in the other world says nothing about a step through a portal in this one. */
    static void forgetTheStep() {
        try {
            Field f = ClientTeleportationManager.class.getDeclaredField("lastPlayerEyePos");
            f.setAccessible(true);
            f.set(null, null);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    /** Its worlds of the session whose values lie in the fields, with the renderers it made for them. */
    static void forgetWorlds() { if (ClientWorldLoader.getIsInitialized()) ClientWorldLoader.cleanUp(); }
}
