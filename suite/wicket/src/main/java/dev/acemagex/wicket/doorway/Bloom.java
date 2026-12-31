package dev.acemagex.wicket.doorway;

/** How an orb shrinks away and its wheel grows out of the same place, and back. It can turn round at any moment, without a jump. */
public final class Bloom {

    private static final double ALL = Feel.ORB_GOES + Feel.WHEEL_COMES;

    /** Seconds on the way from the orb to the wheel. */
    private double gone;
    private boolean open;

    public void open(final boolean now) {
        open = now;
    }

    /** What is wanted, not how far it is. */
    public boolean isOpen() {
        return open;
    }

    public void step(final double seconds) {
        gone = Math.clamp(gone + (open ? seconds : -seconds), 0, ALL);
    }

    /** The orb's size, 1 for all of it. */
    public double orb() {
        return 1 - smooth(gone / Feel.ORB_GOES);
    }

    public double wheel() {
        return smooth((gone - Feel.ORB_GOES) / Feel.WHEEL_COMES);
    }

    static double smooth(final double x) {
        final double k = Math.clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Something that goes from one place to another and back, and can turn round on the way. */
    public static final class Way {

        private double gone;

        public void step(final boolean there, final double seconds) {
            gone = Math.clamp(gone + (there ? seconds : -seconds) / Feel.LOW_COMES, 0, 1);
        }

        /** 0 at the one, 1 at the other. */
        public double now() {
            return smooth(gone);
        }
    }

    /** Something that turns green and grows while it is looked at. */
    public static final class Hover {

        private double now;

        public void step(final boolean looked, final double seconds) {
            now += ((looked ? 1 : 0) - now) * -Math.expm1(-seconds / Feel.HOVER);
        }

        /** 0 to 1. */
        public double now() {
            return now;
        }

        public double size() {
            return 1 + Feel.GROWS * now;
        }
    }
}
