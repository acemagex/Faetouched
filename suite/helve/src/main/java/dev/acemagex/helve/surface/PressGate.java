package dev.acemagex.helve.surface;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The checks Helve makes itself before an owner hears of anything. */
final class PressGate {

    /** Blocks past the player's own range, for a player who moved while the click travelled. */
    static final double SLACK = 1;

    private PressGate() {
    }

    /** What the checks need to know of the player. */
    record Who(boolean real, boolean alive, boolean spectator, Vec3 eye, double range) {
    }

    /** @param box the part's box in the world */
    static boolean near(final Who who, final AABB box) {
        if (!who.real() || !who.alive() || who.spectator()) return false;
        final double far = who.range() + SLACK;
        return box.distanceToSqr(who.eye()) <= far * far;
    }

    /** At most so many messages from one player in any one second of the server's ticks. */
    static final class Rate {
        private final int most;
        private long since = Long.MIN_VALUE;
        private int count;

        Rate(final int most) {
            this.most = most;
        }

        boolean take(final long tick) {
            if (since == Long.MIN_VALUE || tick - since >= 20 || tick < since) {
                since = tick;
                count = 0;
            }
            return ++count <= most;
        }
    }
}
