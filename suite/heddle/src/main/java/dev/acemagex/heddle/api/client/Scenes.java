package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Scenes drawn on this client (H5, H6; suite/heddle/docs/scenes-props-and-drawings.md): a mod's client half hands Heddle the scene its
 * own record describes, under an ID it registered with {@link RegisterHeddleClientEvent#scene}; Heddle draws it every
 * frame and picks it with the crosshair until it is removed or the level changes. A prop that throws while it is drawn is
 * left out by itself; any other failure stops the scene at its one target until it is removed (0.24.1). Implemented by Heddle only. Client
 * thread only.
 *
 * <p>Since 0.10.0.
 */
public interface Scenes {

    /**
     * Shows a scene under a registered ID, replacing what that ID showed at that target. Each drawing whose key and form
     * are unchanged keeps its client state (appended ribbon points, marks, a meter's override); local stamps
     * ({@link SceneHandle#putDrawing}) are dropped.
     *
     * @throws IllegalArgumentException for an ID not registered, or a zone point in a scene whose target is not a zone
     */
    SceneHandle put(ResourceLocation id, Scene scene);

    /**
     * Shows a scene as {@link #put(ResourceLocation, Scene)} does, drawn as {@code look} says: a scene in front of the world,
     * or one in full light. The look holds until the next put, which asks anew. Since 0.27.0.
     *
     * @throws IllegalArgumentException as {@link #put(ResourceLocation, Scene)}
     */
    SceneHandle put(ResourceLocation id, Scene scene, SceneLook look);

    void remove(ResourceLocation id, TargetIdentity target);

    /** Every scene under the ID. */
    void removeAll(ResourceLocation id);

    Optional<SceneHandle> get(ResourceLocation id, TargetIdentity target);

    /**
     * How much room a text takes with this player's font and language: how far under it and beside it the next thing can go. It
     * changes with the language and the resource packs, so ask again whenever things are placed, but not every frame: it lays the
     * words out anew. Since 0.25.0.
     */
    TextSize size(Drawing.Text text);
}
