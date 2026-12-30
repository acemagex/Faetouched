package net.faetouched.fixes.fix.immersiveportals;

import com.lowdragmc.lowdraglib2.client.shader.HDRTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Photon's copies of the screen's depth. Immersive Portals gives the screen a stencil beside its depth and notes that in
 * a flag of its own; Photon asks NeoForge's flag, so its copies went from one format into another, which OpenGL refuses:
 * every effect would be tested against an empty depth and show through walls. Here the driver is asked instead.
 */
public final class PhotonDepth {

    private PhotonDepth() {
    }

    /**
     * Copies depth and stencil when {@code from} has both. The stencil has to come along: Photon draws its late layer
     * with this depth, and in a portal's view the stencil is what keeps the drawing inside the portal.
     *
     * @return false when there is no stencil, so the usual copy is right
     */
    public static boolean copyWithStencil(HDRTarget to, RenderTarget from) {
        if (!match(to, from)) return false;
        to.copyFromInternal(from.frameBufferId, from.width, from.height,
                GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_STENCIL_BUFFER_BIT, GL11.GL_NEAREST);
        return true;
    }

    /**
     * Gives {@code to}'s own depth texture the format of {@code from}'s, if it has another. May leave {@code to} bound:
     * every caller binds what it copies next.
     *
     * @return whether the format holds a stencil
     */
    public static boolean match(HDRTarget to, RenderTarget from) {
        int own = to.getDepthTextureId();
        int source = from instanceof HDRTarget hdr && hdr.hasOtherAttachedDepthTexture()
                ? hdr.getAttachedDepthTexture() : from.getDepthTextureId();
        if (own <= 0 || source <= 0 || to.hasOtherAttachedDepthTexture()) return false;
        int bound = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        DepthFormat wanted = DepthFormat.of(formatOf(source));
        if (wanted != null && formatOf(own) != wanted.internal) {
            // formatOf left our own texture bound
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, wanted.internal, to.width, to.height, 0,
                    wanted.pixels(), wanted.type, null);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, to.frameBufferId);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, wanted.attachment(), GL11.GL_TEXTURE_2D, own, 0);
        }
        GlStateManager._bindTexture(bound);
        return wanted != null && wanted.stencil;
    }

    private static int formatOf(int texture) {
        GlStateManager._bindTexture(texture);
        return GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_INTERNAL_FORMAT);
    }
}
