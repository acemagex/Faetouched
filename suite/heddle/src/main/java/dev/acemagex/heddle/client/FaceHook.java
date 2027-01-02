package dev.acemagex.heddle.client;

import net.minecraft.client.resources.model.BakedModel;

/**
 * What Heddle's Sodium hook does (suite/heddle/docs/own-faces.md): has the faces of a model that are
 * {@link dev.acemagex.heddle.api.client.OwnFace} drawn with their own light and material. Implemented only by
 * {@code dev.acemagex.heddle.compat.sodium.client.SodiumFaces}, loaded when Sodium is present. Internal.
 */
public interface FaceHook {

    /** The same model, drawn so. Faces asked of it in any other way than Sodium's are plain ones. */
    BakedModel with(BakedModel model, MaterialHook materials);
}
