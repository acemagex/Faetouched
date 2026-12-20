package dev.acemagex.heddle.api;

/**
 * Where an answer of {@link InputClaims} came from. <b>Not frozen:</b> a switch over it needs a default branch.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 2.1).
 */
public enum ClaimSource {
    /** A place a mod claimed ({@link InputClaims#claim}). */
    PLACE,
    /** A kind a mod claimed ({@link InputClaims#claimKinds}). */
    KIND,
    /** A scene's pick volume under this client's crosshair now that takes the button, the hovered one or (since 0.18.2) one behind it (a client's {@code under} only). */
    SCENE
}
