package dev.acemagex.wicket.picture;

import dev.acemagex.wicket.picture.Brush.Sheet;

/**
 * The castle over a lake at night, put together anew for every picture out of the sheets of {@link Painting}: about 400 patches in
 * a dozen goes, and no object is made. What moves follows from the time and from how far the castle is.
 */
public final class Night {

    /** Where the water begins, as a part of the height. */
    static final double SHORE = 0.66;
    /** Where the words begin. */
    public static final double WORDS = 0.75;

    private static final int STARS = 120, GLITTER = 18;
    private static final int AMBER = 0xFFA24A, FAE = 0x9DFFD8, MOONLIGHT = 0x93A2EC, HAZE = 0x7C83C2, LOW = 0xA3A9DC;
    /** The castle's last rows stand in the water. */
    private static final int FOOT = Painting.CASTLE_HIGH - 2;
    /** The window that stands beside a row of the menu: the one over the gate, where nothing grows. It is never quite dark. */
    private static final int SIGN = Lights.ORDER.size() - 3;
    private static final double EMBER = 0.2;
    /** The place from which the real castle has the same outline, in blocks: so high over the water, so far before the gate. A block there is two pixels of the painting. */
    private static final double ABOVE = 4, AWAY = 170, BLOCK = 2;
    private static final double U = 1.0 / Painting.WIDE, V = 1.0 / Painting.HIGH;

    private final Brush brush;
    /** One pixel of the painting in pixels of the screen: always a whole number, so that none is wider than its neighbour. */
    private double dot, wide, high, shore, left, top;

    public Night(final Brush brush) {
        this.brush = brush;
    }

    private static double dot(final double wide, final double high) {
        return Math.max(1, Math.floor(Math.min(high / 300, wide / 280)));
    }

    /** How much an eye sees from top to bottom, in degrees, for which the real castle is as large as the painted one in a picture of this size. */
    public static double field(final double wide, final double high) {
        return 2 * Math.toDegrees(Math.atan(high / 2 / (dot(wide, high) * AWAY * BLOCK)));
    }

    /** How that eye looks, in the game's degrees (below 0 is up), so that the water meets the castle at the same height. */
    public static double pitch(final double wide, final double high) {
        return Math.toDegrees(Math.atan(ABOVE / AWAY) - Math.atan((SHORE - 0.5) * high / (dot(wide, high) * AWAY * BLOCK)));
    }

    /**
     * @param wide  the picture in pixels of the screen
     * @param shown how far the castle is, 0 to 1
     * @param time  seconds since the first picture
     */
    public void draw(final double wide, final double high, final double shown, final double time) {
        this.wide = wide;
        this.high = high;
        dot = dot(wide, high);
        shore = snap(high * SHORE);
        left = snap((wide - Painting.CASTLE_WIDE * dot) / 2);
        top = shore - FOOT * dot;
        sky(time);
        castle(shown, time);
        lake(shown, time);
        edges();
        // the words stand on the water, and what it mirrors may not disturb them
        brush.plain(0, high * (WORDS - 0.07), wide, high * WORDS, ink(0x060818, 0), ink(0x060818, 0.5));
        brush.plain(0, high * WORDS, wide, high, ink(0x060818, 0.5), ink(0x060818, 0.5));
    }

    /** What lies over the castle's rooms while its menu is open: the night and its mist, with the room behind them. */
    public void veil(final double wide, final double high, final double time, final double there) {
        this.wide = wide;
        this.high = high;
        dot = dot(wide, high);
        brush.take(Sheet.PLAIN);
        brush.plain(0, 0, wide, high, ink(0x070A1A, 0.74 * there), ink(0x10143A, 0.6 * there));
        brush.take(Sheet.MIST);
        mist(high * 0.52, high * 1.12, 3.2, 5, 0.0, time, HAZE, 0.5 * there);
        mist(high * 0.7, high * 1.1, 2.1, -8, 0.4, time, LOW, 0.42 * there);
        mist(-high * 0.12, high * 0.3, 3.4, -4, 0.7, time, HAZE, 0.24 * there);
        edges();
    }

    /** The picture's mist alone, over the real castle: it stays a little longer than the picture. */
    public void haze(final double wide, final double high, final double time, final double there) {
        this.wide = wide;
        this.high = high;
        dot = dot(wide, high);
        shore = snap(high * SHORE);
        brush.take(Sheet.MIST);
        mist(shore - 96 * dot, shore + 10 * dot, 2, 7, 0.8, time, HAZE, 0.42 * there);
        mist(shore - 24 * dot, shore + 26 * dot, 1.7, 9, 0.1, time, LOW, 0.8 * there);
        mist(shore - 10 * dot, high * 1.05, 3, -6, 0.6, time, HAZE, 0.34 * there);
    }

