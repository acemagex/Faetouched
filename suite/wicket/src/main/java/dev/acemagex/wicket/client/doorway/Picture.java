package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.Wicket;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * A world's or server's own picture. It has a name of its own among the textures: the game's lists use another for the same
 * picture and throw it away when they close.
 */
final class Picture implements AutoCloseable {

    /** What the game's lists show for a world or server without one. */
    private static final ResourceLocation NONE = ResourceLocation.withDefaultNamespace("textures/misc/unknown_server.png");
    /** The game takes no other size either. */
    private static final int SIDE = 64;
    private static int made;

    private byte[] png;
    private ResourceLocation at = NONE;

    /** Null: there is none. */
    void set(final byte[] now) {
        if (now == png || Arrays.equals(now, png)) {
            png = now;
            return;
        }
        close();
        png = now;
        if (now == null) return;
        try {
            final NativeImage i = NativeImage.read(now);
            if (i.getWidth() != SIDE || i.getHeight() != SIDE) {
                i.close();
                return;
            }
            at = ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, "doorway/" + made++);
            Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(i));
        } catch (final IOException e) {
            LogUtils.getLogger().warn("Wicket: a world's or server's picture can't be read: {}", e.toString());
        }
    }

    ResourceLocation at() {
        return at;
    }

    @Override
    public void close() {
        if (at != NONE) Minecraft.getInstance().getTextureManager().release(at);
        at = NONE;
        png = null;
    }
}
