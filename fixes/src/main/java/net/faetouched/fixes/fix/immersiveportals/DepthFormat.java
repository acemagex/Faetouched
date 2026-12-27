package net.faetouched.fixes.fix.immersiveportals;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * The formats a depth texture can have, and what OpenGL wants to be told to make one. OpenGL copies depth only between
 * two textures of the same format and otherwise refuses the whole copy, with an error nobody reads.
 */
public enum DepthFormat {
    DEPTH_16(GL14.GL_DEPTH_COMPONENT16, false, GL11.GL_FLOAT),
    DEPTH_24(GL14.GL_DEPTH_COMPONENT24, false, GL11.GL_FLOAT),
    DEPTH_32(GL14.GL_DEPTH_COMPONENT32, false, GL11.GL_FLOAT),
    DEPTH_32F(GL30.GL_DEPTH_COMPONENT32F, false, GL11.GL_FLOAT),
    DEPTH_24_STENCIL_8(GL30.GL_DEPTH24_STENCIL8, true, GL30.GL_UNSIGNED_INT_24_8),
    DEPTH_32F_STENCIL_8(GL30.GL_DEPTH32F_STENCIL8, true, GL30.GL_FLOAT_32_UNSIGNED_INT_24_8_REV);

    /** What the driver answers when asked for a texture's format. */
    public final int internal;
    public final boolean stencil;
    public final int type;

    DepthFormat(int internal, boolean stencil, int type) {
        this.internal = internal;
        this.stencil = stencil;
        this.type = type;
    }

    public int pixels() {
        return stencil ? GL30.GL_DEPTH_STENCIL : GL11.GL_DEPTH_COMPONENT;
    }

    public int attachment() {
        return stencil ? GL30.GL_DEPTH_STENCIL_ATTACHMENT : GL30.GL_DEPTH_ATTACHMENT;
    }

    /** Null for a format not listed here: such a texture is left alone. */
    @Nullable
    public static DepthFormat of(int internal) {
        for (DepthFormat format : values()) {
            if (format.internal == internal) return format;
        }
        return null;
    }
}
