package dev.acemagex.heddle.api.client;

/**
 * Cues drawn on block faces in the world: a translucent quad on each face a cue covers, lifted a hair off the face,
 * drawn before the translucent terrain (NeoForge's {@code RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES} since 0.7.1;
 * 0.7.0 drew after the particles), so water and stained glass in front of a cue tint it. Implemented by Heddle
 * only; reached through {@link HeddleClientApi#cues()}. Client thread only. The player's client setting
 * {@code cue_opacity} in {@code heddle-client.toml} scales every cue's alpha.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/client-cues-and-hud.md).
 */
public interface BlockCues {

    /** Shows a cue in the client's current level until it is removed or the level changes. */
    CueHandle show(BlockCue cue);
}
