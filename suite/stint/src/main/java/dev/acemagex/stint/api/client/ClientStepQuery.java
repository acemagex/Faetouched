package dev.acemagex.stint.api.client;

/** What a step's client half is told: the record and the step, as the client holds them. Read by accessor. */
public record ClientStepQuery(ClientRecord record, ClientStep step) { }
