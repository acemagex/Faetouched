/**
 * Heddle's public surface: the only package of Heddle that other mods, the suite's own included, may name.
 * Everything outside it is internal and may change in any release.
 *
 * <p>Three registries of rule types (conditions, quantities, outcomes) that share one {@link RuleContext};
 * reading rules from JSON ({@link RuleReader}); data file versions ({@link DataFormat}); merging carriers'
 * data ({@link Mergers}); the made notice ({@link MadeEvent}); sync from server to client ({@link SyncChannel});
 * the medium interface for gas ({@link Medium}, since 0.3.0); named subjects ({@link Subject}, since 0.4.0); and a
 * bridge to vanilla's predicates and loot tables (since 0.5.0). A mod registers everything in
 * {@link RegisterHeddleEvent} and reaches the services through {@link HeddleApi}.
 *
 * <p><b>Who implements what</b> (B-114). Some interfaces here are implemented by mods, some only by Heddle:
 * <ul>
 * <li><b>Implemented by mods:</b> {@link Condition}, {@link Quantity}, {@link Outcome}, {@link ConditionType},
 * {@link QuantityType}, {@link OutcomeType}, {@link Merger} and {@link MediumEngine}. They may only ever gain
 * {@code default} methods, so a type or an engine written today keeps compiling.</li>
 * <li><b>Implemented by Heddle only:</b> {@link RuleReader}, {@link RuleTypes}, {@link Mergers}, {@link Medium},
 * {@link SyncChannel}, {@link HeddleApi.Services} and {@link RegisterHeddleEvent.Registrar}. A mod calls them and
 * never implements them (not even as a test double or a wrapper): they may gain methods in any release.</li>
 * </ul>
 *
 * <p>Documentation for mod authors: suite/heddle/docs/. Rules of the build: suite/README.md.
 */
package dev.acemagex.heddle.api;
