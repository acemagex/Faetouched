package dev.acemagex.heddle.api;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * How lengths, paces and pushes follow the size of a body (docs/body-size.md). The game's size attribute changes a body's box, its
 * eyes and its model, and nothing else: whoever has a length or a push of its own asks here what it is for a smaller body. Plain
 * arithmetic, the same on both sides. A body of normal size or larger keeps every number as it is.
 *
 * <p>Since 0.30.0.
 */
public final class BodySize {

    /** The size that factors are given for: a sixteenth, at which a player is 11 cm tall. */
    public static final double SIXTEENTH = 1 / 16.0;

    private BodySize() {
    }

    /** The size of a body now, whatever set it: 1 for a normal one, and for what isn't alive. */
    public static double of(final Entity body) {
        return body instanceof LivingEntity alive ? alive.getScale() : 1;
    }

    /** What a length on or beside a body is multiplied by, such as how far before the eyes something starts. */
    public static double length(final double size) {
        return size > 0 && size < 1 ? size : 1;
    }

    /**
     * What a pace or a push is multiplied by, where true proportion isn't wanted. It is chosen for a body of a sixteenth, and other
     * sizes follow by the same power, so that it is 1 for a normal body and changes evenly in between.
     *
     * @param atSixteenth the factor for a body of {@link #SIXTEENTH}, more than 0
     */
    public static double factor(final double atSixteenth, final double size) {
        if (!(atSixteenth > 0) || Double.isInfinite(atSixteenth)) throw new IllegalArgumentException("a factor must be more than 0, not " + atSixteenth);
        return size > 0 && size < 1 ? Math.pow(atSixteenth, Math.log(size) / Math.log(SIXTEENTH)) : 1;
    }
}
