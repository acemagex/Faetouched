package dev.acemagex.heddle.api.client;

/**
 * How this client draws a scene, asked for when it is put ({@link Scenes#put(net.minecraft.resources.ResourceLocation,
 * dev.acemagex.heddle.api.Scene, SceneLook)}) and changed while it is shown ({@link SceneHandle#look(SceneLook)}). It is no
 * part of the scene: it is neither stored nor sent.
 *
 * @param front  drawn over the finished world: no block, creature, water, rain or particle covers it, and no other scene,
 *               cue or outline. Within it, and among all scenes in front, things cover each other by their distance. Its
 *               props and texts only: ribbons, decals, meters and bodies, and props drawn by GeckoLib or by an entity,
 *               stay among the blocks. Picking is unchanged. The screen's own things lie over it
 * @param bright its props are drawn in full light, at night as at noon, instead of the light where they are; an entity
 *               that stands for a prop keeps its own. A text always is
 * @param tint   a colour laid over each of its props, argb, the alpha its strength: 0 leaves the prop as it is, 255 shows
 *               nothing but the colour, in the prop's shape. As a drawing in {@code Blend.TINT} colours its surface. An
 *               entity that stands for a prop keeps its own look; drawings have colours of their own. Since 0.33.0
 * @param alpha  how much of its props is seen, 0 to 1, times each prop's own alpha; at 0 they are picked only. Since 0.33.0
 *
 * <p>Since 0.27.0.
 */
public record SceneLook(boolean front, boolean bright, int tint, float alpha) {

    public SceneLook {
        if (!(alpha >= 0 && alpha <= 1)) throw new IllegalArgumentException("a scene's alpha is 0 to 1, not " + alpha);
    }

    /** A look with no tint, in which each prop has its own alpha. */
    public SceneLook(final boolean front, final boolean bright) {
        this(front, bright, 0, 1F);
    }

    /** Among the blocks, in the light where it is: every scene put without a look. */
    public static final SceneLook USUAL = new SceneLook(false, false);
    /** Drawn over the world and in full light. */
    public static final SceneLook FRONT = new SceneLook(true, true);

    /** This look with another colour (argb, the alpha its strength). Since 0.33.0. */
    public SceneLook withTint(final int argb) {
        return new SceneLook(front, bright, argb, alpha);
    }

    /** This look with another alpha. Since 0.33.0. */
    public SceneLook withAlpha(final float a) {
        return new SceneLook(front, bright, tint, a);
    }
}
