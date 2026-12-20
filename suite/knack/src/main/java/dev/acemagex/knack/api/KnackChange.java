package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.Activity;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** A run paused, resumed or restored. by: what outranked a paused run, empty for resumed and restored. Since 0.1.0. */
public record KnackChange<S>(ServerPlayer player, KnackDefinition<S> knack, KnackRun run, Optional<Activity> by) { }
