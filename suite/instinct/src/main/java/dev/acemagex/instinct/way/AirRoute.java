package dev.acemagex.instinct.way;

import java.util.List;

/**
 * A way through the air as found: straight from corner to corner. One that leads all the way has no {@code why}; else it leads to the
 * nearest place that was found.
 *
 * @param points its corners after where it began, each x, y and z; none where it is there already, or can come no nearer
 * @param out    whether the first leads out of water, or of what harms: only walls count on the way to it
 * @param looked how many places were looked at for it
 * @param x      where the goal was taken to be: over the ground, and in its area; so {@code y} and {@code z}
 */
public record AirRoute(List<double[]> points, boolean out, Route.Why why, int looked, double x, double y, double z) {
    public AirRoute {
        points = List.copyOf(points);
    }

    public boolean found() {
        return why == Route.Why.NONE;
    }
}
