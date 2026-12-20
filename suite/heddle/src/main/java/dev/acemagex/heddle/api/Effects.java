package dev.acemagex.heddle.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The effect slot's server side (H7): sends an {@link EffectCall} in Heddle's own message ({@code heddle:effect}), and
 * since 0.11.0 an {@link EffectRun} in {@code heddle:effect_run} (a timed one's stop in {@code heddle:effect_stop}).
 * Implemented by Heddle only; reached through {@link HeddleApi#effects()}. Server thread.
 *
 * <p>Since 0.10.0.
 */
public interface Effects {

    /**
     * Sends the call to every player tracking the anchor's place: the players the chunk holding the point is sent to for
     * a face or zone point (a zone point needs a zone target); for an entity point, the players tracking the entity and
     * the entity itself, if a player. Nothing is sent when the entity is not loaded in {@code level} or the target is not
     * a zone for a zone point.
     */
    void play(ServerLevel level, EffectCall call);

    /**
     * The same, to every such player but {@code except}, who played it on their own client already ({@code ClientEffects}).
     * For an entity point the players are those the entity's chunk is sent to (NeoForge sends to an entity's trackers only
     * all together), which for an entity a player can see are the same.
     */
    void play(ServerLevel level, EffectCall call, ServerPlayer except);

    /** Sends the call to one player only. */
    void play(ServerPlayer player, EffectCall call);

    /**
     * Plays a run once ({@code ticks} 0; refused otherwise): at its anchor or between its two anchors, sent in
     * {@code heddle:effect_run} to the players tracking the first anchor's place. Since 0.11.0.
     */
    void play(ServerLevel level, EffectRun run);

    /** The same, to every such player but {@code except}, who played it on their own client already. Since 0.11.0. */
    void play(ServerLevel level, EffectRun run, ServerPlayer except);

    /**
     * Starts a timed run ({@code ticks} 1 or more; refused otherwise), sent to the players tracking its first anchor's
     * place and, while it lasts, to any player who starts tracking it later (the chunk holding the anchor sent to them, or
     * the anchor's entity tracked). Since 0.11.0.
     */
    EffectHandle start(ServerLevel level, EffectRun run);

    /** The same, never sent to {@code except} (late or not), who started it on their own client. Since 0.11.0. */
    EffectHandle start(ServerLevel level, EffectRun run, ServerPlayer except);
}
