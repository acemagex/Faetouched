package dev.acemagex.wicket.picture;


/**
 * Paints the castle by night once, pixel by pixel, so that no picture file is needed. A placeholder: the final picture is the
 * author's, and one of the same size in place of {@link #castle()} would do. The moon stands to the right, behind the castle.
 */
public final class Painting {

    /** The sheet: the dark castle and beside it the lit one, below them the far hills, the near wood, and the moon. */
    public static final int WIDE = 512, HIGH = 400;
    static final int CASTLE_WIDE = 256, CASTLE_HIGH = 200;
    static final int HILLS_Y = 200, WOOD_Y = 264, LAND_HIGH = 64, MOON_Y = 336, MOON = 48;
    public static final int MIST_WIDE = 256, MIST_HIGH = 128, GLOW = 64;

    private static final int[] STONE = {0xFF0B0E1D, 0xFF141830, 0xFF1F2543, 0xFF2D3558, 0xFF424C76, 0xFF7280AE};
    private static final int[] ROOF = {0xFF0E0B1E, 0xFF191433, 0xFF271F4B, 0xFF3A2F67, 0xFF54488A, 0xFF9284C6};
    private static final int[] LEAF = {0xFF081114, 0xFF0D1D20, 0xFF142D2D, 0xFF1E4540, 0xFF32685A, 0xFF62A58A};
    private static final int[] CLOTH = {0xFF1C0F26, 0xFF33183F, 0xFF4F2558, 0xFF713674, 0xFF9A5396, 0xFFD08CC6};
    private static final int[] FAR = {0xFF141735, 0xFF191D40, 0xFF1F244B, 0xFF262C57, 0xFF2F3664, 0xFF3D4577};
    private static final int[] PALE = {0xFF8D93B8, 0xFFA9AECB, 0xFFC3C7DC, 0xFFDADDEA, 0xFFECEEF5, 0xFFFFFFFF};
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private static final int DARK_GLASS = 0xFF070915;

    private final int[] sheet = new int[WIDE * HIGH];

    private Painting() {
    }

    public static int[] castle() {
        final Painting p = new Painting();
        p.hills();
        p.wood();
        p.moon();
        p.build();
        return p.sheet;
    }

    // ---- the castle, from the back to the front

    private void build() {
        // what stands far off is paler: the last number
        tower(163, 8, 66, 190, 44, 0.42, 11);
        tower(83, 9, 86, 190, 34, 0.34, 12);
        bridge(171, 196, 99, 0.3);
        keep();
        tower(124, 4, 50, 62, 21, 0.1, 13);
        wall(56, 100, 150, 0.1, 21);
        wall(148, 206, 150, 0.1, 22);
        tower(180, 6, 131, 190, 17, 0.06, 14);
        tower(206, 11, 106, 192, 32, 0, 15);
        tower(47, 12, 118, 192, 34, 0, 16);
        gatehouse();
        tower(105, 6, 130, 190, 20, 0, 17);
        tower(143, 6, 130, 190, 20, 0, 18);
        hut(20, 38, 172);
        hut(220, 238, 171);
        cloth(110, 141, 5, 24);
        cloth(134, 141, 5, 24);
        ivy();
        for (final Lights.Window w : Lights.ORDER) frame(w);
        rock();
        steps();
        trees();
        // a second castle with every window lit: each is cut out of it alone
        for (int y = 0; y < CASTLE_HIGH; y++) System.arraycopy(sheet, y * WIDE, sheet, y * WIDE + CASTLE_WIDE, CASTLE_WIDE);
        for (final Lights.Window w : Lights.ORDER) glass(w);
    }

