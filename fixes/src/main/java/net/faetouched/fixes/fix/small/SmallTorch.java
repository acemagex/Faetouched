package net.faetouched.fixes.fix.small;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

/**
 * Fixes {@code lambdynlights_small_torch} and {@code iris_small_torch}: how far a light in a small hand shines on the large world.
 * Whoever is half as large as ever, or larger, gets every number as it was: they still live among the large blocks.
 */
public final class SmallTorch {

    /** As far as LambDynamicLights lets a light reach that is carried, in blocks. */
    static final double REACH = 7.75;

    /** The large world has one light for each whole block: with less than this it would jump from block to block. */
    static final double LEAST = 2;

    /** From this size down it gets less. Somebody of 1/32 among blocks of 1/16 is as tall as somebody half as large among whole ones. */
    static final float WHOLE = 0.5F;

    private SmallTorch() {
    }

    /**
     * @param level  what LambDynamicLights gives to a block
     * @param light  how strongly the light shines where it is
     * @param source who carries it
     */
    public static double onBlock(double level, int light, Object source) {
        return source instanceof LivingEntity body ? onBlock(level, light, body.getScale()) : level;
    }

    static double onBlock(double level, int light, float size) {
        final double reach = Math.max(LEAST, REACH * size / WHOLE);
        if (level <= 0 || reach >= REACH) return level;
        // what it lost on the way, it loses on a shorter one
        return Math.max(0, light - (light - level) * REACH / reach);
    }

    /** What a shader pack is told of the light in the player's own hand. */
    public static int inHand(int light) {
        final LivingEntity player = Minecraft.getInstance().player;
        return player == null ? light : inHand(light, player.getScale());
    }

    /**
     * A pack takes the distance from the eyes, but never as less than some blocks, so that the ground at one's feet isn't glaring. To
     * somebody tiny all about them is that near. With half the light it is as bright as what a large one sees some blocks away.
     */
    static int inHand(int light, float size) {
        return size >= WHOLE ? light : Math.round(light * (1 + size / WHOLE) / 2);
    }
}
