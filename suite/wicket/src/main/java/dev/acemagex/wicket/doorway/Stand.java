package dev.acemagex.wicket.doorway;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where an orb floats beside the door, where the parts of its wheel are, and which of them somebody looks at. The wheel turns
 * about a level axis through {@code middle}: the later things come up from below, face the reader in the centre and lean away
 * over it. All of it is turned together, to face whoever opens it.
 *
 * @param yaw  which way one looks when standing straight before it
 * @param away the side away from the door as the reader sees it: 1 is right, -1 left
 */
public record Stand(Vec3 middle, float yaw, int away) {

    public static final Stand LEFT = beside(-1), RIGHT = beside(1);

    /** The body of the wheel stands so far out over its axis, and its lower and upper end are so much of its radius away. */
    private static final double BODY_OUT = 0.6, BODY_UP = 0.98, BODY_MARGIN = 0.06;
    /** What counts as the menu beside its parts: nothing happens on a click there. */
    private static final double MENU_ASIDE = 0.72, MENU_UNDER = Feel.ARROW_UP + 0.2, MENU_OVER = Feel.WORDS_UP + 0.45;
    /** A button is hit a little beside itself too. */
    private static final double EASY = 1.35;

    public enum Kind { ORB, THUMBNAIL, UP, DOWN, PLUS, MINUS, LAST, WHEEL, MENU }

    /** What is looked at, with its place on the wheel if it is a thumbnail, and how far away it is. */
    public record Spot(Kind kind, long place, double far) {
    }

    private static Stand beside(final int side) {
        final Doorway d = Doorway.CASTLE;
        // the stones of the wall begin as far before the door's plane as it is deep into them
        return new Stand(d.point(side * Feel.ASIDE, Feel.OVER_FLOOR, -0.5 - Feel.FROM_WALL), (float) (d.yaw() + side * Feel.INWARD), side);
    }

    /** The same one, turned to face an eye there, as far as the wall behind it allows. */
    public Stand facing(final Vec3 eye) {
        final Vec3 to = middle.subtract(eye);
        // right over it there is no such way
        if (to.horizontalDistance() < 1e-3) return this;
        final float wall = Doorway.CASTLE.yaw(), way = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        return new Stand(middle, (float) (wall + Math.clamp(Mth.wrapDegrees(way - wall), -Feel.FACES, Feel.FACES)), away);
    }

    /** A place as the reader sees it: to the right, up, and towards them. */
    public Vec3 point(final double right, final double up, final double out) {
        return middle.add(Doorway.right(yaw).scale(right)).subtract(Doorway.ahead(yaw).scale(out)).add(0, up, 0);
    }

    // ---------------------------------------------------------------- the thumbnails

    /** How far a place has turned from the centre, in degrees; above 0 it is below. */
    public static double angle(final Wheel w, final long place) {
        return (place - w.at()) * Feel.STEP;
    }

    public static long first(final Wheel w) {
        return (long) Math.ceil(w.at() - Feel.GONE / Feel.STEP);
    }

    public static long last(final Wheel w) {
        return (long) Math.floor(w.at() + Feel.GONE / Feel.STEP);
    }

    public static double up(final double angle) {
        return -Feel.RADIUS * Math.sin(Math.toRadians(angle));
    }

    public static double out(final double angle) {
        return Feel.RADIUS * Math.cos(Math.toRadians(angle));
    }

    /** The one in the centre is larger. */
    public static double size(final double angle) {
        return 1 + Feel.CENTRED * Bloom.smooth(1 - Math.abs(angle) / Feel.STEP);
    }

    /** How much of it is seen, 0 to 1. */
    public static double seen(final double angle) {
        return Bloom.smooth((Feel.GONE - Math.abs(angle)) / (Feel.GONE - Feel.FULL));
    }

    /** How much of the way to the world played last is seen: nothing while that one is in the centre, or where there is none (-1). */
    public static double last(final Wheel w, final int thing) {
        return thing < 0 ? 0 : Bloom.smooth(Math.abs(w.at() - w.placeOf(thing)) / Feel.LAST_FAR);
    }

    /** How much of a thing's words is seen, by how many places it is from the centre. */
    public static double words(final double places) {
        return Bloom.smooth(1 - Math.abs(places) / Feel.WORDS_NEAR);
    }

    /** So many places the wheel turns when the hand that holds it turns the look by so many degrees, at a wheel so far away. */
    public static double pulled(final double degrees, final double far) {
        return far * Math.toRadians(degrees) / (Feel.RADIUS * Math.toRadians(Feel.STEP)) * Feel.GRIP;
    }

    // ---------------------------------------------------------------- its words, from close up

    /** Where the lowest line of the words stands over the axis and out from it, and how large they are. */
    public record Lines(double up, double out, double size) {
    }

    /**
     * Whether somebody who looks straight at the wheel from there would not see the words over it.
     *
     * @param half how far they see up from the middle of their view, in degrees
     * @param was  whether it was so until now: at the border the words stay where they are
     */
    public boolean tooClose(final Vec3 eye, final double half, final boolean was) {
        final double far = point(0, 0, Feel.ARROW_OUT).subtract(eye).horizontalDistance() - (was ? Feel.LOW_BACK : 0);
        return far * Math.tan(Math.toRadians(half)) < Feel.WORDS_UP + Feel.WORDS_HIGH;
    }