    /** A round tower with a hat. {@code top} is where the hat begins. */
    private void tower(final int mid, final int half, final int top, final int foot, final int roof, final double far, final int seed) {
        for (int y = top; y < foot; y++) {
            for (int x = mid - half; x <= mid + half; x++) stone(x, y, round((x - mid) / (double) half), far, seed);
        }
        // a wider crown on small brackets, in the shadow of the hat
        for (int y = top; y < top + 6; y++) {
            final int out = y < top + 4 ? 2 : y == top + 4 ? 1 : 0;
            for (int x = mid - half - out; x <= mid + half + out; x++) stone(x, y, round((x - mid) / (double) (half + out)) - (y < top + 2 ? 0.34 : 0) + (y == top + 3 ? 0.12 : 0), far, seed + 1);
        }
        for (int x = mid - half; x <= mid + half; x += 3) dot(x, top + 5, STONE, 0.12, far);
        final int brim = half + 5;
        for (int i = 0; i <= roof; i++) {
            final double up = i / (double) roof, wide = brim * Math.pow(1 - up, 1.45) + 0.4;
            final int y = top - i;
            for (int x = (int) Math.ceil(mid - wide); x <= mid + wide; x++) {
                final double across = wide < 1 ? 0.6 : (x - mid) / wide;
                double v = round(across) - (i % 4 == 0 ? 0.13 : 0) + (hash(x / 2, y / 4, seed) - 0.5) * 0.12;
                if (i == 0) v -= 0.2;
                dot(x, y, ROOF, v, far);
            }
        }
        final int tip = top - roof;
        for (int y = tip - 5; y < tip; y++) dot(mid, y, PALE, y % 2 == 0 ? 0.1 : 0.3, far);
        // a small crescent on top
        dot(mid - 1, tip - 7, PALE, 0.5, far);
        dot(mid, tip - 6, PALE, 0.8, far);
        dot(mid + 1, tip - 7, PALE, 0.9, far);
        dot(mid + 1, tip - 8, PALE, 0.9, far);
    }

    private void keep() {
        final int left = 99, right = 149, top = 90;
        for (int y = top; y < 190; y++) {
            for (int x = left; x <= right; x++) {
                final double across = (x - left) / (double) (right - left);
                stone(x, y, 0.2 + 0.34 * across + (x == right ? 0.4 : 0) + (x == left + 16 || x == left + 34 ? 0.12 : 0), 0.14, 31);
            }
        }
        for (int i = 0; i <= 34; i++) {
            final double wide = 29 - i * 0.62 - 3.2 * Math.sin(Math.PI * i / 34.0);
            final int y = top - i;
            for (int x = (int) (124 - wide); x <= 124 + wide; x++) {
                final double across = (x - 124 + wide) / (2 * wide);
                dot(x, y, ROOF, 0.16 + 0.42 * across + (x > 124 + wide - 1.5 ? 0.36 : 0) - (i % 4 == 0 ? 0.12 : 0) - (i < 2 ? 0.14 : 0) + (hash(x / 3, y / 4, 32) - 0.5) * 0.14, 0.14);
            }
        }
        for (int x = left - 2; x <= right + 2; x++) {
            for (int y = top; y < top + 3; y++) dot(x, y, STONE, 0.1 + 0.3 * (x - left) / 50.0 + (y == top + 2 ? 0.16 : 0), 0.14);
        }
        // the two small roofs over the round windows
        for (final int mid : new int[] {114, 135}) {
            for (int i = 0; i < 6; i++) for (int x = mid - 5 + i; x <= mid + 4 - i; x++) dot(x, 75 - i, ROOF, 0.3 + (x - mid) * 0.08 + (x == mid + 4 - i ? 0.3 : 0), 0.05);
            for (int y = 76; y < 83; y++) for (int x = mid - 4; x <= mid + 3; x++) stone(x, y, 0.3 + (x - mid) * 0.05, 0.1, 33);
        }
    }

    private void wall(final int left, final int right, final int top, final double far, final int seed) {
        for (int x = left; x <= right; x++) {
            final double v = 0.24 + 0.2 * (x - left) / (right - left);
            for (int y = top - (x % 6 < 3 ? 5 : 0); y < 192; y++) stone(x, y, v + (y < top + 2 && y >= top ? 0.14 : 0) - (y >= top + 2 && y < top + 5 ? 0.12 : 0) + (y < top && (x + 1) % 6 == 3 ? 0.2 : 0), far, seed);
        }
    }

    private void bridge(final int left, final int right, final int top, final double far) {
        for (int x = left; x <= right; x++) {
            final double k = (x - left) / (double) (right - left);
            final int arch = (int) (top + 21 - 9 * Math.sin(Math.PI * k));
            for (int y = top - (x % 4 < 2 ? 2 : 0); y < Math.min(arch, top + 21); y++) stone(x, y, 0.3 + (y == top ? 0.2 : 0) - (y > arch - 3 ? 0.14 : 0), far, 41);
        }
        // the small roof over it
        for (int i = 0; i < 5; i++) for (int x = left - 1; x <= right + 1; x++) if (i < 4 || x % 3 != 0) dot(x, top - 3 - i, ROOF, 0.34 + (i == 4 ? 0.2 : 0), far);
    }

