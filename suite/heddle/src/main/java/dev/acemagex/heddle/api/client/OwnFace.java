package dev.acemagex.heddle.api.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.jetbrains.annotations.Nullable;

/**
 * A face of a block in the world that has a light of its own and shows another block than the one that stands there
 * (suite/heddle/docs/own-faces.md): a wall of a tiny house, say. A model that gives such faces is handed to
 * {@link HeddleClientApi#withOwnFaces}.
 *
 * <p>Its vertices hold the plain colour of what it shows, and no light but that of a face that shines by itself: it never gets less.
 *
 * <p>Since 0.39.0.
 */
public final class OwnFace extends BakedQuad {

    /** The corners of a face. */
    public static final int CORNERS = 4;
    private static final int LEVELS = 15;
    /** Light is kept in sixteenths of a level, as the game's own smooth light is. */
    private static final int PARTS = 16;
    /** A room without any light isn't pitch dark by day: one sees one's hand. */
    private static final float DARKEST = 0.07f;
    private static final float[] SEEN = new float[LEVELS + 1];

    static {
        // the game's own curve from a light level to what is seen, at the middle setting of brightness
        for (int l = 0; l <= LEVELS; l++) {
            final float f = (float) l / LEVELS;
            final float g = f / (4 - 3 * f);
            SEEN[l] = Math.max(DARKEST, Mth.lerp(0.5f, g, 1 - (1 - g) * (1 - g) * (1 - g) * (1 - g)));
        }
    }

    @Nullable
    private final BlockState shows;
    private final int @Nullable [] light;
    private final float @Nullable [] open;
    private final int around;
    private final boolean still;

    private OwnFace(final int[] vertices, final Direction direction, final TextureAtlasSprite sprite, final boolean shade, final boolean corners, @Nullable final BlockState shows, final int @Nullable [] light, final float @Nullable [] open, final int around, final boolean still) {
        super(vertices, -1, direction, sprite, shade, corners);
        this.shows = shows;
        this.light = light;
        this.open = open;
        this.around = around;
        this.still = still;
    }

    /**
     * A face with a light of its own.
     *
     * @param shows  the block whose material it has under a shader pack; null for the one that stands there
     * @param light  at each corner, lamps and sky as the game packs them for drawing ({@code LightTexture}), in sixteenths of a level
     * @param open   at each corner, what the solid blocks beside it leave of the light, 0 to 1
     * @param around the light that the game would give to the face, packed the same way
     */
    public static OwnFace lit(final int[] vertices, final Direction direction, final TextureAtlasSprite sprite, final boolean shade, @Nullable final BlockState shows, final int[] light, final float[] open, final int around) {
        if (light.length != CORNERS || open.length != CORNERS) throw new IllegalArgumentException("a face has four corners");
        return new OwnFace(vertices, direction, sprite, shade, false, shows, light, open, around, false);
    }

    /** A face that only shows another block, and is lit as the game lights it. */
    public static OwnFace showing(final BakedQuad face, final BlockState shows) {
        return new OwnFace(face.getVertices(), face.getDirection(), face.getSprite(), face.isShade(), face.hasAmbientOcclusion(), shows, null, null, 0, false);
    }

    /**
     * The same face, which stands still: shader packs let leaves and plants sway under the open sky, by lengths of the large world. It keeps
     * its material and is told a little less of the sky.
     */
    public OwnFace still() {
        return new OwnFace(getVertices(), getDirection(), getSprite(), isShade(), hasAmbientOcclusion(), shows, light, open, around, true);
    }

    /** Whether it stands still where a shader pack would let it sway. */
    public boolean isStill() {
        return still;
    }

    /** The block whose material it has; null for the one that stands there. */
    @Nullable
    public BlockState shows() {
        return shows;
    }

    /** Whether its light is its own, and not the game's. */
    public boolean isLit() {
        return light != null;
    }

    /** The light at a corner, packed; only of one that {@link #isLit}. */
    public int light(final int corner) {
        return light[corner];
    }

    /** What is left of the light at a corner, 0 to 1; only of one that {@link #isLit}. */
    public float open(final int corner) {
        return open[corner];
    }

    /**
     * The same face for whoever draws it knowing nothing of this: with the darkness in its colour. The game then gives it the light
     * around it, of lamps or of the sky, whichever is stronger.
     */
    public BakedQuad plain() {
        if (light == null) return new BakedQuad(getVertices(), -1, getDirection(), getSprite(), isShade(), hasAmbientOcclusion());
        final int[] v = getVertices().clone();
        final float outside = seen(Math.max(LightTexture.block(around), LightTexture.sky(around)) * PARTS);
        for (int c = 0; c < CORNERS; c++) {
            final int byItself = v[c * IQuadTransformer.STRIDE + IQuadTransformer.UV2];
            final int lamp = Math.max(light[c] & 0xFFFF, byItself & 0xFFFF);
            final int sky = Math.max(light[c] >>> 16, byItself >>> 16);
            final float most = Math.min(1, seen(Math.max(lamp, sky)) / outside);
            final int at = c * IQuadTransformer.STRIDE + IQuadTransformer.COLOR;
            int out = v[at] & 0xFF000000;
            for (int k = 0; k < 24; k += 8) out |= Math.round((v[at] >> k & 0xFF) * most * open[c]) << k;
            v[at] = out;
            // the colour is darkened by the stronger of the two; what the lamps lose by that is put back
            if (lamp > 0) v[c * IQuadTransformer.STRIDE + IQuadTransformer.UV2] = level(Math.min(1, seen(lamp) / most));
        }
        return new BakedQuad(v, -1, getDirection(), getSprite(), isShade(), false);
    }

    /** All of a list as {@link #plain} ones; those that are none of ours stay. */
    public static List<BakedQuad> plain(final List<BakedQuad> faces) {
        if (faces.isEmpty()) return faces;
        final List<BakedQuad> out = new ArrayList<>(faces.size());
        for (final BakedQuad q : faces) out.add(q instanceof OwnFace f ? f.plain() : q);
        return out;
    }

    /** How bright a light is seen, 0 to 1, by the game's own curve; it never falls to nothing. */
    private static float seen(final int sixteenths) {
        final int whole = Math.min(LEVELS, sixteenths / PARTS);
        return whole == LEVELS ? SEEN[LEVELS] : Mth.lerp((float) (sixteenths % PARTS) / PARTS, SEEN[whole], SEEN[whole + 1]);
    }

    /** The light, in sixteenths, that is seen as this bright. */
    private static int level(final float seen) {
        for (int l = 1; l <= LEVELS; l++) {
            if (SEEN[l] < seen) continue;
            return Math.round(PARTS * (SEEN[l] > SEEN[l - 1] ? l - (SEEN[l] - seen) / (SEEN[l] - SEEN[l - 1]) : l));
        }
        return LEVELS * PARTS;
    }
}
