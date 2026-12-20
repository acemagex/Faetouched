package dev.acemagex.knack.api;

import net.minecraft.server.level.ServerPlayer;

/** A charge asked of a knack (the quantity {@code knack:charge}). Server. Since 0.1.0. */
public record ChargeQuery<S>(ServerPlayer player, KnackContext<S> knack) { }
