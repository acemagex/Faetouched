package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * One thing the arbiter tells an owner ({@link ActivityListener}): the player now, the activity, what outranked it
 * (for a pause or an end by {@link EndReason#OUTRANKED}) and why it ended (for an end). A record, so a later field
 * reaches every listener.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md); {@code note}, the owner's own word given to {@link Activity#end(String)},
 * since 0.21.0 (empty for every other change).
 */
public record ActivityChange(ServerPlayer player, Activity activity, Optional<Activity> by, Optional<EndReason> reason, Optional<String> note) {

    public ActivityChange {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(activity, "activity");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(note, "note");
    }

    /** A change with no note (the form before 0.21.0). */
    public ActivityChange(final ServerPlayer player, final Activity activity, final Optional<Activity> by, final Optional<EndReason> reason) {
        this(player, activity, by, reason, Optional.empty());
    }
}
