package dev.acemagex.dwindle.client;

import dev.acemagex.dwindle.tiny.Rough;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Whether the player at this computer climbs, while tiny. The keys they press are known only here. */
public final class Climbing {

    /** Whether they held on to a wall when the game asked last. */
    private static boolean holding;

    private Climbing() {
    }

    /**
     * On a ladder or a vine that they touch, always; on a rough wall while they press against it. Who then lets go of all keys slides down
     * beside it, and who turns away leaves it. Sneaking holds on to a wall, as on a
     * ladder, but doesn't take hold: a wall jump begins with the same key.
     *
     * @param own the game's answer, which other mods may have changed
     */
    public static boolean climbs(final LocalPlayer body, final boolean own) {
        // somebody else's reason: no ladder is where they stand
        if (own && !body.getInBlockState().isLadder(body.level(), body.blockPosition(), body)) return true;
        if (Rough.hangs(body)) return true;
        if (body.getAbilities().flying || body.isFallFlying()) holding = false;
        else if (body.isShiftKeyDown()) holding = holding && Rough.beside(body);
        else {
            final Vec3 way = wants(body);
            holding = way.lengthSqr() > 0 ? Rough.against(body, way) : holding && !body.onGround() && Rough.beside(body);
        }
        return holding;
    }

    /** Which way the keys lead, turned as they look: {@code Entity.moveRelative}. */
    private static Vec3 wants(final LocalPlayer body) {
        final double turn = Math.toRadians(body.getYRot());
        final double left = body.input.leftImpulse;
        final double ahead = body.input.forwardImpulse;
        return new Vec3(left * Math.cos(turn) - ahead * Math.sin(turn), 0, ahead * Math.cos(turn) + left * Math.sin(turn));
    }
}