    /** A window of the castle by itself, with its light around it and to its right. The place is its middle, {@code size} a pixel of it. */
    public void window(final double x, final double y, final double size, final double lit, final double time) {
        dot = size;
        final Lights.Window w = Lights.ORDER.get(SIGN);
        final double from = Math.floor(x - (w.wide() + 2) / 2.0 * dot), down = Math.floor(y - (w.high() + 2) / 2.0 * dot);
        brush.take(Sheet.GLOW);
        final int band = ink(AMBER, 0.22 * lit);
        brush.patch(x - 34 * dot, y - 15 * dot, x + 118 * dot, y + 15 * dot, 0, 0, 1, 1, band, band);
        brush.take(Sheet.CASTLE);
        cut(from, down, w.x() - 1, w.y() - 1, w.wide() + 2, w.high() + 2, 0xFFFFFFFF);
        cut(from, down, Painting.CASTLE_WIDE + w.x() - 1, w.y() - 1, w.wide() + 2, w.high() + 2, ink(0xFFFFFF, (EMBER + (1 - EMBER) * lit) * flame(0, time)));
        brush.take(Sheet.GLOW);
        round(x, y, 13 * dot, AMBER, 0.5 * lit * flame(0, time));
    }

    private void sky(final double time) {
        brush.take(Sheet.PLAIN);
        brush.plain(0, 0, wide, shore * 0.5, 0xFF05071A, 0xFF0F1538);
        brush.plain(0, shore * 0.5, wide, shore * 0.82, 0xFF0F1538, 0xFF2A2C60);
        brush.plain(0, shore * 0.82, wide, shore, 0xFF2A2C60, 0xFF5B5290);
        for (int i = 0; i < STARS; i++) {
            final double x = snap(Painting.hash(i, 1, 7) * wide), y = snap(Math.pow(Painting.hash(i, 2, 7), 1.3) * shore * 0.72), own = Painting.hash(i, 3, 7);
            final int c = ink(own < 0.3 ? 0xBFD4FF : 0xFFF6E0, (0.4 + 0.6 * own) * (0.62 + 0.38 * Math.sin(time * (0.6 + 1.9 * own) + 40 * own)) * (1 - 0.7 * y / shore));
            brush.plain(x, y, x + dot, y + dot, c, c);
        }
        final double moonX = left + 200 * dot, moonY = top + 42 * dot;
        brush.take(Sheet.GLOW);
        round(moonX, moonY, 150 * dot, MOONLIGHT, 0.34);
        round(moonX, moonY, 52 * dot, MOONLIGHT, 0.5);
        brush.take(Sheet.CASTLE);
        cut(moonX - 24 * dot, moonY - 24 * dot, 0, Painting.MOON_Y, Painting.MOON, Painting.MOON, 0xFFFFFFFF);
        land(Painting.HILLS_Y, shore - 72 * dot, 40);
        brush.take(Sheet.MIST);
        mist(shore - 104 * dot, shore + 6 * dot, 3, 3.5, 0, time, HAZE, 0.5);
        brush.take(Sheet.CASTLE);
        land(Painting.WOOD_Y, shore - 58 * dot, 190);
        brush.take(Sheet.MIST);
        mist(shore - 74 * dot, shore + 8 * dot, 2.4, -5, 0.3, time, HAZE, 0.46);
    }

    /** Hills or wood, as often side by side as the picture is wide. */
    private void land(final int from, final double y, final int shift) {
        final double step = Painting.WIDE * dot;
        for (double x = left - shift * dot - step * Math.ceil((left - shift * dot) / step); x < wide; x += step) cut(x, y, 0, from, Painting.WIDE, Painting.LAND_HIGH, 0xFFFFFFFF);
    }

