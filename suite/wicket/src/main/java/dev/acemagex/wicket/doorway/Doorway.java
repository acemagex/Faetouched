package dev.acemagex.wicket.doorway;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where a door stands and how large its opening is, and what lies where on its other side. A door is an upright plane: whoever
 * walks through it looks {@code yaw}, and comes out at the arrival, looking the way the one who waits there looks.
 *
 * @param sill the middle of its lower edge, in the plane
 * @param yaw  which way one looks when walking straight through, in the game's degrees
 * @param deep how far the opening goes on behind the plane before something solid comes
 */
public record Doorway(Vec3 sill, float yaw, double wide, double high, double deep) {

    /** The one door of the castle: in the wall that the player faces when they come. The castle's file has the stones round it, and must leave this place free. */
    public static final Doorway CASTLE = new Doorway(new Vec3(0.5, 101, -0.5), 180, 3, 4, 0.45);

    /** Whoever is no farther from an opening than this is at the door, in blocks. */
    public static final double NEAR = 2;

    /** What is drawn at the end of the opening lies a little before the stones there. */
    private static final double SLACK = 0.1;

    /** A place as seen by somebody who stands on the sill and is about to walk through. */
    public record Place(double right, double up, double ahead) {
    }

    /** The other side: where one comes out, and which way one looks then. */
    public record Arrival(Vec3 at, float yaw) {

        /** Whether all of the box lies before the door over there, where one who comes out has it behind them. */
        public boolean isBefore(final AABB box) {
            final Vec3 n = ahead(yaw);
            return box.getCenter().subtract(at).dot(n) + (Math.abs(n.x) * box.getXsize() + Math.abs(n.z) * box.getZsize()) / 2 <= 0;
        }
    }

    public static Vec3 ahead(final float yaw) {
        final double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    public static Vec3 right(final float yaw) {
        final double r = Math.toRadians(yaw);
        return new Vec3(-Math.cos(r), 0, -Math.sin(r));
    }

    public Place place(final Vec3 p) {
        final Vec3 d = p.subtract(sill);
        return new Place(d.dot(right(yaw)), d.y, d.dot(ahead(yaw)));
    }

    public Vec3 point(final double right, final double up, final double ahead) {
        return sill.add(turn(yaw, right, up, ahead));
    }

    private static Vec3 turn(final float yaw, final double right, final double up, final double ahead) {
        return right(yaw).scale(right).add(ahead(yaw).scale(ahead)).add(0, up, 0);
    }

    /** The same place on the other side. */
    public Vec3 through(final Vec3 p, final Arrival to) {
        final Place at = place(p);
        return to.at().add(turn(to.yaw(), at.right(), at.up(), at.ahead()));
    }

    /** A step or a push, as it goes on over there. */
    public Vec3 throughTurned(final Vec3 way, final Arrival to) {
        return turn(to.yaw(), way.dot(right(yaw)), way.y, way.dot(ahead(yaw)));
    }

    /** A look, as it goes on over there. It keeps its whole turns, or a head would spin once between two pictures. */
    public float through(final float look, final Arrival to) {
        return look - yaw + to.yaw();
    }

    /** Whether an eye is past the plane and in the opening behind it. There is no other way in there than through the door. */
    public boolean within(final Vec3 eye) {
        final Place p = place(eye);
        return p.ahead() >= 0 && p.ahead() <= deep + SLACK && Math.abs(p.right()) < wide / 2 && p.up() > 0 && p.up() < high;
    }

    /** The middle of the door with the stones over its opening: what it shrinks to where it stands free. */
    public Vec3 middle() {
        return point(0, (high + 1) / 2, 0);
    }

    /**
     * Where somebody of this size stands who would come out at {@code p} on this side: in the opening and free of its stones,
     * neither in the floor nor behind the plane, however the land lay that they came from.
     */
    public Vec3 standing(final Vec3 p, final double broad, final double tall) {
        final Place at = place(p);
        final double aside = (wide - broad) / 2 - 0.01;
        // in somebody's own castle the corners under the lintel may be filled
        return point(Math.clamp(at.right(), -aside, aside), Math.clamp(at.up(), 0, Math.max(0, high - 1 - tall)), Math.min(at.ahead(), 0));
    }

    /** How far a place is from the opening, in blocks, and 0 in it. */
    public double away(final Vec3 from) {
        final Place p = place(from);
        final double right = Math.max(Math.abs(p.right()) - wide / 2, 0), up = Math.max(Math.max(-p.up(), p.up() - high), 0), ahead = Math.max(Math.max(-p.ahead(), p.ahead() - deep), 0);
        return Math.sqrt(right * right + up * up + ahead * ahead);
    }

    /** The whole opening, for the question whether it is in view. */
    public AABB box() {
        return new AABB(point(-wide / 2, 0, 0), point(wide / 2, high, deep));
    }
}
