package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.Layer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * The numbers behind darkened drawings and the order drawings go in (0.19.0, B-219): pure, so a plain test checks them.
 * Internal.
 */
public final class Darkening {

    /** The source colour that leaves the surface as it is. */
    public static final int NEUTRAL = 0xFF7F7F7F;

    private Darkening() {
    }

    /**
     * The colour to draw with through the game's crack blend, which leaves {@code 2 * source * surface}: each channel
     * half of what the surface keeps, {@code 1 - alpha * (1 - channel)}; opaque, since the game's crack shader drops a
     * faint pixel and its blend never reads the alpha.
     */
    public static int source(final int argb) {
        final float strength = (argb >>> 24) / 255F;
        return 0xFF000000 | channel(strength, argb >> 16) << 16 | channel(strength, argb >> 8) << 8 | channel(strength, argb);
    }

    private static int channel(final float strength, final int colour) {
        final float keep = 1 - strength * (1 - (colour & 0xFF) / 255F);
        return Math.min(0x7F, Math.round(127.5F * keep));
    }

    /**
     * Drawings from the lowest layer up, in the order given within a layer. None writes depth, so the one
     * drawn later lies on top.
     */
    public static <T> List<T> byLayer(final List<T> drawings, final Function<T, Layer> layer) {
        final List<T> out = new ArrayList<>(drawings);
        out.sort(Comparator.comparingDouble(d -> layer.apply(d).lift()));
        return out;
    }
}