    private void gatehouse() {
        for (int x = 103; x <= 146; x++) {
            for (int y = 138 - (x % 6 < 3 ? 4 : 0); y < 192; y++) stone(x, y, 0.3 + 0.16 * (x - 103) / 43.0 + (y == 138 ? 0.18 : 0) - (y > 138 && y < 142 ? 0.12 : 0), 0, 51);
        }
        // the great arch round the gate
        for (int y = 154; y < 188; y++) {
            for (int x = 110; x <= 139; x++) {
                final double d = arch(x + 0.5 - 124.5, y, 164, 8.5), e = arch(x + 0.5 - 124.5, y, 164, 12.5);
                if (e <= 0 && d > 0) dot(x, y, STONE, 0.5 + (x - 124) * 0.018 + ((x + y) % 4 == 0 ? -0.14 : 0), 0);
            }
        }
    }

    /** Below 0 inside an arch of that half width whose round part ends at {@code spring}. */
    private static double arch(final double x, final double y, final double spring, final double half) {
        return y >= spring ? Math.abs(x) - half : Math.hypot(x, (y - spring) * 0.92) - half;
    }

    private void hut(final int left, final int right, final int top) {
        final int mid = (left + right) / 2;
        for (int y = top; y < 192; y++) for (int x = left + 2; x <= right - 2; x++) stone(x, y, 0.22 + 0.24 * (x - left) / 18.0, 0, 61);
        for (int i = 0; i < 14; i++) {
            final double wide = (right - left) / 2.0 + 1 - i * 0.78;
            for (int x = (int) Math.ceil(mid - wide); x <= mid + wide; x++) dot(x, top - i, ROOF, 0.24 + 0.36 * (x - mid + wide) / (2 * wide) + (x > mid + wide - 1.3 ? 0.3 : 0) - (i % 3 == 0 ? 0.12 : 0), 0);
        }
    }

    private void cloth(final int left, final int top, final int wide, final int high) {
        for (int y = 0; y < high; y++) {
            for (int x = 0; x < wide; x++) {
                // it ends in two points
                if (y > high - 4 && Math.abs(x - wide / 2) < y - high + 4) continue;
                dot(left + x, top + y, CLOTH, 0.42 + 0.1 * x - 0.012 * y + (y == 0 ? 0.3 : 0), 0);
            }
        }
        dot(left + 2, top + 6, PALE, 0.4, 0);
        dot(left + 1, top + 7, PALE, 0.4, 0);
        dot(left + 1, top + 8, PALE, 0.3, 0);
        dot(left + 2, top + 9, PALE, 0.4, 0);
    }

    private void ivy() {
        final int[][] places = {{37, 140, 13, 48}, {58, 151, 22, 26}, {100, 92, 7, 32}, {197, 128, 9, 58}, {150, 151, 14, 24}, {216, 120, 5, 60}};
        for (int i = 0; i < places.length; i++) {
            final int[] p = places[i];
            for (int x = 0; x < p[2]; x++) {
                final int long_ = (int) (p[3] * (0.25 + 0.75 * hash(x / 2, i, 71)) * (1 - 0.6 * x / p[2]));
                for (int y = 0; y < long_; y++) {
                    if (hash(p[0] + x, p[1] + y, 72) < 0.62 && opaque(p[0] + x, p[1] + y)) dot(p[0] + x, p[1] + y, LEAF, 0.2 + 0.5 * hash(x, y, 73) * (0.5 + x / (2.0 * p[2])), 0);
                }
            }
        }
    }

    // ---- windows

    private boolean inside(final Lights.Window w, final double x, final double y) {
        final double dx = x + 0.5 - w.midX(), dy = y + 0.5 - w.midY();
        return switch (w.kind()) {
            case ROUND, ROSE -> Math.hypot(dx, dy) <= w.wide() / 2.0 + 0.05;
            default -> x >= w.x() && x < w.x() + w.wide() && y < w.y() + w.high() && arch(dx, y + 0.5, w.y() + w.wide() / 2.0, w.wide() / 2.0 + 0.1) <= 0;
        };
    }

    /** Whether a point outside touches the glass. */
    private boolean framed(final Lights.Window w, final int x, final int y) {
        return inside(w, x - 1, y) || inside(w, x + 1, y) || inside(w, x, y - 1) || inside(w, x, y + 1);
    }

