package dev.acemagex.instinct.way;

/** What the body of one hides of another that stands behind it, from where somebody looks. */
public final class Cover {
    /** Of half a leg's width, how far from its middle one may be that it is to hide: at the knee it is narrower, and in a clip it sways. */
    private static final double SWAYS = 1 / 3.0;
    /** Turned farther than this from whoever looks, one leg stands before the other, and each clip shows them otherwise: the cosine of 30 degrees. */
    private static final double ASLANT = 0.866;

    private Cover() {
    }

    /**
     * Where the picture of a body is closed, seen from the front: from so many blocks aside of its middle to so many, on either
     * side. One on two legs has a gap between them, and its box says nothing of it; from 0 on there is none.
     */
    public record Front(double from, double to) {
        double middle() {
            return from == 0 ? 0 : (from + to) / 2;
        }

        double half() {
            return from == 0 ? to : (to - from) / 2;
        }
    }

    /** One that stands somewhere: its feet, how high it is, and which way it faces, in degrees as the game counts them. */
    public record Body(double x, double y, double z, double high, double yaw, Front front) {
        /** How squarely it is turned to that place, or its back is: from 1 to 0, side on. */
        private double square(final double ex, final double ez) {
            final double d = Math.hypot(ex - x, ez - z);
            return d == 0 ? 0 : Math.abs(-Math.sin(Math.toRadians(yaw)) * (ex - x) + Math.cos(Math.toRadians(yaw)) * (ez - z)) / d;
        }

        /** How far aside of its middle its closed part lies, seen from there: less the more it stands aslant. */
        private double aside(final double ex, final double ez) {
            return front.middle() * square(ex, ez);
        }
    }

    /**
     * Whether it hides one that stands at x, y, z from an eye at ex, ey, ez: from side to side and from its feet to its back.
     *
     * @param half blocks from that one's middle to its side
     */
    public static boolean hides(final double ex, final double ey, final double ez, final Body by, final double x, final double y, final double z, final double half, final double high) {
        final double far = Math.hypot(x - ex, z - ez);
        if (far == 0) return false;
        final double dx = (x - ex) / far;
        final double dz = (z - ez) / far;
        final double part = ((by.x - ex) * dx + (by.z - ez) * dz) / far; // of the way to that one
        if (part <= 0 || part >= 1) return false;
        final double off = Math.abs(Math.abs((by.x - ex) * -dz + (by.z - ez) * dx) - by.aside(ex, ez));
        if (off + half * part > by.front.half()) return false;
        if (by.front.from > 0 && (off > by.front.half() * SWAYS || by.square(ex, ez) < ASLANT)) return false;
        final double feet = ey + (y - ey) * part;
        final double back = ey + (y + high - ey) * part;
        return Math.min(feet, back) >= by.y && Math.max(feet, back) <= by.y + by.high;
    }

    /**
     * The way, east and south, from its middle to so many blocks behind it, where its closed part hides somebody from there.
     *
     * @param side 1 or -1: behind which of its two legs
     */
    public static double[] behind(final double ex, final double ez, final Body by, final double far, final int side) {
        final double d = Math.hypot(by.x - ex, by.z - ez);
        if (d == 0) return new double[] {0, 0};
        final double dx = (by.x - ex) / d;
        final double dz = (by.z - ez) / d;
        final double aside = side * by.aside(ex, ez) * (d + far) / d;
        return new double[] {dx * far - dz * aside, dz * far + dx * aside};
    }
}