    private void castle(final double shown, final double time) {
        brush.take(Sheet.CASTLE);
        cut(left, top, 0, 0, Painting.CASTLE_WIDE, Painting.CASTLE_HIGH, 0xFFFFFFFF);
        final int n = Lights.ORDER.size();
        for (int i = 0; i < n; i++) {
            final double k = Lights.lit(i, shown);
            if (k <= 0) continue;
            final Lights.Window w = Lights.ORDER.get(i);
            cut(left + (w.x() - 1) * dot, top + (w.y() - 1) * dot, Painting.CASTLE_WIDE + w.x() - 1, w.y() - 1, w.wide() + 2, w.high() + 2, ink(0xFFFFFF, k * flame(i, time)));
        }
        brush.take(Sheet.GLOW);
        for (int i = 0; i < n; i++) {
            final double k = Lights.lit(i, shown);
            if (k <= 0) continue;
            final Lights.Window w = Lights.ORDER.get(i);
            final double x = left + w.midX() * dot, y = top + w.midY() * dot, size = 9 + 1.6 * Math.max(w.wide(), w.high());
            round(x, y, size * dot, AMBER, (0.56 * k + 0.4 * Lights.flare(i, shown)) * flame(i, time));
            if (w.kind() == Lights.Kind.GATE) round(x, y, 64 * dot, AMBER, 0.4 * k);
        }
        brush.take(Sheet.MIST);
        // in front of the walls, thin enough to see them through it
        mist(shore - 96 * dot, shore + 10 * dot, 2, 7, 0.8, time, HAZE, 0.42);
        brush.take(Sheet.GLOW);
        wisp(shown, time);
    }

    /** The small light that wakes the windows, with a short tail. It hovers while nothing new is heard. */
    private void wisp(final double shown, final double time) {
        final double there = Lights.wisp(shown);
        if (there <= 0) return;
        for (int i = 9; i >= 0; i--) {
            final double was = Math.max(0, shown - i * 0.0016), then = time - i * 0.055, k = there * (1 - i / 10.0);
            final double x = left + Lights.wispX(was, then) * dot, y = top + Lights.wispY(was, then) * dot;
            round(x, y, (i == 0 ? 5 : 3.4 - i * 0.24) * dot, i == 0 ? 0xF2FFF9 : FAE, (i == 0 ? 1 : 0.55) * k);
            if (i == 0) round(x, y, (15 + 2 * Math.sin(time * 3.1)) * dot, FAE, 0.42 * k);
        }
    }

    private void lake(final double shown, final double time) {
        brush.take(Sheet.PLAIN);
        final double deep = shore + (high - shore) * 0.45;
        brush.plain(0, shore, wide, deep, 0xFF2B2E5E, 0xFF10143A);
        brush.plain(0, deep, wide, high, 0xFF10143A, 0xFF060818);
        brush.take(Sheet.CASTLE);
        // the castle upside down in strips, each a little aside
        final int rows = (int) Math.min(FOOT / 2, Math.ceil((high - shore) / (2 * dot)));
        for (int r = 0; r < rows; r++) {
            final double y = shore + 2 * r * dot, x = left + ripple(2 * r, time);
            final int c = ink(0x7F86B4, 0.62 * fade(2 * r));
            brush.patch(x, y, x + Painting.CASTLE_WIDE * dot, y + 2 * dot, 0, (FOOT - 2 * r) * V, Painting.CASTLE_WIDE * U, (FOOT - 2 * r - 2) * V, c, c);
        }
        final int n = Lights.ORDER.size();
        for (int i = 0; i < n; i++) {
            final double k = Lights.lit(i, shown);
            if (k <= 0) continue;
            final Lights.Window w = Lights.ORDER.get(i);
            for (int r = FOOT - w.y() - w.high() & ~1; r < FOOT - w.y(); r += 2) {
                final double x = left + (w.x() - 1) * dot + ripple(r, time), y = shore + r * dot;
                final int c = ink(0xFFFFFF, 0.8 * k * fade(r) * flame(i, time));
                brush.patch(x, y, x + (w.wide() + 2) * dot, y + 2 * dot, (Painting.CASTLE_WIDE + w.x() - 1) * U, (FOOT - r) * V, (Painting.CASTLE_WIDE + w.x() + w.wide() + 1) * U, (FOOT - r - 2) * V, c, c);
            }
        }
        brush.take(Sheet.GLOW);
        for (int i = 0; i < n; i++) {
            final double k = Lights.lit(i, shown);
            if (k <= 0) continue;
            final Lights.Window w = Lights.ORDER.get(i);
            final double under = FOOT - w.midY(), x = left + w.midX() * dot + ripple((int) under, time), y = shore + under * dot, across = (2 + w.wide()) * dot, down = 16 * dot;
            final int c = ink(AMBER, 0.26 * k * fade(under) * flame(i, time));
            brush.patch(x - across, y - down, x + across, y + down, 0, 0, 1, 1, c, c);
        }
        // the moon on the water
        for (int i = 0; i < GLITTER; i++) {
            final double own = Painting.hash(i, 5, 9), down = (i + own) / GLITTER, x = left + (200 + (own - 0.5) * (10 + 46 * down) + 3 * Math.sin(time * 0.9 + 9 * own)) * dot, y = snap(shore + (high - shore) * (0.04 + 0.9 * down));
            final double half = (4 + 9 * down * own) * dot;
            final int c = ink(0xC9D2FF, 0.5 * (1 - 0.6 * down) * Math.max(0, Math.sin(time * (0.8 + own) + 30 * own)));
            brush.patch(x - half, y - dot, x + half, y + dot, 0, 0, 1, 1, c, c);
        }
        final double there = Lights.wisp(shown), under = FOOT - Lights.wispY(shown, time);
        if (there > 0 && under > 0) round(left + Lights.wispX(shown, time) * dot + ripple((int) under, time), shore + under * dot, 9 * dot, FAE, 0.4 * there * fade(under));
        brush.take(Sheet.MIST);
        mist(shore - 24 * dot, shore + 26 * dot, 1.7, 9, 0.1, time, LOW, 0.8);
        mist(shore - 10 * dot, high * 1.05, 3, -6, 0.6, time, HAZE, 0.34);
    }

