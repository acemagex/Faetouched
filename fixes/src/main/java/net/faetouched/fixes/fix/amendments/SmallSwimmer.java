package net.faetouched.fixes.fix.amendments;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Fix {@code amendments_small_swimmers}: Amendments' lengths in water, for a body smaller than the game's own.
 *
 * <p>Amendments holds a swimmer at the surface and lets them push off the bottom or a wall only where the water is deep
 * enough, by fixed numbers of blocks made for a body of 1.8. For one of 0.11 the water at the surface is never deep
 * enough, so they can't climb out. Whoever is of normal size or larger keeps Amendments' own numbers.
 */
public final class SmallSwimmer {

    private SmallSwimmer() {
    }

    private static float size(Entity body) {
        return body instanceof LivingEntity living ? living.getScale() : 1;
    }

    /** A length of Amendments', by this body's measure. */
    public static double length(double own, Entity body) {
        return length(own, size(body));
    }

    /** How strongly a body is drawn to its place at the surface, by the height that is missing. */
    public static double pull(double own, Entity body) {
        return pull(own, size(body));
    }

    static double length(double own, float size) {
        return size > 0 && size < 1 ? own * size : own;
    }

    /** Lengths shrink with the body, but speeds in water less so: without this the pull is too weak to hold them there. */
    static double pull(double own, float size) {
        return size > 0 && size < 1 ? own / Math.sqrt(size) : own;
    }
}
