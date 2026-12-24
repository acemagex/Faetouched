package dev.acemagex.heddle.client;

import net.minecraft.world.phys.Vec3;

/**
 * Whether a view of the world is the player's own or one through a portal (0.27.0). Immersive Portals draws what is behind
 * a portal as a whole level of its own, from a camera moved through it, and a portal may lead into the same dimension. The
 * player's own camera is at their eye or, seen from outside, straight back from it along its look. Plain, tested without a
 * game. Internal.
 */
final class OwnView {

    /** How far beside its line the own camera may be: the game lowers and lifts it smoothly, and a bed moves it. */
    static final double BESIDE = 1;
    /** How far back the own camera may be, seen from outside: the game's 4 blocks, with room for a larger player. */
    static final double BACK = 16;

    private OwnView() {
    }

    /** {@code look} is the camera's own, of length 1; {@code outside}: whether it is set back from the eye. */
    static boolean is(final Vec3 eye, final Vec3 camera, final Vec3 look, final boolean outside) {
        final Vec3 off = eye.subtract(camera);
        final double ahead = outside ? Math.max(0, Math.min(BACK, off.dot(look))) : 0;
        return off.subtract(look.scale(ahead)).lengthSqr() <= BESIDE * BESIDE;
    }
}
