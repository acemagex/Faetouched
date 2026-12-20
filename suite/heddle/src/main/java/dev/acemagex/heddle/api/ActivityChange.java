package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * One thing the arbiter tells an owner ({@link ActivityListener}): the player now, the activity, what outranked it
 * (for a pause or an end by {@link EndReason#OUTRANKED}) and why it ended (for an end). A record, so a later field
 * reaches every listener.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 5).
 */
public record ActivityChange(ServerPlayer player, Activity activity, Optional<Activity> by, Optional<EndReason> reason) {

    public ActivityChange {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(activity, "activity");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(reason, "reason");
    }
}
