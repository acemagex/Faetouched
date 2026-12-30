package dev.acemagex.helve.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where a page stands in the world: on a plane straight across the view it was opened with, as far away as the part it is about. Places
 * on it are told in GUI pixels, right and up from where the crosshair lay then, so from there it is as large as words on the screen.
 *
 * @param far   blocks from the eye to the plane
 * @param pixel how many blocks a GUI pixel is there
 */
record PageStand(Vec3 eye, Vec3 ahead, Vec3 right, double far, double pixel) {

    /** Blocks the eye may move before the sheet is set up anew. */
    private static final double MOVED = 0.5;

    record Spot(double right, double up) {
    }

    /**
     * @param yaw  degrees, which say where right is for a player who looks straight up or down
     * @param fov  the field of view it is read with, in degrees from top to bottom
     * @param high the screen's height in GUI pixels
     */
    static PageStand before(final Vec3 eye, final Vec3 view, final float yaw, final double far, final double fov, final int high) {
        return new PageStand(eye, view, OpenFan.right(view, yaw), far, 2 * far * Math.tan(Math.toRadians(fov) / 2) / high);
    }

    Vec3 up() {
        return right.cross(ahead);
    }

    Vec3 at(final double r, final double u) {
        return eye.add(ahead.scale(far)).add(right.scale(r * pixel)).add(up().scale(u * pixel));
    }

    /** Whether the eye has stayed about where it was, and looks not far to the right of where it looked, over it or under it. */
    boolean keeps(final Vec3 from, final Vec3 view, final int screenWide, final int screenHigh) {
        final Spot at = seen(from, view);
        return at != null && from.distanceTo(eye) <= MOVED && at.right() <= screenWide / 6.0 && Math.abs(at.up()) <= screenHigh / 4.0;
    }

    /** How far left of where the crosshair lay a box begins; 0 if it lies right of there. */
    double left(final Vec3 from, final AABB box) {
        double out = 0;
        for (int i = 0; i < 8; i++) {
            final Vec3 corner = new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
            final Spot at = seen(from, corner.subtract(from).normalize());
            if (at != null) out = Math.max(out, -at.right());
        }
        return out;
    }

    /**
     * Whether a view lies on the sheet or at its rim.
     *
     * @param beside how far left of where the crosshair lay the sheet ends
     */
    boolean on(final Vec3 from, final Vec3 view, final double beside, final int wide, final int high) {
        final Spot at = seen(from, view);
        final double left = at == null ? 0 : -at.right() - beside;
        return at != null && left > -PageBox.BESIDE && left < wide + PageBox.BESIDE && Math.abs(at.up()) < high / 2.0 + PageBox.BESIDE;
    }

    /** Where a view meets the plane; null if it doesn't. */
    Spot seen(final Vec3 from, final Vec3 view) {
        final Vec3 to = at(0, 0).subtract(from);
        final double facing = view.dot(ahead);
        final double along = to.dot(ahead);
        if (facing < 0.1 || along <= 0.05) return null;
        final Vec3 at = view.scale(along / facing).subtract(to);
        return new Spot(at.dot(right) / pixel, at.dot(up()) / pixel);
    }
}
