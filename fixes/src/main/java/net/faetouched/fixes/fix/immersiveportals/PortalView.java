package net.faetouched.fixes.fix.immersiveportals;

import com.mojang.blaze3d.systems.RenderSystem;
import qouteall.imm_ptl.core.render.context_management.WorldRenderInfo;

/** Whose view is being drawn. Names no optional mod but Immersive Portals, so every portal fix can ask it. */
public final class PortalView {

    private PortalView() {
    }

    /** Whether the code asking is drawing a view through a portal. */
    public static boolean isBeingDrawn() {
        return RenderSystem.isOnRenderThread() && WorldRenderInfo.isRendering();
    }
}