    private void frame(final Lights.Window w) {
        for (int y = w.y() - 1; y <= w.y() + w.high(); y++) {
            for (int x = w.x() - 1; x <= w.x() + w.wide(); x++) {
                if (inside(w, x, y)) {
                    set(x, y, DARK_GLASS);
                    if (w.kind() == Lights.Kind.GATE && ((x - w.x()) % 4 == 2 || (y - w.y()) % 5 == 4)) set(x, y, 0xFF1A1E36);
                    // the moon in the glass
                    else if (w.wide() > 3 && w.kind() != Lights.Kind.GATE && x - w.x() == w.wide() - 2 && y - w.y() < w.high() / 2) set(x, y, 0xFF1D2342);
                } else if (framed(w, x, y)) {
                    dot(x, y, STONE, y == w.y() + w.high() ? 0.72 : x > w.midX() ? 0.5 : 0.38, 0);
                }
            }
        }
    }

    /** The same window with a light behind it, on the lit castle. */
    private void glass(final Lights.Window w) {
        for (int y = w.y() - 1; y <= w.y() + w.high(); y++) {
            for (int x = w.x() - 1; x <= w.x() + w.wide(); x++) {
                final int at = x + CASTLE_WIDE;
                if (!inside(w, x, y)) {
                    // the frame takes some of the light
                    final int c = sheet[y * WIDE + at];
                    if (c >>> 24 != 0 && framed(w, x, y)) sheet[y * WIDE + at] = mix(c, 0xFFE0924A, 0.42);
                    continue;
                }
                final double dx = x + 0.5 - w.midX(), dy = y + 0.5 - w.midY();
                final double hot = 1 - Math.min(1, Math.hypot(dx / w.wide(), (dy - w.high() * 0.12) / w.high()) * 1.55);
                int c = hot < 0.35 ? mix(0xFFD9722E, 0xFFF7AC4E, hot / 0.35) : mix(0xFFF7AC4E, 0xFFFFF2C4, (hot - 0.35) / 0.65);
                final boolean bar = switch (w.kind()) {
                    case ARCH, BIG -> x - w.x() == w.wide() / 2 && y - w.y() > 1 || y - w.y() == w.high() / 2;
                    case ROSE -> Math.abs(Math.hypot(dx, dy) - 4.2) < 0.5 || Math.hypot(dx, dy) > 1.6 && (Math.abs(dx) < 0.6 || Math.abs(dy) < 0.6 || Math.abs(Math.abs(dx) - Math.abs(dy)) < 0.6);
                    case GATE -> (x - w.x()) % 4 == 2 && y < w.y() + 14 || (y - w.y()) % 5 == 4 && y < w.y() + 14;
                    default -> false;
                };
                if (w.kind() == Lights.Kind.ROSE && !bar) {
                    // coloured glass, by the part of the ring
                    final int part = (int) Math.floor((Math.atan2(dy, dx) + Math.PI) / (Math.PI / 4));
                    c = mix(c, part % 2 == 0 ? 0xFFE86FB4 : 0xFF7FE0C2, Math.hypot(dx, dy) > 4.2 ? 0.62 : 0.2);
                }
                if (bar) c = mix(c, 0xFF3A2436, w.kind() == Lights.Kind.GATE ? 0.72 : 0.6);
                sheet[y * WIDE + at] = c;
            }
        }
    }

    // ---- the ground

    private static double ground(final int x) {
        final double k = (x - 128) / 128.0;
        return 200 - 14 * Math.pow(Math.max(0, 1 - Math.pow(Math.abs(k), 5)), 0.6) + 1.6 * Math.sin(x * 0.21) + 1.1 * Math.sin(x * 0.53 + 2);
    }

    private void rock() {
        for (int x = 0; x < CASTLE_WIDE; x++) {
            final int top = (int) Math.round(ground(x));
            for (int y = Math.max(0, top); y < CASTLE_HIGH; y++) {
                final int deep = y - top;
                if (deep < 3) dot(x, y, LEAF, 0.36 + 0.3 * hash(x, y, 81) + 0.12 * (x / 256.0) - deep * 0.12, 0);
                else dot(x, y, STONE, 0.24 + 0.3 * (hash(x / 3, y / 2, 82) - 0.4) - 0.02 * deep, 0);
            }
        }
    }

