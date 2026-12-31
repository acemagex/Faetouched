package dev.acemagex.wicket.picture;

import java.util.List;

/**
 * The castle's windows in the order they light up, and the small light that goes from one to the next and wakes them. Everything
 * here follows from how far the castle is and from the time, so nothing is remembered from picture to picture.
 */
public final class Lights {

    enum Kind { SLIT, ARCH, BIG, ROUND, ROSE, GATE }

    /** In the castle's own small picture, {@code x} and {@code y} being the upper left corner. */
    record Window(Kind kind, int x, int y, int wide, int high) {
        double midX() {
            return x + wide / 2.0;
        }

        double midY() {
            return y + high / 2.0;
        }
    }

    /**
     * Round the castle once, tower by tower: from the hut at the left shore up to the spires, down again to the right shore, back
     * along the wall, and at last the rose and the gate.
     */
    static final List<Window> ORDER = List.of(
            arch(27, 176),
            arch(46, 164), arch(41, 146), slit(51, 128),
            slit(66, 160), slit(77, 164), slit(88, 160),
            arch(82, 130), slit(87, 112), slit(81, 95),
            slit(104, 139),
            arch(113, 122), arch(106, 97), round(112, 77),
            slit(123, 53),
            slit(163, 75), slit(166, 93), arch(160, 118),
            slit(178, 102), slit(186, 102),
            slit(205, 115), arch(200, 132), arch(206, 152),
            arch(227, 175),
            slit(192, 160), slit(180, 164), slit(168, 160),
            slit(177, 137),
            slit(142, 139),
            round(133, 77), arch(138, 97), arch(131, 122),
            arch(122, 124),
            new Window(Kind.ROSE, 117, 98, 15, 15),
            new Window(Kind.GATE, 116, 162, 17, 24));

    /** What part of a window's turn the small light spends on its way there. */
    private static final double WAY = 0.62;

    private Lights() {
    }

    private static Window arch(final int x, final int y) {
        return new Window(Kind.ARCH, x, y, 5, 8);
    }

    private static Window slit(final int x, final int y) {
        return new Window(Kind.SLIT, x, y, 3, 7);
    }

    private static Window round(final int x, final int y) {
        return new Window(Kind.ROUND, x, y, 4, 4);
    }

    /** How bright a window is, 0 to 1. At 0 all are dark, at 1 all are lit, and each waits for the one before. */
    static double lit(final int window, final double shown) {
        return smooth((shown * ORDER.size() - window - WAY) / (1 - WAY));
    }

    /** A window flares up as it lights: 0 before and after, 1 in the middle of it. */
    static double flare(final int window, final double shown) {
        final double k = lit(window, shown);
        return 4 * k * (1 - k);
    }

    /** Which window the small light is on its way to, or stands at. */
    static int next(final double shown) {
        return Math.clamp((int) (shown * ORDER.size()), 0, ORDER.size() - 1);
    }

    /** How much of the small light is left: at the very end it goes in at the gate. */
    static double wisp(final double shown) {
        return 1 - smooth((shown * ORDER.size() - ORDER.size() + 0.35) / 0.3);
    }

    static double wispX(final double shown, final double time) {
        final int to = next(shown);
        final double way = way(shown, to), a = to == 0 ? 6 : ORDER.get(to - 1).midX(), b = ORDER.get(to).midX();
        return a + (b - a) * way + 1.8 * Math.sin(time * 1.7) + 0.8 * Math.sin(time * 4.1);
    }

    static double wispY(final double shown, final double time) {
        final int to = next(shown);
        final double way = way(shown, to), a = to == 0 ? 204 : ORDER.get(to - 1).midY(), b = ORDER.get(to).midY();
        final double across = ORDER.get(to).midX() - (to == 0 ? 6 : ORDER.get(to - 1).midX());
        // up and over, the farther the higher
        return a + (b - a) * way - (5 + 0.3 * Math.abs(across)) * 4 * way * (1 - way) + 1.6 * Math.sin(time * 2.3 + 1) + 0.7 * Math.sin(time * 5.3);
    }

    private static double way(final double shown, final int to) {
        return smooth((shown * ORDER.size() - to) / WAY);
    }

    static double smooth(final double x) {
        final double k = Math.clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
