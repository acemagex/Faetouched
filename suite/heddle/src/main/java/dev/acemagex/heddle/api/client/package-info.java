/**
 * Heddle's public client surface (since 0.7.0): the services and types that name the game's client classes, so they
 * live under a {@code client} package and are reached only on a physical client (suite/README.md, rule 4). It is part
 * of Heddle's {@code api}: other mods may name it, and it names none of Heddle's internal classes.
 *
 * <p>Cues on block faces ({@link BlockCues}, {@link BeatCue}), reached through {@link HeddleClientApi}.
 *
 * <p><b>Who implements what.</b> Implemented by mods: {@link CueColour}. Implemented by Heddle only: {@link BlockCues}
 * and {@link CueHandle}. Documentation for mod authors: suite/heddle/docs/client-cues-and-hud.md.
 */
package dev.acemagex.heddle.api.client;
