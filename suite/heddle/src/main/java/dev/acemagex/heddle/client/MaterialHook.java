package dev.acemagex.heddle.client;

import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What Heddle's Iris hook does (suite/heddle/docs/own-faces.md): tells a shader pack which block the next faces show.
 * Implemented only by {@code dev.acemagex.heddle.compat.iris.client.IrisMaterials}, loaded when Iris is present. Internal.
 */
public interface MaterialHook {

    /** Without Iris nobody asks. */
    MaterialHook NONE = (renderer, shows) -> false;

    /**
     * @param renderer what draws the faces
     * @param shows    null for the block that stands there itself
     * @return whether a shader pack is on
     */
    boolean show(Object renderer, @Nullable BlockState shows);
}
