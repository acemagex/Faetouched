package net.faetouched.fixes.fix.immersiveportals;

/**
 * Whether a cache that serves one view can be trusted. It cannot while several dimensions are loaded, while a view
 * through a portal is drawn, or in the frame after one, when the player's own view would find the portal's answer.
 */
public final class SharedColors {

    private int lastPortalFrame = Integer.MIN_VALUE;

    /** @return whether the asker must work out its own colours */
    public boolean mustRefresh(int dimensions, boolean portalView, int frame) {
        if (portalView) {
            lastPortalFrame = frame;
        }
        return dimensions > 1 || frame == lastPortalFrame || frame == lastPortalFrame + 1;
    }
}
