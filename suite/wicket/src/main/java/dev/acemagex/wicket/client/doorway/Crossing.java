package dev.acemagex.wicket.client.doorway;

import dev.acemagex.wicket.doorway.Doorway;
import net.minecraft.Util;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** The step through the doorway: whoever waits in the world goes on exactly where, how and as fast as the one from the castle. */
public final class Crossing {

    /** Milliseconds in which the view makes up what the land over there left no room for. */
    private static final double MAKES_UP = 250;

    private static Vec3 rest = Vec3.ZERO;
    private static long since;

    private Crossing() {
    }

    static void take(final Doorway door, final Portals portals, final LocalPlayer here, final LocalPlayer there) {
        final Doorway.Arrival to = new Doorway.Arrival(there.position(), there.getYRot());
        final Vec3 now = door.through(here.position(), to), before = door.through(new Vec3(here.xo, here.yo, here.zo), to);
        // they walk the step themselves, so that no step ends in a wall
        there.move(MoverType.SELF, now.subtract(there.position()));
        final Vec3 missing = now.subtract(there.position()), last = before.subtract(missing);
        there.xo = there.xOld = last.x;
        there.yo = there.yOld = last.y;
        there.zo = there.zOld = last.z;
        rest = missing.lengthSqr() < 1e-8 ? Vec3.ZERO : missing;
        since = Util.getMillis();
        there.setDeltaMovement(door.throughTurned(here.getDeltaMovement(), to));
        there.setYRot(door.through(here.getYRot(), to));
        there.setXRot(here.getXRot());
        there.yRotO = door.through(here.yRotO, to);
        there.xRotO = here.xRotO;
        there.yHeadRot = there.yHeadRotO = there.getYRot();
        there.yBodyRot = there.yBodyRotO = there.getYRot();
        there.yBob = door.through(here.yBob, to);
        there.yBobO = door.through(here.yBobO, to);
        there.xBob = here.xBob;
        there.xBobO = here.xBobO;
        there.input = here.input;
        there.setSprinting(here.isSprinting());
        sway(here, there);
        portals.forgetTheStep();
    }

    /** The view sways with the steps of the one who walks, on both sides of the door alike. */
    static void sway(final LocalPlayer from, final LocalPlayer to) {
        to.walkDist = from.walkDist;
        to.walkDistO = from.walkDistO;
        to.bob = from.bob;
        to.oBob = from.oBob;
    }

    /** How far the view still stands beside the player. Asked with every picture of any world. */
    public static Vec3 rest() {
        if (rest == Vec3.ZERO) return rest;
        final double k = (Util.getMillis() - since) / MAKES_UP;
        if (k >= 1) {
            rest = Vec3.ZERO;
            return rest;
        }
        return rest.scale(1 - k * k * (3 - 2 * k));
    }
}
