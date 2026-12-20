package dev.acemagex.knack.behaviour.speed;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * The arithmetic of the guarded fall, and the names of Knack's speed modifiers. A modifier is
 * {@code knack:speed/<namespace>/<path>}, one per knack, {@code ADD_MULTIPLIED_TOTAL} with the amount
 * {@code multiplier - 1}, so each multiplies the break speed by its own factor and can be divided out alone.
 */
public final class SpeedGuard {

    /** The path prefix of every Knack speed modifier. */
    public static final String PREFIX = "speed/";

    private SpeedGuard() {
    }

    /** One Knack modifier as a client holds it: the factor it applies, and the most this side allows it. */
    public record Applied(double applied, double allowed) { }

    /**
     * The factor that brings the speed down to what this side allows: the product of {@code allowed / applied} over the
     * modifiers that apply more than allowed. Never above 1, so the guard only ever lowers a speed: a rise waits for the
     * server's modifier.
     */
    public static double factor(final List<Applied> modifiers) {
        double f = 1;
        for (final Applied a : modifiers) {
            if (!(a.applied() > 0) || !Double.isFinite(a.applied())) continue;
            final double allowed = Double.isFinite(a.allowed()) ? Math.max(1, a.allowed()) : 1;
            if (allowed < a.applied()) f *= allowed / a.applied();
        }
        return f;
    }

    /** The modifier's ID for a knack: {@code knack:speed/<namespace>/<path>}. */
    public static ResourceLocation modifierId(final ResourceLocation knack) {
        return ResourceLocation.fromNamespaceAndPath("knack", PREFIX + knack.getNamespace() + "/" + knack.getPath());
    }

    /** The knack a modifier ID names, when it is one of Knack's speed modifiers. */
    public static Optional<ResourceLocation> knackOf(final ResourceLocation modifier) {
        if (!"knack".equals(modifier.getNamespace()) || !modifier.getPath().startsWith(PREFIX)) return Optional.empty();
        final String rest = modifier.getPath().substring(PREFIX.length());
        final int slash = rest.indexOf('/');
        if (slash <= 0 || slash == rest.length() - 1) return Optional.empty();
        return Optional.ofNullable(ResourceLocation.tryBuild(rest.substring(0, slash), rest.substring(slash + 1)));
    }

    /**
     * Whether the server still keeps a modifier whose knack left the held stack at {@code since}: for Knack's margin
     * ({@code KnackRuns.MARGIN_TICKS}), so a stack the server replaced reaches the client before the speed falls there.
     */
    public static boolean holdsAfterLeaving(final long since, final long clock) {
        return clock - since < dev.acemagex.knack.api.KnackRuns.MARGIN_TICKS && clock >= since;
    }

    /** What a client allows a knack's modifier: what its own view says, and 1 outside survival or for a knack not held. */
    public static double allowed(final boolean survival, final boolean held, final double fromView) {
        return survival && held ? Math.max(1, fromView) : 1;
    }

    /** The modifier's amount for a multiplier (a multiplier of 1 or less is no modifier). */
    public static double amount(final double multiplier) {
        return Math.max(0, multiplier - 1);
    }
}
