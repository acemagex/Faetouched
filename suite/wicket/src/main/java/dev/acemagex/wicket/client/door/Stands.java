package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.doorway.Doorway;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The castle's door in the world that the player came into by it. It stands where they came out for as long as they stay near, and
 * the castle lives on behind it. Then it goes, and with it the way back.
 */
final class Stands {

    /** Whoever draws it has so long to let it vanish. */
    private static final long VANISHES_NS = 3_000_000_000L;

    private static Beyond.Standing door;
    private static ClientLevel in;
    private static int ids;

    private Stands() {
    }

    /** @param sill where whoever waited stood before the step, and {@code yaw} the way they looked */
    static void comes(final ClientLevel level, final Vec3 sill, final float yaw) {
        door = new Beyond.Standing(++ids, sill, yaw, true, false, Util.getNanos());
        in = level;
    }

    /** What stands in this land now. */
    static List<Beyond.Standing> all(final ClientLevel level) {
        if (door == null) return List.of();
        if (door.goes() && Util.getNanos() - door.since() > VANISHES_NS) {
            forget();
            return List.of();
        }
        return level == in ? List.of(door) : List.of();
    }

    /** Whether its owner may still walk back. */
    static boolean isOpen() {
        return door != null && !door.goes();
    }

    /** Whether they have left it: too far away, in another land, or dead, since nobody comes back to life beside it. */
    static boolean isLeft(final LocalPlayer p) {
        return !isOpen() || p == null || p.level() != in || p.isDeadOrDying() || away(p.position()) >= Doorway.NEAR;
    }

    /** As the one who draws it reckons it: seen by somebody who walks back. */
    private static double away(final Vec3 feet) {
        final Doorway c = Doorway.CASTLE;
        return new Doorway(door.sill(), door.yaw() + 180, c.wide(), c.high(), c.deep()).away(feet);
    }

    static void goes() {
        if (isOpen()) door = new Beyond.Standing(door.id(), door.sill(), door.yaw(), true, true, Util.getNanos());
    }

    static void forget() {
        door = null;
        in = null;
    }
}