    private void steps() {
        for (int y = 186; y < CASTLE_HIGH; y++) {
            final double half = 8.5 + (y - 186) * 0.75;
            for (int x = (int) Math.ceil(124.5 - half); x < 124.5 + half; x++) dot(x, y, STONE, (y % 3 == 0 ? 0.66 : y % 3 == 1 ? 0.42 : 0.2) + (x - 124) * 0.008, 0);
        }
    }

    private void trees() {
        final int[][] at = {{8, 22}, {15, 31}, {40, 17}, {55, 24}, {62, 34}, {71, 21}, {80, 15}, {92, 19}, {156, 16}, {163, 25}, {172, 19}, {186, 14}, {214, 23}, {243, 33}, {236, 18}, {250, 20}, {3, 14}, {30, 13}};
        for (int i = 0; i < at.length; i++) {
            final int mid = at[i][0], high = at[i][1], foot = (int) ground(Math.clamp(mid, 0, 255)) + 2;
            for (int y = 0; y < high; y++) {
                // boughs in layers, ragged at the edge
                final double wide = (y / (double) high) * high * 0.27 * (0.62 + 0.38 * ((y % 5) / 4.0)) + 0.3 + 0.8 * hash(y, i, 91);
                for (int x = (int) Math.ceil(mid - wide); x <= mid + wide; x++) dot(x, foot - high + y, LEAF, 0.1 + 0.24 * (x - mid + wide) / (2 * wide + 0.01) + (x > mid + wide - 1.1 ? 0.24 : 0) + 0.14 * (hash(x, y, 92 + i) - 0.5), 0);
            }
            for (int y = foot; y < foot + 2; y++) dot(mid, y, STONE, 0.05, 0);
        }
    }

    // ---- what lies behind

    private void hills() {
        for (int x = 0; x < WIDE; x++) {
            final double t = x * 2 * Math.PI / WIDE;
            // whole waves only, so that it goes on without a seam
            final double top = 26 + 12 * Math.sin(2 * t + 0.6) + 8 * Math.sin(5 * t + 2) + 4 * Math.sin(11 * t) + 2 * Math.sin(23 * t + 1);
            for (int y = Math.max(0, (int) top); y < LAND_HIGH; y++) plot(x, HILLS_Y + y, FAR, 0.62 - 0.012 * (y - top) + (y - top < 1.5 ? 0.24 : 0));
        }
    }

    private void wood() {
        for (int x = 0; x < WIDE; x++) {
            final double t = x * 2 * Math.PI / WIDE;
            final double land = 38 + 7 * Math.sin(3 * t + 1.2) + 4 * Math.sin(7 * t + 0.4);
            double top = land;
            // firs: the highest of those that reach this column
            for (int i = -2; i <= 2; i++) {
                final int n = Math.floorDiv(x, 7) + i, tree = Math.floorMod(n, WIDE / 7);
                if (n * 7 >= WIDE - WIDE % 7) continue;
                final double mid = n * 7 + 3 + 3 * hash(tree, 1, 101), high = 9 + 13 * hash(tree, 2, 101);
                top = Math.min(top, land - high + Math.abs(x - mid) * 3.2 + 1.2 * ((x * 5 + tree) % 3));
            }
            for (int y = Math.max(0, (int) top); y < LAND_HIGH; y++) plot(x, WOOD_Y + y, FAR, 0.12 + (y - top < 1.2 ? 0.16 : 0) - 0.004 * (y - top));
        }
    }

    private void moon() {
        for (int y = 0; y < MOON; y++) {
            for (int x = 0; x < MOON; x++) {
                final double dx = (x + 0.5 - MOON / 2.0) / (MOON / 2.0), dy = (y + 0.5 - MOON / 2.0) / (MOON / 2.0), d = Math.hypot(dx, dy);
                if (d > 1) continue;
                double v = 0.92 - 0.3 * d * d - 0.16 * dx * 0.5;
                for (final double[] c : new double[][] {{-0.35, -0.25, 0.26}, {0.2, 0.3, 0.32}, {0.42, -0.38, 0.16}, {-0.2, 0.5, 0.17}, {-0.62, 0.2, 0.12}}) {
                    final double e = Math.hypot(dx - c[0], dy - c[1]) / c[2];
                    if (e < 1) v -= 0.26 * (1 - e * e * 0.6);
                }
                plot(x, MOON_Y + y, PALE, v);
            }
        }
    }

    // ---- soft sheets

