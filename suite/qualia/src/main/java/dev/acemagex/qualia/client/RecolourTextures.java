package dev.acemagex.qualia.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.acemagex.qualia.look.Recolour;
import dev.acemagex.qualia.look.RecolourCache;
import dev.acemagex.qualia.look.RecolourKey;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * The recolour cache on a client (api-sketch-0.6.md section 18 c and e): a texture is readable when a resource stands
 * behind its location; it is read again from the resource manager (the game frees a texture's pixels once uploaded),
 * recoloured by {@link Recolour}, and registered with the texture manager as a {@link DynamicTexture} under its key's
 * location. The bookkeeping (caps, budget, drops, failures, script keys) is {@link RecolourCache}'s. Render thread only:
 * the texture manager keeps a plain map. Internal.
 */
final class RecolourTextures {

    private static final RecolourCache<RecolourKey, ResourceLocation> CACHE = new RecolourCache<>(RecolourTextures::release);
    /** The slowest recolour this run, read to registered, for {@code /qualia look status} (render thread only). */
    private static long slowestNanos;
    private static String slowest = "";

    private RecolourTextures() {
    }

    /** The recoloured texture for a key, or why there is none. Render thread. */
    static RecolourCache.Answer<ResourceLocation> get(final RecolourKey key, final boolean script) {
        return CACHE.get(key, MAKER, script);
    }

    private static final RecolourCache.Maker<RecolourKey, ResourceLocation> MAKER = new RecolourCache.Maker<>() {
        @Override
        public int pixels(final RecolourKey key) throws IOException {
            return size(key);
        }

        @Override
        public RecolourCache.Made<ResourceLocation> make(final RecolourKey key) throws IOException {
            return RecolourTextures.make(key);
        }
    };

    /** The start of a frame: drops that waited are released, the budget starts again. Render thread. */
    static void frame(final long frame) {
        CACHE.frame(frame);
    }

    /** A resource reload, or leaving a world: every recoloured texture released. Render thread. */
    static void releaseAll() {
        CACHE.releaseAll();
    }

    static RecolourCache<RecolourKey, ResourceLocation> cache() {
        return CACHE;
    }

    private static void release(final ResourceLocation location) {
        Minecraft.getInstance().getTextureManager().release(location);
    }

    /** The slowest recolour this run, as {@code /qualia look status} says it, or empty before the first. */
    static String slowest() {
        return slowestNanos == 0 ? "" : String.format(java.util.Locale.ROOT, "%.2f ms (%s)", slowestNanos / 1e6, slowest);
    }

    private static RecolourCache.Made<ResourceLocation> make(final RecolourKey key) throws IOException {
        final long start = System.nanoTime();
        final RecolourCache.Made<ResourceLocation> made = read(key);
        final long took = System.nanoTime() - start;
        if (took > slowestNanos) {
            slowestNanos = took;
            slowest = key.source() + ", " + made.pixels() + " pixels, " + key.describe();
        }
        return made;
    }

    /** The resource behind a key's source texture, refused when there is none or its .mcmeta asks for blur or clamp. */
    private static Resource resource(final RecolourKey key) throws IOException {
        final ResourceLocation source = key.source();
        final Optional<Resource> found = Minecraft.getInstance().getResourceManager().getResource(source);
        if (found.isEmpty()) {
            throw new IOException("no resource behind " + source + (source.getPath().startsWith("skins/") ? " (a downloaded skin)" : ""));
        }
        final Resource resource = found.get();
        final Optional<TextureMetadataSection> meta = resource.metadata().getSection(TextureMetadataSection.SERIALIZER);
        if (meta.isPresent() && (meta.get().isBlur() || meta.get().isClamp())) throw new IOException("its .mcmeta asks for blur or clamp");
        return resource;
    }

    /** A texture's size in pixels from its PNG header (its first 24 bytes), before anything is decoded. */
    private static int size(final RecolourKey key) throws IOException {
        final byte[] head;
        try (InputStream in = resource(key).open()) {
            head = in.readNBytes(24);
        }
        if (head.length < 24 || head[12] != 'I' || head[13] != 'H' || head[14] != 'D' || head[15] != 'R') throw new IOException("not a PNG");
        final long w = (head[16] & 0xFFL) << 24 | (head[17] & 0xFF) << 16 | (head[18] & 0xFF) << 8 | head[19] & 0xFF;
        final long h = (head[20] & 0xFFL) << 24 | (head[21] & 0xFF) << 16 | (head[22] & 0xFF) << 8 | head[23] & 0xFF;
        if (w <= 0 || h <= 0 || w * h > RecolourCache.MAX_PIXELS) throw new IOException("its size, " + w + " x " + h + ", is past the cache's " + RecolourCache.MAX_PIXELS + " pixels");
        return (int) (w * h);
    }

    private static RecolourCache.Made<ResourceLocation> read(final RecolourKey key) throws IOException {
        final Minecraft mc = Minecraft.getInstance();
        final Resource resource = resource(key);
        final NativeImage image;
        try (InputStream in = resource.open()) {
            image = NativeImage.read(in);
        }
        final int w = image.getWidth();
        final int h = image.getHeight();
        boolean registered = false;
        try {
            final int[] px = new int[w * h];
            // NativeImage packs a pixel as 0xAABBGGRR; Recolour works on 0xAARRGGBB
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = swapRedBlue(image.getPixelRGBA(x, y));
            final int[] out = Recolour.apply(px, key.mode(), key.arg(), key.multiply());
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, swapRedBlue(out[y * w + x]));
            final ResourceLocation location = key.location();
            mc.getTextureManager().register(location, new DynamicTexture(image));
            registered = true;
            return new RecolourCache.Made<>(location, w * h);
        } finally {
            // on any throw, errors included, the image's native memory is freed; once registered, the texture owns it
            if (!registered) image.close();
        }
    }

    /** 0xAABBGGRR to 0xAARRGGBB, and back. */
    static int swapRedBlue(final int c) {
        return c & 0xFF00FF00 | (c >> 16) & 0xFF | (c & 0xFF) << 16;
    }

    /**
     * {@code Qualia.recoloured} through the holder (section 18 d): the recoloured texture's location as text, or
     * {@code texture} unchanged when it cannot (off the render thread, a look switch off, a failure); never throws.
     */
    static String forScript(final String texture, final Recolour.Mode mode, final int arg) {
        try {
            if (!RenderSystem.isOnRenderThread()) {
                ClientLook.warnOnce("recoloured-thread", "Qualia: Qualia.recoloured was called off the render thread, so it answers the texture unchanged");
                return texture;
            }
            if (!ClientLook.recolourAllowed()) return texture;
            final ResourceLocation source = ResourceLocation.tryParse(texture);
            if (source == null) return texture;
            // multiply (0.7.0) takes the colour as its argument; colourise and hue_shift as before
            final RecolourKey key = mode.texture() ? new RecolourKey(source, mode, arg) : RecolourKey.multiply(source, arg);
            final RecolourCache.Answer<ResourceLocation> a = get(key, true);
            if (a.handle().isPresent()) {
                ClientLook.drewRecolour = true;
                return a.handle().get().toString();
            }
            ClientLook.missed(key, a);
            return texture;
        } catch (final RuntimeException | LinkageError e) {
            ClientLook.recolourFailed(texture, e);
            return texture;
        }
    }
}
