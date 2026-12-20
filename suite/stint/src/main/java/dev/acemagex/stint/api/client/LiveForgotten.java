package dev.acemagex.stint.api.client;

import dev.acemagex.heddle.api.TargetIdentity;

/** What {@link LiveClient#forgotten} is handed (Stint 0.9.0). Read by accessor, never by a record pattern. */
public record LiveForgotten(TargetIdentity record) { }
