/**
 * Stint's public surface: the only package of Stint (with {@code api.client}) that other mods may name, and only a mod
 * that declares Stint a required dependency. Everything outside it is internal and may change in any release.
 *
 * <p>A system mod registers step types and live mechanics in {@code RegisterStintEvent}, begins stints on targets it
 * found through {@code StintApi.stints()}, reads records through {@code StintApi.records(server)}, and listens to
 * Stint's events. A pack declares target files and sequence files as data. Docs: suite/stint/docs/; rules:
 * suite/README.md; the design record: knowledge/archive/suite-api-sketches/stint/api-sketch-0.1.md.
 *
 * <p><b>Who implements what.</b> A mod implements {@code StepType}, {@code LiveMechanic} and {@code ActForm} and, on the client,
 * {@code StepClient} and {@code LiveClient} (they may only gain {@code default} methods). Only Stint implements
 * {@code StepContext}, {@code LiveContext}, {@code Stints}, {@code StintRecords}, {@code RecordView},
 * {@code StepView}, {@code Recordings}, {@code RecordedAt}, {@code StintRecording}, {@code StintReplay} and {@code StintApi.Services}, posts its events and calls {@code StintApi.install}; those may gain
 * methods in any minor release.
 */
package dev.acemagex.stint.api;
