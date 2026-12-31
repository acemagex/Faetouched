package dev.acemagex.heddle.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * How a scene's props are tinted (0.33.0, {@link dev.acemagex.heddle.api.client.SceneLook#tint}, suite/heddle/docs/scenes-in-front.md):
 * the way the game reddens a hurt creature. Its entity shader lays a pixel of a small picture over the texture, and each
 * corner names the pixel. Here is such a picture of our own, with a tint in each pixel. A shader pack knows this way from the
 * game's own creatures. All tints share one type for each texture, so the faces of all tinted props are sorted together.
 * Client thread only. Internal.
 */
final class TintDraw {

    private static DynamicTexture picture;
    private static final TintBook BOOK = new TintBook((place, argb) -> {
        if (picture == null) picture = new DynamicTexture(TintBook.SIDE, TintBook.SIDE, true);
        picture.getPixels().setPixelRGBA(TintBook.u(place), TintBook.v(place), TintBook.pixel(argb));
        picture.upload();
    });

    /** Each of our types, and what it is drawn in once Heddle has sorted its faces: the same without the game's sorting. */
    private static final Map<RenderType, RenderType> IN_ORDER = new LinkedHashMap<>();
    private static final Function<ResourceLocation, RenderType> TYPE = Util.memoize(texture -> {
        final RenderType sorted = create(texture, true);
        IN_ORDER.put(sorted, create(texture, false));
        return sorted;
    });

    /** The game's see-through type for creatures, with our picture for its overlay, and its back faces left out. */
    private static RenderType create(final ResourceLocation texture, final boolean sorted) {
        return RenderType.create(sorted ? "heddle_tinted" : "heddle_tinted_in_order", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, sorted,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setLightmapState(RenderStateShard.LIGHTMAP)
                        .setOverlayState(new Overlay())
                        .createCompositeState(true));
    }

    private TintDraw() {
    }

    /** The type a tinted thing with this texture is drawn in, whether it is see-through or not. */
    static RenderType type(final ResourceLocation texture) {
        return TYPE.apply(texture);
    }

    /** The place of a tint in the picture. */
    static int place(final int argb) {
        return BOOK.place(argb);
    }

    /** The tinted faces of a frame's props among the blocks, kept back until all are written, then drawn in order. */
    static final class Faces {
        private final Map<RenderType, FaceSort> kept = new LinkedHashMap<>();

        /** {@code to}, but for what is written in one of our types. */
        MultiBufferSource around(final MultiBufferSource to) {
            return type -> IN_ORDER.containsKey(type) ? kept.computeIfAbsent(type, t -> new FaceSort()).begin() : to.getBuffer(type);
        }

        void drawTo(final MultiBufferSource to) {
            kept.forEach((type, faces) -> {
                if (!faces.isEmpty()) faces.drawTo(to.getBuffer(IN_ORDER.get(type)));
            });
        }
    }

    /** Hands the shader our picture instead of the game's. */
    private static final class Overlay extends RenderStateShard.OverlayStateShard {
        Overlay() {
            super(true);
        }

        @Override
        public void setupRenderState() {
            if (picture != null) RenderSystem.setupOverlayColor(picture.getId(), TintBook.SIDE);
        }

        @Override
        public void clearRenderState() {
            RenderSystem.teardownOverlayColor();
        }
    }
}
