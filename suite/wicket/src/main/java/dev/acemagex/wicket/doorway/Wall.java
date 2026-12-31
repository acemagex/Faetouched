package dev.acemagex.wicket.doorway;

import net.minecraft.world.phys.Vec3;

/**
 * A piece of wall with framed pictures in rows, a heading over them and an arrow at each end of it. The first picture hangs at
 * the top beside the door, and the last place of every page is kept for the empty frame.
 *
 * @param foot      the middle of its lower edge, just before the stones
 * @param yaw       which way one looks when standing straight before it
 * @param leftwards whether the rows begin at the right, since the door is there
 */
public record Wall(Vec3 foot, float yaw, boolean leftwards, int columns, int rows) {

    /** On both sides of the castle's door. */
    public static final Wall WORLDS = new Wall(new Vec3(-3, 101, 0.02), 180, true, 2, 3), SERVERS = new Wall(new Vec3(4, 101, 0.02), 180, false, 2, 3);

    /** From one picture to the next, across and up. */
    public static final double ACROSS = 0.95, UP = 1.15;
    /** The side of a picture, and how far its frame stands out round it. */
    public static final double SIDE = 0.70, FRAME = 0.06;
    /** The middle of the lowest row and of the heading over the floor. */
    static final double LOWEST = 1.05, HEADING = 4.25;
    /** From the middle of the heading to that of an arrow, and half of an arrow's side as far as a click goes. */
    public static final double ARROW = 0.78, ARROW_HALF = 0.17;

    public enum Kind { PICTURE, BACK, ON, WALL }

    /** What is looked at: a picture's place on the page with {@link Kind#PICTURE}, and how far away it is. */
    public record Spot(Kind kind, int slot, double far) {
    }

    /** How many things a page holds beside the empty frame. */
    public int room() {
        return columns * rows - 1;
    }

    /** The empty frame's place. */
    public int empty() {
        return columns * rows - 1;
    }

    public int pages(final int things) {
        return Math.max(1, (things + room() - 1) / room());
    }

    private double right(final int slot) {
        final double r = (slot % columns - (columns - 1) / 2.0) * ACROSS;
        return leftwards ? -r : r;
    }

    private double up(final int slot) {
        return LOWEST + (rows - 1 - slot / columns) * UP;
    }

    public Vec3 picture(final int slot) {
        return point(right(slot), up(slot));
    }

    public Vec3 heading() {
        return point(0, HEADING);
    }

    public Vec3 arrow(final boolean on) {
        return point(on ? ARROW : -ARROW, HEADING);
    }

    private Vec3 point(final double right, final double up) {
        return foot.add(Doorway.right(yaw).scale(right)).add(0, up, 0);
    }

    /** What an eye looks at here, or null. {@code look} has the length 1. */
    public Spot spot(final Vec3 eye, final Vec3 look, final double reach) {
        final Vec3 ahead = Doorway.ahead(yaw);
        final double gap = foot.subtract(eye).dot(ahead), speed = look.dot(ahead);
        if (gap <= 0 || speed < 1e-4 || gap / speed > reach) return null;
        final double far = gap / speed;
        final Vec3 p = eye.add(look.scale(far)).subtract(foot);
        final double r = p.dot(Doorway.right(yaw)), u = p.y;
        for (int i = 0; i < columns * rows; i++) {
            if (Math.abs(r - right(i)) <= SIDE / 2 + FRAME && Math.abs(u - up(i)) <= SIDE / 2 + FRAME) return new Spot(Kind.PICTURE, i, far);
        }
        if (Math.abs(u - HEADING) <= ARROW_HALF && Math.abs(Math.abs(r) - ARROW) <= ARROW_HALF) return new Spot(r > 0 ? Kind.ON : Kind.BACK, -1, far);
        return Math.abs(r) <= columns * ACROSS / 2 && u > 0 && u < HEADING + ARROW_HALF ? new Spot(Kind.WALL, -1, far) : null;
    }
}
