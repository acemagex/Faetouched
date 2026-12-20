package dev.acemagex.knack.api;

import net.minecraft.server.level.ServerPlayer;

/** A run ended, for a reason from the fixed list. Since 0.1.0. */
public record KnackEnd<S>(ServerPlayer player, KnackDefinition<S> knack, KnackRun run, KnackEndReason reason) { }
