package net.faetouched.fixes.fix.small;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * How much of another mod's fixed push fits a small body. A push made for 1.8 blocks throws a small player many times their
 * height, so it is cut to the share that is left of the body's own jump or of its own gravity: both stand in the game's
 * attributes, whoever set them. A glide whose gravity and whose every push are cut alike keeps its shape and is only slower.
 * A body of normal size or larger gets the whole push, exactly.
 */
public final class SmallPace {

    private SmallPace() {
    }

    /** The share of a length. */
    public static double length(LivingEntity body) {
        return length(body.getScale());
    }

    /** The share of a push that is a jump of some kind. */
    public static double jump(LivingEntity body) {
        return share(body, Attributes.JUMP_STRENGTH);
    }

    /** The share of a speed that falling, gliding or being carried through the air ends in. */
    public static double air(LivingEntity body) {
        return share(body, Attributes.GRAVITY);
    }

    /** The share of the speed upward that a jump has after its first tick: gravity has taken its part once. */
    public static double rise(LivingEntity body) {
        return share(body.getScale(), body.getAttributeValue(Attributes.JUMP_STRENGTH) - body.getAttributeValue(Attributes.GRAVITY),
                Attributes.JUMP_STRENGTH.value().getDefaultValue() - Attributes.GRAVITY.value().getDefaultValue());
    }

    private static double share(LivingEntity body, Holder<Attribute> of) {
        return share(body.getScale(), body.getAttributeValue(of), of.value().getDefaultValue());
    }

    static double length(float size) {
        return size > 0 && size < 1 ? size : 1;
    }

    /** @param usual what a body has with nothing changed */
    static double share(float size, double own, double usual) {
        return length(size) < 1 ? Math.max(0, own / usual) : 1;
    }
}
