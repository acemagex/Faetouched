package dev.acemagex.heddle.api.client;

/**
 * How this client draws a scene, asked for when it is put ({@link Scenes#put(net.minecraft.resources.ResourceLocation,
 * dev.acemagex.heddle.api.Scene, SceneLook)}). It is no part of the scene: it is neither stored nor sent.
 *
 * @param front  drawn over the finished world: no block, creature, water, rain or particle covers it, and no other scene,
 *               cue or outline. Within it, and among all scenes in front, things cover each other by their distance. Its
 *               props and texts only: ribbons, decals, meters and bodies, and props drawn by GeckoLib or by an entity,
 *               stay among the blocks. Picking is unchanged. The screen's own things lie over it
 * @param bright its props are drawn in full light, at night as at noon, instead of the light where they are; an entity
 *               that stands for a prop keeps its own. A text always is
 *
 * <p>Since 0.27.0.
 */
public record SceneLook(boolean front, boolean bright) {

    /** Among the blocks, in the light where it is: every scene put without a look. */
    public static final SceneLook USUAL = new SceneLook(false, false);
    /** Drawn over the world and in full light. */
    public static final SceneLook FRONT = new SceneLook(true, true);
}