    /**
     * @param high how high the words are at their full size
     * @param low  how far they have come down, 0 to 1
     */
    public Lines lines(final Vec3 eye, final double half, final double high, final double low) {
        final double view = point(0, 0, Feel.LOW_OUT).subtract(eye).horizontalDistance() * Math.tan(Math.toRadians(half));
        final double size = Math.min(1, Feel.LOW_SIZE * view), up = Math.min(Feel.LOW_UP, Feel.LOW_TOP * view - high * size);
        return new Lines(between(low, Feel.WORDS_UP, up), between(low, Feel.ARROW_OUT, Feel.LOW_OUT), between(low, 1, size));
    }

    private static double between(final double k, final double from, final double to) {
        return from + (to - from) * k;
    }

    // ---------------------------------------------------------------- what is looked at

    /** An eye and its look as the reader's place has them. */
    private record Ray(double r, double u, double o, double dr, double du, double dout) {

        /** How far it is to the plane so far out, or -1. */
        double to(final double out) {
            return dout < -1e-4 && o > out ? (out - o) / dout : -1;
        }

        double right(final double far) {
            return r + dr * far;
        }

        double up(final double far) {
            return u + du * far;
        }

        double out(final double far) {
            return o + dout * far;
        }
    }

    private Ray ray(final Vec3 eye, final Vec3 look) {
        final Vec3 e = eye.subtract(middle), right = Doorway.right(yaw), ahead = Doorway.ahead(yaw);
        return new Ray(e.dot(right), e.y, -e.dot(ahead), look.dot(right), look.y, -look.dot(ahead));
    }

    /** How much of the orb is seen from there, 0 to 1. */
    public double orbSeen(final Vec3 eye) {
        return Bloom.smooth((eye.distanceTo(middle) - Feel.INSIDE) / (Feel.BEFORE - Feel.INSIDE));
    }

    /** The orb, or null. {@code look} has the length 1. */
    public Spot orb(final Vec3 eye, final Vec3 look) {
        final Vec3 to = middle.subtract(eye);
        final double far = to.dot(look), r = Feel.ORB * (1 + Feel.GROWS);
        return far > 0 && to.lengthSqr() - far * far <= r * r && orbSeen(eye) > 0 ? new Spot(Kind.ORB, 0, far) : null;
    }

    /**
     * A part of the open wheel, or null for whatever is no part of the menu at all.
     *
     * @param last whether the way to the world played last is there
     */
    public Spot wheel(final Vec3 eye, final Vec3 look, final Wheel w, final boolean last) {
        final Ray ray = ray(eye, look);
        Spot s = null;
        for (long p = first(w); p <= last(w); p++) if (w.thing(p) >= 0) s = nearer(s, thumbnail(ray, w, p));
        s = nearer(s, button(ray, Kind.UP, 0, Feel.ARROW_UP, Feel.ARROW_OUT, Feel.ARROW));
        s = nearer(s, button(ray, Kind.DOWN, 0, -Feel.ARROW_UP, Feel.ARROW_OUT, Feel.ARROW));
        s = nearer(s, button(ray, Kind.PLUS, away * Feel.BUTTON_ASIDE, Feel.BUTTON_UP, Feel.BUTTON_OUT, Feel.BUTTON));
        s = nearer(s, button(ray, Kind.MINUS, away * Feel.BUTTON_ASIDE, -Feel.BUTTON_UP, Feel.BUTTON_OUT, Feel.BUTTON));
        final Spot way = button(ray, Kind.LAST, -away * Feel.BUTTON_ASIDE, 0, Feel.BUTTON_OUT, Feel.BUTTON);
        if (last) s = nearer(s, way);
        if (s != null) return s;
        final double body = ray.to(BODY_OUT * Feel.RADIUS);
        if (body > 0 && Math.abs(ray.right(body)) <= Feel.SIDE * (1 + Feel.CENTRED) / 2 + BODY_MARGIN && Math.abs(ray.up(body)) <= BODY_UP * Feel.RADIUS) return new Spot(Kind.WHEEL, 0, body);
        // it goes from under the crosshair once it was clicked, and one more click there closes nothing
        if (way != null) return new Spot(Kind.MENU, 0, way.far());
        final double all = ray.to(Feel.ARROW_OUT);
        return all > 0 && Math.abs(ray.right(all)) <= MENU_ASIDE && ray.up(all) >= -MENU_UNDER && ray.up(all) <= MENU_OVER ? new Spot(Kind.MENU, 0, all) : null;
    }

    private static Spot nearer(final Spot a, final Spot b) {
        return a == null || b != null && b.far() < a.far() ? b : a;
    }

    private static Spot button(final Ray ray, final Kind kind, final double right, final double up, final double out, final double half) {
        final double far = ray.to(out);
        return far > 0 && Math.hypot(ray.right(far) - right, ray.up(far) - up) <= half * EASY ? new Spot(kind, 0, far) : null;
    }

    private static Spot thumbnail(final Ray ray, final Wheel w, final long place) {
        final double angle = angle(w, place), a = Math.toRadians(angle), sin = Math.sin(a), cos = Math.cos(a);
        // it faces away from the axis
        final double towards = -ray.du() * sin + ray.dout() * cos;
        if (towards > -1e-4) return null;
        final double far = (Feel.RADIUS - (-ray.u() * sin + ray.o() * cos)) / towards;
        if (far <= 0) return null;
        final double along = (ray.up(far) - up(angle)) * cos + (ray.out(far) - out(angle)) * sin, half = Feel.SIDE * size(angle) / 2;
        return Math.abs(ray.right(far)) <= half && Math.abs(along) <= half ? new Spot(Kind.THUMBNAIL, place, far) : null;
    }
}
