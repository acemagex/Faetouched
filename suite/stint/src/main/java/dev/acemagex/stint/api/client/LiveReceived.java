package dev.acemagex.stint.api.client;

import net.minecraft.resources.ResourceLocation;

/** What {@link LiveClient#received} is handed (Stint 0.9.0): the record as the client holds it, the live step's ID, the mechanic's, and its view. Read by accessor, never by a record pattern. */
public record LiveReceived<L>(ClientRecord record, String step, ResourceLocation mechanic, L view) { }
