package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Scene;
import java.util.Optional;

/**
 * A shown scene. Lasts until the scene is removed or the level changes (a respawn, travel, leaving the world); then
 * {@link #shown()} is false and every call does nothing. Implemented by Heddle only. Client thread only.
 *
 * <p>Since 0.10.0.
 */
public interface SceneHandle {

    /** The scene as last put, with this client's local stamps. */
    Scene scene();

    boolean shown();

    /**
     * Draws the scene in another look from now on, until the next change or put. Cheap: meant for a tint or an alpha that
     * changes from frame to frame or tick to tick (a pulse, a fade). Since 0.33.0.
     */
    void look(SceneLook look);

    /** A ribbon of this scene, to feed while it draws (interface point 4). */
    Optional<RibbonHandle> ribbon(String key);

    /** A meter's fill, overridden on this client from now on (a countdown the mod works out itself). */
    void meterFill(String key, Drawing.MeterFill fill);

    /**
     * A drawing stamped on this client alone (a crack under the player's own hit), until the next {@code put} drops it.
     * A body ({@link Drawing.Body}) is refused: it comes with the scene (since 0.13.0).
     */
    void putDrawing(Drawing drawing);

    void removeDrawing(String key);

    /** A body of this scene, to change and read on this client (since 0.13.0). */
    Optional<BodyHandle> body(String key);
}
