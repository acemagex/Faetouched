package dev.acemagex.heddle.activity;

import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.EndReason;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Heddle's own observer of the arbiter (the timed input service, suite/heddle/docs/timed-input.md): told of every pause,
 * resume and end before the owning mod's listener, and of every restored activity with the timed input it saved.
 * Internal.
 */
public interface ActivityObserver {

    void paused(ServerPlayer player, Activity activity);

    void resumed(ServerPlayer player, Activity activity);

    void ended(ServerPlayer player, Activity activity, EndReason reason);

    /** At login, before the owner's restored: the activity and the timed input saved with it, if any. */
    void restored(ServerPlayer player, Activity activity, Optional<CompoundTag> timed);
}
