package dev.acemagex.helve.client;

import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.helve.Helve;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One fan as it stands: around the crosshair of the player it opened for, whatever it is about, since what lights up under
 * the crosshair is what they pick. {@code eye}, {@code ahead}, {@code right}, {@code up} and {@code feet} are as they were then.
 *
 * @param step how far the player had come in the last tick
 * @param spot what the crosshair lay on then, as far away as the thing the fan is about
 */
record OpenFan(int number, boolean flat, FanRing ring, Vec3 eye, Vec3 step, Vec3 ahead, Vec3 right, Vec3 up, Vec3 spot, Vec3 feet, TargetIdentity target, FanHand hand) {

    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, "fan");
    /** Ticks after it opened in which a second click may still be the first one's, and how far beside it the view may lie. */
    private static final int SETTLING = 8;
    private static final double STEADY = Math.toRadians(4);
    /** Blocks a tick, a little more than a jump at a sprint: who falls or flies faster is not walking between two clicks. */
    private static final double LONGEST_STEP = 0.4;

    /** Where the crosshair meets the ring's plane. */
    record Aim(double right, double up) {
        static final Aim MIDDLE = new Aim(0, 0);
    }

    /**
     * @param step how far the player has come in the last tick
     * @param yaw degrees, which say where right is for a player who looks straight up or down
     */
    static OpenFan at(final int number, final boolean flat, final FanRing ring, final Vec3 about, final ResourceKey<Level> level, final Vec3 eye, final Vec3 step, final Vec3 view,
            final float yaw, final Vec3 feet, final FanHand hand) {
        final Vec3 right = right(view, yaw);
        final TargetIdentity target = TargetIdentity.of(KIND, level, new TargetId.AtBlock(BlockPos.containing(eye.add(view.scale(FanRing.REACH)))));
        return new OpenFan(number, flat, ring, eye, step, view, right, right.cross(view), eye.add(view.scale(about.distanceTo(eye))), feet, target, hand);
    }

    /** The level way to the right of a view; {@code yaw}, in degrees, says it for one straight up or down. */
    static Vec3 right(final Vec3 view, final float yaw) {
        final double turn = Math.toRadians(yaw);
        return view.horizontalDistance() < 0.1 ? new Vec3(-Math.cos(turn), 0, -Math.sin(turn)) : new Vec3(-view.z, 0, view.x).normalize();
    }

    /** Whether a click now may still be the second of two quick ones, made before the player saw the fan. */
    static boolean early(final int age) {
        return age <= SETTLING;
    }

    Vec3 middle() {
        return eye.add(ahead.scale(FanRing.REACH));
    }

    /**
     * What the player points at, null for nothing. The ring stays in its place, so it slides from under the crosshair of one
     * who walks: a quick second click counts as one on the middle all the same.
     *
     * @param age ticks since it opened
     * @param stepNow how far the player has come in the last tick
     */
    Aim aimed(final int age, final Vec3 from, final Vec3 stepNow, final Vec3 view) {
        return early(age) && steady(from, stepNow, view) ? Aim.MIDDLE : pointed(from, view);
    }

    /**
     * Whether the view is still that of the first click. A player aims in a picture drawn between two ticks, so with an eye that
     * may be a whole step behind the one the game has by now: 5 degrees at a sprint, at either click.
     */
    private boolean steady(final Vec3 from, final Vec3 stepNow, final Vec3 view) {
        final Vec3 to = spot.subtract(from);
        final Vec3 then = walked(step);
        final Vec3 now = walked(stepNow);
        return Stream.of(to, to.subtract(then), to.add(now), to.subtract(then).add(now)).anyMatch(t -> beside(view, ahead, t.normalize()) <= STEADY);
    }

    private static Vec3 walked(final Vec3 step) {
        return step.length() <= LONGEST_STEP ? step : step.normalize().scale(LONGEST_STEP);
    }

    /** A flat ring turns with the eye and stays put as the player walks; one in the world stands where it is. */
    private Aim pointed(final Vec3 from, final Vec3 view) {
        final Vec3 to = flat ? ahead.scale(FanRing.REACH) : middle().subtract(from);
        final double facing = view.dot(ahead);
        final double along = to.dot(ahead);
        if (facing < 0.1 || along <= 0.05) return null;
        final Vec3 at = view.scale(along / facing).subtract(to);
        return new Aim(at.dot(right), at.dot(up));
    }

    /**
     * The angle between a view and the nearest way from {@code a} to {@code b}. A player who walks between two clicks keeps
     * looking the same way, or at the same spot, or does something between the two.
     */
    private static double beside(final Vec3 view, final Vec3 a, final Vec3 b) {
        final Vec3 across = a.cross(b);
        if (across.lengthSqr() > 1e-6) {
            final Vec3 n = across.normalize();
            if (a.cross(view).dot(n) >= 0 && view.cross(b).dot(n) >= 0) return Math.asin(Mth.clamp(Math.abs(view.dot(n)), 0, 1));
        }
        return Math.acos(Mth.clamp(Math.max(view.dot(a), view.dot(b)), -1, 1));
    }
}
