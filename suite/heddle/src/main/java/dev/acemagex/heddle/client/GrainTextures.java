package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.Heddle;
import dev.acemagex.heddle.scene.Grain;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * The textures of unevenly darkened marks (0.20.0, B-223): one for a colour and a grain, made from the grey picture
 * {@link #PICTURE}, each pixel already in the colour it is drawn in ({@link Grain#pixels}), so the corners are white. A
 * texture and not a colour per corner: a shader pack may take one colour for a whole crack quad (Complementary does).
 * Client thread only. Internal.
 */
final class GrainTextures {

    private static final Logger LOG = LogUtils.getLogger();
    /** The pattern, a placeholder made by {@code tools/grain-texture.js}: a square of greys over {@link Grain#BLOCKS} blocks. */
    static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(Heddle.MOD_ID, "textures/drawing/grain.png");
    /** Textures kept; the one longest unused goes first. */
    private static final int MOST = 32;

    /** The tint of a player who has {@code drawing_darken = tint}: as {@code SceneDraw}'s, with a texture. */
    private static final Function<ResourceLocation, RenderType> TINT = texture ->
            RenderType.create("heddle_drawing_grain", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(texture, false, true))
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setCullState(RenderStateShard.NO_CULL)
                            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .createCompositeState(false));

    private record Key(int argb, float grain, boolean darken) { }

    private record Made(ResourceLocation texture, RenderType type) { }

    private final Map<Key, Made> made = new LinkedHashMap<>(16, 0.75F, true);
    private int count;
    /** The darkening type over a texture that has smaller versions of itself. */
    private final Function<ResourceLocation, RenderType> darkened;

    GrainTextures(final Function<ResourceLocation, RenderType> darkened) {
        this.darkened = darkened;
    }

    /** The type to draw a mark of this colour and grain in, its texture made when there is none yet: to darken its surface, or to be laid over it. */
    RenderType type(final int argb, final float grain, final boolean darken) {
        return made.computeIfAbsent(new Key(argb, grain, darken), k -> {
            final ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Heddle.MOD_ID, "drawing_grain/" + count++);
            Minecraft.getInstance().getTextureManager().register(id, new Texture(k));
            return new Made(id, (k.darken ? darkened : TINT).apply(id));
        }).type;
    }

    /** Before a frame is drawn, when no buffer holds a type of the last one: lets go of the textures past {@link #MOST}. */
    void trim() {
        final Iterator<Made> oldest = made.values().iterator();
        while (made.size() > MOST) {
            final Made m = oldest.next();
            oldest.remove();
            Minecraft.getInstance().getTextureManager().release(m.texture);
        }
    }

    /** One texture, read again from the picture whenever the game reloads its resources. */
    private static final class Texture extends AbstractTexture {
        private final Key key;

        Texture(final Key key) {
            this.key = key;
        }

        @Override
        public void load(final ResourceManager resources) {
            int size = 1;
            int[] greys = {0x7F};
            try (InputStream in = resources.open(PICTURE); NativeImage image = NativeImage.read(in)) {
                if (image.getWidth() != image.getHeight()) throw new IOException("it is not square");
                size = image.getWidth();
                greys = image.getPixelsRGBA();
            } catch (final IOException e) {
                LOG.warn("Heddle: {} cannot be used, so darkened marks are even: {}", PICTURE, e.toString());
            }
            final List<int[]> levels = new ArrayList<>(List.of(Grain.pixels(greys, key.argb, key.grain, key.darken)));
            for (int s = size; s > 1 && s % 2 == 0; s /= 2) levels.add(Grain.half(levels.get(levels.size() - 1), s));
            TextureUtil.prepareImage(getId(), levels.size() - 1, size, size);
            for (int level = 0; level < levels.size(); level++) {
                final int side = size >> level;
                final int[] px = levels.get(level);
                final NativeImage image = new NativeImage(side, side, false);
                // the game's pixels are 0xAABBGGRR
                for (int i = 0; i < px.length; i++) image.setPixelRGBA(i % side, i / side, px[i] & 0xFF00FF00 | (px[i] >> 16) & 0xFF | (px[i] & 0xFF) << 16);
                image.upload(level, 0, 0, 0, 0, side, side, levels.size() > 1, true);
            }
        }
    }
}
