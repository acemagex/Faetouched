package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * One arbiter of what a player is doing. A mod registers kinds of activity with their rules
 * ({@link RegisterHeddleEvent#activityKind}), begins activities for a real player, and is told what the arbiter pauses,
 * resumes and ends. The arbiter keeps the running set on the player (saved, sent to that player only) and keeps the
 * player's own clock. Implemented by Heddle only; reached through {@link HeddleApi#activities()}.
 *
 * <p>Since 0.7.0. Documentation: suite/heddle/docs/activities.md.
 */
public interface Activities {

    /**
     * Server thread: begins an activity. Refused for a machine's stand-in player ({@code FakePlayer}, but not a {@link Worker}), for an unregistered
     * kind, for a survival-only kind outside survival, for a one-at-a-time kind with another key running, and when a
     * running activity of equal or higher priority claims what it claims; lower ones on a shared claim are paused or
     * ended by their own rules.
     */
    Begun begin(ServerPlayer player, BeginRequest request);

    /** Server thread: the running activity of this kind and key, if any. */
    Optional<Activity> get(ServerPlayer player, ResourceLocation kind, String key);

    /** Either side: the running set (on a client, the copy the server last sent). */
    List<ActivityView> list(Player player);

    /**
     * Either side: the player's own clock, in ticks, which runs only while the player is in the world. On a client it is
     * for display only (a HUD timer): nothing both sides must agree on may be worked out from it there.
     */
    long clock(Player player);

    /** Server thread: a being's worker goes: all it was doing ends as at a logout ({@link Worker#dismiss}). Since 0.32.0. */
    void dismiss(Worker worker);
}
