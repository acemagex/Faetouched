package dev.acemagex.wicket.doorway;

import net.minecraft.world.phys.Vec3;

/**
 * A hand that holds a wheel. The place that it took hold of stays under the crosshair, so whoever looks up or down, or walks,
 * turns the wheel with it.
 *
 * <p>Towards the end of what is seen of the wheel its rim turns away from the eye, and there the least movement would send it
 * round at any speed. So from {@link Feel#STEEP} on it goes on as fast as it goes there, also when the look has left the wheel,
 * until that is {@link Feel#FOLLOWS} beside it.
 */
public final class Grip {

    private static final double STEEP = Math.toRadians(Feel.STEEP), FOLLOWS = Math.toRadians(Feel.FOLLOWS);
    private static final double HALF = Feel.SIDE * (1 + Feel.CENTRED) / 2;

    private final Stand stand;
    /** So far from the wheel's axis is what the hand holds. */
    private final double radius;
    private double was;

    /** @param spot what is looked at on that wheel */
    public Grip(final Stand stand, final Stand.Spot spot, final Vec3 eye, final Vec3 look) {
        this.stand = stand;
        final Stand.Ray ray = stand.ray(eye, look);
        radius = spot.kind() == Stand.Kind.THUMBNAIL ? Math.hypot(ray.up(spot.far()), ray.out(spot.far())) : Feel.RADIUS;
        was = place(ray);
    }

    /** So many places the wheel has to go on for the held one to be under the look again. NaN: it slipped out of the hand. */
    public double pull(final Vec3 eye, final Vec3 look) {
        final Stand.Ray ray = stand.ray(eye, look);
        final double now = slipped(ray) ? Double.NaN : place(ray), by = now - was;
        was = now;
        return by;
    }

    private static double far(final Stand.Ray ray) {
        return Math.hypot(ray.u(), ray.o());
    }

    /** By how much the look goes over the axis, seen from the side. */
    private static double over(final Stand.Ray ray) {
        return Math.atan2(ray.o() * ray.du() - ray.u() * ray.dout(), -ray.o() * ray.dout() - ray.u() * ray.du());
    }

    private boolean slipped(final Stand.Ray ray) {
        final double far = far(ray);
        // the eye is in the wheel
        if (far <= radius) return true;
        final double aside = Math.atan2(ray.dr(), Math.hypot(ray.du(), ray.dout())) - Math.atan2(-ray.r(), far);
        return Math.abs(over(ray)) > Math.asin(radius / far) + FOLLOWS || Math.abs(aside) > Math.atan(HALF / far) + FOLLOWS;
    }

    /** Where the look meets the rim, counted in places. */
    private double place(final Stand.Ray ray) {
        final double far = Math.max(far(ray), radius), over = over(ray), by = Math.abs(over), steep = Math.asin(radius * Math.sin(STEEP) / far);
        // the slant at which the look meets the rim, less the look's own, is the angle at the axis
        final double round = by <= steep ? Math.asin(Math.min(1, far * Math.sin(by) / radius)) - by
                : STEEP - steep + (by - steep) * (far * Math.cos(steep) / (radius * Math.cos(STEEP)) - 1);
        return Math.toDegrees(Math.atan2(ray.u(), ray.o()) + Math.signum(over) * round) / Feel.STEP;
    }
}
