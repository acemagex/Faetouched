package dev.acemagex.stint.pattern;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * How many layers deep a box or a push/pull goes, set by looking or by the wheel (docs/api-sketch-patterns.md, 4.7). Seen
 * from the side, the crosshair is followed along the line the layers go by. Seen nearly end on that line is a point on the
 * screen, where a hair's turn would run through the whole log, so there looking up makes it deeper and down shallower.
 * Which of the two it is, is settled at the start. Once the wheel has set the depth, looking leaves it alone. Pure: every
 * position is in cells of the log's own frame; every direction is a unit vector of it.
 */
public final class Depth {

    /** Under this angle between the look and the layers' way they are seen end on. */
    static final double END_ON = Math.toRadians(25);
    /** Followed from the side, the crosshair says nothing once the look comes this near the layers' way. */
    private static final double LOST = Math.toRadians(8);

    private final Vec3 through;
    private final Direction going;
    private final Vec3 way;
    private final int most;
    private final boolean endOn;
    private final Vec3 up;
    private final double step;
    private final double from;
    private final int start;
    private int layers;
    private boolean wheel;

    /**
     * @param eye where it is looked from, and {@code look} which way, as it begins
     * @param up up on the player's screen then
     * @param through a point on the line the layers go along
     * @param start the layers it begins with, 1 to {@code most}
     * @param step the turn of the look, in radians, that is one layer when seen end on
     */
    public Depth(final Vec3 eye, final Vec3 look, final Vec3 up, final Vec3 through, final Direction going, final int start, final int most, final double step) {
        this.through = through;
        this.going = going;
        this.way = new Vec3(going.getStepX(), going.getStepY(), going.getStepZ());
        this.most = Math.max(1, most);
        this.up = up;
        this.step = step;
        this.start = Math.max(1, Math.min(this.most, start));
        this.layers = this.start;
        this.endOn = between(look) < END_ON;
        this.from = endOn ? 0 : along(eye, look);
    }

    public int layers() {
        return layers;
    }

    public int most() {
        return most;
    }

    /** Whether the wheel has set it, so that looking no longer does. */
    public boolean byWheel() {
        return wheel;
    }

    /** The same depth looked at from elsewhere, or with the log turned: what it has is kept, and looking goes on from here. */
    public Depth again(final Vec3 eye, final Vec3 look, final Vec3 upNow) {
        final Depth d = new Depth(eye, look, upNow, through, going, layers, most, step);
        d.wheel = wheel;
        return d;
    }

    /** The player looks here now. True when the layers changed. A whole layer's worth of travel is one layer, so a click that shakes stays a click. */
    public boolean look(final Vec3 eye, final Vec3 look) {
        if (wheel) return false;
        final double travel;
        if (endOn) {
            travel = Math.asin(Math.max(-1, Math.min(1, look.dot(up)))) / step;
        } else {
            if (between(look) < LOST) return false;
            travel = along(eye, look) - from;
        }
        return Double.isFinite(travel) && set(start + (int) Math.max(-most, Math.min(most, travel)));
    }

    /** The wheel: a layer more or fewer. True when the layers changed. */
    public boolean scroll(final int by) {
        wheel = true;
        return set(layers + by);
    }

    private boolean set(final int n) {
        final int was = layers;
        layers = Math.max(1, Math.min(most, n));
        return layers != was;
    }

    /** The angle between a look and the line the layers go along, 0 to a right angle. */
    private double between(final Vec3 look) {
        return Math.acos(Math.min(1, Math.abs(look.dot(way))));
    }

    /** How far along the layers' line, from {@link #through}, it comes nearest the look's own. */
    private double along(final Vec3 eye, final Vec3 look) {
        final Vec3 w = through.subtract(eye);
        final double b = look.dot(way);
        return (b * look.dot(w) - way.dot(w)) / (1 - b * b);
    }
}