    /** Two sheets of mist that drift against each other, so that it seems to well up. It is thickest in the middle of its band. */
    private void mist(final double from, final double to, final double grain, final double speed, final double shift, final double time, final int colour, final double thick) {
        final double mid = from + (to - from) * 0.6, across = wide / (Painting.MIST_WIDE * grain * dot), down = 1 / (Painting.MIST_HIGH * grain * dot * 0.7);
        for (int i = 0; i < 2; i++) {
            final double u = shift + i * 0.37 + time * speed * (i == 0 ? 1 : -0.55) / (Painting.MIST_WIDE * grain), v = shift * 1.7 + i * 0.53 + 0.02 * Math.sin(time * 0.21 + i * 2 + shift * 9);
            final int none = ink(colour, 0), full = ink(colour, thick * (i == 0 ? 0.85 : 0.6));
            brush.patch(0, from, wide, mid, u, v, u + across, v + (mid - from) * down, none, full);
            brush.patch(0, mid, wide, to, u, v + (mid - from) * down, u + across, v + (to - from) * down, full, none);
        }
    }

    private void edges() {
        brush.take(Sheet.PLAIN);
        final int none = 0x03040C, dark = ink(none, 0.62), side = ink(none, 0.5);
        brush.plain(0, 0, wide, high * 0.2, ink(none, 0.45), none);
        brush.plain(0, high * 0.74, wide, high, none, dark);
        brush.patch(0, 0, wide * 0.2, high, 0, 0, 0, 0, side, none, side, none);
        brush.patch(wide * 0.8, 0, wide, high, 0, 0, 0, 0, none, side, none, side);
    }

    // ---- small things

    private void cut(final double x, final double y, final int u, final int v, final int w, final int h, final int colour) {
        brush.patch(x, y, x + w * dot, y + h * dot, u * U, v * V, (u + w) * U, (v + h) * V, colour, colour);
    }

    private void round(final double x, final double y, final double half, final int colour, final double strong) {
        final int c = ink(colour, strong);
        brush.patch(x - half, y - half, x + half, y + half, 0, 0, 1, 1, c, c);
    }

    /** How far a row of the water lies aside, in pixels of the screen: the deeper, the farther. */
    private double ripple(final int row, final double time) {
        return dot * Math.round((0.5 + row * 0.022) * Math.sin(row * 0.33 + time * 1.7) + (0.2 + row * 0.012) * Math.sin(row * 0.12 - time * 1.1));
    }

    private static double fade(final double row) {
        return Math.max(0, 1 - row / FOOT * 1.15);
    }

    /** No flame is quite still. */
    private static double flame(final int window, final double time) {
        return 0.93 + 0.045 * Math.sin(time * (2.1 + window % 5 * 0.4) + window * 2.4) + 0.025 * Math.sin(time * (7.3 + window % 3) + window);
    }

    private double snap(final double x) {
        return Math.round(x / dot) * dot;
    }

    static int ink(final int rgb, final double alpha) {
        return (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | rgb & 0xFFFFFF;
    }
}
