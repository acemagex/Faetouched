package dev.acemagex.dwindle.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Where a body that grows finds room, near where it stands. Knows nothing of the game: {@link Ground} answers for it. Neither search
 * leads through a wall. A body moved aside by no more than half its width still holds the spot it grew from, and a spot farther off
 * must be seen from the small body's eyes.
 */
public final class Room {

    /** How far a spot may be that is only seen, in blocks: along the ground, and up or down. */
    public static final int FAR = 2;

    /** Finer than this no gap is looked for: a sixteenth of the body's half width. */
    public static final int FINE = 16;
    /** For the look once a second, which may miss a narrow gap. */
    public static final int COARSE = 4;

    /** Where a straight line is tried to, in parts of the grown body's height: its middle, its head, its feet. One that arrives is enough. */
    public static final List<Double> SEEN_AT = List.of(0.5, 0.9, 0.1);

    private Room() {
    }

    /** Feet, in blocks. */
    public record Spot(double x, double y, double z) {
        double from(final double x, final double y, final double z) {
            return Math.sqrt((this.x - x) * (this.x - x) + (this.y - y) * (this.y - y) + (this.z - z) * (this.z - z));
        }
    }

    /** The world, asked for a body of the size to come. */
    public interface Ground {
        /** Whether the grown body can stand here: nothing in its way, nothing that harms it, and something to stand on. */
        boolean fits(double x, double y, double z);

        /** Whether a straight line leads from the small body's eyes to the body that would stand here. */
        boolean sees(double x, double y, double z);
    }

    /** Here, or moved aside as little as will do, up to half the grown body's width: a wall beside a small body is no hindrance. */
    public static Optional<Spot> aside(final Ground ground, final double x, final double y, final double z, final double halfWidth, final int steps) {
        final List<Spot> spots = new ArrayList<>();
        for (int i = -steps; i <= steps; i++) for (int k = -steps; k <= steps; k++) spots.add(new Spot(x + halfWidth * i / steps, y, z + halfWidth * k / steps));
        return nearest(spots, x, y, z).stream().filter(s -> ground.fits(s.x(), s.y(), s.z())).findFirst();
    }

    /** The nearest spot not too far off that is seen from here: in the middle of a block, every quarter of a block up and down. */
    public static Optional<Spot> seen(final Ground ground, final double x, final double y, final double z) {
        final List<Spot> spots = new ArrayList<>();
        for (int i = -FAR; i <= FAR; i++) for (int k = -FAR; k <= FAR; k++) {
            final double sx = Math.floor(x) + i + 0.5;
            final double sz = Math.floor(z) + k + 0.5;
            if (Math.hypot(sx - x, sz - z) > FAR) continue;
            spots.add(new Spot(sx, y, sz));
            for (int j = -4 * FAR; j <= 4 * FAR; j++) spots.add(new Spot(sx, Math.floor(y) + j / 4.0, sz));
        }
        return nearest(spots, x, y, z).stream().filter(s -> ground.fits(s.x(), s.y(), s.z()) && ground.sees(s.x(), s.y(), s.z())).findFirst();
    }

    /** How far a small body is lifted out of what closed about it, in blocks: along the ground less than a whole wall is thick, and up. */
    private static final double OUT = 0.95;
    private static final double UP = 2;
    private static final double STEP = 1 / 8.0;

    /**
     * The nearest place beside or on top of what has closed about a small body, from where it last stood free. {@link Ground} answers for
     * the small body here.
     */
    public static Optional<Spot> out(final Ground ground, final double x, final double y, final double z) {
        final List<Spot> spots = new ArrayList<>();
        final int wide = (int) (OUT / STEP);
        for (int i = -wide; i <= wide; i++) for (int k = -wide; k <= wide; k++) {
            if (Math.hypot(i, k) * STEP > OUT) continue;
            for (int j = -2; j <= UP / STEP; j++) spots.add(new Spot(x + i * STEP, y + j * STEP, z + k * STEP));
        }
        return nearest(spots, x, y, z).stream().filter(s -> ground.fits(s.x(), s.y(), s.z())).findFirst();
    }

    private static List<Spot> nearest(final List<Spot> spots, final double x, final double y, final double z) {
        spots.sort(Comparator.comparingDouble(s -> s.from(x, y, z)));
        return spots;
    }
}