    /** Mist without a seam on any side: white, and as thick as it is dense there. */
    public static int[] mist() {
        final int[] out = new int[MIST_WIDE * MIST_HIGH];
        for (int y = 0; y < MIST_HIGH; y++) {
            for (int x = 0; x < MIST_WIDE; x++) {
                double n = 0, all = 0;
                for (int o = 0, cells = 4; o < 5; o++, cells *= 2) {
                    final double w = Math.pow(0.55, o);
                    n += w * noise(x * cells / (double) MIST_WIDE, y * cells / (double) MIST_HIGH, cells, o);
                    all += w;
                }
                final double k = Lights.smooth((n / all - 0.34) / 0.42);
                out[y * MIST_WIDE + x] = (int) (255 * k) << 24 | 0xFFFFFF;
            }
        }
        return out;
    }

    private static double noise(final double x, final double y, final int cells, final int seed) {
        final int x0 = (int) x, y0 = (int) y;
        final double fx = Lights.smooth(x - x0), fy = Lights.smooth(y - y0);
        final double a = hash(x0 % cells, y0 % cells, seed), b = hash((x0 + 1) % cells, y0 % cells, seed), c = hash(x0 % cells, (y0 + 1) % cells, seed), d = hash((x0 + 1) % cells, (y0 + 1) % cells, seed);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    /** A soft round light. */
    public static int[] glow() {
        final int[] out = new int[GLOW * GLOW];
        for (int y = 0; y < GLOW; y++) {
            for (int x = 0; x < GLOW; x++) {
                final double d = Math.min(1, Math.hypot(x + 0.5 - GLOW / 2.0, y + 0.5 - GLOW / 2.0) / (GLOW / 2.0));
                out[y * GLOW + x] = (int) (255 * Math.pow(1 - d, 2.2)) << 24 | 0xFFFFFF;
            }
        }
        return out;
    }

    // ---- a single pixel

    /** Light on something round, from the left edge (-1) to the right (1): the moon catches the right side. */
    private static double round(final double across) {
        final double k = (across + 1) / 2;
        return 0.1 + 0.52 * k * k + (across > 0.82 ? 0.3 : 0) + (across < -0.85 ? 0.08 : 0);
    }

    private void stone(final int x, final int y, final double v, final double far, final int seed) {
        final int row = Math.floorDiv(y, 4), shift = (row & 1) * 3, brick = Math.floorDiv(x + shift, 7);
        final boolean joint = Math.floorMod(y, 4) == 0 || Math.floorMod(x + shift, 7) == 0;
        dot(x, y, STONE, v + (joint ? -0.06 : 0) + (hash(brick, row, seed) - 0.5) * 0.17, far);
    }

    private void dot(final int x, final int y, final int[] colours, final double v, final double far) {
        if (x < 0 || y < 0 || x >= CASTLE_WIDE || y >= CASTLE_HIGH) return;
        set(x, y, mix(tone(x, y, colours, v), 0xFF343C6B, far * 0.7));
    }

    private void plot(final int x, final int y, final int[] colours, final double v) {
        sheet[y * WIDE + x] = tone(x, y, colours, v);
    }

    /** One of six tones, two of them mixed as a chequer where the light lies between them. */
    private static int tone(final int x, final int y, final int[] colours, final double v) {
        final double k = Math.clamp(v, 0, 1) * (colours.length - 1) + (BAYER[(y & 3) * 4 + (x & 3)] + 0.5) / 16 - 0.5;
        return colours[Math.clamp((int) Math.round(k), 0, colours.length - 1)];
    }

    private void set(final int x, final int y, final int colour) {
        if (x >= 0 && y >= 0 && x < CASTLE_WIDE && y < CASTLE_HIGH) sheet[y * WIDE + x] = colour;
    }

    private boolean opaque(final int x, final int y) {
        return x >= 0 && y >= 0 && x < CASTLE_WIDE && y < CASTLE_HIGH && sheet[y * WIDE + x] >>> 24 != 0;
    }

    static int mix(final int a, final int b, final double k) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= (int) Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * k) << s;
        return out;
    }

    /** The same number for the same place at every start, 0 to 1. */
    static double hash(final int x, final int y, final int seed) {
        int h = x * 0x27D4EB2D ^ y * 0x165667B1 ^ seed * 0x9E3779B1;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return ((h ^ h >>> 16) >>> 8) / (double) (1 << 24);
    }
}
