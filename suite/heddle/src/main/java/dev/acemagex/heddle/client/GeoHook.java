package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.heddle.api.GeoRef;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;

/**
 * What Heddle's GeckoLib hook does (suite/heddle/docs/scenes-props-and-drawings.md): draw one prop's GeckoLib model in a pose stack
 * already set to the prop's posed frame (floor centre on the pivot), looping the animation its state names. Implemented
 * only by {@code dev.acemagex.heddle.compat.geckolib.client.GeoProps}, loaded when GeckoLib is present. Internal.
 */
public interface GeoHook {

    /** One prop to draw: its identity for its animation state, its files, its state, its light, its opacity, the type to draw it in (null: the model's own), the partial tick. */
    record Draw(Object key, GeoRef geo, String state, int light, float alpha, @Nullable RenderType type, float partial) { }

    /** Draws the prop; false when it could not (its files are missing), so the block model is drawn instead. */
    boolean draw(PoseStack pose, MultiBufferSource buffers, Draw draw);

    /** Forgets the props not drawn this frame (their animation state). Once the whole frame is drawn: a portal draws the scenes more than once in it. */
    void endFrame();

    /** Forgets every prop (the level changed). */
    void clear();
}
