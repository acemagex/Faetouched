package dev.acemagex.heddle.api.client;

/**
 * What a mod's client hears of its scenes' pick volumes, for what must show at once (a ghost preview, a growing
 * stroke): the hover entering, moving and leaving, and each pick report as Heddle sends it. A held stroke that began is
 * always heard to end, also when its scene has failed or is gone by then (since 0.24.1). Registered with
 * {@link RegisterHeddleClientEvent#scene}. Implemented by a mod; only default methods are ever added. Client thread.
 *
 * <p>Since 0.10.0.
 */
public interface SceneListener {

    default void hover(final ClientHover hover) {
    }

    default void picked(final ClientPick pick) {
    }
}
