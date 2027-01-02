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

    /** What LambDynamicLights takes off over the whole of {@link #REACH}. */
    private static final double FADES = 15;

    /** What is left of the light that a shader pack is told of, for the tiniest. With it the light is as faint two blocks away as a large one's is eight blocks away. */
    private static final float FAINTEST = 0.55F;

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
        // A corner of the ground gets the middle of the four blocks about it. So on a short way the light stays high near by and falls
        // late: in a straight line down the dark neighbours would take half of it from the ground at one's feet.
        final double late = 1 + 2 * (REACH - reach) / (REACH - LEAST);
        final double way = (light - level) / FADES * REACH / reach;
        return Math.max(0, light - FADES * Math.pow(way, late));
    }

    /** What a shader pack is told of the light in the player's own hand. */
    public static int inHand(int light) {
        final LivingEntity player = Minecraft.getInstance().player;
        return player == null ? light : inHand(light, player.getScale());
    }

    /**
     * A pack takes the distance from the eyes, but never as less than some blocks, so that the ground at one's feet isn't glaring. To
     * somebody tiny all about them is that near. So it is told of less light.
     */
    static int inHand(int light, float size) {
        return size >= WHOLE ? light : Math.round(light * (FAINTEST + (1 - FAINTEST) * size / WHOLE));
    }
}
