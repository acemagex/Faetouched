package dev.acemagex.heddle.client;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which place each tint has in the picture of {@link TintDraw} (0.33.0): 16 by 16 places, a colour each. A colour keeps its
 * place while it is asked for; a new one takes a free place, or that of the colour not asked for the longest. So a tint may
 * change from frame to frame, and only a frame with more than {@link #PLACES} different ones would mix them up. Plain,
 * tested without a game. Internal.
 */
final class TintBook {

    static final int SIDE = 16;
    static final int PLACES = SIDE * SIDE;

    /** Paints one place. */
    @FunctionalInterface
    interface Painter {
        void paint(int place, int argb);
    }

    private final Painter painter;
    private final Map<Integer, Integer> places = new LinkedHashMap<>(16, 0.75F, true);   // by when last asked for

    TintBook(final Painter painter) {
        this.painter = painter;
    }

    /** The place of a colour (argb, its alpha the strength), painted if it wasn't there. */
    int place(final int argb) {
        final Integer known = places.get(argb);
        if (known != null) return known;
        final int place;
        if (places.size() < PLACES) {
            place = places.size();
        } else {
            final var oldest = places.entrySet().iterator();
            place = oldest.next().getValue();
            oldest.remove();
        }
        painter.paint(place, argb);
        places.put(argb, place);
        return place;
    }

    static int u(final int place) {
        return place % SIDE;
    }

    static int v(final int place) {
        return place / SIDE;
    }

    /**
     * The picture's pixel for a tint, as the game's entity shaders read one: its alpha is how much of the texture stays, so
     * the tint's strength turned round. In the order a {@code NativeImage} takes: alpha, blue, green, red.
     */
    static int pixel(final int argb) {
        return 255 - (argb >>> 24) << 24 | (argb & 0xFF) << 16 | argb & 0xFF00 | argb >> 16 & 0xFF;
    }
}
